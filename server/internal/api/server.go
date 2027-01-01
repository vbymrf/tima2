// Package api — HTTP-поверхность бэкенда (api-overview.md).
//
// Конверты ходят как protobuf (Content-Type: application/x-protobuf); JSON в ответах —
// обвязка с base64url для бинарных полей (api-overview.md §Общее).
// Авторизация — Bearer device JWT (internal/auth); auth-эндпоинты публичные.
package api

import (
	"context"
	"encoding/base64"
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"
	"strconv"
	"sync"
	"time"

	"google.golang.org/protobuf/proto"

	"tima/server/internal/auth"
	"tima/server/internal/blob"
	"tima/server/internal/calls"
	timacrypto "tima/server/internal/crypto"
	"tima/server/internal/events"
	pb "tima/server/internal/proto"
	"tima/server/internal/ratelimit"
	"tima/server/internal/store"
)

const maxEnvelopeBytes = 4 << 20 // конверт с payload; медиа ходят через MinIO, не сюда

type Server struct {
	Store  *store.Store
	Auth   *auth.Issuer
	Blob   *blob.Client       // nil → media-эндпоинты отвечают 503
	Events *events.Bus        // nil → /ws отвечает 503, доставка только REST-историей
	Limit  *ratelimit.Limiter // nil → без лимитов частоты (dev без Redis)
	// EpochReminders — как часто напоминать тихим группам о смене ключа на новую эпоху
	// (ADR-0017 §3). Ноль — не напоминать по расписанию (тесты, разработка).
	EpochReminders time.Duration
	DevSMS         bool // TIMA_DEV_SMS=1: код из /auth/sms/request возвращается в ответе
	// DeviceTrust — режим доверия к устройствам (TIMA_DEVICE_TRUST: off|record|require; пусто —
	// record). ПЛАН-(ДУ+ИУ)-УСТРОЙСТВ-И-ИСТОРИИ Р24: строгость включает сервер, а не выпуск клиента.
	DeviceTrust string
	// Attestation — режим аттестации телефона (TIMA_ATTESTATION: off|record|require; пусто — off).
	Attestation string
	// AttestationPolicy — разрешённые корни и подписи приложения (ДУ8, Р25).
	AttestationPolicy AttestationPolicy
	// Rereg — сроки перерегистрации (ДУ9, Р51). RunRereg — смотреть на сроки в этом процессе:
	// исходы и извещения; в тестах выключено, проход зовётся руками.
	Rereg    ReregTimes
	RunRereg bool

	// Переопределение лимитов auth (0 → прод-дефолт). Для dev/тестов, где с одного
	// IP регистрируется много устройств (иначе rate limit ложно срабатывает).
	SMSPerPhone, SMSPerIP, VerifyPerCode int
	// DevicePerMin — предел запросов с одного устройства в минуту; 0 — [rlDevicePerMin].
	DevicePerMin int

	// Звонки: LiveKit-токены (nil → /calls отвечает 503). LiveKitURL клиент получает
	// для подключения к SFU.
	Calls      *calls.Issuer
	LiveKitURL string
	// CallVideo — потолок видео звонка, который получает клиент (ПЛАН-(В)-ВИДЕО.md В5б).
	// Нулевой — умолчание, 1280×720, 24 кадра/с, 800 кбит/с.
	CallVideo VideoLimits
	// CallGroups — правила группового звонка (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ, решение 4).
	CallGroups GroupCallRules
	// Rooms — управление комнатами LiveKit (закрыть, выкинуть участника).
	// nil → «завершить звонок» меняет только наше состояние, комната живёт до
	// empty_timeout, и клиент, не услышавший уведомление, продолжает публиковать.
	Rooms *calls.RoomClient

	// EscrowURL — адрес stub-анклава (ESCROW_URL); "" → /escrow/pubkey отвечает 503
	EscrowURL string
	// EscrowRegion — измерение региона в реестре ключей; "" → "ru". Заведено сразу,
	// хотя значение пока одно: добавить измерение позже — миграция всех ссылок.
	EscrowRegion string
	// EscrowOverlap — за сколько до конца эпохи клиенту отдаётся и следующий ключ.
	// 0 → неделя. Без перекрытия смена эпохи останавливает отправку у клиентов с
	// закэшированным конфигом.
	EscrowOverlap time.Duration
	escrowMu      sync.Mutex
	escrowCached  []byte
	escrowFetched time.Time

	// AppVer — последняя версия клиента для авто-обновления (nil → /app/version отдаёт 204)
	AppVer *AppVersion
	// AppVerWin — то же для ПК: отдаётся по ?platform=windows (ПЛАН-(О)-ОБНОВЛЕНИЯ.md, О1).
	//
	// Отдельное поле, а не карта платформ: платформ ровно две, и карта потребовала бы
	// проверять ключи там, где сейчас достаточно прочитать поле. Появится третья —
	// тогда и карта.
	AppVerWin *AppVersion
}

// requireActiveDevice verifies both the device JWT and the device's current
// server-side status. JWTs are otherwise valid until expiry after a revoke.
func (s *Server) requireActiveDevice(next http.HandlerFunc) http.HandlerFunc {
	return s.Auth.Require(func(w http.ResponseWriter, r *http.Request) {
		id, ok := auth.FromContext(r.Context())
		if !ok {
			writeErr(w, http.StatusUnauthorized, "unauthorized", "нужна авторизация")
			return
		}
		// До базы: шквал не должен до неё доходить (ПЛАН-(ЗШ)).
		if !devicePace(s.Limit, orDefault(s.DevicePerMin, rlDevicePerMin), w, r, id.DeviceID) {
			return
		}
		active, err := s.Store.IsActiveDevice(r.Context(), id.UserID, id.DeviceID)
		if err != nil {
			log.Printf("requireActiveDevice: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if !active {
			// Причина — экрану отключения (ДУ9, ДУ11): перерегистрация, спор, удаление личности.
			rv, _ := s.Store.RevokedDevice(r.Context(), id.DeviceID, id.UserID)
			body := revokedBody(rv)
			w.Header().Set("Content-Type", "application/json")
			w.WriteHeader(http.StatusUnauthorized)
			_ = json.NewEncoder(w).Encode(body)
			return
		}
		// Требование аттестации у этого телефона (ПЛАН-(ЗБ)-ЗАЩИТЫ-ОТ-БОТОВ ЗБ1): до свежей
		// годной аттестации — отказ во всём, кроме самой аттестации и вызова для неё.
		if !attestationPath(r) {
			demanded, err := s.Store.AttestationDemanded(r.Context(), id.DeviceID)
			if err != nil {
				log.Printf("requireActiveDevice: attestation demand: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			if demanded {
				// Заголовок — чтобы клиент узнал требование в общем месте, не разбирая тело.
				w.Header().Set(attestationHeader, "required")
				writeErr(w, http.StatusForbidden, attestationRequired,
					"Сервер просит подтвердить, что это настоящий телефон. Проверка идёт сама; пока она не пройдена, действия недоступны.")
				return
			}
		}
		// Ответ на любой запрос говорит телефону, жив ли его канал событий (ПЛАН-(СВ) §3). Проверка на nil — здесь: в
		// интерфейсе пустой указатель nil-ом уже не выглядит.
		if s.Events != nil {
			hintChannel(r, w.Header(), s.Events, s.Store, id.UserID, id.DeviceID)
		}
		next(w, r)
	})
}

// Требование аттестации (ЗБ1): код отказа и заголовок, по которому клиент его узнаёт.
const (
	attestationRequired = "attestation_required"
	attestationHeader   = "X-Tima-Attestation"
)

// attestationPath — запросы, которые пропускаются и под требованием: без них устройство не
// пройдёт аттестацию, а значит не выйдет из-под требования никогда.
func attestationPath(r *http.Request) bool {
	if r.Method != http.MethodPost {
		return false
	}
	switch r.URL.Path {
	case "/api/v1/devices/me/attestation", "/api/v1/users/me/reidentify/challenge":
		return true
	}
	return false
}

func (s *Server) Register(mux *http.ServeMux) {
	// Публичные (до токена)
	mux.HandleFunc("GET /api/v1/app/version", s.appVersion)
	mux.HandleFunc("POST /api/v1/auth/sms/request", s.smsRequest)
	mux.HandleFunc("POST /api/v1/auth/sms/verify", s.smsVerify)
	mux.HandleFunc("POST /api/v1/auth/register", s.register)
	// Под device JWT
	// Личные сообщения и состояния переписки (шаг 4).
	RegisterMessages(mux, s.Store, func() Publisher {
		if s.Events == nil {
			return nil
		}
		return s.Events
	}, s.notifier(), s.requireActiveDevice, func() bool { return s.EscrowURL != "" })
	// Чаты: архив, копии и восстановление истории (шаг 4).
	RegisterChats(mux, s.Store, s.notifier(), s.requireActiveDevice, func() string { return NormalizeDeviceTrust(s.DeviceTrust) })
	mux.HandleFunc("GET /api/v1/keys/devices", s.requireActiveDevice(s.listDeviceKeys))
	// Люди и аккаунт (шаг 4): справочник, имена, личности, удаление.
	RegisterUsers(mux, s.Store, func() IdentityTokens { return s.Auth },
		func() *ratelimit.Limiter { return s.Limit }, s.requireActiveDevice)
	// Устройства и привязка по QR (шаг 4). link/start и link/claim идут без
	// requireDevice: их зовёт устройство, у которого токена ещё нет.
	RegisterDevices(mux, s.Store, func() *ratelimit.Limiter { return s.Limit },
		func() TokenIssuer { return s.Auth }, s.notifier(), s.requireActiveDevice,
		func() string { return NormalizeDeviceTrust(s.DeviceTrust) })
	RegisterDeviceTrust(mux, s.Store, s.requireActiveDevice, func() string { return normalizeAttestation(s.Attestation) })
	// Ключ шифрования устройства на эпоху (ПЛАН-(ПС) ПС3).
	RegisterEpochKeys(mux, s.Store, time.Now, s.requireActiveDevice)
	RegisterIdentityCancel(mux, s.Store, func() IdentityTokens { return s.Auth }, s.notifier(), s.requireActiveDevice)
	RegisterReregistration(mux, s.Store, func() IdentityTokens { return s.Auth }, s.notifier(), s.requireActiveDevice)
	// Смена SIM — смена номера аккаунта (ДУ9): сроки те же, что у перерегистрации.
	RegisterPhoneChange(mux, s.Store, func() IdentityTokens { return s.Auth }, s.notifier(),
		func() ReregTimes { return s.Rereg }, s.requireActiveDevice)
	if s.RunRereg {
		go runRereg(context.Background(), s.Store, s.notifier(), func() ReregTimes { return s.Rereg })
	}
	RegisterAttestation(mux, s.Store, func() IdentityTokens { return s.Auth },
		func() string { return normalizeAttestation(s.Attestation) }, func() AttestationPolicy { return s.AttestationPolicy }, s.requireActiveDevice)
	mux.HandleFunc("GET /api/v1/escrow/pubkey", s.requireActiveDevice(s.escrowPubkey))
	mux.HandleFunc("GET /api/v1/escrow/key", s.requireActiveDevice(s.escrowKeyForChat))
	// Группы: состав, сообщения и ключи (шаг 4). Три файла держатся вместе
	// инвариантом ротации: смена состава обязана менять ключ.
	if s.EpochReminders > 0 {
		go runEpochReminders(context.Background(), s.Store,
			groupsDeps{store: s.Store, limiter: func() *ratelimit.Limiter { return s.Limit }, notifier: s.notifier()}, s.EpochReminders)
	}
	RegisterGroups(mux, s.Store, func() *ratelimit.Limiter { return s.Limit }, s.notifier(), s.requireActiveDevice,
		func() time.Duration { return s.CallGroups.orDefault().TTL },
		func() string { return NormalizeDeviceTrust(s.DeviceTrust) }, store.DeletionsOf(s.Store), store.RoleLogOf(s.Store))
	// Медиа (шаг 4): вместе с маршрутами уехало поле Blob.
	RegisterMedia(mux, s.Store, func() *blob.Client { return s.Blob }, s.notifier(), s.requireActiveDevice)
	// Каналы — первая группа, вынесенная в registrar (шаг 4 программы). Дальше
	// сюда добавляются вызовы Register<Группа>, а не строки маршрутов.
	RegisterChannels(mux, s.Store, s.notifier(), s.requireActiveDevice)
	// Выключатели обсуждения, удаление записей и модераторы канала (К3). Отдельным
	// регистратором, а не внутри каналов: у него свой узкий интерфейс, и модерация
	// будет расти отдельно от вещания.
	RegisterChannelModeration(mux, s.Store, s.requireActiveDevice)
	// Сообщества: контейнер, который связывает готовые группы и каналы. Стоит рядом с
	// каналами, потому что в них и складывается.
	RegisterCommunities(mux, s.Store, s.notifier(), func(ctx context.Context, channelID, authorID, system, text string) error {
		return store.ChannelServicePost(ctx, s.Store, channelID, authorID, system, text)
	}, s.requireActiveDevice)
	RegisterCommunityOrder(mux, store.CommunityOrderOf(s.Store), s.requireActiveDevice)
	// Секретные сущности и приглашения (ПЛАН-(СЦ) СЦ2): в секретную — только так.
	RegisterInvites(mux, s.Store, groupsDeps{store: s.Store, limiter: func() *ratelimit.Limiter { return s.Limit }, notifier: s.notifier()},
		s.notifier(), s.requireActiveDevice)
	RegisterSecret(mux, s.Store, s.requireActiveDevice)
	// Владение по ключу личности (ПЛАН-(СЦ) §6, СЦ11): цепочка, предложение и принятие передачи.
	RegisterOwnership(mux, s.Store, store.OwnershipOf(s.Store), s.notifier(), s.requireActiveDevice)
	// Удаление с месяцем на отмену (СЦ14): каналы и сообщества — удалить; все три — отменить.
	RegisterDeletion(mux, s.Store, store.DeletionsOf(s.Store), s.requireActiveDevice)
	// Переписка «сущность — человек» (СЦ15): одна лента на пару, автор стороны сущности скрыт, пять людей в сутки.
	RegisterThreads(mux, s.Store, store.ThreadsOf(s.Store), s.notifier(), s.requireActiveDevice)
	// Аватар сущности (СЦ5): ставят владелец и админ; строкам Социума — одним запросом.
	RegisterEntityAvatars(mux, s.Store, s.requireActiveDevice)
	// Коды ссылок на сущности (ПЛАН-(СЦ) §1.21): https://tim-a.ru/e/<код> — без адреса сервера.
	RegisterEntityLinks(mux, s.Store, s.requireActiveDevice)
	// Поиск сущностей (ПЛАН-(СЦ) §1.22): по имени, названию и описанию.
	RegisterEntitySearch(mux, s.Store, func() *ratelimit.Limiter { return s.Limit }, s.requireActiveDevice)
	RegisterEntityRoleLogs(mux, s.Store, s.requireActiveDevice)
	// Девятый–одиннадцатый круг Социума (СЦ18–СЦ23): админ канала, подписчики и бан с наследованием,
	// «Показывать участников», медленный режим комментариев, правка описания.
	RegisterSocialRound(mux, s.Store, s.notifier(), s.requireActiveDevice)
	// Эмоции, пальцы, комментарии к уровню 0, настройки «Описания» (ПЛАН-(СЦ) §1.18, СЦ37–СЦ40)
	RegisterReactions(mux, s.Store, s.notifier(), s.requireActiveDevice)
	// Звуковой чат в сообществе (СЦ7): вход по видимости, предел, выгнанные, ведущий, настройки.
	RegisterCommunityVoice(mux, s.Store, store.CommunityVoiceOf(s.Store), s.livekitSettings, s.notifier(), s.requireActiveDevice)
	// Закреплённое и описание (ПЛАН-(ЗО) ЗО1–ЗО2).
	RegisterShowcase(mux, s.Store, s.notifier(), s.requireActiveDevice)
	// Закреплённые группой (ПЛАН-(СЦ) СЦ12): до 20, название; прежние «…/pin» — поверх того же списка.
	RegisterPinGroups(mux, s.Store, store.PinBoardOf(s.Store), s.notifier(), s.requireActiveDevice)
	// Страна и язык человека: две задачи — отсев у клиента и региональные ленты у
	// сервера (ПЛАН-(Я)-ЯЗЫКА). Ни перевода, ни определения языка по тексту здесь нет.
	RegisterLocale(mux, s.Store, s.requireActiveDevice)
	// Копия личных данных аккаунта — книга и разделы — блобом под ключом служебной
	// группы (ПЛАН-(РЗ)-РАЗДЕЛОВ Р2а). Сервер её не читает: принимает, отдаёт, следит за ревизией.
	RegisterAccountStore(mux, s.Store, s.notifier().StoreChanged, s.requireActiveDevice)
	// Страница человека: своя лента и перенос к себе. Лента — канал, который ищут по
	// человеку, поэтому регистратор стоит рядом с каналами, а не с группами.
	RegisterFeeds(mux, s.Store, s.requireActiveDevice)
	// Стена (ПЛАН-(ОЛ) ОЛ10–ОЛ12): «Показывать», подписчики, подписка, друзья, лента друзей.
	RegisterWalls(mux, s.Store, s.requireActiveDevice)
	RegisterVirtuals(mux, s.Store, func() VirtualTokens { return s.Auth }, s.requireActiveDevice)
	RegisterNews(mux, s.Store, s.requireActiveDevice)
	RegisterStates(mux, s.Store, s.notifier(), s.requireActiveDevice)
	RegisterTransfers(mux, s.Store, func() VirtualTokens { return s.Auth }, s.requireActiveDevice)

	// Обновление токена доступа подписью устройства. Публичная по необходимости: её
	// зовут ровно тогда, когда прежний токен уже не принимается, и требовать для неё
	// токен значило бы требовать то, за чем сюда и пришли.
	RegisterDeviceToken(mux, s.Store, func() *ratelimit.Limiter { return s.Limit }, func() TokenIssuer { return s.Auth })

	// Отчёты о проблеме (ПЛАН-(Б)-ОТЛАДКИ.md, Б4). Ручка публичная: токен разбирается
	// внутри и необязателен — «не могу войти» самая частая жалоба, и требовать для неё
	// авторизацию значит её не услышать.
	RegisterProblems(mux, s.Store, func() *auth.Issuer { return s.Auth })
	// Звонки, групповые звонки и аудио-комнаты (шаг 4): сюда же уехали поля
	// Calls, Rooms и LiveKitURL — их видят только эти двенадцать маршрутов.
	RegisterCalls(mux, s.Store, s.livekitSettings, s.notifier(), s.requireActiveDevice)
	mux.HandleFunc("GET /ws", s.handleWS) // auth — первым кадром, не Bearer (websocket-events.md)
}

// livekitSettings — снимок полей звонков НА МОМЕНТ ВЫЗОВА. Передаётся функцией, а
// не значением: cmd/tima и тесты заполняют эти поля уже после Register.
func (s *Server) livekitSettings() LiveKitSettings {
	return LiveKitSettings{Issuer: s.Calls, Rooms: s.Rooms, URL: s.LiveKitURL, Video: s.CallVideo, Group: s.CallGroups}
}

// notifier — уведомитель для registrar-ов: тот же порядок доставки, что у notify,
// но без доступа к остальным полям Server.
func (s *Server) notifier() *Notifier {
	return &Notifier{store: s.Store, bus: func() Publisher {
		// Проверка на nil здесь, а не в Notifier: s.Events — указатель, и
		// nil-указатель, положенный в интерфейс, перестаёт быть nil при
		// сравнении. Publish на таком дал бы панику вместо «шины нет».
		if s.Events == nil {
			return nil
		}
		return s.Events
	}}
}

// Доставку события устройству делает Notifier (`registrar.go`), а не метод сервера.
//
// Метод `notify` здесь был и не звался **ни разу**: все ручки давно ходят через
// уведомитель, а он остался копией — с тем же порядком «сначала журнал, потом шина» и
// теми же ошибками. Переход на подсказки (П4) это и обнаружил: править пришлось бы оба.
// Копия доставки — худшее место для расхождения, и убрана она поэтому насовсем, а не
// «пока не понадобится».

func writeErr(w http.ResponseWriter, status int, code, msg string) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(map[string]string{"code": code, "message": msg})
}

// postMessage — приём конверта: protobuf → валидация размеров → подпись → хранение.
func postMessage(deps messagesDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		body, err := io.ReadAll(io.LimitReader(r.Body, maxEnvelopeBytes+1))
		if err != nil || len(body) > maxEnvelopeBytes {
			writeErr(w, http.StatusRequestEntityTooLarge, "envelope_too_large", "конверт больше 4 MiB")
			return
		}
		var env pb.Envelope
		if err := proto.Unmarshal(body, &env); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_protobuf", "конверт не парсится")
			return
		}
		if msg := validateEnvelope(&env); msg != "" {
			writeErr(w, http.StatusBadRequest, "bad_envelope", msg)
			return
		}
		// Ключ депозитария, на который завёрнут ключ сообщения, обязан быть из реестра (ADR-0012
		// «Что осталось»; ПЛАН-(ДУ+ИУ)-УСТРОЙСТВ-И-ИСТОРИИ, часть 3): иначе копия для ордера ложится под
		// ключ, которого у анклава нет, — и сообщение молча выпадает из депозитария. Проверка —
		// там, где депозитарий настроен; без него (тесты, разработка) реестр пуст.
		if deps.escrowOn != nil && deps.escrowOn() {
			if _, err := deps.store.EscrowKeyEpoch(r.Context(), env.GetEscrow().GetEscrowKeyVersion()); errors.Is(err, store.ErrEscrowKeyUnknown) {
				writeErr(w, http.StatusBadRequest, "unknown_escrow_key", "ключ депозитария этой версии неизвестен — обновите конфигурацию депозитария")
				return
			}
		}
		meta := env.GetMeta()

		// Отправитель конверта обязан совпадать с владельцем токена: чужим именем не подписаться
		id, _ := auth.FromContext(r.Context())
		if meta.GetSenderId() != id.UserID || meta.GetSenderDevice() != id.DeviceID {
			writeErr(w, http.StatusForbidden, "sender_mismatch", "sender_id/sender_device не совпадают с токеном")
			return
		}

		// Подпись: ключ устройства отправителя обязан существовать и принадлежать sender_id
		signingPub, err := deps.store.SigningKey(r.Context(), meta.GetSenderDevice(), meta.GetSenderId())
		if errors.Is(err, store.ErrDeviceUnknown) {
			writeErr(w, http.StatusForbidden, "unknown_device", "устройство отправителя не зарегистрировано")
			return
		} else if err != nil {
			log.Printf("postMessage: signing key: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		cb := timacrypto.CanonicalBytesV2(env.GetFormatVersion(), timacrypto.EnvelopeMeta{
			MessageID:       meta.GetMessageId(),
			ChatID:          meta.GetChatId(),
			SenderID:        meta.GetSenderId(),
			SenderDevice:    meta.GetSenderDevice(),
			Kind:            uint32(meta.GetKind()),
			CreatedAtUnixMs: meta.GetCreatedAtUnixMs(),
			ReplyTo:         meta.GetReplyTo(),
			EditOf:          meta.GetEditOf(),
		},
			env.GetEncryptedPayload(),
			append(append([]byte{}, env.GetEscrow().GetMlkemCt()...), env.GetEscrow().GetWrappedMessageKey()...),
			env.GetSenderEphemeralPub(),
			env.GetRatchetEnvelope(),
			env.GetKeyCommitment(),
		)
		if !timacrypto.VerifyEnvelopeSignature(signingPub, cb, env.GetSignature()) {
			writeErr(w, http.StatusForbidden, "bad_signature", "подпись конверта не прошла проверку")
			return
		}

		wrapped := make(map[string][]byte, len(env.GetWrappedKeys()))
		recipients := make([]string, 0, len(env.GetWrappedKeys()))
		for _, wk := range env.GetWrappedKeys() {
			wrapped[wk.GetRecipient()] = wk.GetWrapped()
			recipients = append(recipients, wk.GetRecipient())
		}

		// chat_id обязан быть выведен из пары «отправитель и собеседник».
		//
		// **Зачем.** Идентификатор личной переписки сервер не назначает — его считает
		// клиент из двух user_id (personalChatID, раскладка общая с Kotlin). Без этой
		// проверки посторонний, знающий оба user_id (их отдаёт справочник) и публичные
		// ключи чужих устройств (их отдаёт /keys/devices), клал бы своё сообщение
		// ВНУТРЬ чужой переписки. Прочитать её он и так не может, подделать отправителя
		// не даёт подпись, — но появиться в чужой ветке со своим именем мог.
		//
		// **Собеседник берётся из получателей**, а не из chat_id: chat_id и есть то,
		// что проверяется, и доверять ему при проверке самого себя нельзя.
		if len(recipients) > 0 {
			owners, err := deps.store.UsersOfDevices(r.Context(), recipients)
			if err != nil {
				log.Printf("postMessage: владельцы устройств: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			peers := make(map[string]struct{}, 2)
			for _, user := range owners {
				if user != id.UserID {
					peers[user] = struct{}{}
				}
			}
			switch len(peers) {
			case 0:
				// Получатели — только свои устройства. Либо это чат с самим собой, либо
				// у собеседника нет ни одного живого устройства. Проверять нечего и,
				// главное, некого защищать: в чужую переписку так не попасть.
			case 1:
				var peer string
				for user := range peers {
					peer = user
				}
				if meta.GetChatId() != personalChatID(id.UserID, peer) {
					writeErr(w, http.StatusForbidden, "chat_id_mismatch",
						"chat_id не выведен из пары отправителя и получателя")
					return
				}
			default:
				// Личная переписка — это двое. Конверт, завёрнутый на устройства
				// нескольких разных людей, — это уже группа, и путь у неё свой.
				writeErr(w, http.StatusBadRequest, "too_many_peers",
					"в личной переписке один собеседник; для нескольких есть группы")
				return
			}
		}
		if meta.GetEditOf() != 0 {
			if _, code, msg, status := checkEdit(r.Context(), deps.store, false, meta.GetChatId(), int64(meta.GetEditOf()), id.UserID, 0); code != "" {
				writeErr(w, status, code, msg)
				return
			}
		}
		clientMsgID := r.Header.Get("X-Client-Msg-Id") // дедупликация повторной отправки (api-overview: client_msg_id)
		if clientMsgID == "" {
			writeErr(w, http.StatusBadRequest, "no_client_msg_id", "нужен заголовок X-Client-Msg-Id (UUID)")
			return
		}
		// Время приёма — часы сервера (2026-10-29): порядок у всех по нему, а не по часам отправителя.
		receivedAt := time.Now().UnixMilli()
		err = deps.store.SaveMessage(r.Context(), store.Message{
			ChatID:             meta.GetChatId(),
			MessageID:          meta.GetMessageId(),
			ClientMsgID:        clientMsgID,
			SenderID:           meta.GetSenderId(),
			SenderDevice:       meta.GetSenderDevice(),
			Kind:               int32(meta.GetKind()),
			CreatedAtUnixMs:    meta.GetCreatedAtUnixMs(),
			ReplyTo:            meta.GetReplyTo(),
			FormatVersion:      int32(env.GetFormatVersion()),
			EncryptedPayload:   env.GetEncryptedPayload(),
			EscrowMlkemCt:      env.GetEscrow().GetMlkemCt(),
			EscrowWrappedKey:   env.GetEscrow().GetWrappedMessageKey(),
			EscrowKeyVersion:   int32(env.GetEscrow().GetEscrowKeyVersion()),
			SenderEphemeralPub: env.GetSenderEphemeralPub(),
			RatchetEnvelope:    env.GetRatchetEnvelope(),
			Signature:          env.GetSignature(),
			KeyCommitment:      env.GetKeyCommitment(),
			EditOf:             meta.GetEditOf(),
			WrappedKeys:        wrapped,
			ReceivedAtUnixMs:   receivedAt,
		})
		if errors.Is(err, store.ErrDuplicate) {
			w.Header().Set("Content-Type", "application/json")
			_ = json.NewEncoder(w).Encode(map[string]any{"duplicate": true, "message_id": meta.GetMessageId()})
			return
		} else if err != nil {
			log.Printf("postMessage: save: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		// Счётчик профиля отправителя (0052) — получатель переспросит карточку только при
		// разнице с запомненным. Личная переписка без группы — цвета полосы здесь нет.
		var senderRev int32
		if revs, err := deps.store.ProfileRevs(r.Context(), []string{id.UserID}); err == nil {
			senderRev = revs[id.UserID]
		}
		// Доставка адресатам: event log (+ live онлайн-устройствам) — конверт
		// с единственной обёрткой адресата. Push-очередь офлайн — итерация worker-а.
		for _, wk := range env.GetWrappedKeys() {
			single := proto.Clone(&env).(*pb.Envelope)
			single.WrappedKeys = []*pb.WrappedKey{wk}
			raw, err := proto.Marshal(single)
			if err != nil {
				continue
			}
			event := map[string]any{
				"chat_id":    meta.GetChatId(),
				"message_id": meta.GetMessageId(),
				// Кто прислал — открыто, он и так в конверте: по нему /users/me/news не
				// считает своё новым (2026-10-07). Поле новое, клиент его не читает.
				"sender_id":          meta.GetSenderId(),
				"envelope":           base64.RawURLEncoding.EncodeToString(raw),
				"sender_profile_rev": senderRev,
				// Время приёма сервером: по нему получатель ставит сообщение на место (2026-10-29).
				"received_at_unix_ms": receivedAt,
			}
			// Правка едет тем же событием и в той же полосе — порядок с исходным важен, — но
			// помечена: ни уведомления, ни счёта нового (ADR-0045 §5).
			if meta.GetEditOf() != 0 {
				event["edit_of"] = meta.GetEditOf()
			}
			deps.notifier.Device(r.Context(), wk.GetRecipient(), "message.new", event)
		}

		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusCreated)
		_ = json.NewEncoder(w).Encode(map[string]any{"message_id": meta.GetMessageId(), "received_at_unix_ms": receivedAt})
	}
}

// validateEnvelope — жёсткие инварианты wire-формата (envelope.proto). Пустая строка = ок.
func validateEnvelope(env *pb.Envelope) string {
	switch {
	// Версия 1 не принимается (поправка к ADR-0013, заказчик 2026-10-18): конверт без
	// обязательства по ключу обходил бы его проверку. Клиенты собирают v2 с ADR-0013.
	case env.GetFormatVersion() != timacrypto.FormatVersion && env.GetFormatVersion() != timacrypto.FormatVersionEdit:
		return "неподдерживаемый format_version (принимаются 2 и 3)"
	// Версия 3 — только правка, и правка — только версия 3 (ADR-0045): номер исходного обязан
	// стоять под подписью, иначе его переносят на другое сообщение того же автора.
	case env.GetFormatVersion() == timacrypto.FormatVersionEdit && env.GetMeta().GetEditOf() == 0:
		return "format_version 3 — только у правки: нужен edit_of"
	case env.GetFormatVersion() != timacrypto.FormatVersionEdit && env.GetMeta().GetEditOf() != 0:
		return "edit_of бывает только в конверте версии 3"
	// Сервер не знает message_key и проверить ЗНАЧЕНИЕ обязательства не может —
	// но обязан требовать его наличия и правильной длины. Само значение защищено
	// подписью: оно входит в canonical_bytes.
	case env.GetFormatVersion() >= timacrypto.FormatVersion && len(env.GetKeyCommitment()) != timacrypto.CommitmentSize:
		return "key_commitment должен быть 32 байта при format_version >= 2"
	case env.GetMeta() == nil:
		return "нет meta"
	case env.GetMeta().GetChatId() == "" || env.GetMeta().GetSenderId() == "" || env.GetMeta().GetSenderDevice() == "":
		return "пустые идентификаторы meta"
	case len(env.GetEncryptedPayload()) < 24+16: // nonce + MAC SecretBox
		return "encrypted_payload короче минимума SecretBox"
	case env.GetEscrow() == nil:
		return "нет escrow (ADR-0004: escrow обязателен)"
	case len(env.GetEscrow().GetMlkemCt()) != 1088:
		return "escrow.mlkem_ct должен быть 1088 байт (ML-KEM-768)"
	case len(env.GetEscrow().GetWrappedMessageKey()) < 24+16+32:
		return "escrow.wrapped_message_key короче обёрнутого ключа"
	case len(env.GetSenderEphemeralPub()) != 32:
		return "sender_ephemeral_pub должен быть 32 байта (X25519)"
	case len(env.GetSignature()) != 64:
		return "signature должна быть 64 байта (Ed25519)"
	case len(env.GetWrappedKeys()) == 0:
		return "нет wrapped_keys (план Б обязателен)"
	}
	for _, wk := range env.GetWrappedKeys() {
		if wk.GetRecipient() == "" || len(wk.GetWrapped()) < 24+16+32 {
			return "некорректный wrapped_key"
		}
	}
	return ""
}

// listMessages — история чата: конверт (protobuf, base64url) + wrapped_key устройства.
func listMessages(deps messagesDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		deviceID := id.DeviceID
		var before uint64
		if v := r.URL.Query().Get("before"); v != "" {
			before, _ = strconv.ParseUint(v, 10, 64)
		}
		limit, _ := strconv.Atoi(r.URL.Query().Get("limit"))

		msgs, err := deps.store.ListMessages(r.Context(), r.PathValue("chatID"), deviceID, before, limit)
		if err != nil {
			log.Printf("listMessages: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := make([]personalItem, 0, len(msgs))
		for _, m := range msgs {
			it, err := personalMessageItem(m, deviceID)
			if err != nil {
				log.Printf("listMessages: marshal: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка сериализации")
				return
			}
			out = append(out, it)
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"messages": out})
	}
}

// personalItem — личное сообщение в выдаче: конверт с единственной обёрткой запросившего
// устройства. Общее для истории и для выдачи одного сообщения по номеру.
type personalItem struct {
	MessageID  uint64 `json:"message_id"`
	Envelope   string `json:"envelope"`                 // base64url(protobuf Envelope) с единственной обёрткой устройства
	WrappedKey string `json:"wrapped_key"`              // base64url — дублирует обёртку из конверта для удобства
	WrapEph    string `json:"wrap_ephemeral,omitempty"` // эфемерал обёртки восстановления (иначе — sender_ephemeral_pub конверта)
	// ReceivedAt — когда сервер принял, по его часам (2026-10-29): клиент ставит сообщение на место по нему.
	ReceivedAt int64 `json:"received_at_unix_ms,omitempty"`
}

func personalMessageItem(m store.StoredMessage, deviceID string) (personalItem, error) {
	b64 := base64.RawURLEncoding
	env := &pb.Envelope{
		FormatVersion: uint32(m.FormatVersion),
		Meta: &pb.Metadata{
			MessageId:       m.MessageID,
			ChatId:          m.ChatID,
			SenderId:        m.SenderID,
			SenderDevice:    m.SenderDevice,
			Kind:            pb.ContentKind(m.Kind),
			CreatedAtUnixMs: m.CreatedAtUnixMs,
			ReplyTo:         m.ReplyTo,
			EditOf:          m.EditOf,
		},
		EncryptedPayload: m.EncryptedPayload,
		KeyCommitment:    m.KeyCommitment,
		Escrow: &pb.EscrowBlob{
			MlkemCt:           m.EscrowMlkemCt,
			WrappedMessageKey: m.EscrowWrappedKey,
			EscrowKeyVersion:  uint32(m.EscrowKeyVersion),
		},
		SenderEphemeralPub: m.SenderEphemeralPub,
		RatchetEnvelope:    m.RatchetEnvelope,
		Signature:          m.Signature,
		WrappedKeys:        []*pb.WrappedKey{{Recipient: deviceID, Wrapped: m.WrappedKeyForDevice}},
	}
	raw, err := proto.Marshal(env)
	if err != nil {
		return personalItem{}, err
	}
	it := personalItem{MessageID: m.MessageID, Envelope: b64.EncodeToString(raw), WrappedKey: b64.EncodeToString(m.WrappedKeyForDevice), ReceivedAt: m.ReceivedAtUnixMs}
	if len(m.WrapEphemeral) == 32 {
		it.WrapEph = b64.EncodeToString(m.WrapEphemeral)
	}
	return it, nil
}
