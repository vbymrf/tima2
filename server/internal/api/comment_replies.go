package api

import (
	"encoding/json"
	"log"
	"net/http"
	"strconv"

	"tima/server/internal/auth"
	"tima/server/internal/store"
)

// commentReplies — GET /api/v1/comments/replies: ответы на мои комментарии, новые сверху (ПЛАН-(КВ), решение 8 —
// «Общение → Ответы»). У группы вложение не хранится — клиент раскладывает ветку сам; thread_comment_id там 0.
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
		out := make([]map[string]any, 0, len(list))
		for _, c := range list {
			out = append(out, map[string]any{
				"kind": c.Kind, "entity_id": c.EntityID, "message_id": c.MessageID, "comment_id": c.CommentID,
				"thread_comment_id": c.ThreadCommentID, "reply_to": c.ReplyTo, "author_id": c.AuthorID,
				"created_at_unix_ms": c.CreatedAtUnixMs, "text": c.Text,
			})
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"replies": out})
	}
}
