// Публичные каналы (communities.md): вещание постов подписчикам. Контент публичный
// (не E2E) — осознанно для трансляции. Посты публикует владелец (MVP; авторы/премодерация —
// с who_can_post позже). Доставка новым постам — WS channel.post подписчикам.
//
// ── ПЕРВЫЙ REGISTRAR ────────────────────────────────────────────────────────
//
// Каналы вынесены первыми (программа архитектурных изменений, шаг 4): семь маршрутов,
// молодой код, минимум связей. Handler-ы здесь — свободные функции, а не методы
// *Server: им дают ровно то, чем они пользуются, и ничего больше.
//
// URL, коды ответов и тела не изменились ни в одном месте — существующие channels_test.go
// проходят без правки ожиданий, и это и есть проверка переноса.
package api

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"
	"strconv"
	"strings"
	"time"

	"tima/server/internal/auth"
	"tima/server/internal/store"
)

// ChannelStore — что каналам нужно от хранилища. Ровно десять методов из 132.
//
// Интерфейс объявлен ЗДЕСЬ, у потребителя, а не рядом со Store: так его сужение
// или расширение — правка этого файла, а не общего типа, который читают все.
// *store.Store реализует его без единого изменения, что и проверяет строка ниже.
type ChannelStore interface {
	SearchOpen(ctx context.Context, channel bool, container, q string, maxLevel int16, limit int) ([]store.SearchHit, error)
	CreateChannel(ctx context.Context, c store.Channel) (string, error)
	GetChannel(ctx context.Context, channelID string) (store.Channel, error)
	MyChannels(ctx context.Context, userID string) ([]store.ChannelView, error)
	DiscoverChannels(ctx context.Context, userID string, limit int, country string, langs []string) ([]store.ChannelView, error)
	Subscribe(ctx context.Context, channelID, userID string) error
	Unsubscribe(ctx context.Context, channelID, userID string) error
	IsSubscribed(ctx context.Context, channelID, userID string) (bool, error)
	SubscriberIDs(ctx context.Context, channelID string) ([]string, error)
	// Вершина канала подписчикам вместо копии поста (ПЛАН-(ОУ) ОУ1, ОУ2).
	RaiseTopsStore
	CreatePost(ctx context.Context, p store.ChannelPost) (uint64, error)
	// Предел описания — не больше 50 записей уровня 0 (ПЛАН-(ЗО) ЗО2).
	ShowcaseCount(ctx context.Context, kind, container string) (int, error)
	ListPosts(ctx context.Context, channelID string, before uint64, limit int, maxLevel int16, viewerID string, noShowcase bool) ([]store.ChannelPost, error)

	// Комментарии (ADR-0024): та же таблица, тот же вид записи — отсюда и то, что
	// методы лежат в этом же интерфейсе, а не в отдельном.
	GetPost(ctx context.Context, channelID string, postID uint64) (store.ChannelPost, error)
	CreateComment(ctx context.Context, p store.ChannelPost, rootID uint64) (uint64, error)
	ListComments(ctx context.Context, channelID string, rootID, after uint64, limit int) ([]store.ChannelPost, error)
	CommentCounts(ctx context.Context, channelID string, rootIDs []uint64) (map[uint64]int, error)
	CommentsAllowed(ctx context.Context, channelID string, rootID uint64) (bool, error)

	// Поимённое разрешение на запись уровня 3 (К4): разговор наследует круг корня,
	// значит и разрешение проверяется по корню.
	FeedGrantActive(ctx context.Context, channelID string, postID uint64, userID string) (bool, error)

	// Секретный канал открыт подписчику, владельцу и приглашённому (ПЛАН-(СЦ) СЦ2).
	HasPendingInvite(ctx context.Context, kind, entityID, userID string) (bool, error)
}

// channelClosedTo — закрыт ли секретный канал этому человеку: не владелец, не подписчик, не приглашён. Ошибка
// хранилища — закрыт: секретное лучше не показать лишний раз, чем показать.
func channelClosedTo(ctx context.Context, st ChannelStore, ch store.Channel, userID string) bool {
	if ch.OwnerID == userID {
		return false
	}
	if sub, err := st.IsSubscribed(ctx, ch.ChannelID, userID); err == nil && sub {
		return false
	}
	invited, err := st.HasPendingInvite(ctx, "channel", ch.ChannelID, userID)
	return err != nil || !invited
}

// Проверка соответствия — обязанность компилятора, а не прогона: разошлись
// сигнатуры — не собралось.
var _ ChannelStore = (*store.Store)(nil)

// RegisterChannels — все маршруты каналов одним вызовом.
func RegisterChannels(mux *http.ServeMux, st ChannelStore, n *Notifier, requireDevice Middleware) {
	mux.HandleFunc("POST /api/v1/channels", requireDevice(createChannel(st)))
	mux.HandleFunc("GET /api/v1/channels", requireDevice(listMyChannels(st)))
	mux.HandleFunc("GET /api/v1/channels/discover", requireDevice(discoverChannels(st)))
	mux.HandleFunc("POST /api/v1/channels/{channelID}/subscribe", requireDevice(subscribeChannel(st)))
	mux.HandleFunc("DELETE /api/v1/channels/{channelID}/subscribe", requireDevice(unsubscribeChannel(st)))
	mux.HandleFunc("POST /api/v1/channels/{channelID}/posts", requireDevice(postToChannel(st, n)))
	mux.HandleFunc("GET /api/v1/channels/{channelID}/posts", requireDevice(listChannelPosts(st)))
	mux.HandleFunc("GET /api/v1/channels/{channelID}/search", requireDevice(searchChannel(st)))
	mux.HandleFunc("GET /api/v1/channels/{channelID}/posts/{postID}", requireDevice(getChannelPost(st)))

	// Разговор под записью. Тот же набор обслуживает и ленту человека: она сделана
	// каналом, и комментарий к её записи лежит в ней же.
	mux.HandleFunc("GET /api/v1/channels/{channelID}/posts/{postID}/comments", requireDevice(listComments(st)))
	mux.HandleFunc("POST /api/v1/channels/{channelID}/posts/{postID}/comments", requireDevice(addComment(st, n)))
}

func createChannel(st ChannelStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		var req struct {
			Title       string `json:"title"`
			Description string `json:"description"`
			// Виден ли канал в каталоге. Поле необязательное: не прислали — виден, как
			// было до его появления. «По подписке» значит «не в каталоге»: канал
			// находят по ссылке, а не листая список.
			IsPublic *bool `json:"is_public,omitempty"`
			// Принимает ли канал обсуждения (ADR-0024 §6). Тоже необязательное: молчание
			// не должно закрывать разговор.
			CommentsEnabled *bool `json:"comments_enabled,omitempty"`
			// Секретный (ПЛАН-(СЦ) СЦ2): не в каталоге, подписка по приглашению.
			Hidden bool `json:"hidden"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 64<<10)).Decode(&req); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_json", "тело не парсится")
			return
		}
		if req.Title == "" || len(req.Title) > 200 {
			writeErr(w, http.StatusBadRequest, "bad_title", "title обязателен, до 200 байт")
			return
		}
		public := true
		if req.IsPublic != nil {
			public = *req.IsPublic
		}
		comments := true
		if req.CommentsEnabled != nil {
			comments = *req.CommentsEnabled
		}
		id, _ := auth.FromContext(r.Context())
		channelID, err := st.CreateChannel(r.Context(), store.Channel{
			Title: req.Title, Description: req.Description, OwnerID: id.UserID,
			IsPublic: public, CommentsEnabled: comments, Hidden: req.Hidden,
		})
		if err != nil {
			log.Printf("createChannel: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusCreated)
		_ = json.NewEncoder(w).Encode(map[string]any{"channel_id": channelID})
	}
}

func channelJSON(c store.ChannelView) map[string]any {
	return map[string]any{
		"channel_id": c.ChannelID, "title": c.Title, "description": c.Description,
		"owner_id": c.OwnerID, "is_public": c.IsPublic, "subscribed": c.Subscribed, "owner": c.Owner,
		// Выключатель обсуждений канала (ADR-0024 §6) и сообщество, с которым канал
		// связан. Второе клиенту нужно ровно для того, чтобы не предлагать внести
		// уже внесённое.
		"comments_enabled": c.CommentsEnabled, "community_id": c.CommunityID,
		// Секретный (ПЛАН-(СЦ) СЦ2).
		"hidden": c.Hidden,
		// Лента человека, а не канал; модератор ли просящий (ПЛАН-(СЦ) СЦ3).
		"feed": c.Feed, "moderator": c.Moderator,
	}
}

func listMyChannels(st ChannelStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		channels, err := st.MyChannels(r.Context(), id.UserID)
		if err != nil {
			log.Printf("listMyChannels: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		// Админ канала (СЦ21): `moderator` остаётся «в команде», `admin` — роль выше; прежний клиент видит модератора.
		var admin map[string]bool
		// Время последней записи (2026-11-30): строка канала в «Каталоге» — со временем и у автора, которому вершина не
		// ставится («своё новым не бывает»). Поле добавлено; прежний клиент его не читает.
		var last map[string]int64
		if s, isStore := st.(*store.Store); isStore {
			if admin, err = store.MyChannelAdmin(r.Context(), s, id.UserID); err != nil {
				log.Printf("listMyChannels: админ: %v", err)
			}
			ids := make([]string, 0, len(channels))
			for _, c := range channels {
				ids = append(ids, c.ChannelID)
			}
			if last, err = store.ChannelLastPosts(r.Context(), s, ids); err != nil {
				log.Printf("listMyChannels: последние записи: %v", err)
			}
		}
		out := make([]map[string]any, 0, len(channels))
		for _, c := range channels {
			item := channelJSON(c)
			item["admin"] = admin[c.ChannelID]
			item["last_post_at_ms"] = last[c.ChannelID]
			out = append(out, item)
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"channels": out})
	}
}

// discoverChannels — GET /channels/discover: публичные каналы для подписки.
func discoverChannels(st ChannelStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		limit, _ := strconv.Atoi(r.URL.Query().Get("limit"))
		// Отбор по стране и языкам — параметрами запроса (ПЛАН-(Я)-ЯЗЫКА Я6). Настройка
		// живёт на клиенте, а `WHERE` отрабатывает здесь: отфильтровать полученное
		// клиент может у списка контактов, но не у ленты, которая листается.
		channels, err := st.DiscoverChannels(r.Context(), id.UserID, limit,
			r.URL.Query().Get("country"), langsOf(r.URL.Query().Get("langs")))
		if err != nil {
			log.Printf("discoverChannels: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		writeChannels(w, channels)
	}
}

// langsOf — список языков из параметра `langs=ru,en`. Пусто — отбора по языку нет.
//
// Язык — элемент выбора: читатель говорит, на каких языках хочет видеть выдачу. Пустой
// список значит «на любых», а не «ни на каких»: молчание не должно закрывать человеку
// всё сразу.
func langsOf(raw string) []string {
	if raw == "" {
		return nil
	}
	out := make([]string, 0, 4)
	for _, part := range strings.Split(raw, ",") {
		if trimmed := strings.TrimSpace(part); trimmed != "" {
			out = append(out, trimmed)
		}
	}
	return out
}

func writeChannels(w http.ResponseWriter, channels []store.ChannelView) {
	out := make([]map[string]any, 0, len(channels))
	for _, c := range channels {
		out = append(out, channelJSON(c))
	}
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(map[string]any{"channels": out})
}

func subscribeChannel(st ChannelStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		channelID := r.PathValue("channelID")
		ch, err := st.GetChannel(r.Context(), channelID)
		if errors.Is(err, store.ErrChannelNotFound) {
			writeErr(w, http.StatusNotFound, "not_found", "канал не найден")
			return
		} else if err != nil {
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		id, _ := auth.FromContext(r.Context())
		// Секретный — только по приглашению (СЦ2; МОДЕРАЦИЯ.md §6.1: раньше подписывался любой, кто знает номер).
		if ch.Hidden && channelClosedTo(r.Context(), st, ch, id.UserID) {
			writeErr(w, http.StatusNotFound, "not_found", "канал не найден")
			return
		}
		// Забаненный в канале или в его сообществе не подписывается (СЦ21, СЦ23).
		if refuseBanned(w, r, st, "channel", channelID, id.UserID) {
			return
		}
		if err := st.Subscribe(r.Context(), channelID, id.UserID); err != nil {
			log.Printf("subscribeChannel: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"subscribed": true})
	}
}

func unsubscribeChannel(st ChannelStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		if err := st.Unsubscribe(r.Context(), r.PathValue("channelID"), id.UserID); err != nil {
			log.Printf("unsubscribeChannel: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"subscribed": false})
	}
}

// postToChannel — POST /channels/{id}/posts: только владелец (MVP).
func postToChannel(st ChannelStore, n *Notifier) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		channelID := r.PathValue("channelID")
		ch, err := st.GetChannel(r.Context(), channelID)
		if errors.Is(err, store.ErrChannelNotFound) {
			writeErr(w, http.StatusNotFound, "not_found", "канал не найден")
			return
		} else if err != nil {
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		id, _ := auth.FromContext(r.Context())
		// Публикуют владелец, админ и модератор (ПЛАН-(СЦ) §1.12, 1; до 2026-11-23 — только владелец).
		if !channelTeamHas(r.Context(), st, ch, id.UserID) {
			writeErr(w, http.StatusForbidden, "not_owner", "публикуют владелец, админ и модератор канала")
			return
		}
		var req struct {
			Text string `json:"text"`
			// Nodes/Markup — ADR-0011 §4: публичный контур, узлы и разметка открытым
			// текстом. Пусто — клиент старого формата: заворачиваем text в один узел,
			// тот же переходный путь, что и у личных сообщений.
			Nodes  []string `json:"nodes,omitempty"`
			Markup string   `json:"markup,omitempty"` // компактный JSON (ADR-0011 §6); пусто = без разметки
			// Level — круг записи (ADR-0019). Поле НЕОБЯЗАТЕЛЬНОЕ: не прислали —
			// «всем», как было до его появления. Колонка `level` живёт с миграции
			// 0036, но обработчик её не принимал, и уровень 2 в канале был
			// недостижим — а ответ «уровень 2 — подписчик» без него не проверить.
			Level *int16 `json:"level,omitempty"`
			// Lang — язык записи, если автор указал его сам (ПЛАН-(Я)-ЯЗЫКА Я8). Пусто —
			// берётся из профиля автора. Страну клиент не присылает вовсе: её ставит
			// сервер, иначе «своя страна» перестала бы что-либо значить.
			Lang string `json:"lang,omitempty"`
			// OnlyContinuation — «только продолжение» (Решения §11.3): необязательное; в ленту не идёт.
			OnlyContinuation bool `json:"only_continuation,omitempty"`
			// Body — тело документом (СЦ22): блоки и вложения; есть тело — текст может быть пустым.
			Body string `json:"body,omitempty"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 256<<10)).Decode(&req); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_text", "нужен непустой text")
			return
		}
		nodes, markup, body, ok := openPostBody{Text: req.Text, Nodes: req.Nodes, Markup: req.Markup, Body: req.Body}.parse(w)
		if !ok {
			return
		}
		// Шифра в канале нет вовсе — трансляция открытая, поэтому −1 здесь не бывает.
		level := levelEveryone
		if req.Level != nil {
			level = *req.Level
		}
		if level < levelPublicShowcase || level > levelByGrant {
			writeErr(w, http.StatusBadRequest, "bad_level", "круг вне 0…3")
			return
		}
		if level == levelPublicShowcase && showcaseFull(w, r, st, store.PinChannel, channelID) {
			return
		}
		now := time.Now().UnixMilli()
		postID, err := st.CreatePost(r.Context(), store.ChannelPost{
			ChannelID: channelID, AuthorID: id.UserID, Text: req.Text,
			Nodes: nodes, Markup: markup, MarkupVersion: 1, CreatedAtUnixMs: now, Level: level,
			Lang: req.Lang, OnlyContinuation: req.OnlyContinuation,
		})
		if err != nil {
			log.Printf("postToChannel: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if s, isStore := st.(*store.Store); isStore {
			if err := store.SetPostBody(r.Context(), s, channelID, postID, body); err != nil {
				log.Printf("postToChannel: тело: %v", err)
			}
		}
		// ── ПОСТ НЕ КОПИРУЕТСЯ ПОДПИСЧИКАМ (ПЛАН-(ОУ) ОУ1, ОУ2) ─────────────────
		//
		// До 2026-10-08 здесь каждому устройству каждого подписчика уходило событие
		// `channel.post` с постом целиком — а приложение его не знало, забирало и выбрасывало
		// («незнакомый кадр»), ленту же брало заново при открытии канала. Теперь подписчику —
		// одна строка «в канале новое до №N» в ленте состояний; сигнал — тем, у кого
		// уведомления канала не отключены. Автору — нет: своё новым не бывает.
		// Описание (уровень 0) вершину не поднимает: его забирают окном «Описание» (ПЛАН-(ЗО) ЗО2).
		if subs, err := st.SubscriberIDs(r.Context(), channelID); err == nil && level != levelPublicShowcase {
			owners := make([]string, 0, len(subs))
			for _, s := range subs {
				if s != id.UserID {
					owners = append(owners, s)
				}
			}
			raiseTops(r.Context(), st, n, "channel", channelID, owners, int64(postID), now)
		}
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusCreated)
		_ = json.NewEncoder(w).Encode(map[string]any{"post_id": postID})
	}
}

// listChannelPosts — GET /channels/{id}/posts: лента. Публичный канал читают все;
// приватный (позже) — только подписчики.
// channelPostItem — запись канала в выдаче. Общая для ленты канала и для выдачи одной записи
// по номеру (ПЛАН-(РС) РС3).
func channelPostItem(p store.ChannelPost, comments int) map[string]any {
	item := map[string]any{
		"post_id": p.PostID, "author_id": p.AuthorID, "text": p.Text,
		"nodes": p.Nodes, "created_at_unix_ms": p.CreatedAtUnixMs,
		"level": p.Level, "comments": comments,
		// Выключатель обсуждения этой записи (ADR-0024 §6): экран говорит
		// «обсуждение закрыто» словом, а не пустым списком.
		"comments_closed": p.CommentsClosed,
		// Язык и страна записи (ПЛАН-(Я)-ЯЗЫКА Я5): по ним клиент отсеивает, а
		// сервер готовит региональные ленты. Метаданные открытые.
		"lang": p.Lang, "country": p.Country,
	}
	// Служебная запись (0102, «В2а»): клиент рисует строкой по центру, без откликов.
	if p.System != "" {
		item["system"] = p.System
	}
	if len(p.Markup) > 0 {
		item["markup"] = json.RawMessage(p.Markup)
	}
	return item
}

func listChannelPosts(st ChannelStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		channelID := r.PathValue("channelID")
		ch, err := st.GetChannel(r.Context(), channelID)
		if errors.Is(err, store.ErrChannelNotFound) {
			writeErr(w, http.StatusNotFound, "not_found", "канал не найден")
			return
		} else if err != nil {
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		id, _ := auth.FromContext(r.Context())
		if ch.Hidden && channelClosedTo(r.Context(), st, ch, id.UserID) {
			writeErr(w, http.StatusNotFound, "not_found", "канал не найден")
			return
		}
		if !ch.IsPublic {
			if sub, _ := st.IsSubscribed(r.Context(), channelID, id.UserID); !sub && ch.OwnerID != id.UserID {
				writeErr(w, http.StatusForbidden, "not_subscribed", "лента приватного канала — для подписчиков")
				return
			}
		}
		var before uint64
		if v := r.URL.Query().Get("before"); v != "" {
			before, _ = strconv.ParseUint(v, 10, 64)
		}
		limit, _ := strconv.Atoi(r.URL.Query().Get("limit"))
		posts, err := st.ListPosts(r.Context(), channelID, before, limit, maxLevelInChannel(r, st, ch, id.UserID), id.UserID,
			r.URL.Query().Get("no_showcase") == "1")
		if err != nil {
			log.Printf("listChannelPosts: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		// Счётчик комментариев приходит вместе с записями — одним запросом на всю
		// страницу, а не по одному на запись (ADR-0024, следствие 4).
		ids := make([]uint64, 0, len(posts))
		for _, p := range posts {
			ids = append(ids, p.PostID)
		}
		counts, err := st.CommentCounts(r.Context(), channelID, ids)
		if err != nil {
			log.Printf("listChannelPosts: счётчик: %v", err)
			counts = nil
		}
		out := make([]map[string]any, 0, len(posts))
		for _, p := range posts {
			out = append(out, channelPostItem(p, counts[p.PostID]))
		}
		attachBodies(r.Context(), st, channelID, out)
		// Эмоции записи и свой палец (§1.18, СЦ37): одним запросом на страницу, как счётчик комментариев
		attachReactions(r.Context(), st, "channel", channelID, id.UserID, "post_id", out, false)
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"channel": channelJSON(store.ChannelView{Channel: ch}), "posts": out})
	}
}
