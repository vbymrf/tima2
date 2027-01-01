// Стена (ПЛАН-(ОЛ)-ЛЕНТ ОЛ10–ОЛ12): лист Стены, подписчики, читательская подписка, мои друзья,
// мои подписки и лента друзей.
//
// ── СТЕНА — ПРЕЖНЯЯ ЛЕНТА ЧЕЛОВЕКА ─────────────────────────────────────────
//
// Записи, удаление, обсуждение, закрепление — маршруты ленты (user_feed.go) и канала: Стена и есть
// канал. Здесь — то, что к ней добавилось 2026-12-31: доступ у всей Стены («Показывать»), вторая
// сущность доступа (подписчик), запрет и лента друзей.
//
// ── ЧТО ЗАБРАЛИ — ЛЕЖИТ У НИХ ──────────────────────────────────────────────
//
// Удалённое у источника сервер просто перестаёт отдавать (ListFeed); рассылки об удалении нет —
// устройства, уже получившие запись, её держат (заказчик 2026-12-31). Поэтому лента друзей отдаётся
// порциями в обе стороны: «after» — только новое для базы устройства, «before» — старое прокруткой.
package api

import (
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"
	"strconv"

	"tima/server/internal/auth"
	"tima/server/internal/store"
)

// RegisterWalls — маршруты Стены.
func RegisterWalls(mux *http.ServeMux, st *store.Store, requireDevice Middleware) {
	mux.HandleFunc("GET /api/v1/users/me/wall", requireDevice(myWall(st)))
	mux.HandleFunc("PATCH /api/v1/users/me/wall", requireDevice(patchMyWall(st)))
	mux.HandleFunc("GET /api/v1/users/me/wall/followers", requireDevice(myWallFollowers(st)))
	mux.HandleFunc("POST /api/v1/users/me/wall/followers/seen", requireDevice(seenWallFollowers(st)))
	mux.HandleFunc("DELETE /api/v1/users/me/wall/followers/{userID}", requireDevice(removeWallFollower(st)))
	mux.HandleFunc("DELETE /api/v1/users/me/wall/bans/{userID}", requireDevice(unbanWallFollower(st)))
	mux.HandleFunc("GET /api/v1/users/me/wall/friends", requireDevice(myWallFriends(st)))
	mux.HandleFunc("GET /api/v1/users/me/following", requireDevice(myFollowing(st)))
	mux.HandleFunc("GET /api/v1/users/me/feed/friends", requireDevice(friendsFeed(st)))
	mux.HandleFunc("POST /api/v1/users/me/wall/events", requireDevice(announceEvent(st)))
	mux.HandleFunc("POST /api/v1/users/{userID}/wall/follow", requireDevice(followWall(st)))
	mux.HandleFunc("DELETE /api/v1/users/{userID}/wall/follow", requireDevice(unfollowWall(st)))
}

// wallJSON — лист Стены: «Показывать», обсуждение, подписчики и новые среди них.
func wallJSON(ws store.WallSettings) map[string]any {
	return map[string]any{
		"channel_id": ws.ChannelID, "show_to": ws.ShowTo, "comments_enabled": ws.CommentsEnabled,
		"followers": ws.Followers, "followers_new": ws.FollowersNew,
	}
}

// myWall — GET /users/me/wall: лист своей Стены. Стена заводится при первом обращении, как и лента.
func myWall(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		if _, err := st.EnsureFeed(r.Context(), id.UserID, "Лента"); err != nil {
			log.Printf("myWall: ensure: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		ws, err := store.WallSettingsOf(r.Context(), st, id.UserID)
		if err != nil {
			log.Printf("myWall: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		writeWallJSON(w, http.StatusOK, wallJSON(ws))
	}
}

// patchMyWall — PATCH /users/me/wall {show_to?, comments_enabled?}: «Показывать» и обсуждение.
func patchMyWall(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		var req struct {
			ShowTo          *int16 `json:"show_to"`
			CommentsEnabled *bool  `json:"comments_enabled"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_json", "тело не парсится")
			return
		}
		if req.ShowTo != nil && (*req.ShowTo < store.WallShowNobody || *req.ShowTo > store.WallShowSubscribers) {
			writeErr(w, http.StatusBadRequest, "bad_show_to", "show_to — 0 никому, 1 друзьям, 2 друзьям и подписчикам")
			return
		}
		if _, err := st.EnsureFeed(r.Context(), id.UserID, "Лента"); err != nil {
			log.Printf("patchMyWall: ensure: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if req.ShowTo != nil {
			if err := store.SetWallShowTo(r.Context(), st, id.UserID, *req.ShowTo); err != nil {
				log.Printf("patchMyWall: show_to: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
		}
		if req.CommentsEnabled != nil {
			if err := store.SetWallComments(r.Context(), st, id.UserID, *req.CommentsEnabled); err != nil {
				log.Printf("patchMyWall: comments: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
		}
		ws, err := store.WallSettingsOf(r.Context(), st, id.UserID)
		if err != nil {
			log.Printf("patchMyWall: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		writeWallJSON(w, http.StatusOK, wallJSON(ws))
	}
}

// myWallFollowers — GET /users/me/wall/followers: свои подписчики, новые сверху и отмечены.
func myWallFollowers(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		list, err := store.WallFollowers(r.Context(), st, id.UserID)
		if err != nil {
			log.Printf("myWallFollowers: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := make([]map[string]any, 0, len(list))
		for _, f := range list {
			out = append(out, map[string]any{"user_id": f.UserID, "since_unix_ms": f.Since.UnixMilli(), "new": f.New})
		}
		writeWallJSON(w, http.StatusOK, map[string]any{"followers": out})
	}
}

// seenWallFollowers — POST /users/me/wall/followers/seen: владелец посмотрел — новых больше нет.
func seenWallFollowers(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		if err := store.MarkWallFollowersSeen(r.Context(), st, id.UserID); err != nil {
			log.Printf("seenWallFollowers: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// removeWallFollower — DELETE /users/me/wall/followers/{userID}[?ban=1]: «Убрать» или «Запретить».
func removeWallFollower(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		ban := r.URL.Query().Get("ban") == "1"
		err := store.RemoveWallFollower(r.Context(), st, id.UserID, r.PathValue("userID"), ban)
		if errors.Is(err, store.ErrUserUnknown) {
			writeErr(w, http.StatusNotFound, "user_not_found", "пользователь не существует")
			return
		} else if err != nil {
			log.Printf("removeWallFollower: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// unbanWallFollower — DELETE /users/me/wall/bans/{userID}: снять запрет.
func unbanWallFollower(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		if err := store.UnbanWallFollower(r.Context(), st, id.UserID, r.PathValue("userID")); err != nil {
			log.Printf("unbanWallFollower: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// myWallFriends — GET /users/me/wall/friends: мои друзья (кому открыта моя Стена) и взаимно ли.
func myWallFriends(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		list, err := store.WallFriendsOf(r.Context(), st, id.UserID)
		if err != nil {
			log.Printf("myWallFriends: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := make([]map[string]any, 0, len(list))
		for _, f := range list {
			out = append(out, map[string]any{"user_id": f.UserID, "mutual": f.Mutual})
		}
		writeWallJSON(w, http.StatusOK, map[string]any{"friends": out})
	}
}

// myFollowing — GET /users/me/following: на чьи Стены я подписан («Подписки» → «Люди»).
func myFollowing(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		list, err := store.WallFollowingOf(r.Context(), st, id.UserID)
		if err != nil {
			log.Printf("myFollowing: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := make([]map[string]any, 0, len(list))
		for _, f := range list {
			out = append(out, map[string]any{"user_id": f.OwnerID, "since_unix_ms": f.Since.UnixMilli()})
		}
		writeWallJSON(w, http.StatusOK, map[string]any{"following": out})
	}
}

// followWall — POST /users/{userID}/wall/follow: подписаться на Стену человека.
func followWall(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		owner := r.PathValue("userID")
		if owner == id.UserID {
			writeErr(w, http.StatusBadRequest, "self", "на свою Стену не подписываются")
			return
		}
		err := store.FollowWall(r.Context(), st, owner, id.UserID)
		switch {
		case errors.Is(err, store.ErrNoFeed):
			writeErr(w, http.StatusNotFound, "feed_not_found", "у этого человека нет Стены")
		case errors.Is(err, store.ErrWallBanned):
			writeErr(w, http.StatusForbidden, "wall_banned", "владелец запретил вам подписываться")
		case errors.Is(err, store.ErrWallClosed):
			writeErr(w, http.StatusForbidden, "wall_closed", "Стена открыта только друзьям")
		case errors.Is(err, store.ErrUserUnknown):
			writeErr(w, http.StatusNotFound, "user_not_found", "пользователь не существует")
		case err != nil:
			log.Printf("followWall: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		default:
			writeWallJSON(w, http.StatusCreated, map[string]any{"following": true})
		}
	}
}

// unfollowWall — DELETE /users/{userID}/wall/follow: отписаться.
func unfollowWall(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		if err := store.UnfollowWall(r.Context(), st, r.PathValue("userID"), id.UserID); err != nil {
			log.Printf("unfollowWall: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// friendsFeed — GET /users/me/feed/friends?before=&after=&limit=&count=1: лента друзей (ОЛ12).
//
// before — старше (новые сверху вниз по убыванию); after — новее, по возрастанию: для базы
// устройства, чтобы не качать ленту заново при каждом открытии. count=1 с after — только число новых
// (на вкладке «Друзья» и на «Социуме», 11а) и, тем же ответом, число новых подписчиков своей Стены.
func friendsFeed(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		q := r.URL.Query()
		before, _ := strconv.ParseUint(q.Get("before"), 10, 64)
		after, _ := strconv.ParseUint(q.Get("after"), 10, 64)
		limit, _ := strconv.Atoi(q.Get("limit"))
		if q.Get("count") == "1" {
			n, followers, err := store.WallNews(r.Context(), st, id.UserID, after)
			if err != nil {
				log.Printf("friendsFeed: count: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			writeWallJSON(w, http.StatusOK, map[string]any{"count": n, "followers_new": followers})
			return
		}
		items, err := store.ListFriendsFeed(r.Context(), st, id.UserID, before, after, limit)
		if err != nil {
			log.Printf("friendsFeed: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		// Число комментариев — по каналу каждой Стены: записи идут с разных.
		counts := map[uint64]int{}
		byChannel := map[string][]uint64{}
		owners := map[string]string{}
		for _, it := range items {
			owners[it.WallOwner] = ""
		}
		for owner := range owners {
			if ch, err := st.FeedOf(r.Context(), owner); err == nil {
				owners[owner] = ch
			}
		}
		for _, it := range items {
			if ch := owners[it.WallOwner]; ch != "" {
				byChannel[ch] = append(byChannel[ch], it.PostID)
			}
		}
		for ch, ids := range byChannel {
			if c, err := st.CommentCounts(r.Context(), ch, ids); err == nil {
				for k, v := range c {
					counts[k] = v
				}
			}
		}
		out := feedItemsJSON(items, counts)
		for i, it := range items {
			out[i]["channel_id"] = owners[it.WallOwner]
		}
		// Эмоции — по каналу каждой Стены, как у её собственной выдачи.
		rowsOf := map[string][]map[string]any{}
		for i, it := range items {
			rowsOf[owners[it.WallOwner]] = append(rowsOf[owners[it.WallOwner]], out[i])
		}
		for ch, rows := range rowsOf {
			if ch != "" {
				attachReactions(r.Context(), st, "channel", ch, id.UserID, "post_id", rows, false)
			}
		}
		writeWallJSON(w, http.StatusOK, map[string]any{"items": out})
	}
}

// announceEvent — POST /users/me/wall/events {group_id, kind}: «Рассказать на Стене» после того, как человек сам
// создал группу или вступил в неё (ОЛ15). Право — по факту: «created» — он владелец, «joined» — он участник;
// секретная группа события не даёт (PostWallEvent молча пропускает). Нужен клиенту, у которого выключатель стоит
// после действия: мастер создания, принятое приглашение.
func announceEvent(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		var req struct {
			GroupID string `json:"group_id"`
			Kind    string `json:"kind"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil || req.GroupID == "" {
			writeErr(w, http.StatusBadRequest, "bad_json", "нужны group_id и kind")
			return
		}
		if req.Kind != "created" && req.Kind != "joined" {
			writeErr(w, http.StatusBadRequest, "bad_kind", "kind — created или joined")
			return
		}
		role, err := st.GroupRole(r.Context(), req.GroupID, id.UserID)
		if err != nil || role == "" || (req.Kind == "created" && role != "owner") {
			writeErr(w, http.StatusForbidden, "not_member", "рассказать можно только о своей группе")
			return
		}
		if err := store.PostWallEvent(r.Context(), st, id.UserID, req.GroupID, req.Kind); err != nil {
			log.Printf("announceEvent: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// writeWallJSON — ответ JSON с кодом.
func writeWallJSON(w http.ResponseWriter, code int, v any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(code)
	_ = json.NewEncoder(w).Encode(v)
}

// announceOnWall — событие «вступил / создал группу» на Стене человека (ОЛ11). Ошибка записи не
// роняет основное действие: человек вступил или создал группу в любом случае, событие — вдогонку.
func announceOnWall(r *http.Request, st any, userID, groupID, kind string) {
	s, isStore := st.(*store.Store)
	if !isStore {
		return
	}
	if err := store.PostWallEvent(r.Context(), s, userID, groupID, kind); err != nil {
		log.Printf("announceOnWall: %s %s: %v", kind, groupID, err)
	}
}
