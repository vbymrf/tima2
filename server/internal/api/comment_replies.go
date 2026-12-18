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
		sort.SliceStable(list, func(i, j int) bool { return list[i].CreatedAtUnixMs > list[j].CreatedAtUnixMs })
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
			out = append(out, row)
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"replies": out})
	}
}
