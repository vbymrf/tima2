// Лента пользователя и перенос ссылкой (ADR-0019 §7, ПЛАН-(Г)-СОЦИУМА Г8).
//
// Лента — это канал, который ищут по человеку (решение заказчика 2026-09-04). Не новая
// подсистема: посты, подписчики, удаление и уведомления у канала уже есть. Здесь добавлены
// три вещи — связь «человек → его канал», пост-ссылка вместо копии и выдача, которая
// раскрывает ссылку из оригинала.
package store

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
)

// ErrNoFeed — ленты у человека ещё нет. Не поломка: она заводится при первом обращении
// владельца, и до тех пор чужой странице нечего показать.
var ErrNoFeed = errors.New("ленты нет")

// ErrCannotCarry — эту запись не выносят: уровень 3 отдан поимённо, шифр читают по ключу
// (ADR-0019 §7). Ни то, ни другое ссылкой не передаётся.
var ErrCannotCarry = errors.New("запись не выносится")

// ErrAlreadyCarried — эта запись уже лежит на странице. Не поломка: повтор ничего не
// добавляет, а в ленте выглядел бы дубликатом. Держит это уникальный индекс, а не проверка
// перед вставкой, — иначе два нажатия подряд успевают пройти оба.
var ErrAlreadyCarried = errors.New("запись уже принесена")

// FeedItem — строка ленты: своя запись или ссылка на чужую.
//
// У ссылки содержимое приходит из оригинала, поэтому автор здесь **не** владелец ленты:
// принёсший назван отдельно. Иначе на странице чужая запись выглядела бы написанной
// хозяином страницы — ровно та подмена авторства, которой ссылка и избегает.
type FeedItem struct {
	PostID          uint64
	Level           int16
	CreatedAtUnixMs int64
	AuthorID        string
	Text            string
	Nodes           []string
	// Markup — разметка своей записи или записи канала-оригинала (ADR-0011 §4, открытый контур):
	// без неё запись из редактора страницы показывалась текстом (журнал работ, строка 30). nil — нет.
	Markup []byte
	// CarriedBy — кто принёс. Пусто у собственной записи.
	CarriedBy string
	// RefKind/RefContainerID/RefMessageID — адрес оригинала: вид контейнера, сам
	// контейнер и запись в нём. Пусто у собственной записи.
	//
	// Вид нужен потому, что правило комментариев говорит про КОНТЕЙНЕР оригинала:
	// принесена из канала — комментарий уходит в тот канал; из группы — комментариев
	// нет вовсе (ADR-0024 §3).
	RefKind        string
	RefContainerID string
	RefMessageID   int64
	// SourceTitle — от чьего лица показывать: название группы, откуда принесено.
	SourceTitle string
	// Payload/Signature/SenderDevice/Kind — содержимое оригинала как есть, чтобы клиент
	// проверил подпись автора. Пересобирать их нельзя: подпись считается по тем байтам,
	// что были отправлены.
	Payload      []byte
	Signature    []byte
	SenderDevice string
	Kind         int32
	// CommentsClosed — обсуждение этой записи выключено (ADR-0024 §6).
	CommentsClosed bool
	// Unavailable — принесённая запись, чей оригинал удалён или сужен: вместо содержимого
	// строка «Недоступно» (ПЛАН-(РС) РС3, один механизм доступа по ссылке). Бывает, только
	// если просили заглушки.
	Unavailable bool
	// OriginalLevel — уровень оригинала, если он есть; -100 — оригинала нет.
	OriginalLevel int16

	// EventKind — запись-событие Стены (ПЛАН-(ОЛ) ОЛ11): «joined» или «created»; пусто у обычной.
	// EventGroup* — карточка группы на момент выдачи: название, вид, число участников и состоит ли
	// в ней смотрящий (от этого его кнопка — «Открыть» или «Попроситься»).
	EventKind           string
	EventGroupID        string
	EventGroupTitle     string
	EventGroupKind      string
	EventGroupMembers   int
	EventViewerIsMember bool

	// WallOwner — чья это Стена: заполнено в ленте друзей (ОЛ12), где записи идут с разных Стен.
	// Via — почему эта Стена в ленте: «friend» (владелец добавил меня) или «follow» (я подписан).
	WallOwner string
	Via       string
}

// FeedOf — канал-лента этого человека.
func (s *Store) FeedOf(ctx context.Context, userID string) (string, error) {
	var channelID string
	err := s.pool.QueryRow(ctx,
		`SELECT channel_id FROM user_feeds WHERE user_id = $1`, userID).Scan(&channelID)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return "", ErrNoFeed
	}
	return channelID, err
}

// EnsureFeed — лента этого человека; заводит её, если ленты ещё нет.
//
// **Лениво, а не при регистрации.** У аккаунта, который ничего себе не приносил и на
// странице не писал, пустой канал был бы записью ни о чём. Заводит ленту только сам
// владелец — чужое обращение получает ErrNoFeed, потому что показывать ему нечего.
func (s *Store) EnsureFeed(ctx context.Context, userID, title string) (string, error) {
	if channelID, err := s.FeedOf(ctx, userID); err == nil {
		return channelID, nil
	} else if !errors.Is(err, ErrNoFeed) {
		return "", err
	}

	tx, err := s.pool.Begin(ctx)
	if err != nil {
		return "", err
	}
	defer tx.Rollback(ctx) //nolint:errcheck — no-op после Commit

	var channelID string
	// is_public = false: лента не лежит в каталоге каналов и не ищется там. Её находят по
	// человеку, а не среди каналов — иначе страница каждого попала бы в общий список.
	// comments_enabled = false: обсуждение Стены по умолчанию выключено (ПЛАН-(ОЛ) ОЛ10, заказчик
	// 2026-12-31 «по умолчанию все выключено»); включает владелец в листе Стены.
	if err := tx.QueryRow(ctx, `
		INSERT INTO channels (title, owner_id, is_public, comments_enabled)
		VALUES ($1, $2, FALSE, FALSE)
		RETURNING channel_id`, title, userID).Scan(&channelID); err != nil {
		return "", err
	}
	if _, err := tx.Exec(ctx, `
		INSERT INTO channel_subscriptions (channel_id, subscriber_id)
		VALUES ($1, $2) ON CONFLICT DO NOTHING`, channelID, userID); err != nil {
		return "", err
	}
	// Гонка двух устройств одного человека: второе получит DO NOTHING и возьмёт ленту,
	// заведённую первым, — оттого возврат идёт повторным чтением, а не переменной.
	if _, err := tx.Exec(ctx, `
		INSERT INTO user_feeds (user_id, channel_id) VALUES ($1, $2)
		ON CONFLICT (user_id) DO NOTHING`, userID, channelID); err != nil {
		return "", err
	}
	if err := tx.Commit(ctx); err != nil {
		return "", err
	}
	return s.FeedOf(ctx, userID)
}

// SubscribeToFeed — открыть свою ленту человеку.
//
// **Исправлено 2026-09-05.** Здесь было «подписчиком становится тот, кто ленту открыл»:
// прохожий, заглянувший на страницу, становился своим. Теперь подписывает ВЛАДЕЛЕЦ —
// его клиент сводит книгу со своим списком друзей и просит открыть ленту каждому.
//
// Повтор безвреден: вторая подписка не заводится.
func (s *Store) SubscribeToFeed(ctx context.Context, channelID, userID string) error {
	_, err := s.pool.Exec(ctx, `
		INSERT INTO channel_subscriptions (channel_id, subscriber_id)
		VALUES ($1, $2) ON CONFLICT DO NOTHING`, channelID, userID)
	return err
}

// CarryToFeed кладёт в ленту ссылку на чужую запись.
//
// level — круг, который назначает **принёсший**: у себя он решает, кому показать
// (ADR-0019 §7, «круг пересчитывается на каждом шаге»). visibleTo — граница, до которой
// оригинал показан самому принёсшему.
//
// Возвращает ErrCannotCarry, если оригинал не выносится, и ErrGroupMessageNotFound, если
// его нет или он удалён.
func (s *Store) CarryToFeed(
	ctx context.Context,
	channelID, carrierID, srcKind, srcContainerID string,
	srcMessageID int64,
	level, visibleTo int16,
) (uint64, error) {
	var srcLevel int16
	var err error
	switch srcKind {
	case "channel":
		err = s.pool.QueryRow(ctx, `
			SELECT level FROM channel_posts
			 WHERE channel_id = $1 AND post_id = $2 AND NOT deleted
			   AND parent_post_id IS NULL`,
			srcContainerID, srcMessageID).Scan(&srcLevel)
	default:
		srcKind = "group"
		err = s.pool.QueryRow(ctx, `
			SELECT level FROM group_messages
			 WHERE group_id = $1 AND message_id = $2 AND NOT deleted`,
			srcContainerID, srcMessageID).Scan(&srcLevel)
	}
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return 0, ErrGroupMessageNotFound
	}
	if err != nil {
		return 0, err
	}
	// Унести можно только показанное. Записи, которую сервер этому человеку не отдавал,
	// для него не существует — оттого «не найдено», а не «нельзя»: иначе отказ сам
	// сообщал бы, что запись есть.
	if srcLevel > visibleTo {
		return 0, ErrGroupMessageNotFound
	}
	if srcLevel < 0 || srcLevel > 2 {
		return 0, ErrCannotCarry
	}

	var postID uint64
	// text и nodes пустые: содержимого у ссылки нет по построению, а плоское поле text не
	// заполняется нигде (Plan.md §0.0 решение 9).
	err = s.pool.QueryRow(ctx, `
		INSERT INTO channel_posts
		    (channel_id, author_id, text, nodes, created_at_unix_ms, level,
		     ref_kind, ref_container_id, ref_message_id)
		VALUES ($1, $2, '', '{}', (EXTRACT(EPOCH FROM now()) * 1000)::bigint, $3, $4, $5, $6)
		RETURNING post_id`,
		channelID, carrierID, level, srcKind, srcContainerID, srcMessageID).Scan(&postID)
	if err != nil && isUniqueViolation(err) {
		return 0, ErrAlreadyCarried
	}
	return postID, err
}

// ListFeed — лента с раскрытыми ссылками.
//
// **Уровень 3 открывается поимённо** (К4): названный владельцем видит эту запись, хотя
// граница его круга ниже. Разрешение проверяется тем же запросом — списком в `WHERE`, а
// не вторым обращением на каждую строку.
//
// **Содержимое ссылки берётся у оригинала, и способ зависит от вида контейнера.**
// У группового сообщения это `payload`+`signature`: подпись считается по тем байтам, что
// были отправлены, и пересобирать их нельзя. У поста канала подписи нет вовсе — контур
// открытый, — поэтому берутся `nodes` и `text` оригинала.
//
// **Комментарии в ленту не попадают** (ADR-0024, следствие 1): они лежат в той же
// таблице, и без `parent_post_id IS NULL` ветка вылезла бы на страницу как запись.
//
// **Ссылка отдаётся только вместе с живым оригиналом.** Оригинал удалён — строки нет; круг
// оригинала сужен до «по разрешению» — строки нет. Так и выполняются обещания ADR-0019 §7:
// «удалил оригинал — исчезло везде», «сузил доступ — подействовало везде». Проверка живёт
// в запросе, а не в обработчике: обойти её тогда нечем.
//
// **stubs** (2026-10-18, один механизм доступа по ссылке): такая строка не пропадает, а
// приходит заглушкой — `Unavailable`, без содержимого оригинала, с его уровнем, если он есть.
// Содержимое по-прежнему не отдаётся: проверка та же, меняется только «пропасть» на «недоступно».
func (s *Store) ListFeed(
	ctx context.Context,
	channelID string,
	before uint64,
	limit int,
	maxLevel int16,
	viewerID string,
	stubs bool,
) ([]FeedItem, error) {
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	if before == 0 {
		before = ^uint64(0) >> 1
	}
	q := feedSelect("$5", "''", "''") + `
		 WHERE p.channel_id = $1 AND p.post_id < $2
		   AND (p.level <= $4 OR fg.user_id IS NOT NULL)
		   AND ` + feedLive + `
		   AND ($6::boolean OR ` + feedAvailable + `)
		 ORDER BY p.post_id DESC
		 LIMIT $3`
	rows, err := s.pool.Query(ctx, q, channelID, before, limit, maxLevel, viewerID, stubs)
	if err != nil {
		return nil, err
	}
	return scanFeed(rows)
}

// feedAvailable — живая ли ссылка: оригинал не удалён, его круг не «по разрешению», а источник открыт (linkSourceOpen:
// стал секретным — записи на Стенах нет, сняли секретность — она вернулась). У своей записи и у события ссылки нет — они
// доступны всегда (событие проверяется отдельно, feedLive).
const feedAvailable = `((p.ref_container_id IS NULL
		        OR (p.ref_kind = 'group'   AND o.message_id IS NOT NULL AND o.level   BETWEEN 0 AND 2)
		        OR (p.ref_kind = 'channel' AND src.post_id  IS NOT NULL AND src.level BETWEEN 0 AND 2))
		        AND ` + linkSourceOpen + `)`

// feedLive — запись не удалена, не комментарий, не продолжение; событие — только пока жива группа,
// она не секретная и владелец Стены в ней состоит (ОЛ11, решение 7а: «исчезает само»). Проверяется
// при выдаче, а не чисткой: тогда событие пропадает везде одновременно.
//
// Событие не старше нынешнего вступления (2027-01-01): вышел и вступил снова, сказав «не рассказывать», — прежняя
// запись возвращалась на Стену вместе с членством. Время обоих — часы базы (PostWallEvent).
const feedLive = `NOT p.deleted
		   AND p.parent_post_id IS NULL
		   AND NOT p.only_continuation
		   AND (p.event_kind IS NULL OR (eg.group_id IS NOT NULL AND eg.deleted_at IS NULL AND NOT eg.hidden
		        AND EXISTS (SELECT 1 FROM memberships em
		                     WHERE em.target_type = 'group' AND em.target_id = p.event_group_id
		                       AND em.user_id = p.author_id AND em.left_at IS NULL
		                       AND p.created_at_unix_ms >= floor(extract(epoch FROM em.joined_at) * 1000))))`

// feedSelect — столбцы и соединения записи ленты; один на Стену и на ленту друзей, чтобы правило
// доступа по ссылке и карточка события не разошлись между ними. viewer — параметр смотрящего;
// owner и via — выражения владельца Стены и причины (в ленте друзей — из CTE walls).
func feedSelect(viewer, owner, via string) string {
	return `
		SELECT p.post_id, p.level, p.created_at_unix_ms,
		       -- Обсуждение Стены выключено (ПЛАН-(ОЛ) ОЛ10) — запись закрыта для новых комментариев: в ленте
		       -- друзей у записей разных Стен свой выключатель, и клиент узнаёт его только отсюда.
		       (p.comments_closed OR NOT COALESCE((SELECT wc.comments_enabled FROM channels wc
		                                            WHERE wc.channel_id = p.channel_id), TRUE)) AS comments_closed,
		       COALESCE(src.text, p.text) AS text,
		       COALESCE(src.nodes, p.nodes) AS nodes,
		       COALESCE(src.markup, p.markup)::text AS markup,
		       COALESCE(o.sender_id::text, src.author_id::text, p.author_id::text) AS author_id,
		       CASE WHEN p.ref_container_id IS NULL THEN '' ELSE p.author_id::text END AS carried_by,
		       COALESCE(p.ref_kind, ''),
		       COALESCE(p.ref_container_id::text, ''),
		       COALESCE(p.ref_message_id, 0),
		       COALESCE(g.title, sc.title, ''),
		       COALESCE(o.payload, ''::bytea), COALESCE(o.signature, ''::bytea),
		       COALESCE(o.sender_device::text, ''), COALESCE(o.kind, 0),
		       ` + feedAvailable + ` AS available,
		       COALESCE(o.level, src.level, -100)::smallint AS original_level,
		       COALESCE(p.event_kind, ''), COALESCE(p.event_group_id::text, ''),
		       COALESCE(eg.title, ''), COALESCE(eg.kind, ''),
		       CASE WHEN p.event_group_id IS NULL THEN 0 ELSE
		            (SELECT count(*) FROM memberships mc
		              WHERE mc.target_type = 'group' AND mc.target_id = p.event_group_id AND mc.left_at IS NULL) END,
		       CASE WHEN p.event_group_id IS NULL THEN FALSE ELSE
		            EXISTS (SELECT 1 FROM memberships mv
		                     WHERE mv.target_type = 'group' AND mv.target_id = p.event_group_id
		                       AND mv.user_id::text = ` + viewer + `::text AND mv.left_at IS NULL) END,
		       ` + owner + `, ` + via + `
		  FROM channel_posts p
		  LEFT JOIN group_messages o
		         ON p.ref_kind = 'group' AND o.group_id = p.ref_container_id
		        AND o.message_id = p.ref_message_id AND NOT o.deleted
		  LEFT JOIN channel_posts src
		         ON p.ref_kind = 'channel' AND src.channel_id = p.ref_container_id
		        AND src.post_id = p.ref_message_id AND NOT src.deleted
		  LEFT JOIN groups g ON p.ref_kind = 'group' AND g.group_id = p.ref_container_id
		  LEFT JOIN channels sc ON p.ref_kind = 'channel' AND sc.channel_id = p.ref_container_id
		  LEFT JOIN groups eg ON eg.group_id = p.event_group_id
		  LEFT JOIN feed_level_grants fg
		         ON fg.channel_id = p.channel_id AND fg.post_id = p.post_id
		        AND fg.user_id::text = ` + viewer + `::text AND (fg.until IS NULL OR fg.until > now())`
}

// scanFeed — строки feedSelect в записи; недоступная ссылка — заглушкой без содержимого.
func scanFeed(rows pgx.Rows) ([]FeedItem, error) {
	defer rows.Close()
	var out []FeedItem
	for rows.Next() {
		var it FeedItem
		var available bool
		var markup *string
		if err := rows.Scan(&it.PostID, &it.Level, &it.CreatedAtUnixMs, &it.CommentsClosed, &it.Text, &it.Nodes, &markup,
			&it.AuthorID, &it.CarriedBy, &it.RefKind, &it.RefContainerID,
			&it.RefMessageID, &it.SourceTitle,
			&it.Payload, &it.Signature, &it.SenderDevice, &it.Kind, &available, &it.OriginalLevel,
			&it.EventKind, &it.EventGroupID, &it.EventGroupTitle, &it.EventGroupKind,
			&it.EventGroupMembers, &it.EventViewerIsMember, &it.WallOwner, &it.Via); err != nil {
			return nil, err
		}
		if markup != nil {
			it.Markup = []byte(*markup)
		}
		if !available {
			// Заглушка: содержимое оригинала не отдаётся ни в каком виде.
			it.Unavailable = true
			it.Text, it.Nodes, it.Payload, it.Signature, it.SenderDevice, it.Kind = "", nil, nil, nil, "", 0
			it.Markup = nil
		}
		out = append(out, it)
	}
	return out, rows.Err()
}

// RemoveFeedItem убирает запись со своей страницы.
//
// Помечает удалённой, а не стирает: пост-ссылка — местное решение владельца страницы, и
// его отмена не трогает ни оригинал, ни чужие ленты. Чужую ленту править нельзя вовсе —
// отсюда владелец в условии.
func (s *Store) RemoveFeedItem(ctx context.Context, channelID string, postID uint64, ownerID string) error {
	ct, err := s.pool.Exec(ctx, `
		UPDATE channel_posts p SET deleted = TRUE
		 WHERE p.channel_id = $1 AND p.post_id = $2 AND NOT p.deleted
		   AND EXISTS (SELECT 1 FROM channels c
		                WHERE c.channel_id = p.channel_id AND c.owner_id = $3)`,
		channelID, postID, ownerID)
	if err != nil {
		return err
	}
	if ct.RowsAffected() == 0 {
		return ErrGroupMessageNotFound
	}
	return nil
}

// FeedSubscribers — кому открыта эта лента.
//
// Список подписчиков ленты **и есть** список друзей владельца: отдельной таблицы друзей
// нет (миграция 0040), потому что она хранила бы то же отношение вторым способом.
//
// Отдаются текущие личности: клиент работает с ними, а не с аккаунтами.
func (s *Store) FeedSubscribers(ctx context.Context, channelID string) ([]string, error) {
	// Владелец подписан на свою ленту с её создания — так она попадает в его же
	// список каналов. В списке друзей ему делать нечего: «дружу сам с собой» не
	// значит ничего, а в счёт друзей эта строка попадала бы всегда.
	rows, err := s.pool.Query(ctx, `
		SELECT s.subscriber_id
		FROM channel_subscriptions s
		JOIN channels c ON c.channel_id = s.channel_id
		WHERE s.channel_id = $1 AND s.subscriber_id <> c.owner_id
		ORDER BY s.created_at`, channelID)
	if err != nil {
		if isBadUUID(err) {
			return nil, nil
		}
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
