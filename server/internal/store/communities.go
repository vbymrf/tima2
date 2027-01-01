// Сообщества: контейнер, который связывает готовое (ПЛАН-(СО)-СООБЩЕСТВ С1…С3).
//
// **Ничего не пересылает и не забирает себе чужого.** Внесли группу — поменялась одна
// ссылка; переписка, участники и ключи остались там, где лежали. Отсюда и отсутствие в
// этом файле чего-либо про содержимое групп и каналов: его здесь нет и быть не должно.
//
// Своё содержимое у сообщества ровно одно — сообщения уровня 0, то есть описание
// (уточнение заказчика 2026-09-08).
package store

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
)

var ErrCommunityNotFound = errors.New("сообщество не найдено")

// ErrElementBusy — элемент уже в другом сообществе.
//
// Отдельная ошибка, а не «нельзя»: человеку надо сказать, что группа не свободна, а не
// что ему не разрешено. Разрешено — просто она уже занята.
var ErrElementBusy = errors.New("элемент уже в сообществе")

type Community struct {
	CommunityID string
	Title       string
	OwnerID     string
	IsPublic    bool
	// Hidden — секретное (ПЛАН-(СЦ) СЦ2): не в `discover`, страница постороннему — «не найдено».
	Hidden bool
}

// CommunityView — сообщество глазами просящего.
type CommunityView struct {
	Community
	Subscribed bool
	Owner      bool
	Admin      bool
}

// CommunityItem — элемент состава: группа или канал.
type CommunityItem struct {
	Kind  string // group | channel
	ID    string
	Title string
	// Personal — личная группа (`groups.kind = 'private'`): та, что с ключом и составом.
	// В списке страницы она не показывается никогда (ADR-0018 п. 5), и признак нужен
	// именно для этого.
	Personal bool
	// Hidden — секретный элемент (СЦ2): постороннему в списке не показывается, как личная.
	Hidden bool
	// Mine — смотрящий участник группы или подписчик канала (Б1а, 2026-12-10).
	Mine bool
	// Members — сколько людей внутри: из этих чисел устройство складывает число сообщества (ПЛАН-(ДС) §7.4).
	Members int
}

// CommunityMessage — сообщение уровня 0: описание сообщества.
type CommunityMessage struct {
	MessageID       int64
	CommunityID     string
	AuthorID        string
	Nodes           []string
	Markup          []byte
	MarkupVersion   int32
	CreatedAtUnixMs int64
}

// CreateCommunity заводит сообщество и подписывает владельца.
func (s *Store) CreateCommunity(ctx context.Context, c Community) (string, error) {
	tx, err := s.pool.Begin(ctx)
	if err != nil {
		return "", err
	}
	defer tx.Rollback(ctx) //nolint:errcheck

	var id string
	if err := tx.QueryRow(ctx, `
		INSERT INTO communities (title, owner_id, is_public, hidden)
		VALUES ($1,$2,$3,$4) RETURNING community_id`,
		c.Title, c.OwnerID, c.IsPublic, c.Hidden).Scan(&id); err != nil {
		return "", err
	}
	// Владелец подписан со дня основания: иначе своё же сообщество не попадёт в его
	// список, и он будет искать его в каталоге среди чужих.
	if _, err := tx.Exec(ctx, `
		INSERT INTO community_subscriptions (community_id, subscriber_id) VALUES ($1,$2)`,
		id, c.OwnerID); err != nil {
		return "", err
	}
	return id, tx.Commit(ctx)
}

func (s *Store) GetCommunity(ctx context.Context, communityID string) (Community, error) {
	var c Community
	err := s.pool.QueryRow(ctx, `
		SELECT community_id, title, owner_id, is_public, hidden
		  FROM communities WHERE community_id = $1 AND deleted_at IS NULL`, communityID).
		Scan(&c.CommunityID, &c.Title, &c.OwnerID, &c.IsPublic, &c.Hidden)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return c, ErrCommunityNotFound
	}
	return c, err
}

// MyCommunities — папки человека: он владелец, админ или есть хотя бы в одной сущности внутри (ПЛАН-(ДС) §7.1).
func (s *Store) MyCommunities(ctx context.Context, userID string) ([]CommunityView, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT c.community_id, c.title, c.owner_id, c.is_public, c.hidden,
		       TRUE AS subscribed,
		       (c.owner_id = $1) AS owner,
		       EXISTS (SELECT 1 FROM community_admins a
		                WHERE a.community_id = c.community_id AND a.user_id = $1) AS admin
		  FROM communities c
		 WHERE c.deleted_at IS NULL AND c.community_id IN (`+communitiesOf("$1")+`)
		 ORDER BY c.created_at DESC`, userID)
	if err != nil {
		return nil, err
	}
	return scanCommunityViews(rows)
}

// DiscoverCommunities — публичные сообщества, где человека ещё нет ни в одной сущности.
func (s *Store) DiscoverCommunities(ctx context.Context, userID string, limit int) ([]CommunityView, error) {
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	rows, err := s.pool.Query(ctx, `
		SELECT c.community_id, c.title, c.owner_id, c.is_public, c.hidden,
		       FALSE AS subscribed, (c.owner_id = $1) AS owner, FALSE AS admin
		  FROM communities c
		 WHERE c.deleted_at IS NULL AND c.is_public AND NOT c.hidden
		   AND c.community_id NOT IN (`+communitiesOf("$1")+`)
		 ORDER BY c.created_at DESC
		 LIMIT $2`, userID, limit)
	if err != nil {
		return nil, err
	}
	return scanCommunityViews(rows)
}

func scanCommunityViews(rows pgx.Rows) ([]CommunityView, error) {
	defer rows.Close()
	var out []CommunityView
	for rows.Next() {
		var v CommunityView
		if err := rows.Scan(&v.CommunityID, &v.Title, &v.OwnerID, &v.IsPublic, &v.Hidden,
			&v.Subscribed, &v.Owner, &v.Admin); err != nil {
			return nil, err
		}
		out = append(out, v)
	}
	return out, rows.Err()
}

// CommunityItems — состав: группы и каналы, связанные с сообществом.
//
// Секретные отдаются с признаком, а не отсеиваются здесь: «показывать или нет» решает выдача.
//
// Порядок — авторский (миграция 0100, заказчик 2026-12-10: «папка… в порядке, что он их положил»): по месту, при равном —
// как прежде, по виду и названию.
//
// [viewerID] — кто смотрит: у элемента признак Mine — участник группы или подписчик канала (Б1а, 2026-12-10: секретное
// видят только свои, где бы оно ни лежало).
func (s *Store) CommunityItems(ctx context.Context, communityID, viewerID string) ([]CommunityItem, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT kind, id, title, personal, hidden, mine, members FROM (
			SELECT 'group' AS kind, g.group_id::text AS id, g.title, (g.kind = 'private') AS personal, g.hidden,
			       g.community_pos AS pos,
			       `+insideOf(groupReach("g.group_id"), "$2::uuid")+` AS mine,
			       (SELECT count(*) FROM memberships pm
			         WHERE pm.target_type = 'group' AND pm.target_id = g.group_id AND pm.left_at IS NULL) AS members
			  FROM groups g WHERE g.community_id = $1 AND g.deleted_at IS NULL
			UNION ALL
			SELECT 'channel', c.channel_id::text, c.title, NOT c.is_public, c.hidden, c.community_pos,
			       `+insideOf(channelReach("c.channel_id"), "$2::uuid")+`,
			       (SELECT count(*) FROM channel_subscriptions ps WHERE ps.channel_id = c.channel_id)
			  FROM channels c WHERE c.community_id = $1 AND c.deleted_at IS NULL
		) items
		 ORDER BY pos, kind, title`, communityID, viewerID)
	if err != nil {
		if isBadUUID(err) {
			return nil, ErrCommunityNotFound
		}
		return nil, err
	}
	defer rows.Close()
	var out []CommunityItem
	for rows.Next() {
		var it CommunityItem
		if err := rows.Scan(&it.Kind, &it.ID, &it.Title, &it.Personal, &it.Hidden, &it.Mine, &it.Members); err != nil {
			return nil, err
		}
		out = append(out, it)
	}
	return out, rows.Err()
}

// LinkItem связывает группу или канал с сообществом, LinkItem с community="" — отвязывает.
//
// **Право: владелец сообщества И владелец элемента одновременно** (решение заказчика по
// развилке С-2). Иначе связывание становится способом присвоить чужую группу.
//
// Оба условия стоят в запросе, а не читаются перед ним: между чтением и записью владелец
// элемента может смениться, и проверка «до» разрешила бы то, что уже запрещено.
//
// Состав сущности не меняется (ПЛАН-(ДС) §7.3): до 2027-01-01 внесённая получала подписчиков сообщества, а теперь их у
// него нет — раздавать некого.
func (s *Store) LinkItem(ctx context.Context, communityID, kind, itemID, actorID string) error {
	table, key := "groups", "group_id"
	if kind == "channel" {
		table, key = "channels", "channel_id"
	}
	// Элемент уже в другом сообществе — отдельный ответ: он не «запрещён», он занят.
	var current *string
	err := s.pool.QueryRow(ctx,
		`SELECT community_id::text FROM `+table+` WHERE `+key+` = $1 AND deleted_at IS NULL`,
		itemID).Scan(&current)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return ErrCommunityNotFound
	}
	if err != nil {
		return err
	}
	if current != nil && *current != communityID {
		return ErrElementBusy
	}

	// Внесённое встаёт в конец папки (0100): место — следующее за последним.
	ct, err := s.pool.Exec(ctx, `
		UPDATE `+table+` SET community_id = $1,
		       community_pos = (SELECT COALESCE(MAX(p), 0) + 1 FROM (
		           SELECT community_pos AS p FROM groups WHERE community_id = $1
		           UNION ALL
		           SELECT community_pos FROM channels WHERE community_id = $1) placed)
		 WHERE `+key+` = $2 AND deleted_at IS NULL AND owner_id = $3
		   AND EXISTS (SELECT 1 FROM communities c
		                WHERE c.community_id = $1 AND c.owner_id = $3 AND c.deleted_at IS NULL)`,
		communityID, itemID, actorID)
	if err != nil {
		if isBadUUID(err) {
			return ErrCommunityNotFound
		}
		return err
	}
	if ct.RowsAffected() == 0 {
		return ErrNotAllowed
	}
	return nil
}

// UnlinkItem возвращает элемент в отдельное состояние.
//
// Право то же: владелец сообщества и владелец элемента. Отвязать чужую группу из своего
// сообщества нельзя — она чужая; вынуть свою из чужого сообщества тоже нельзя, потому что
// связал её туда владелец сообщества.
func (s *Store) UnlinkItem(ctx context.Context, communityID, kind, itemID, actorID string) error {
	table, key := "groups", "group_id"
	if kind == "channel" {
		table, key = "channels", "channel_id"
	}
	ct, err := s.pool.Exec(ctx, `
		UPDATE `+table+` SET community_id = NULL
		 WHERE `+key+` = $2 AND community_id = $1 AND owner_id = $3
		   AND EXISTS (SELECT 1 FROM communities c
		                WHERE c.community_id = $1 AND c.owner_id = $3)`,
		communityID, itemID, actorID)
	if err != nil {
		if isBadUUID(err) {
			return ErrCommunityNotFound
		}
		return err
	}
	if ct.RowsAffected() == 0 {
		return ErrNotAllowed
	}
	// Люди остаются (ПЛАН-(ДС) §7.3); снимается только пометка «вошёл через сообщество» — иначе отписка от него в
	// установленном приложении вывела бы и отсюда.
	forget := `UPDATE memberships SET via_community = NULL
		WHERE target_type = 'group' AND target_id = $2 AND via_community = $1 AND left_at IS NULL`
	if kind == "channel" {
		forget = `UPDATE channel_subscriptions SET via_community = NULL WHERE channel_id = $2 AND via_community = $1`
	}
	_, err = s.pool.Exec(ctx, forget, communityID, itemID)
	return err
}

// CommunityItemRef — элемент состава для порядка: вид и номер.
type CommunityItemRef struct {
	Kind string
	ID   string
}

// CommunityOrder — авторский порядок папки сообщества (0100). Отдельным типом, а не методом *Store: бюджет методов
// хранилища только уменьшается (TestArchitectureBudgets) — так же устроены звуковые чаты (CommunityVoiceOf).
type CommunityOrder struct{ s *Store }

// CommunityOrderOf — порядок папки поверх хранилища.
func CommunityOrderOf(s *Store) CommunityOrder { return CommunityOrder{s: s} }

// OrderItems — места 1, 2, 3… по [items]. Право — владелец сообщества, как у «внести». Чего нет в составе,
// пропускается; чего нет в списке — сохраняет место (новое внесённое — в конце). Одной транзакцией: половинный порядок
// хуже прежнего.
func (o CommunityOrder) OrderItems(ctx context.Context, communityID, actorID string, items []CommunityItemRef) error {
	tx, err := o.s.pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer func() { _ = tx.Rollback(ctx) }()
	var owner bool
	err = tx.QueryRow(ctx, `SELECT owner_id = $2 FROM communities WHERE community_id = $1 AND deleted_at IS NULL`,
		communityID, actorID).Scan(&owner)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return ErrCommunityNotFound
	}
	if err != nil {
		return err
	}
	if !owner {
		return ErrNotAllowed
	}
	for i, it := range items {
		table, key := "groups", "group_id"
		if it.Kind == "channel" {
			table, key = "channels", "channel_id"
		}
		if _, err := tx.Exec(ctx, `UPDATE `+table+` SET community_pos = $3 WHERE `+key+` = $2 AND community_id = $1`,
			communityID, it.ID, i+1); err != nil {
			if isBadUUID(err) {
				continue
			}
			return err
		}
	}
	return tx.Commit(ctx)
}

// joinCommunityGroups — вступить через сообщество (0102, «Б2б, Б3б»): публичные группы — всегда, личные — у секретного
// сообщества, секретные — никогда. Был участником сам — строка не трогается (ON CONFLICT); вышел из-за отписки — вступает
// снова; вышел сам или исключён — нет (тогда пометки сообщества у строки нет).
const joinCommunityGroups = `
	INSERT INTO memberships (target_type, target_id, user_id, role, via_community)
	SELECT 'group', g.group_id, cs.subscriber_id, 'member', $1
	  FROM groups g
	  JOIN communities c ON c.community_id = $1 AND c.deleted_at IS NULL
	  JOIN community_subscriptions cs ON cs.community_id = $1
	 WHERE g.community_id = $1 AND g.deleted_at IS NULL AND NOT g.hidden AND (g.kind = 'public' OR c.hidden)
	   AND cs.subscriber_id::text = $2
	ON CONFLICT (target_type, target_id, user_id) DO UPDATE SET left_at = NULL, joined_at = now()
	 WHERE memberships.via_community = $1 AND memberships.left_at IS NOT NULL`

// leaveCommunityGroups — выйти из вступленного через сообщество ($2 — кто).
// Роль выше участника (назначили модератором) не снимается: это уже не «через сообщество».
const leaveCommunityGroups = `
	UPDATE memberships SET left_at = now()
	 WHERE target_type = 'group' AND via_community = $1 AND left_at IS NULL AND role = 'member'
	   AND user_id::text = $2`

// SubscribeCommunity — «Подписаться» установленных приложений (клиент до 331): вводит во всё открытое внутри, отписка —
// выводит из того же. Своей подписки у сообщества нет (ПЛАН-(ДС) §7), и папка появляется и пропадает сама.
//
// **Группы — вступает** (0102, заказчик 2026-12-10: «Б2б, Б3б»; пересматривает ADR-0018): публичные — всегда, личные —
// только у секретного сообщества (подписка на него — по приглашению), секретные — никогда. Ключ личной группы новый
// участник получает, открыв её: телефон просит восстановление у модераторов (ADR-0017).
//
// **Открытые каналы — подписывает** (миграция 0101, заказчик 2026-12-10: «А2»): строка подписки на канал помнит
// сообщество (`via_community`). Отписка снимает только такие строки — на что человек подписался сам, остаётся.
// Секретные каналы и каналы, где человек забанен, не подписываются. Одной транзакцией с подпиской на сообщество.
func (s *Store) SubscribeCommunity(ctx context.Context, communityID, userID string, on bool) error {
	tx, err := s.pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer func() { _ = tx.Rollback(ctx) }()
	if on {
		_, err = tx.Exec(ctx, `
			INSERT INTO community_subscriptions (community_id, subscriber_id)
			SELECT $1, $2 FROM communities WHERE community_id = $1 AND deleted_at IS NULL
			ON CONFLICT DO NOTHING`, communityID, userID)
		if err == nil {
			_, err = tx.Exec(ctx, `
				INSERT INTO channel_subscriptions (channel_id, subscriber_id, via_community)
				SELECT c.channel_id, $2, $1 FROM channels c
				 WHERE c.community_id = $1 AND c.deleted_at IS NULL AND c.is_public AND NOT c.hidden
				   AND EXISTS (SELECT 1 FROM community_subscriptions cs WHERE cs.community_id = $1 AND cs.subscriber_id = $2)
				   AND NOT EXISTS (SELECT 1 FROM entity_bans b
				                    WHERE b.kind = 'channel' AND b.entity_id = c.channel_id AND b.user_id = $2)
				ON CONFLICT DO NOTHING`, communityID, userID)
		}
		if err == nil {
			_, err = tx.Exec(ctx, joinCommunityGroups, communityID, userID)
		}
	} else {
		_, err = tx.Exec(ctx, `
			DELETE FROM community_subscriptions
			 WHERE community_id = $1 AND subscriber_id = $2`, communityID, userID)
		if err == nil {
			_, err = tx.Exec(ctx, `
				DELETE FROM channel_subscriptions WHERE subscriber_id = $2 AND via_community = $1`, communityID, userID)
		}
		if err == nil {
			_, err = tx.Exec(ctx, leaveCommunityGroups, communityID, userID)
		}
	}
	if err != nil {
		if isBadUUID(err) {
			return ErrCommunityNotFound
		}
		return err
	}
	return tx.Commit(ctx)
}

// SetCommunityAdmin — назначить или снять админа сообщества. Только владелец.
func (s *Store) SetCommunityAdmin(ctx context.Context, communityID, ownerID, userID string, on bool) error {
	var (
		ct  commandTag
		err error
	)
	if on {
		ct, err = s.pool.Exec(ctx, `
			INSERT INTO community_admins (community_id, user_id)
			SELECT $1, $3 FROM communities
			 WHERE community_id = $1 AND owner_id = $2 AND deleted_at IS NULL
			ON CONFLICT DO NOTHING`, communityID, ownerID, userID)
	} else {
		ct, err = s.pool.Exec(ctx, `
			DELETE FROM community_admins a
			 WHERE a.community_id = $1 AND a.user_id = $3
			   AND EXISTS (SELECT 1 FROM communities c
			                WHERE c.community_id = $1 AND c.owner_id = $2)`,
			communityID, ownerID, userID)
	}
	if err != nil {
		if isBadUUID(err) {
			return ErrCommunityNotFound
		}
		return err
	}
	if ct.RowsAffected() == 0 {
		var owner bool
		if err := s.pool.QueryRow(ctx,
			`SELECT EXISTS (SELECT 1 FROM communities WHERE community_id = $1 AND owner_id = $2)`,
			communityID, ownerID).Scan(&owner); err != nil {
			return err
		}
		if !owner {
			return ErrNotAllowed
		}
	}
	return nil
}

// CommunityAdmins — кто распоряжается сообществом, кроме владельца.
func (s *Store) CommunityAdmins(ctx context.Context, communityID string) ([]string, error) {
	rows, err := s.pool.Query(ctx,
		`SELECT user_id FROM community_admins WHERE community_id = $1 ORDER BY added_at`, communityID)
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

// AddCommunityMessage — описание сообщества: сообщение уровня 0.
//
// Пишут владелец и админы (решение Н-4). Уровень в запрос не принимается вовсе: у
// сообщества бывает только нулевой, и параметр означал бы, что бывает другой.
func (s *Store) AddCommunityMessage(ctx context.Context, m CommunityMessage, actorID string) (int64, error) {
	var markupParam any
	if len(m.Markup) > 0 {
		markupParam = string(m.Markup)
	}
	var id int64
	err := s.pool.QueryRow(ctx, `
		INSERT INTO community_messages
		    (community_id, author_id, nodes, markup, markup_version, created_at_unix_ms)
		SELECT $1, $2, $3, $4, $5, $6
		 WHERE EXISTS (SELECT 1 FROM communities c
		                WHERE c.community_id = $1 AND c.deleted_at IS NULL
		                  AND (c.owner_id = $2
		                    OR EXISTS (SELECT 1 FROM community_admins a
		                                WHERE a.community_id = $1 AND a.user_id = $2)))
		RETURNING message_id`,
		m.CommunityID, actorID, m.Nodes, markupParam, m.MarkupVersion, m.CreatedAtUnixMs).Scan(&id)
	if errors.Is(err, pgx.ErrNoRows) {
		return 0, ErrNotAllowed
	}
	if err != nil && isBadUUID(err) {
		return 0, ErrCommunityNotFound
	}
	return id, err
}

// CommunityMessages — описание: всё, что уровня 0. Старые сверху: описание читают с начала.
func (s *Store) CommunityMessages(ctx context.Context, communityID string, limit int) ([]CommunityMessage, error) {
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	rows, err := s.pool.Query(ctx, `
		SELECT message_id, community_id, author_id, nodes, markup, markup_version, created_at_unix_ms
		  FROM community_messages
		 WHERE community_id = $1 AND NOT deleted AND parent_message_id IS NULL
		 ORDER BY message_id ASC LIMIT $2`, communityID, limit)
	if err != nil {
		if isBadUUID(err) {
			return nil, ErrCommunityNotFound
		}
		return nil, err
	}
	defer rows.Close()
	var out []CommunityMessage
	for rows.Next() {
		var m CommunityMessage
		if err := rows.Scan(&m.MessageID, &m.CommunityID, &m.AuthorID, &m.Nodes, &m.Markup,
			&m.MarkupVersion, &m.CreatedAtUnixMs); err != nil {
			return nil, err
		}
		out = append(out, m)
	}
	return out, rows.Err()
}
