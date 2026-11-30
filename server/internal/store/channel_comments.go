// Комментарии в каналах и лентах (ADR-0024, ПЛАН-(К)-КАНАЛОВ К1).
//
// Комментарий — обычная запись канала, у которой заполнен parent_post_id. Своей таблицы,
// своего вида и своего права у него нет: круг берётся у корня в момент выдачи, а не
// копируется при записи, — иначе сужение записи задним числом (ADR-0019 §6) оставило бы
// разговор под закрытой записью открытым.
package store

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
)

// ErrCommentRoot — корня нет, он удалён или он сам комментарий.
//
// Один ответ на три случая намеренно: «корень удалён» и «корень — комментарий» различает
// только тот, кто уже видит таблицу, а для пишущего это одно и то же — отвечать не на что.
var ErrCommentRoot = errors.New("корня для комментария нет")

// GetPost — одна запись канала: нужна, чтобы посчитать круг корня перед выдачей разговора.
//
// Удалённая не отдаётся: у неё нет и комментариев (ADR-0024 §9 — сироты выглядят как
// поломка, и это единственный случай, где каскад честнее пометки).
func (s *Store) GetPost(ctx context.Context, channelID string, postID uint64) (ChannelPost, error) {
	var p ChannelPost
	var parent *int64
	err := s.pool.QueryRow(ctx, `
		SELECT channel_id, post_id, author_id, text, nodes, markup, markup_version,
		       created_at_unix_ms, level, parent_post_id
		  FROM channel_posts
		 WHERE channel_id = $1 AND post_id = $2 AND NOT deleted`,
		channelID, postID).Scan(&p.ChannelID, &p.PostID, &p.AuthorID, &p.Text, &p.Nodes,
		&p.Markup, &p.MarkupVersion, &p.CreatedAtUnixMs, &p.Level, &parent)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return ChannelPost{}, ErrChannelNotFound
	}
	if parent != nil {
		p.ParentPostID = uint64(*parent)
	}
	return p, err
}

// CreateComment кладёт комментарий к записи rootID.
//
// Корень проверяется **внутри вставки**, а не чтением перед ней: два условия — «корень
// жив» и «корень сам не комментарий» — обязаны выполняться в тот же момент, когда строка
// появляется. Отдельный SELECT дал бы окно, в котором корень успевают удалить.
//
// Уровень у комментария не заполняется и не читается: колонка `level` остаётся с
// умолчанием 1 и ничего не значит. Круг считается по корню (ADR-0024 §2).
func (s *Store) CreateComment(ctx context.Context, p ChannelPost, rootID uint64) (uint64, error) {
	var markupParam any
	if len(p.Markup) > 0 {
		markupParam = string(p.Markup)
	}
	var id uint64
	err := s.pool.QueryRow(ctx, `
		INSERT INTO channel_posts
		    (channel_id, author_id, text, nodes, markup, markup_version, created_at_unix_ms, parent_post_id,
		     thread_comment_id, reply_to_post_id)
		SELECT $1, $2, $3, $4, $5, $6, $7, $8, NULLIF($9::bigint, 0), NULLIF($10::bigint, 0)
		 WHERE EXISTS (
		     SELECT 1 FROM channel_posts r
		      WHERE r.channel_id = $1 AND r.post_id = $8
		        AND r.parent_post_id IS NULL AND NOT r.deleted)
		RETURNING post_id`,
		p.ChannelID, p.AuthorID, p.Text, p.Nodes, markupParam, p.MarkupVersion,
		p.CreatedAtUnixMs, rootID, int64(p.ThreadCommentID), int64(p.ReplyToPostID)).Scan(&id)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return 0, ErrCommentRoot
	}
	return id, err
}

// ListComments — разговор под записью, старые сверху.
//
// Порядок обратен ленте, и это решение заказчика 2026-09-08: разговор читают с начала, а
// ленту с конца. Отсюда и постраничность «после», а не «до».
func (s *Store) ListComments(ctx context.Context, channelID string, rootID, after uint64, limit int) ([]ChannelPost, error) {
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	rows, err := s.pool.Query(ctx, `
		SELECT `+commentColumns+`, 0
		  FROM channel_posts p
		 WHERE p.channel_id = $1 AND p.parent_post_id = $2 AND p.post_id > $3 AND NOT p.deleted
		 ORDER BY p.post_id ASC LIMIT $4`, channelID, rootID, after, limit)
	return scanComments(rows, err)
}

// commentColumns — поля комментария в выдаче; последним вызывающий добавляет число ответов.
const commentColumns = `p.channel_id, p.post_id, p.author_id, p.text, p.nodes, p.markup, p.markup_version,
		       p.created_at_unix_ms, p.parent_post_id, COALESCE(p.thread_comment_id, 0), COALESCE(p.reply_to_post_id, 0)`

func scanComments(rows pgx.Rows, err error) ([]ChannelPost, error) {
	if err != nil {
		if isBadUUID(err) {
			return nil, ErrChannelNotFound
		}
		return nil, err
	}
	defer rows.Close()
	var out []ChannelPost
	for rows.Next() {
		var p ChannelPost
		var parent *int64
		var thread, replyTo int64
		if err := rows.Scan(&p.ChannelID, &p.PostID, &p.AuthorID, &p.Text, &p.Nodes, &p.Markup,
			&p.MarkupVersion, &p.CreatedAtUnixMs, &parent, &thread, &replyTo, &p.Replies); err != nil {
			return nil, err
		}
		if parent != nil {
			p.ParentPostID = uint64(*parent)
		}
		p.ThreadCommentID, p.ReplyToPostID = uint64(thread), uint64(replyTo)
		out = append(out, p)
	}
	return out, rows.Err()
}

// ListCommentsTop — комментарии верхнего уровня, старые сверху, с числом ответов под каждым (ПЛАН-(КВ), решение 16:
// первые 30 и «Показать ещё» — страница после номера `after`). Ответы подгружаются по нажатию — ListCommentReplies.
func ListCommentsTop(ctx context.Context, s *Store, channelID string, rootID, after uint64, limit int) ([]ChannelPost, error) {
	if limit <= 0 || limit > 100 {
		limit = 30
	}
	rows, err := s.pool.Query(ctx, `
		SELECT `+commentColumns+`,
		       (SELECT count(*)::int FROM channel_posts r
		         WHERE r.channel_id = p.channel_id AND r.thread_comment_id = p.post_id AND NOT r.deleted)
		  FROM channel_posts p
		 WHERE p.channel_id = $1 AND p.parent_post_id = $2 AND p.thread_comment_id IS NULL
		   AND p.post_id > $3 AND NOT p.deleted
		 ORDER BY p.post_id ASC LIMIT $4`, channelID, rootID, after, limit)
	return scanComments(rows, err)
}

// ListCommentReplies — ответы под комментарием верхнего уровня thread, старые сверху (вложение одно — глубже нет).
func ListCommentReplies(ctx context.Context, s *Store, channelID string, rootID, thread uint64) ([]ChannelPost, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT `+commentColumns+`, 0
		  FROM channel_posts p
		 WHERE p.channel_id = $1 AND p.parent_post_id = $2 AND p.thread_comment_id = $3 AND NOT p.deleted
		 ORDER BY p.post_id ASC LIMIT 500`, channelID, rootID, thread)
	return scanComments(rows, err)
}

// ErrCommentTarget — отвечают на комментарий, которого под этим корнем нет (удалён или чужой).
var ErrCommentTarget = errors.New("комментария, на который отвечают, нет")

// CommentTarget — куда ложится ответ на комментарий target под корнем rootID: вложение (комментарий верхнего уровня)
// и автор того, кому ответили. Ответ на ответ ложится в то же вложение (вложение одно).
func CommentTarget(ctx context.Context, s *Store, channelID string, rootID, target uint64) (uint64, string, error) {
	var thread int64
	var author string
	err := s.pool.QueryRow(ctx, `
		SELECT COALESCE(thread_comment_id, post_id), author_id::text FROM channel_posts
		 WHERE channel_id = $1 AND post_id = $2 AND parent_post_id = $3 AND NOT deleted`,
		channelID, target, rootID).Scan(&thread, &author)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return 0, "", ErrCommentTarget
	}
	return uint64(thread), author, err
}

// CommentCounts — число комментариев у перечисленных записей, ОДНИМ запросом.
//
// Иначе лента из двадцати записей превращается в двадцать один запрос (ADR-0024,
// следствие 4). Записи без комментариев в ответе отсутствуют — ноль подставляет
// вызывающий, и это дешевле, чем возвращать нули строками.
//
// Считаются все живые комментарии корня: круг у них не свой, а корневой, — значит тому,
// кому корень показан, показаны и они все. «Считает видимые, а не все» выполняется тем,
// что счётчик спрашивают только для записей, уже прошедших выдачу.
func (s *Store) CommentCounts(ctx context.Context, channelID string, rootIDs []uint64) (map[uint64]int, error) {
	out := make(map[uint64]int, len(rootIDs))
	if len(rootIDs) == 0 {
		return out, nil
	}
	ids := make([]int64, 0, len(rootIDs))
	for _, id := range rootIDs {
		ids = append(ids, int64(id))
	}
	rows, err := s.pool.Query(ctx, `
		SELECT p.parent_post_id, count(*)
		  FROM channel_posts p
		 WHERE p.channel_id = $1 AND p.parent_post_id = ANY($2) AND NOT p.deleted
		   -- ответы под удалённым комментарием не видны — и не считаются (ПЛАН-(КВ), решение 7: все с ответами)
		   AND (p.thread_comment_id IS NULL OR EXISTS (SELECT 1 FROM channel_posts t
		        WHERE t.channel_id = p.channel_id AND t.post_id = p.thread_comment_id AND NOT t.deleted))
		 GROUP BY p.parent_post_id`, channelID, ids)
	if err != nil {
		if isBadUUID(err) {
			return out, nil
		}
		return nil, err
	}
	defer rows.Close()
	for rows.Next() {
		var root int64
		var n int
		if err := rows.Scan(&root, &n); err != nil {
			return nil, err
		}
		out[uint64(root)] = n
	}
	return out, rows.Err()
}
