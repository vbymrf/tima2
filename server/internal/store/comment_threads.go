// Комментарии «Описания» групп и сообществ — сообщения с родителем-сообщением (ADR-0024; ПЛАН-(КВ), решение 9).
//
// Сообщество: комментарий — строка community_messages с parent_message_id (корень), thread_comment_id (вложение) и
// reply_to_message_id (на что ответили). Группа: комментарий — ответ в ветке сообщения уровня 0 (group_messages,
// thread_root = корень, level = 0, без шифра, подписан устройством). Вложение группы считается по reply_to: ответ на
// комментарий верхнего уровня ложится под него, ответ на ответ — туда же (вложение одно, решение 5).
//
// Прежние комментарии группы из level0_comments подписи не имеют и сообщениями группы стать не могут; они отдаются
// вместе с ответами ветки — с отрицательным номером, чтобы не совпасть с номером сообщения, — пока таблицу не уберут
// (КВ4). Ответить на них нельзя: ответ ложится в ветку, а их в ветке нет.
package store

import (
	"context"
	"errors"
	"time"

	"github.com/jackc/pgx/v5"
)

// EntityComment — комментарий «Описания» в выдаче: и сообщества, и группы.
type EntityComment struct {
	CommentID       int64
	AuthorID        string
	Text            string // сообщество: первый узел; группа — пусто, содержимое в Body
	Body            []byte // MessageBody открытым: у сообщества — тело, у группы — payload сообщения
	CreatedAtUnixMs int64
	ThreadCommentID int64 // ноль — верхний уровень
	ReplyTo         int64
	Replies         int // только у верхнего уровня в выдаче top
}

// ErrCommentTargetGone — ответ на комментарий, которого под этим корнем нет.
var ErrCommentTargetGone = errors.New("комментария, на который отвечают, нет")

// ── Сообщество ────────────────────────────────────────────────────────────

// CommunityCommentTarget — вложение (комментарий верхнего уровня) и автор комментария target под корнем.
func CommunityCommentTarget(ctx context.Context, s *Store, communityID string, root, target int64) (int64, string, error) {
	var thread int64
	var author string
	err := s.pool.QueryRow(ctx, `
		SELECT COALESCE(thread_comment_id, message_id), author_id::text FROM community_messages
		 WHERE community_id::text = $1 AND message_id = $2 AND parent_message_id = $3 AND NOT deleted`,
		communityID, target, root).Scan(&thread, &author)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return 0, "", ErrCommentTargetGone
	}
	return thread, author, err
}

// AddCommunityComment — комментарий к сообщению «Описания» сообщества. Права, настройку, корень проверяет вызывающий.
func AddCommunityComment(ctx context.Context, s *Store, communityID string, root int64, authorID, text string, body []byte,
	thread, replyTo int64) (int64, error) {
	nodes := []string{}
	if text != "" {
		nodes = []string{text}
	}
	var id int64
	err := s.pool.QueryRow(ctx, `
		INSERT INTO community_messages (community_id, author_id, nodes, created_at_unix_ms, parent_message_id,
		                                thread_comment_id, reply_to_message_id, body)
		VALUES ($1::uuid, $2::uuid, $3, $4, $5, NULLIF($6::bigint, 0), NULLIF($7::bigint, 0), $8)
		RETURNING message_id`,
		communityID, authorID, nodes, time.Now().UnixMilli(), root, thread, replyTo, body).Scan(&id)
	return id, err
}

// CommunityComments — комментарии к сообщению «Описания» сообщества, старые сверху. top — только верхний уровень с
// числом ответов (после номера after, не больше limit); thread != 0 — ответы под этим комментарием; иначе — все.
func CommunityComments(ctx context.Context, s *Store, communityID string, root int64, top bool, thread, after int64, limit int) ([]EntityComment, error) {
	if limit <= 0 || limit > 500 {
		limit = 200
	}
	rows, err := s.pool.Query(ctx, `
		SELECT c.message_id, c.author_id::text, COALESCE(c.nodes[1], ''), c.body, c.created_at_unix_ms,
		       COALESCE(c.thread_comment_id, 0), COALESCE(c.reply_to_message_id, 0),
		       CASE WHEN $4 THEN (SELECT count(*)::int FROM community_messages r
		            WHERE r.community_id = c.community_id AND r.thread_comment_id = c.message_id AND NOT r.deleted)
		            ELSE 0 END
		  FROM community_messages c
		 WHERE c.community_id::text = $1 AND c.parent_message_id = $2 AND NOT c.deleted
		   AND (NOT $4 OR c.thread_comment_id IS NULL)
		   AND ($5::bigint = 0 OR c.thread_comment_id = $5)
		   AND c.message_id > $3
		 ORDER BY c.message_id ASC LIMIT $6`, communityID, root, after, top, thread, limit)
	if err != nil {
		if isBadUUID(err) {
			return nil, nil
		}
		return nil, err
	}
	defer rows.Close()
	var out []EntityComment
	for rows.Next() {
		var c EntityComment
		if err := rows.Scan(&c.CommentID, &c.AuthorID, &c.Text, &c.Body, &c.CreatedAtUnixMs, &c.ThreadCommentID,
			&c.ReplyTo, &c.Replies); err != nil {
			return nil, err
		}
		out = append(out, c)
	}
	return out, rows.Err()
}

// CommunityCommentCounts — номер сообщения «Описания» → число комментариев вместе с ответами (решение 7).
func CommunityCommentCounts(ctx context.Context, s *Store, communityID string, ids []int64) (map[int64]int, error) {
	out := map[int64]int{}
	if len(ids) == 0 {
		return out, nil
	}
	rows, err := s.pool.Query(ctx, `
		SELECT c.parent_message_id, count(*)::int FROM community_messages c
		 WHERE c.community_id::text = $1 AND c.parent_message_id = ANY($2) AND NOT c.deleted
		   AND (c.thread_comment_id IS NULL OR EXISTS (SELECT 1 FROM community_messages t
		        WHERE t.community_id = c.community_id AND t.message_id = c.thread_comment_id AND NOT t.deleted))
		 GROUP BY c.parent_message_id`, communityID, ids)
	if err != nil {
		if isBadUUID(err) {
			return out, nil
		}
		return nil, err
	}
	defer rows.Close()
	for rows.Next() {
		var id int64
		var n int
		if err := rows.Scan(&id, &n); err != nil {
			return nil, err
		}
		out[id] = n
	}
	return out, rows.Err()
}

// ── Группа ────────────────────────────────────────────────────────────────

// GroupShowcaseRootOpen — корень для комментария «Описания» группы: живое сообщение уровня 0 верхнего уровня (не
// правка и не само ответ ветки). Только к нему участник может написать ответ уровня 0.
func GroupShowcaseRootOpen(ctx context.Context, s *Store, groupID string, root int64) (bool, error) {
	var ok bool
	err := s.pool.QueryRow(ctx, `SELECT EXISTS (SELECT 1 FROM group_messages
		WHERE group_id::text = $1 AND message_id = $2 AND level = 0 AND gk_version IS NULL AND NOT deleted
		  AND edit_of = 0 AND thread_root IS NULL)`, groupID, root).Scan(&ok)
	if isBadUUID(err) {
		return false, nil
	}
	return ok, err
}

// GroupComments — комментарии к сообщению «Описания» группы: ответы его ветки уровня 0 и прежние строки
// level0_comments (с отрицательным номером). Раскладка как у сообщества: top, thread, иначе все.
func GroupComments(ctx context.Context, s *Store, groupID string, root int64, top bool, thread, after int64, limit int) ([]EntityComment, error) {
	all, err := groupCommentsAll(ctx, s, groupID, root)
	if err != nil {
		return nil, err
	}
	if limit <= 0 || limit > 500 {
		limit = 200
	}
	replies := map[int64]int{}
	for _, c := range all {
		if c.ThreadCommentID != 0 {
			replies[c.ThreadCommentID]++
		}
	}
	var out []EntityComment
	for _, c := range all {
		switch {
		case thread != 0:
			if c.ThreadCommentID != thread {
				continue
			}
		case top:
			if c.ThreadCommentID != 0 {
				continue
			}
			c.Replies = replies[c.CommentID]
		}
		// Страница «после номера» — по порядку выдачи: прежние строки (отрицательные номера) идут первыми.
		if after != 0 && !commentAfter(c.CommentID, after) {
			continue
		}
		out = append(out, c)
		if len(out) == limit {
			break
		}
	}
	return out, nil
}

// commentAfter — стоит ли комментарий id после комментария after в выдаче: прежние строки (отрицательные) — по
// возрастанию модуля и раньше всех сообщений ветки.
func commentAfter(id, after int64) bool {
	switch {
	case after < 0 && id < 0:
		return -id > -after
	case after < 0:
		return true
	case id < 0:
		return false
	default:
		return id > after
	}
}

func groupCommentsAll(ctx context.Context, s *Store, groupID string, root int64) ([]EntityComment, error) {
	var out []EntityComment
	legacy, err := s.pool.Query(ctx, `
		SELECT comment_id, author_id::text, text, body, created_at_unix_ms FROM level0_comments
		 WHERE kind = 'group' AND entity_id::text = $1 AND message_id = $2 AND NOT deleted
		 ORDER BY comment_id`, groupID, root)
	if err != nil {
		if isBadUUID(err) {
			return nil, nil
		}
		return nil, err
	}
	for legacy.Next() {
		var c EntityComment
		if err := legacy.Scan(&c.CommentID, &c.AuthorID, &c.Text, &c.Body, &c.CreatedAtUnixMs); err != nil {
			legacy.Close()
			return nil, err
		}
		c.CommentID = -c.CommentID
		out = append(out, c)
	}
	legacy.Close()
	if err := legacy.Err(); err != nil {
		return nil, err
	}
	rows, err := s.pool.Query(ctx, `
		SELECT message_id, sender_id::text, payload, created_at_unix_ms, COALESCE(reply_to, 0)
		  FROM group_messages
		 WHERE group_id::text = $1 AND thread_root = $2 AND level = 0 AND gk_version IS NULL AND NOT deleted
		   AND edit_of = 0
		 ORDER BY message_id`, groupID, root)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	top := map[int64]int64{} // номер → комментарий верхнего уровня, под которым он лежит (сам себя — у верхнего)
	for rows.Next() {
		var c EntityComment
		var replyTo int64
		if err := rows.Scan(&c.CommentID, &c.AuthorID, &c.Body, &c.CreatedAtUnixMs, &replyTo); err != nil {
			return nil, err
		}
		c.ReplyTo = replyTo
		if t, ok := top[replyTo]; ok && replyTo != 0 {
			c.ThreadCommentID = t
			top[c.CommentID] = t
		} else {
			// Ответ на корень, на прежнюю строку или на удалённое — верхний уровень.
			c.ReplyTo = 0
			top[c.CommentID] = c.CommentID
		}
		out = append(out, c)
	}
	return out, rows.Err()
}

// GroupCommentCounts — номер сообщения «Описания» группы → число комментариев (ветка уровня 0 и прежние строки).
func GroupCommentCounts(ctx context.Context, s *Store, groupID string, ids []int64) (map[int64]int, error) {
	out := map[int64]int{}
	if len(ids) == 0 {
		return out, nil
	}
	rows, err := s.pool.Query(ctx, `
		SELECT root, sum(n)::int FROM (
		    SELECT thread_root AS root, count(*) AS n FROM group_messages
		     WHERE group_id::text = $1 AND thread_root = ANY($2) AND level = 0 AND gk_version IS NULL
		       AND NOT deleted AND edit_of = 0
		     GROUP BY thread_root
		    UNION ALL
		    SELECT message_id, count(*) FROM level0_comments
		     WHERE kind = 'group' AND entity_id::text = $1 AND message_id = ANY($2) AND NOT deleted
		     GROUP BY message_id) x
		 GROUP BY root`, groupID, ids)
	if err != nil {
		if isBadUUID(err) {
			return out, nil
		}
		return nil, err
	}
	defer rows.Close()
	for rows.Next() {
		var id int64
		var n int
		if err := rows.Scan(&id, &n); err != nil {
			return nil, err
		}
		out[id] = n
	}
	return out, rows.Err()
}

// GroupCommentAuthor — автор сообщения ветки «Описания» группы: кому уйдёт «ответ на ваш комментарий».
func GroupCommentAuthor(ctx context.Context, s *Store, groupID string, root, messageID int64) (string, error) {
	var author string
	err := s.pool.QueryRow(ctx, `SELECT sender_id::text FROM group_messages
		WHERE group_id::text = $1 AND message_id = $2 AND thread_root = $3 AND level = 0 AND NOT deleted`,
		groupID, messageID, root).Scan(&author)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return "", nil
	}
	return author, err
}
