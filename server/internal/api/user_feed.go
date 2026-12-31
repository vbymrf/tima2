// Лента пользователя: страница, куда человек кладёт своё и принесённое (ADR-0019 §7,
// ПЛАН-(Г)-СОЦИУМА Г8).
//
// ── ЛЕНТА ЕСТЬ КАНАЛ ────────────────────────────────────────────────────────
//
// Решение заказчика 2026-09-04: лента — не новая подсистема, а канал, который ищут по
// человеку. Односторонняя трансляция: пишет владелец, читают остальные. Оттого посты,
// подписчики и удаление достались готовыми, а добавились три вещи — связь «человек → его
// канал», пост-ссылка вместо копии и граница выдачи по кругу.
//
// ── ПОДПИСКУ ДЕЛАЕТ ВЛАДЕЛЕЦ ────────────────────────────────────────────────
//
// **Исправлено 2026-09-05.** Здесь было: «подписчиком становится тот, кто открыл
// страницу». Это делало своим любого прохожего — открыл чужую страницу и стал
// подписчиком, то есть тем, кому владелец якобы что-то доверил.
//
// Теперь наоборот: **подписывает владелец**. Его клиент берёт свой список друзей и
// просит подписать их на свою ленту (`/users/me/feed/subscribers`). Открытие чужой
// страницы не подписывает ни на что.
//
// ── ПОДПИСКА И ЕСТЬ ДРУЖБА ──────────────────────────────────────────────────
//
// Отдельной таблицы друзей на сервере нет: она прожила один день и снята миграцией
// 0040. Список подписчиков ленты и есть список друзей владельца — то же отношение,
// записанное с той стороны, с какой сервер его применяет.
//
// **Дружба односторонняя и асимметричная.** Я дружу с тобой — ты видишь мою ленту; ты
// со мной не дружишь — я твою не вижу. Законны все четыре состояния пары.
//
// ── УРОВНИ НЕ МЕНЯЮТСЯ ──────────────────────────────────────────────────────
//
// Не друг видит уровень 1 «всем», друг — до 2 «своим», 3 — поимённо по разрешению.
// Дружба двигает границу, а не открывает ленту целиком. О выданном разрешении никого
// не уведомляют.
//
// ── ЛЕНТА — КАНАЛ, А НЕ ГРУППА ──────────────────────────────────────────────
//
// Уточнение заказчика 2026-09-05: писать в чужую ленту нельзя — как в канал. Отвечать
// можно **комментарием**, и уходит он туда, где лежит контейнер оригинала:
//
//   - запись принесена из КАНАЛА  → комментарий уходит в тот канал;
//   - запись принесена из ГРУППЫ  → комментариев нет вовсе.
//
// **Ни того, ни другого сейчас не существует**, и это надо знать, читая правило:
// комментариев на сервере нет ни в каком виде, а перенос умеет только группу
// (`ref_group_id`/`ref_message_id`) — из канала принести нечего. Значит правило пока
// выполняется вырожденно: всё, что попадает на страницу, принесено из группы, и
// комментариев у него нет. Заведётся перенос из канала — правило начнёт работать
// по-настоящему, и тогда же понадобится ветка комментариев.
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
	"time"

	"tima/server/internal/auth"
	"tima/server/internal/store"
)

// FeedStore — что ленте нужно от хранилища.
//
// Узкий интерфейс у потребителя, как у каналов и групп: сужение или расширение — правка
// этого файла, а не общего типа, который читают все.
type FeedStore interface {
	FeedOf(ctx context.Context, userID string) (string, error)
	EnsureFeed(ctx context.Context, userID, title string) (string, error)
	SubscribeToFeed(ctx context.Context, channelID, userID string) error
	CarryToFeed(ctx context.Context, channelID, carrierID, srcKind, srcContainerID string, srcMessageID int64, level, visibleTo int16) (uint64, error)

	// Источником переноса стал ещё и канал (К2): право спрашивается у него — подписка
	// и круг, а не роль в группе.
	GetChannel(ctx context.Context, channelID string) (store.Channel, error)
	ListFeed(ctx context.Context, channelID string, before uint64, limit int, maxLevel int16, viewerID string, stubs bool) ([]store.FeedItem, error)

	// Поимённое разрешение на свою запись (К4): владелец называет, кому она открыта,
	// бессрочно или до даты.
	SetFeedGrant(ctx context.Context, channelID string, postID uint64, ownerID, userID string, until *time.Time, grant bool) error
	FeedGrants(ctx context.Context, channelID string, postID uint64) ([]store.FeedGrant, error)
	RemoveFeedItem(ctx context.Context, channelID string, postID uint64, ownerID string) error

	// Подписка и есть дружба: подписан на ленту владельца — свой (Д1б, пересмотр).
	IsSubscribed(ctx context.Context, channelID, userID string) (bool, error)
	Unsubscribe(ctx context.Context, channelID, userID string) error
	FeedSubscribers(ctx context.Context, channelID string) ([]string, error)

	// Право видеть оригинал проверяется до переноса: унести можно только то, что тебе
	// показали. Роль и поимённое разрешение отвечают на этот вопрос вместе.
	GroupRole(ctx context.Context, groupID, userID string) (string, error)
	GrantedLevelFor(ctx context.Context, groupID, userID string) (int16, error)

	// Счётчик комментариев к записям страницы — одним запросом на страницу (ADR-0024,
	// следствие 4). Сам разговор живёт в маршрутах канала: лента и есть канал.
	CommentCounts(ctx context.Context, channelID string, rootIDs []uint64) (map[uint64]int, error)
}

var _ FeedStore = (*store.Store)(nil)

// RegisterFeeds — четыре маршрута страницы.
func RegisterFeeds(mux *http.ServeMux, st FeedStore, requireDevice Middleware) {
	mux.HandleFunc("GET /api/v1/users/me/feed", requireDevice(myFeed(st)))
	mux.HandleFunc("POST /api/v1/users/me/feed/items", requireDevice(carryToFeed(st)))
	mux.HandleFunc("DELETE /api/v1/users/me/feed/items/{postID}", requireDevice(removeFeedItem(st)))

	// Кому открыта моя лента — то же, что «кто у меня в друзьях». Правит только
	// владелец: доступ к своему даёт хозяин, а не тот, кто пришёл.
	mux.HandleFunc("GET /api/v1/users/me/feed/subscribers", requireDevice(feedSubscribers(st)))
	mux.HandleFunc("POST /api/v1/users/me/feed/subscribers", requireDevice(addFeedSubscriber(st)))
	mux.HandleFunc("DELETE /api/v1/users/me/feed/subscribers/{userID}", requireDevice(removeFeedSubscriber(st)))
	// Кому открыта конкретная запись уровня 3 — поимённо, бессрочно или до даты (К4).
	// Отдельно от подписчиков: подписка это «свой», а разрешение — «эта запись, этому».
	mux.HandleFunc("GET /api/v1/users/me/feed/items/{postID}/grants", requireDevice(feedGrants(st)))
	mux.HandleFunc("POST /api/v1/users/me/feed/items/{postID}/grants", requireDevice(setFeedGrant(st)))
	// Позже «me», иначе «me» будет принято за идентификатор пользователя.
	mux.HandleFunc("GET /api/v1/users/{userID}/feed", requireDevice(userFeed(st)))
}

// myFeed — GET /users/me/feed: своя страница, создаётся при первом обращении.
func myFeed(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		channelID, err := st.EnsureFeed(r.Context(), id.UserID, "Лента")
		if err != nil {
			log.Printf("myFeed: ensure: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		// Своя страница видна целиком: круги нужны, чтобы показывать другим, а не себе.
		writeFeed(w, st, r, channelID, levelByGrant)
	}
}

// userFeed — GET /users/{userID}/feed: чужая страница.
func userFeed(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		owner := r.PathValue("userID")
		channelID, err := st.FeedOf(r.Context(), owner)
		if errors.Is(err, store.ErrNoFeed) {
			// Ленты нет — показывать нечего. Не ошибка человека и не тайна: страницу
			// просто ещё не завели.
			writeErr(w, http.StatusNotFound, "feed_not_found", "у этого человека нет ленты")
			return
		}
		if err != nil {
			log.Printf("userFeed: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if owner == id.UserID {
			writeFeed(w, st, r, channelID, levelByGrant)
			return
		}
		// ── ДОСТУП У ВСЕЙ СТЕНЫ (ПЛАН-(ОЛ) ОЛ10, заказчик 2026-12-31) ──
		// «Показывать»: никому, друзьям (по умолчанию), друзьям и подписчикам. Друг видит до
		// «своим», подписчик — до «всем», остальные — ничего: «если не разрешил — только друзьям».
		// Прежде посторонний видел записи «всем»; это правило снято решением заказчика.
		s, isStore := st.(*store.Store)
		if !isStore {
			writeErr(w, http.StatusInternalServerError, "internal", "хранилище без Стены")
			return
		}
		a, err := store.WallAccessFor(r.Context(), s, owner, id.UserID)
		if err != nil {
			log.Printf("userFeed: доступ %s: %v", owner, err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		// Признаки — клиенту: строка состояния страницы человека («друг», «подписаны», «только
		// друзьям», «скрыта») и кнопка «Подписаться». Число подписчиков видно всем (Р14).
		access := "open"
		switch {
		case a.ShowTo == store.WallShowNobody:
			access = "hidden"
		case a.MaxLevel < 0:
			access = "friends_only"
		}
		extra := map[string]any{
			"friend": a.Friend, "following": a.Following, "access": access,
			"can_follow": a.ShowTo == store.WallShowSubscribers && !a.Banned && !a.Friend,
			"followers":  a.Followers,
		}
		if a.MaxLevel < 0 {
			if a.ShowTo == store.WallShowNobody {
				writeFeedEmpty(w, channelID, extra)
				return
			}
			// Поимённое разрешение (К4) — исключение: владелец сам назвал этого человека для
			// этой записи. Круг -1 — никаких записей по кругу, только открытые ему по имени.
			writeFeedLevels(w, st, r, channelID, -1, extra)
			return
		}
		writeFeedLevels(w, st, r, channelID, a.MaxLevel, extra)
	}
}

// feedSubscribers — GET /users/me/feed/subscribers: кому открыта моя лента.
//
// Свой список и только свой: чужой не отдаётся никому. По одному знакомому иначе
// раскручивался бы круг общения человека.
func feedSubscribers(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		channelID, err := st.EnsureFeed(r.Context(), id.UserID, "Лента")
		if err != nil {
			log.Printf("feedSubscribers: ensure: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		ids, err := st.FeedSubscribers(r.Context(), channelID)
		if err != nil {
			log.Printf("feedSubscribers: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if ids == nil {
			ids = []string{}
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"subscribers": ids})
	}
}

// addFeedSubscriber — POST /users/me/feed/subscribers {user_id}: «этот мне друг».
//
// Клиент шлёт это сам, сведя книгу со своим списком друзей: сущность «друзья» живёт у
// него, а сервер знает лишь, кому открыта лента.
func addFeedSubscriber(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		var req struct {
			UserID string `json:"user_id"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil || req.UserID == "" {
			writeErr(w, http.StatusBadRequest, "bad_json", "нужен user_id")
			return
		}
		id, _ := auth.FromContext(r.Context())
		if req.UserID == id.UserID {
			// Себе свою ленту открывать не нужно: владелец видит её целиком и так.
			writeErr(w, http.StatusBadRequest, "self_subscribe", "своя лента открыта вам всегда")
			return
		}
		channelID, err := st.EnsureFeed(r.Context(), id.UserID, "Лента")
		if err != nil {
			log.Printf("addFeedSubscriber: ensure: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if err := st.SubscribeToFeed(r.Context(), channelID, req.UserID); err != nil {
			log.Printf("addFeedSubscriber: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusCreated)
	}
}

// removeFeedSubscriber — DELETE /users/me/feed/subscribers/{userID}: «больше не друг».
func removeFeedSubscriber(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		channelID, err := st.FeedOf(r.Context(), id.UserID)
		if errors.Is(err, store.ErrNoFeed) {
			// Ленты нет — и открывать было нечего.
			w.WriteHeader(http.StatusNoContent)
			return
		} else if err != nil {
			log.Printf("removeFeedSubscriber: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if err := st.Unsubscribe(r.Context(), channelID, r.PathValue("userID")); err != nil {
			log.Printf("removeFeedSubscriber: отписка: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// feedGrants — GET /users/me/feed/items/{postID}/grants: кому открыта эта запись.
func feedGrants(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		channelID, postID, ok := myFeedPost(w, r, st)
		if !ok {
			return
		}
		grants, err := st.FeedGrants(r.Context(), channelID, postID)
		if err != nil {
			log.Printf("feedGrants: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := make([]map[string]any, 0, len(grants))
		for _, g := range grants {
			item := map[string]any{"user_id": g.UserID, "granted_at": g.GrantedAt.UTC().Format(time.RFC3339)}
			// Пусто значит «бессрочно», и это не то же самое, что «срок в прошлом»:
			// первое открыто навсегда, второе закрылось само.
			if g.Until != nil {
				item["until"] = g.Until.UTC().Format(time.RFC3339)
			}
			out = append(out, item)
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"grants": out})
	}
}

// setFeedGrant — POST /users/me/feed/items/{postID}/grants: открыть запись или закрыть.
func setFeedGrant(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		channelID, postID, ok := myFeedPost(w, r, st)
		if !ok {
			return
		}
		var req struct {
			UserID string `json:"user_id"`
			// Until — RFC 3339; пусто значит бессрочно. Прошедшее время не отвергается:
			// это законный способ закрыть доступ, оставив в списке след, что он был.
			Until string `json:"until,omitempty"`
			Grant *bool  `json:"grant,omitempty"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil || req.UserID == "" {
			writeErr(w, http.StatusBadRequest, "bad_json", "нужен user_id")
			return
		}
		var until *time.Time
		if req.Until != "" {
			t, err := time.Parse(time.RFC3339, req.Until)
			if err != nil {
				writeErr(w, http.StatusBadRequest, "bad_until", "until — время в формате RFC 3339")
				return
			}
			until = &t
		}
		grant := true
		if req.Grant != nil {
			grant = *req.Grant
		}
		id, _ := auth.FromContext(r.Context())
		err := st.SetFeedGrant(r.Context(), channelID, postID, id.UserID, req.UserID, until, grant)
		switch {
		case errors.Is(err, store.ErrNotAllowed):
			writeErr(w, http.StatusForbidden, "not_allowed", "это может владелец страницы")
			return
		case errors.Is(err, store.ErrChannelNotFound):
			writeErr(w, http.StatusNotFound, "item_not_found", "записи нет на вашей странице")
			return
		case err != nil:
			log.Printf("setFeedGrant: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"granted": grant})
	}
}

// myFeedPost — лента этого человека и номер записи из пути.
func myFeedPost(w http.ResponseWriter, r *http.Request, st FeedStore) (string, uint64, bool) {
	postID, err := strconv.ParseUint(r.PathValue("postID"), 10, 64)
	if err != nil || postID == 0 {
		writeErr(w, http.StatusBadRequest, "bad_post_id", "post_id — целое число")
		return "", 0, false
	}
	id, _ := auth.FromContext(r.Context())
	channelID, err := st.FeedOf(r.Context(), id.UserID)
	if errors.Is(err, store.ErrNoFeed) {
		writeErr(w, http.StatusNotFound, "feed_not_found", "ленты нет")
		return "", 0, false
	} else if err != nil {
		log.Printf("myFeedPost: %v", err)
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return "", 0, false
	}
	return channelID, postID, true
}

func writeFeed(w http.ResponseWriter, st FeedStore, r *http.Request, channelID string, maxLevel int16) {
	writeFeedLevels(w, st, r, channelID, maxLevel, nil)
}

// writeFeedEmpty — чужая Стена без доступа: записей нет, признаки есть. Не 403: страница человека
// открывается и говорит словами, почему пусто («только друзьям», «скрыта»).
func writeFeedEmpty(w http.ResponseWriter, channelID string, extra map[string]any) {
	payload := map[string]any{"channel_id": channelID, "items": []map[string]any{}}
	for k, v := range extra {
		payload[k] = v
	}
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(payload)
}

func writeFeedLevels(
	w http.ResponseWriter, st FeedStore, r *http.Request,
	channelID string, maxLevel int16, extra map[string]any,
) {
	var before uint64
	if v := r.URL.Query().Get("before"); v != "" {
		before, _ = strconv.ParseUint(v, 10, 64)
	}
	limit, _ := strconv.Atoi(r.URL.Query().Get("limit"))

	id, _ := auth.FromContext(r.Context())
	// stubs=1 — перенесённое с исчезнувшим или суженным оригиналом приходит заглушкой, а не
	// пропадает (ПЛАН-(РС) РС3). Новый необязательный параметр: без него — как было.
	stubs := r.URL.Query().Get("stubs") == "1"
	items, err := st.ListFeed(r.Context(), channelID, before, limit, maxLevel, id.UserID, stubs)
	if err != nil {
		log.Printf("writeFeed: %v", err)
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return
	}
	ids := make([]uint64, 0, len(items))
	for _, it := range items {
		ids = append(ids, it.PostID)
	}
	counts, err := st.CommentCounts(r.Context(), channelID, ids)
	if err != nil {
		log.Printf("writeFeed: счётчик комментариев: %v", err)
		counts = nil
	}
	out := feedItemsJSON(items, counts)
	// Эмоции записей Стены — как у записей канала (ПЛАН-(ОЛ): «всё — от ленты канала»): Стена и есть канал.
	attachReactions(r.Context(), st, "channel", channelID, id.UserID, "post_id", out, false)
	payload := map[string]any{"channel_id": channelID, "items": out}
	// Выключатель канала целиком. Спрашивается здесь, а не в каждой строке: он один на
	// страницу, и повторять его двадцать раз значит двадцать раз сказать одно и то же.
	if ch, err := st.GetChannel(r.Context(), channelID); err == nil {
		payload["comments_enabled"] = ch.CommentsEnabled
	}
	// Признаки чужой Стены — дружба, подписка, доступ (ОЛ10). У своей их нет: «вы дружите с
	// собой» не значит ничего.
	for k, v := range extra {
		payload[k] = v
	}
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(payload)
}

// feedItemsJSON — записи ленты для выдачи; одна на Стену и на ленту друзей (ОЛ12).
func feedItemsJSON(items []store.FeedItem, counts map[uint64]int) []map[string]any {
	b64 := base64.RawURLEncoding
	out := make([]map[string]any, 0, len(items))
	for _, it := range items {
		if it.Unavailable {
			stub := map[string]any{
				"post_id": it.PostID, "level": it.Level, "created_at_unix_ms": it.CreatedAtUnixMs,
				"author_id": it.AuthorID, "carried_by": it.CarriedBy,
				"ref_kind": it.RefKind, "ref_container_id": it.RefContainerID, "ref_message_id": it.RefMessageID,
				"source_title": it.SourceTitle, "unavailable": true,
			}
			if it.OriginalLevel > -100 {
				stub["original_level"] = it.OriginalLevel
			}
			out = append(out, stub)
			continue
		}
		out = append(out, map[string]any{
			// Разговор один на запись: у принесённой ссылки своих комментариев нет,
			// они лежат у оригинала (ADR-0024 §3). Здесь считаются комментарии этой
			// строки — и у ссылки их всегда ноль.
			"comments": counts[it.PostID],
			// Закрыта для новых комментариев: своя отметка записи или выключенное обсуждение Стены (ПЛАН-(ОЛ)) —
			// в ленте друзей у разных Стен разный выключатель, клиент узнаёт его только отсюда.
			"comments_closed":    it.CommentsClosed,
			"post_id":            it.PostID,
			"level":              it.Level,
			"created_at_unix_ms": it.CreatedAtUnixMs,
			"author_id":          it.AuthorID,
			"nodes":              it.Nodes,
			// Разметка — расширение выдачи (журнал работ, строка 30): прежние клиенты её не читают.
			"markup": markupJSON(it.Markup),
			// Пусто у своей записи, заполнено у принесённой. По этим трём полям экран
			// показывает её «от лица группы», а не как свою.
			"carried_by": it.CarriedBy,
			// Адрес оригинала целиком: вид контейнера, сам контейнер, запись в нём.
			// Прежнее `ref_group_id` снято решением заказчика 2026-09-08 — оно было
			// половиной адреса и молчало о том, что источником бывает канал.
			"ref_kind":         it.RefKind,
			"ref_container_id": it.RefContainerID,
			"ref_message_id":   it.RefMessageID,
			"source_title":     it.SourceTitle,
			// Содержимое оригинала как есть: подпись считается по этим байтам, и
			// пересобирать их нельзя.
			"payload":       b64.EncodeToString(it.Payload),
			"signature":     b64.EncodeToString(it.Signature),
			"sender_device": it.SenderDevice,
			"kind":          it.Kind,
		})
		row := out[len(out)-1]
		// Событие «вступил / создал группу» (ОЛ11): карточка группы на момент выдачи.
		if it.EventKind != "" {
			row["event_kind"] = it.EventKind
			row["event_group_id"] = it.EventGroupID
			row["event_group_title"] = it.EventGroupTitle
			row["event_group_kind"] = it.EventGroupKind
			row["event_group_members"] = it.EventGroupMembers
			row["event_viewer_member"] = it.EventViewerIsMember
		}
		// Лента друзей (ОЛ12): чья Стена и почему она здесь.
		if it.WallOwner != "" {
			row["wall_owner"] = it.WallOwner
			row["via"] = it.Via
		}
	}
	return out
}

// carryToFeed — POST /users/me/feed/items: принести чужую запись к себе.
func carryToFeed(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		var req struct {
			// Адрес оригинала: вид контейнера, контейнер, запись в нём. Все три
			// обязательны — вид не угадывается по умолчанию, потому что «контейнер» и
			// есть то, о чём говорит правило комментариев (ADR-0024 §3).
			Kind        string `json:"kind"`
			ContainerID string `json:"container_id"`
			MessageID   int64  `json:"message_id"`
			Level       *int16 `json:"level"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4<<10)).Decode(&req); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_json", "тело не парсится")
			return
		}
		kind, container := req.Kind, req.ContainerID
		if kind != "group" && kind != "channel" {
			writeErr(w, http.StatusBadRequest, "bad_kind", "kind — group или channel")
			return
		}
		if container == "" || req.MessageID <= 0 {
			writeErr(w, http.StatusBadRequest, "bad_request", "нужны container_id и message_id")
			return
		}
		// Круг у себя назначает принёсший (ADR-0019 §7). Не назвал — «всем»: страница по
		// смыслу открытая, а «всем и всегда» это витрина группы, и она не переносится.
		level := levelEveryone
		if req.Level != nil {
			level = *req.Level
		}
		if level < levelPublicShowcase || level > levelByGrant {
			writeErr(w, http.StatusBadRequest, "bad_level", "круг вне 0…3")
			return
		}

		// **Унести можно только то, что тебе показали.** Иначе перенос стал бы способом
		// достать запись, которую сервер тебе не отдавал. Спрашивается это у контейнера
		// оригинала, и потому вид контейнера решает, кого спрашивать.
		var visible int16
		if kind == "channel" {
			ch, err := st.GetChannel(r.Context(), container)
			if errors.Is(err, store.ErrChannelNotFound) {
				writeErr(w, http.StatusNotFound, "message_not_found", "записи нет")
				return
			} else if err != nil {
				log.Printf("carryToFeed: канал: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			visible = maxLevelInChannel(r, st, ch, id.UserID)
		} else {
			role, err := st.GroupRole(r.Context(), container, id.UserID)
			if err != nil && !errors.Is(err, store.ErrNotMember) {
				log.Printf("carryToFeed: role: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			visible = maxLevelFor(role)
			if role != "" && visible < levelByGrant {
				if granted, err := st.GrantedLevelFor(r.Context(), container, id.UserID); err != nil {
					log.Printf("carryToFeed: grant: %v", err)
				} else if granted > visible {
					visible = granted
				}
			}
		}

		channelID, err := st.EnsureFeed(r.Context(), id.UserID, "Лента")
		if err != nil {
			log.Printf("carryToFeed: ensure: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}

		postID, err := st.CarryToFeed(r.Context(), channelID, id.UserID, kind, container, req.MessageID, level, visible)
		switch {
		case errors.Is(err, store.ErrGroupMessageNotFound):
			writeErr(w, http.StatusNotFound, "message_not_found", "записи нет")
			return
		case errors.Is(err, store.ErrAlreadyCarried):
			// Повтор — не ошибка человека: он нажал дважды. Отдельный код, чтобы экран
			// сказал «уже у вас», а не «что-то пошло не так».
			writeErr(w, http.StatusConflict, "already_carried", "эта запись уже на вашей странице")
			return
		case errors.Is(err, store.ErrCannotCarry):
			writeErr(w, http.StatusForbidden, "cannot_carry", "эту запись нельзя унести к себе")
			return
		case err != nil:
			log.Printf("carryToFeed: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}

		w.WriteHeader(http.StatusCreated)
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"post_id": postID, "level": level})
	}
}

// removeFeedItem — DELETE /users/me/feed/items/{postID}: убрать со своей страницы.
func removeFeedItem(st FeedStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		postID, err := strconv.ParseUint(r.PathValue("postID"), 10, 64)
		if err != nil || postID == 0 {
			writeErr(w, http.StatusBadRequest, "bad_post_id", "post_id — целое число")
			return
		}
		channelID, err := st.FeedOf(r.Context(), id.UserID)
		if errors.Is(err, store.ErrNoFeed) {
			writeErr(w, http.StatusNotFound, "feed_not_found", "ленты нет")
			return
		}
		if err != nil {
			log.Printf("removeFeedItem: feed: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if err := st.RemoveFeedItem(r.Context(), channelID, postID, id.UserID); err != nil {
			if errors.Is(err, store.ErrGroupMessageNotFound) {
				writeErr(w, http.StatusNotFound, "item_not_found", "записи нет на вашей странице")
				return
			}
			log.Printf("removeFeedItem: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// markupJSON — разметка как объект JSON (так её отдаёт и лента канала); нет — null.
func markupJSON(raw []byte) any {
	if len(raw) == 0 {
		return nil
	}
	return json.RawMessage(raw)
}
