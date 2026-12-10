// Публичные каналы (data-model.md §3): вещание владельца/админов подписчикам.
// Контент публичный (не E2E) — осознанно для трансляции.
package store

import (
	"context"
	"errors"
	"time"

	"github.com/jackc/pgx/v5"
)

var ErrChannelNotFound = errors.New("канал не найден")

type Channel struct {
	ChannelID   string
	Title       string
	Description string
	OwnerID     string
	IsPublic    bool
	// CommentsEnabled — принимает ли канал обсуждения вообще (ADR-0024 §6). Второй
	// выключатель — у отдельной записи; они про разные желания и потому оба.
	CommentsEnabled bool
	// CommunityID — сообщество, с которым канал связан. Пусто — отдельный.
	CommunityID string
	// Hidden — секретный (ПЛАН-(СЦ) СЦ2): не в `discover`, подписка только по приглашению.
	Hidden bool
}

type ChannelView struct {
	Channel
	Subscribed bool
	Owner      bool
	// Feed — это лента человека (страница), а не канал: в «Каталоге» Социума её нет (ПЛАН-(СЦ) СЦ3, ЛС §1).
	Feed bool
	// Moderator — просящий модератор канала: название в строке — цветом роли (СЦ3).
	Moderator bool
}

type ChannelPost struct {
	ChannelID       string
	PostID          uint64
	AuthorID        string
	Text            string
	Nodes           []string // ADR-0011 §4: публичный контур, узлы открытым текстом
	Markup          []byte   // компактный JSON (ADR-0011 §6); nil = без разметки
	MarkupVersion   int32
	CreatedAtUnixMs int64
	// Level — круг записи (ADR-0019): 0 всем и всегда, 1 всем, 2 подписчикам,
	// 3 поимённо. Шифра в канале нет, поэтому −1 здесь не бывает.
	Level int16
	// Lang/Country — язык и страна записи (ПЛАН-(Я)-ЯЗЫКА Я5). Ставятся ШТАМПОМ при
	// публикации, из профиля автора: переезд автора не должен переписывать прошлое.
	Lang    string
	Country string
	// ParentPostID — корень, если это комментарий (ADR-0024). Ноль значит обычная
	// запись. Своего круга у комментария нет: он берётся у корня при выдаче.
	ParentPostID uint64
	// ThreadCommentID — у ответа на комментарий: комментарий верхнего уровня, под которым ответ лежит (ПЛАН-(КВ),
	// решение 5 — вложение одно). ReplyToPostID — на что ответили, для цитаты. Ноль — комментарий верхнего уровня.
	ThreadCommentID uint64
	ReplyToPostID   uint64
	// Replies — сколько ответов под комментарием верхнего уровня; заполняет только выдача верхнего уровня.
	Replies int
	// CommentsClosed — обсуждение этой записи выключено владельцем (ADR-0024 §6).
	// Старые комментарии при этом остаются видны: выключено значит «новых не принимаем».
	CommentsClosed bool
	// OnlyContinuation — «только продолжение» (Решения §11.3): в ленту канала и страницы не
	// попадает; по номеру отдаётся как обычно.
	OnlyContinuation bool
	// System — служебная запись (0102, «В2а»): вид, а Text — название сообщества; пусто — обычная запись.
	System string
}

// CreateChannel создаёт канал и подписывает владельца одной транзакцией.
func (s *Store) CreateChannel(ctx context.Context, c Channel) (string, error) {
	tx, err := s.pool.Begin(ctx)
	if err != nil {
		return "", err
	}
	defer tx.Rollback(ctx) //nolint:errcheck

	var id string
	if err := tx.QueryRow(ctx, `
		INSERT INTO channels (title, description, owner_id, is_public, comments_enabled, hidden)
		VALUES ($1,$2,$3,$4,$5,$6) RETURNING channel_id`,
		c.Title, c.Description, c.OwnerID, c.IsPublic, c.CommentsEnabled, c.Hidden).Scan(&id); err != nil {
		return "", err
	}
	if _, err := tx.Exec(ctx, `
		INSERT INTO channel_subscriptions (channel_id, subscriber_id) VALUES ($1,$2)`, id, c.OwnerID); err != nil {
		return "", err
	}
	return id, tx.Commit(ctx)
}

func (s *Store) GetChannel(ctx context.Context, channelID string) (Channel, error) {
	var c Channel
	err := s.pool.QueryRow(ctx, `
		SELECT channel_id, title, description, owner_id, is_public, comments_enabled, hidden,
		       COALESCE(community_id::text, '')
		FROM channels WHERE channel_id = $1 AND deleted_at IS NULL`, channelID).
		Scan(&c.ChannelID, &c.Title, &c.Description, &c.OwnerID, &c.IsPublic, &c.CommentsEnabled, &c.Hidden, &c.CommunityID)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return c, ErrChannelNotFound
	}
	return c, err
}

// MyChannels — каналы, где пользователь владелец или подписчик.
func (s *Store) MyChannels(ctx context.Context, userID string) ([]ChannelView, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT c.channel_id, c.title, c.description, c.owner_id, c.is_public, c.comments_enabled,
		       COALESCE(c.community_id::text, ''), c.hidden,
		       TRUE AS subscribed, (c.owner_id = $1) AS owner,
		       EXISTS (SELECT 1 FROM user_feeds f WHERE f.channel_id = c.channel_id) AS feed,
		       EXISTS (SELECT 1 FROM channel_moderators m WHERE m.channel_id = c.channel_id AND m.user_id = $1) AS moderator
		FROM channels c
		JOIN channel_subscriptions s ON s.channel_id = c.channel_id AND s.subscriber_id = $1
		WHERE c.deleted_at IS NULL
		ORDER BY c.created_at DESC`, userID)
	if err != nil {
		return nil, err
	}
	return scanChannelViews(rows)
}

// ChannelLastPosts — время последней записи ленты по каналам (2026-11-30, заказчик «2а#»: строка своего канала в
// «Каталоге» — со временем, как у группы). Лента — как у вершины: корневые, не удалённые, не продолжения, без «Описания»
// (уровень 0). Нет записей — канала в ответе нет.
func ChannelLastPosts(ctx context.Context, s *Store, ids []string) (map[string]int64, error) {
	out := map[string]int64{}
	if len(ids) == 0 {
		return out, nil
	}
	rows, err := s.pool.Query(ctx, `
		SELECT channel_id::text, max(created_at_unix_ms) FROM channel_posts
		 WHERE channel_id::text = ANY($1) AND NOT deleted AND parent_post_id IS NULL
		   AND NOT only_continuation AND level <> 0
		 GROUP BY channel_id`, ids)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	for rows.Next() {
		var id string
		var at int64
		if err := rows.Scan(&id, &at); err != nil {
			return nil, err
		}
		out[id] = at
	}
	return out, rows.Err()
}

// DiscoverChannels — публичные каналы, на которые пользователь ещё НЕ подписан.
//
// **Отбор по стране и языку** (ПЛАН-(Я)-ЯЗЫКА Я6): канал считается подходящим, если у него
// есть хоть одна запись нужной страны и языка. Отбирается именно по записям, а не по
// каналу: у канала своей страны нет — он там, откуда в нём пишут.
//
// Пустая страна и пустой список языков значат «без отбора». Молчание не должно закрывать
// человеку всё сразу, а незаполненная настройка — это молчание.
//
// `COALESCE(cardinality(...), 0)` не для красоты: пустой список приезжает из Go как NULL, а
// `cardinality(NULL) = 0` — это NULL, то есть «не истина». Без обёртки условие тихо
// отсекало бы ВСЕ каналы у всех, кто не задал языки, — что и случилось на первом прогоне.
func (s *Store) DiscoverChannels(
	ctx context.Context,
	userID string,
	limit int,
	country string,
	langs []string,
) ([]ChannelView, error) {
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	rows, err := s.pool.Query(ctx, `
		SELECT c.channel_id, c.title, c.description, c.owner_id, c.is_public, c.comments_enabled,
		       COALESCE(c.community_id::text, ''), c.hidden,
		       FALSE AS subscribed, (c.owner_id = $1) AS owner,
		       EXISTS (SELECT 1 FROM user_feeds f WHERE f.channel_id = c.channel_id) AS feed,
		       FALSE AS moderator
		FROM channels c
		WHERE c.deleted_at IS NULL AND c.is_public AND NOT c.hidden
		  AND NOT EXISTS (SELECT 1 FROM channel_subscriptions s
		                  WHERE s.channel_id = c.channel_id AND s.subscriber_id = $1)
		  AND ($3 = '' OR EXISTS (
		        SELECT 1 FROM channel_posts p
		         WHERE p.channel_id = c.channel_id AND NOT p.deleted
		           AND p.parent_post_id IS NULL AND p.country = $3))
		  AND (COALESCE(cardinality($4::text[]), 0) = 0 OR EXISTS (
		        SELECT 1 FROM channel_posts p
		         WHERE p.channel_id = c.channel_id AND NOT p.deleted
		           AND p.parent_post_id IS NULL AND p.lang = ANY($4)))
		ORDER BY c.created_at DESC
		LIMIT $2`, userID, limit, country, langs)
	if err != nil {
		return nil, err
	}
	return scanChannelViews(rows)
}

func scanChannelViews(rows pgx.Rows) ([]ChannelView, error) {
	defer rows.Close()
	var out []ChannelView
	for rows.Next() {
		var v ChannelView
		if err := rows.Scan(&v.ChannelID, &v.Title, &v.Description, &v.OwnerID, &v.IsPublic, &v.CommentsEnabled,
			&v.CommunityID, &v.Hidden,
			&v.Subscribed, &v.Owner, &v.Feed, &v.Moderator); err != nil {
			return nil, err
		}
		out = append(out, v)
	}
	return out, rows.Err()
}

// Subscribe — подписаться самому. Была подписка через сообщество (0101) — становится своей: отписка от сообщества её
// больше не снимет.
func (s *Store) Subscribe(ctx context.Context, channelID, userID string) error {
	_, err := s.pool.Exec(ctx, `
		INSERT INTO channel_subscriptions (channel_id, subscriber_id) VALUES ($1,$2)
		ON CONFLICT (channel_id, subscriber_id) DO UPDATE SET via_community = NULL`, channelID, userID)
	return err
}

func (s *Store) Unsubscribe(ctx context.Context, channelID, userID string) error {
	_, err := s.pool.Exec(ctx, `
		DELETE FROM channel_subscriptions WHERE channel_id = $1 AND subscriber_id = $2`, channelID, userID)
	return err
}

func (s *Store) IsSubscribed(ctx context.Context, channelID, userID string) (bool, error) {
	var ok bool
	err := s.pool.QueryRow(ctx, `
		SELECT EXISTS(SELECT 1 FROM channel_subscriptions WHERE channel_id=$1 AND subscriber_id=$2)`,
		channelID, userID).Scan(&ok)
	return ok, err
}

// SubscriberIDs — user_id подписчиков (для fan-out поста по устройствам через notify).
func (s *Store) SubscriberIDs(ctx context.Context, channelID string) ([]string, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT subscriber_id FROM channel_subscriptions WHERE channel_id = $1`, channelID)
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

// CreatePost — запись канала со штампом языка и страны.
//
// **Штамп ставит сервер, а не клиент**, и ставит из профиля автора одним запросом с
// вставкой: чтение профиля отдельным шагом дало бы окно, в котором человек меняет страну
// между чтением и записью. Язык клиент может назвать сам (автор указал принудительно) —
// тогда берётся присланный; страна всегда из профиля.
//
// ADR-0011 §4: публичный контур хранит nodes/markup открытым текстом
// отдельными колонками (в отличие от приватного, где они едут внутри
// зашифрованной нагрузки и база их не видит вовсе).
func (s *Store) CreatePost(ctx context.Context, p ChannelPost) (uint64, error) {
	// markup — JSONB; nil-слайс обязан лечь как SQL NULL, а не как bytea (у bytea
	// нет приведения к jsonb) и не как пустая строка (не валидный JSON). string —
	// то, что pgx приводит к text, а PostgreSQL умеет неявно привести text к jsonb.
	var markupParam any
	if len(p.Markup) > 0 {
		markupParam = string(p.Markup)
	}
	var id uint64
	err := s.pool.QueryRow(ctx, `
		INSERT INTO channel_posts
		    (channel_id, author_id, text, nodes, markup, markup_version, created_at_unix_ms, level,
		     lang, country, search_key, only_continuation)
		SELECT $1,$2,$3,$4,$5,$6,$7,$8,
		       COALESCE(NULLIF($9, ''), u.lang), u.country, $10, $11
		  FROM users u WHERE u.user_id = $2
		RETURNING post_id`,
		p.ChannelID, p.AuthorID, p.Text, p.Nodes, markupParam, p.MarkupVersion, p.CreatedAtUnixMs,
		p.Level, p.Lang, SearchKey(postSearchText(p)), p.OnlyContinuation).Scan(&id)
	return id, err
}

// ListPosts — лента канала (новые → старые).
//
// maxLevel — граница выдачи: владельцу 3, подписчику 2, постороннему 1 (ADR-0019).
//
// Названный поимённо видит запись уровня 3, хотя граница его круга ниже (К4).
//
// **Комментарии исключены здесь и в ListFeed** условием `parent_post_id IS NULL`. Они
// лежат в той же таблице, и без этого условия ветка вылезает в ленту как запись
// (ADR-0024, следствие 1). Условие покрыто отдельным тестом.
//
// noShowcase — без уровня 0 (ПЛАН-(ЗО) ЗО2): описание канала забирается окном «Описание».
func (s *Store) ListPosts(ctx context.Context, channelID string, before uint64, limit int, maxLevel int16, viewerID string, noShowcase bool) ([]ChannelPost, error) {
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	if before == 0 {
		before = ^uint64(0) >> 1
	}
	rows, err := s.pool.Query(ctx, `
		SELECT p.channel_id, p.post_id, p.author_id, p.text, p.nodes, p.markup,
		       p.markup_version, p.created_at_unix_ms, p.level, p.comments_closed,
		       p.lang, p.country, COALESCE(p.system, '')
		FROM channel_posts p
		LEFT JOIN feed_level_grants fg
		       ON fg.channel_id = p.channel_id AND fg.post_id = p.post_id
		      AND fg.user_id = $5 AND (fg.until IS NULL OR fg.until > now())
		WHERE p.channel_id = $1 AND p.post_id < $2 AND NOT p.deleted
		  AND p.parent_post_id IS NULL
		  AND NOT p.only_continuation
		  AND (p.level <= $4 OR fg.user_id IS NOT NULL)
		  AND NOT ($6 AND p.level = 0)
		ORDER BY p.post_id DESC LIMIT $3`, channelID, before, limit, maxLevel, viewerID, noShowcase)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []ChannelPost
	for rows.Next() {
		var p ChannelPost
		if err := rows.Scan(&p.ChannelID, &p.PostID, &p.AuthorID, &p.Text, &p.Nodes, &p.Markup,
			&p.MarkupVersion, &p.CreatedAtUnixMs, &p.Level, &p.CommentsClosed,
			&p.Lang, &p.Country, &p.System); err != nil {
			return nil, err
		}
		out = append(out, p)
	}
	return out, rows.Err()
}

// ChannelServicePost — служебная запись ленты канала (0102, заказчик 2026-12-10: «В2а»): [system] — вид
// («community_linked», «community_unlinked»), [text] — название сообщества; фразу строит клиент на своём языке. Уровень 1 —
// всем, кто видит ленту; обсуждение закрыто. Пакетной функцией: бюджет методов Store только уменьшается.
func ChannelServicePost(ctx context.Context, s *Store, channelID, authorID, system, text string) error {
	_, err := s.pool.Exec(ctx, `
		INSERT INTO channel_posts (channel_id, author_id, text, nodes, created_at_unix_ms, level, comments_closed, system)
		VALUES ($1, $2, $3, $4, $5, 1, TRUE, $6)`,
		channelID, authorID, text, []string{}, time.Now().UnixMilli(), system)
	return err
}
