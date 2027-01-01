package api

import (
	"encoding/json"
	"log"
	"net/http"
	"sort"
	"strconv"

	"tima/server/internal/auth"
	"tima/server/internal/store"
)

// commentReplies — GET /api/v1/comments/replies: ответы на мои комментарии, новые сверху (ПЛАН-(КВ), решение 8 —
// «Общение → Ответы»). У группы вложение не хранится — клиент раскладывает ветку сам; thread_comment_id там 0.
//
// С `groups=1` — ещё и ответы и упоминания в переписке групп (ПЛАН-(УО) §4, 4): message_id у них 0 — корня нет, номер
// самого сообщения — comment_id, у упоминания `mention`. Без параметра их нет: прежний клиент открыл бы «Описание».
//
// С `branches=1` — ещё и новое в ветках комментариев канала, где человек писал (ПЛАН-(КВ), решение 34): у строки `branch`.
// Без параметра их нет: прежний клиент назвал бы их ответами на ваш комментарий.
//
// С `wall=1` — ещё и комментарии к записям на своей Стене (ПЛАН-(ОЛ) Р23): у строки `wall`. Новое в ветке под своей
// записью тогда приходит один раз — строкой Стены.
func commentReplies(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		me, _ := auth.FromContext(r.Context())
		limit, _ := strconv.Atoi(r.URL.Query().Get("limit"))
		list, err := store.CommentRepliesTo(r.Context(), st, me.UserID, limit)
		if err != nil {
			log.Printf("commentReplies: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if r.URL.Query().Get("groups") == "1" {
			inGroups, err := store.GroupAddressedTo(r.Context(), st, me.UserID, limit)
			if err != nil {
				log.Printf("commentReplies: группы: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			list = append(list, inGroups...)
		}
		if r.URL.Query().Get("branches") == "1" {
			news, err := store.BranchNewsFor(r.Context(), st, me.UserID, limit)
			if err != nil {
				log.Printf("commentReplies: ветки: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			list = append(list, news...)
		}
		if r.URL.Query().Get("wall") == "1" {
			onWall, err := store.WallCommentsFor(r.Context(), st, me.UserID, limit)
			if err != nil {
				log.Printf("commentReplies: Стена: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			list = withWallComments(list, onWall)
		}
		// Текст ответа — только оттуда, что человеку открыто и сейчас (ПЛАН-(ДС) §3).
		if list, err = store.VisibleReplies(r.Context(), st, me.UserID, list); err != nil {
			log.Printf("commentReplies: доступ: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		// Два комментария в одну миллисекунду — новее тот, чей номер больше: без этого порядок строк случаен.
		sort.SliceStable(list, func(i, j int) bool {
			if list[i].CreatedAtUnixMs != list[j].CreatedAtUnixMs {
				return list[i].CreatedAtUnixMs > list[j].CreatedAtUnixMs
			}
			return list[i].CommentID > list[j].CommentID
		})
		if limit > 0 && len(list) > limit {
			list = list[:limit]
		}
		out := make([]map[string]any, 0, len(list))
		for _, c := range list {
			row := map[string]any{
				"kind": c.Kind, "entity_id": c.EntityID, "message_id": c.MessageID, "comment_id": c.CommentID,
				"thread_comment_id": c.ThreadCommentID, "reply_to": c.ReplyTo, "author_id": c.AuthorID,
				"created_at_unix_ms": c.CreatedAtUnixMs, "text": c.Text,
			}
			if c.Mention {
				row["mention"] = true
			}
			if c.Branch {
				row["branch"] = true
			}
			if c.Wall {
				row["wall"] = true
			}
			out = append(out, row)
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"replies": out})
	}
}

// withWallComments — к строкам добавить комментарии Стены; новое в ветке под той же записью — тот же комментарий, и
// остаётся он строкой Стены.
func withWallComments(list, onWall []store.CommentReply) []store.CommentReply {
	type at struct {
		entity  string
		comment int64
	}
	mine := make(map[at]bool, len(onWall))
	for _, c := range onWall {
		mine[at{c.EntityID, c.CommentID}] = true
	}
	out := make([]store.CommentReply, 0, len(list)+len(onWall))
	for _, c := range list {
		if c.Branch && mine[at{c.EntityID, c.CommentID}] {
			continue
		}
		out = append(out, c)
	}
	return append(out, onWall...)
}
