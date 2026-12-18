// Ветки в комментариях канала (заказчик 2026-12-18; ПЛАН-(КВ), решение 34).
//
// Ответ на комментарий — вложение, как было. Ответ на ответ — уже разговор: комментарий верхнего уровня со всеми ответами
// становится веткой. Хранить про неё нечего: ветка выводится из reply_to_post_id — во вложении есть ответ не самому
// верхнему комментарию. Место ветки в списке — её последнее сообщение, а не первое: новое в старой ветке видно внизу.
package store

import (
	"context"
)

// branchPeopleLimit — скольким последним собеседникам ветки говорить о новом в ней.
const branchPeopleLimit = 100

// ListCommentsBranched — верхний уровень, где ветка стоит на месте последнего сообщения: страницы — после места after, а
// не после номера комментария. Второй ответ — последнее сообщение ветки по номеру её верхнего комментария; у комментария
// без ветки его нет. Место комментария — номер последнего сообщения ветки, а без неё — свой.
func ListCommentsBranched(ctx context.Context, s *Store, channelID string, rootID, after uint64, limit int) ([]ChannelPost, map[uint64]ChannelPost, error) {
	if limit <= 0 || limit > 100 {
		limit = 30
	}
	rows, err := s.pool.Query(ctx, `
		SELECT `+commentColumns+`, COALESCE(r.n, 0)
		  FROM channel_posts p
		  LEFT JOIN LATERAL (
		      SELECT count(*)::int AS n, max(r.post_id) AS last, bool_or(r.reply_to_post_id <> r.thread_comment_id) AS branch
		        FROM channel_posts r
		       WHERE r.channel_id = p.channel_id AND r.thread_comment_id = p.post_id AND NOT r.deleted) r ON TRUE
		 WHERE p.channel_id = $1 AND p.parent_post_id = $2 AND p.thread_comment_id IS NULL AND NOT p.deleted
		   AND (CASE WHEN r.branch THEN r.last ELSE p.post_id END) > $3
		 ORDER BY (CASE WHEN r.branch THEN r.last ELSE p.post_id END) ASC LIMIT $4`, channelID, rootID, after, limit)
	top, err := scanComments(rows, err)
	if err != nil || len(top) == 0 {
		return top, nil, err
	}
	ids := make([]int64, 0, len(top))
	for _, p := range top {
		if p.Replies > 1 {
			ids = append(ids, int64(p.PostID))
		}
	}
	last := make(map[uint64]ChannelPost, len(ids))
	if len(ids) == 0 {
		return top, last, nil
	}
	rows, err = s.pool.Query(ctx, `
		SELECT DISTINCT ON (p.thread_comment_id) `+commentColumns+`, 0
		  FROM channel_posts p
		 WHERE p.channel_id = $1 AND p.thread_comment_id = ANY($2) AND NOT p.deleted
		   AND EXISTS (SELECT 1 FROM channel_posts r
		        WHERE r.channel_id = p.channel_id AND r.thread_comment_id = p.thread_comment_id AND NOT r.deleted
		          AND r.reply_to_post_id <> r.thread_comment_id)
		 ORDER BY p.thread_comment_id, p.post_id DESC`, channelID, ids)
	lasts, err := scanComments(rows, err)
	for _, p := range lasts {
		last[p.ThreadCommentID] = p
	}
	return top, last, err
}

// BranchPeople — кто писал в ветке комментария thread, последние первыми; ветки нет (никто не ответил на ответ) — пусто.
// Удалившие своё оттуда и ушли: их сообщений в ветке больше нет.
func BranchPeople(ctx context.Context, s *Store, channelID string, thread uint64) ([]string, error) {
	rows, err := s.pool.Query(ctx, `
		WITH b AS (
		    SELECT post_id, author_id, reply_to_post_id FROM channel_posts
		     WHERE channel_id = $1 AND (post_id = $2 OR thread_comment_id = $2) AND NOT deleted)
		SELECT author_id::text FROM b
		 WHERE EXISTS (SELECT 1 FROM b n WHERE n.reply_to_post_id <> $2)
		 GROUP BY author_id ORDER BY max(post_id) DESC LIMIT $3`, channelID, int64(thread), branchPeopleLimit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []string
	for rows.Next() {
		var id string
		if err := rows.Scan(&id); err != nil {
			return nil, err
		}
		out = append(out, id)
	}
	return out, rows.Err()
}

// BranchNewsFor — новое в ветках, где человек писал, новые сверху: строки «Общение → Ответы». Только то, что написано
// после его первого сообщения в ветке, и только с того времени, как вложение стало веткой. Своё и ответы ему самому не
// входят: ответы — в CommentRepliesTo.
func BranchNewsFor(ctx context.Context, s *Store, userID string, limit int) ([]CommentReply, error) {
	if limit <= 0 || limit > 200 {
		limit = 50
	}
	rows, err := s.pool.Query(ctx, `
		WITH mine AS (
		    SELECT channel_id, COALESCE(thread_comment_id, post_id) AS thread, min(post_id) AS since
		      FROM channel_posts
		     WHERE author_id::text = $1 AND parent_post_id IS NOT NULL AND NOT deleted
		     GROUP BY 1, 2)
		SELECT r.channel_id::text, r.parent_post_id, r.post_id, r.thread_comment_id, COALESCE(r.reply_to_post_id, 0),
		       r.author_id::text, r.created_at_unix_ms, left(r.text, 200)
		  FROM mine
		  JOIN channel_posts r ON r.channel_id = mine.channel_id AND r.thread_comment_id = mine.thread AND r.post_id > mine.since
		 WHERE NOT r.deleted AND r.author_id::text <> $1
		   AND NOT EXISTS (SELECT 1 FROM channel_posts t
		        WHERE t.channel_id = r.channel_id AND t.post_id = r.reply_to_post_id AND t.author_id::text = $1)
		   AND EXISTS (SELECT 1 FROM channel_posts n
		        WHERE n.channel_id = r.channel_id AND n.thread_comment_id = r.thread_comment_id AND n.post_id <= r.post_id
		          AND NOT n.deleted AND n.reply_to_post_id <> n.thread_comment_id)
		 ORDER BY r.post_id DESC LIMIT $2`, userID, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []CommentReply
	for rows.Next() {
		c := CommentReply{Kind: "channel", Branch: true}
		if err := rows.Scan(&c.EntityID, &c.MessageID, &c.CommentID, &c.ThreadCommentID, &c.ReplyTo, &c.AuthorID,
			&c.CreatedAtUnixMs, &c.Text); err != nil {
			return nil, err
		}
		out = append(out, c)
	}
	return out, rows.Err()
}
