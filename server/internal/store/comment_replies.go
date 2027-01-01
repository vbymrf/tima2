// Ответы на мои комментарии — для «Общение → Ответы» (ПЛАН-(КВ), решение 8).
//
// Ответ — комментарий, у которого «на что ответили» (reply_to) — мой комментарий: в канале, в «Описании» сообщества и
// в «Описании» группы (ответ ветки уровня 0). Свои ответы на свои — не в счёт.
package store

import (
	"context"
	"errors"
)

// CommentReply — ответ на мой комментарий: где он (вид, сущность, корень), сам ответ и кто ответил.
type CommentReply struct {
	Kind            string // channel | community | group
	EntityID        string
	MessageID       int64 // корень: запись канала, сообщение «Описания»
	CommentID       int64 // сам ответ
	ThreadCommentID int64 // вложение: комментарий верхнего уровня
	ReplyTo         int64 // мой комментарий, на который ответили
	AuthorID        string
	CreatedAtUnixMs int64
	// Text — начало ответа для строки списка (2026-12-09): у канала и сообщества — открытый текст, у группы — пусто
	// (тело сообщения группы сервер не читает).
	Text string
	// Mention — не ответ, а упоминание в группе (GroupAddressedTo).
	Mention bool
	// Branch — не ответ, а новое в ветке комментариев, где человек писал (BranchNewsFor).
	Branch bool
	// Wall — не ответ, а комментарий к записи на Стене самого человека (WallCommentsFor).
	Wall bool
}

// VisibleReplies — из строк «Ответов» только те, что человек и сейчас может открыть: ответ несёт текст, а из канала могли
// исключить, сущность — закрыть, запись — сузить. Правило общее (SightOf), сущность спрашивается один раз на список.
func VisibleReplies(ctx context.Context, s *Store, userID string, list []CommentReply) ([]CommentReply, error) {
	var channels []string
	var posts []int64
	for _, c := range list {
		if c.Kind == "channel" {
			channels, posts = append(channels, c.EntityID), append(posts, c.MessageID)
		}
	}
	levels := map[int64]int16{}
	if len(posts) > 0 {
		rows, err := s.pool.Query(ctx, `
			SELECT p.post_id, p.level FROM unnest($1::text[], $2::bigint[]) AS want(channel, post)
			  JOIN channel_posts p ON p.channel_id = want.channel::uuid AND p.post_id = want.post`, channels, posts)
		if err != nil {
			return nil, err
		}
		for rows.Next() {
			var post int64
			var level int16
			if err := rows.Scan(&post, &level); err != nil {
				rows.Close()
				return nil, err
			}
			levels[post] = level
		}
		rows.Close()
		if err := rows.Err(); err != nil {
			return nil, err
		}
	}
	type entity struct{ kind, id string }
	sights := map[entity]Sight{}
	out := make([]CommentReply, 0, len(list))
	for _, c := range list {
		at := entity{c.Kind, c.EntityID}
		sight, asked := sights[at]
		if !asked {
			var err error
			if sight, err = SightOf(ctx, s, c.Kind, c.EntityID, userID); err != nil && !errors.Is(err, entityGone(c.Kind)) {
				return nil, err
			}
			sights[at] = sight
		}
		// Запись удалили — у комментария под ней круга не стало; у «Описания» круг всегда 0.
		level, known := levels[c.MessageID]
		if c.Kind == "channel" && !known {
			continue
		}
		open := sight.Sees(level)
		if !open && c.Kind == "channel" {
			named, err := PostNamed(ctx, s, sight, c.EntityID, uint64(c.MessageID), userID)
			if err != nil {
				return nil, err
			}
			open = named
		}
		if open {
			out = append(out, c)
		}
	}
	return out, nil
}

// CommentRepliesTo — последние ответы на комментарии человека, новые сверху.
func CommentRepliesTo(ctx context.Context, s *Store, userID string, limit int) ([]CommentReply, error) {
	if limit <= 0 || limit > 200 {
		limit = 50
	}
	rows, err := s.pool.Query(ctx, `
		SELECT * FROM (
		    SELECT 'channel', r.channel_id::text, r.parent_post_id, r.post_id, COALESCE(r.thread_comment_id, 0),
		           r.reply_to_post_id, r.author_id::text, r.created_at_unix_ms, left(r.text, 200)
		      FROM channel_posts r
		      JOIN channel_posts t ON t.channel_id = r.channel_id AND t.post_id = r.reply_to_post_id
		     WHERE r.reply_to_post_id IS NOT NULL AND t.author_id::text = $1 AND r.author_id::text <> $1
		       AND NOT r.deleted
		    UNION ALL
		    SELECT 'community', r.community_id::text, r.parent_message_id, r.message_id, COALESCE(r.thread_comment_id, 0),
		           r.reply_to_message_id, r.author_id::text, r.created_at_unix_ms, left(array_to_string(r.nodes, ' '), 200)
		      FROM community_messages r
		      JOIN community_messages t ON t.community_id = r.community_id AND t.message_id = r.reply_to_message_id
		     WHERE r.reply_to_message_id IS NOT NULL AND t.author_id::text = $1 AND r.author_id::text <> $1
		       AND NOT r.deleted
		    UNION ALL
		    SELECT 'group', r.group_id::text, r.thread_root, r.message_id, 0,
		           r.reply_to, r.sender_id::text, r.created_at_unix_ms, ''
		      FROM group_messages r
		      JOIN group_messages t ON t.group_id = r.group_id AND t.message_id = r.reply_to
		     WHERE r.thread_root IS NOT NULL AND r.level = 0 AND r.reply_to IS NOT NULL
		       AND t.thread_root = r.thread_root AND t.sender_id::text = $1 AND r.sender_id::text <> $1
		       AND NOT r.deleted
		) x
		 ORDER BY 8 DESC LIMIT $2`, userID, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []CommentReply
	for rows.Next() {
		var c CommentReply
		if err := rows.Scan(&c.Kind, &c.EntityID, &c.MessageID, &c.CommentID, &c.ThreadCommentID, &c.ReplyTo,
			&c.AuthorID, &c.CreatedAtUnixMs, &c.Text); err != nil {
			return nil, err
		}
		out = append(out, c)
	}
	return out, rows.Err()
}

// WallCommentsFor — новые комментарии к записям на своей Стене, новые сверху (ПЛАН-(ОЛ) Р23): строки «Общение →
// Ответы». Свои комментарии не входят; ответ на мой комментарий — тоже: он уже в CommentRepliesTo. Удалённая запись
// забирает свои комментарии с собой.
func WallCommentsFor(ctx context.Context, s *Store, userID string, limit int) ([]CommentReply, error) {
	if limit <= 0 || limit > 200 {
		limit = 50
	}
	rows, err := s.pool.Query(ctx, `
		SELECT r.channel_id::text, r.parent_post_id, r.post_id, COALESCE(r.thread_comment_id, 0),
		       COALESCE(r.reply_to_post_id, 0), r.author_id::text, r.created_at_unix_ms, left(r.text, 200)
		  FROM user_feeds f
		  JOIN channel_posts r ON r.channel_id = f.channel_id
		  JOIN channel_posts root ON root.channel_id = r.channel_id AND root.post_id = r.parent_post_id
		 WHERE f.user_id::text = $1 AND r.author_id::text <> $1 AND NOT r.deleted AND NOT root.deleted
		   AND NOT EXISTS (SELECT 1 FROM channel_posts t
		        WHERE t.channel_id = r.channel_id AND t.post_id = r.reply_to_post_id AND t.author_id::text = $1)
		 ORDER BY r.post_id DESC LIMIT $2`, userID, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []CommentReply
	for rows.Next() {
		c := CommentReply{Kind: "channel", Wall: true}
		if err := rows.Scan(&c.EntityID, &c.MessageID, &c.CommentID, &c.ThreadCommentID, &c.ReplyTo, &c.AuthorID,
			&c.CreatedAtUnixMs, &c.Text); err != nil {
			return nil, err
		}
		out = append(out, c)
	}
	return out, rows.Err()
}
