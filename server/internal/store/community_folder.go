// Сообщество — папка (ПЛАН-(ДС) §7, заказчик 2027-01-01): своего состава у него нет. Кто в нём есть, сколько людей и чья
// это папка — считается по его группам и каналам; правило «кто видит» — в access.go.
//
// Мест управления людьми столько, сколько сущностей, и ещё одно — само сообщество: приглашение, исключение и бан из него
// действуют сразу на всё внутри, секретное и личное тоже.
//
// Пакетными функциями: бюджет методов Store только уменьшается (TestArchitectureBudgets).
package store

import "context"

// CommunityPeople — люди сообщества: все, кто есть хотя бы в одной его сущности, которую видит смотрящий. Того, что он не
// видит, нет и в списке: состав секретной группы иначе узнавался бы отсюда.
func CommunityPeople(ctx context.Context, s *Store, communityID, viewerID string) ([]string, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT user_id::text FROM (
		    SELECT m.user_id, m.joined_at AS at FROM groups pg
		      JOIN memberships m ON m.target_type = 'group' AND m.target_id = pg.group_id AND `+memberNow+`
		     WHERE pg.community_id = $1::uuid AND pg.deleted_at IS NULL
		       AND ((NOT pg.hidden AND pg.kind = 'public') OR `+insideOf(groupReach("pg.group_id"), "$2::uuid")+`)
		    UNION ALL
		    SELECT ps.subscriber_id, ps.created_at FROM channels pc
		      JOIN channel_subscriptions ps ON ps.channel_id = pc.channel_id
		     WHERE pc.community_id = $1::uuid AND pc.deleted_at IS NULL
		       AND (NOT pc.hidden OR `+insideOf(channelReach("pc.channel_id"), "$2::uuid")+`)
		) people GROUP BY user_id ORDER BY min(at), user_id`, communityID, viewerID)
	if err != nil {
		if isBadUUID(err) {
			return []string{}, nil
		}
		return nil, err
	}
	defer rows.Close()
	out := []string{}
	for rows.Next() {
		var u string
		if err := rows.Scan(&u); err != nil {
			return nil, err
		}
		out = append(out, u)
	}
	return out, rows.Err()
}

// communityPeopleCount — число подписчиков сообщества для смотрящего (выражение SQL): сумма по сущностям, которые он
// видит; человек в двух каналах посчитан дважды (В5). Ту же сумму приложение складывает само из состава папки.
func communityPeopleCount(id, viewer string) string {
	return `(SELECT COALESCE(sum(part.n), 0) FROM (
		    SELECT count(*) AS n FROM groups pg
		      JOIN memberships pm ON pm.target_type = 'group' AND pm.target_id = pg.group_id AND pm.left_at IS NULL
		     WHERE pg.community_id = ` + id + ` AND pg.deleted_at IS NULL
		       AND (NOT pg.hidden OR ` + insideOf(groupReach("pg.group_id"), viewer) + `)
		    UNION ALL
		    SELECT count(*) FROM channels pc JOIN channel_subscriptions ps ON ps.channel_id = pc.channel_id
		     WHERE pc.community_id = ` + id + ` AND pc.deleted_at IS NULL
		       AND (NOT pc.hidden OR ` + insideOf(channelReach("pc.channel_id"), viewer) + `)) part)`
}

// InsideWhole — есть ли человек во всех сущностях сообщества: звать его больше некуда. Пустое сообщество — нет.
func InsideWhole(ctx context.Context, s *Store, communityID, userID string) (bool, error) {
	var total, in int
	err := s.pool.QueryRow(ctx, `
		SELECT count(*), count(*) FILTER (WHERE mine) FROM (
		    SELECT `+insideOf(groupReach("pg.group_id"), "$2::uuid")+` AS mine FROM groups pg
		     WHERE pg.community_id = $1::uuid AND pg.deleted_at IS NULL
		    UNION ALL
		    SELECT `+insideOf(channelReach("pc.channel_id"), "$2::uuid")+` FROM channels pc
		     WHERE pc.community_id = $1::uuid AND pc.deleted_at IS NULL) parts`, communityID, userID).Scan(&total, &in)
	if isBadUUID(err) {
		return false, nil
	}
	return total > 0 && total == in, err
}

// EnterCommunity — войти по приглашению от сообщества: сразу во все его группы и каналы, секретные и личные тоже, кроме
// канала, где человек забанен. Возвращает личные группы, где он новый: там меняется ключ.
//
// Строки помнят сообщество (`via_community`): установленные приложения умеют от него отписаться и выйдут ровно из того,
// во что вошли этим.
func EnterCommunity(ctx context.Context, s *Store, communityID, userID string) ([]string, error) {
	tx, err := s.pool.Begin(ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(ctx) }()
	// Прежняя таблица подписок не читается; строка остаётся на случай возврата прежнего сервера.
	if _, err := tx.Exec(ctx, `INSERT INTO community_subscriptions (community_id, subscriber_id) VALUES ($1, $2)
		ON CONFLICT DO NOTHING`, communityID, userID); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(ctx, `
		INSERT INTO channel_subscriptions (channel_id, subscriber_id, via_community)
		SELECT c.channel_id, $2, $1 FROM channels c
		 WHERE c.community_id = $1 AND c.deleted_at IS NULL
		   AND NOT EXISTS (SELECT 1 FROM entity_bans b
		                    WHERE b.kind = 'channel' AND b.entity_id = c.channel_id AND b.user_id = $2)
		ON CONFLICT DO NOTHING`, communityID, userID); err != nil {
		return nil, err
	}
	rows, err := tx.Query(ctx, `
		WITH entered AS (
		    INSERT INTO memberships (target_type, target_id, user_id, role, via_community)
		    SELECT 'group', g.group_id, $2, 'member', $1 FROM groups g WHERE g.community_id = $1 AND g.deleted_at IS NULL
		    ON CONFLICT (target_type, target_id, user_id) DO UPDATE
		       SET left_at = NULL, joined_at = now(), role = 'member', via_community = $1, until_epoch = NULL
		     WHERE memberships.left_at IS NOT NULL
		    RETURNING target_id)
		SELECT g.group_id::text FROM entered e JOIN groups g ON g.group_id = e.target_id WHERE g.kind = 'private'`,
		communityID, userID)
	if err != nil {
		return nil, err
	}
	var private []string
	for rows.Next() {
		var g string
		if err := rows.Scan(&g); err != nil {
			rows.Close()
			return nil, err
		}
		private = append(private, g)
	}
	rows.Close()
	if err := rows.Err(); err != nil {
		return nil, err
	}
	return private, tx.Commit(ctx)
}

// PrivateGroupsIn — личные группы сообщества, где человек участник: после исключения из сообщества в них меняется ключ.
func PrivateGroupsIn(ctx context.Context, s *Store, communityID, userID string) ([]string, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT g.group_id::text FROM groups g
		  JOIN memberships m ON m.target_type = 'group' AND m.target_id = g.group_id AND m.user_id = $2::uuid AND m.left_at IS NULL
		 WHERE g.community_id = $1::uuid AND g.deleted_at IS NULL AND g.kind = 'private' AND m.role <> 'owner'`, communityID, userID)
	if err != nil {
		if isBadUUID(err) {
			return nil, nil
		}
		return nil, err
	}
	defer rows.Close()
	var out []string
	for rows.Next() {
		var g string
		if err := rows.Scan(&g); err != nil {
			return nil, err
		}
		out = append(out, g)
	}
	return out, rows.Err()
}

// ListsPeople — видит ли человек состав сущности как её команда, хотя в команду не входит: владелец и админ сообщества —
// у публичной группы и несекретного канала своей папки. Личная и секретная — только тем, кто в них есть.
func ListsPeople(ctx context.Context, s *Store, kind, entityID, userID string) (bool, error) {
	q := `SELECT g.community_id::text FROM groups g
		WHERE g.group_id = $1 AND g.deleted_at IS NULL AND NOT g.hidden AND g.kind = 'public' AND g.community_id IS NOT NULL`
	if kind == "channel" {
		q = `SELECT c.community_id::text FROM channels c
		WHERE c.channel_id = $1 AND c.deleted_at IS NULL AND NOT c.hidden AND c.community_id IS NOT NULL`
	}
	rows, err := s.pool.Query(ctx, q, entityID)
	if err != nil {
		if isBadUUID(err) {
			return false, nil
		}
		return false, err
	}
	community := ""
	for rows.Next() {
		if err := rows.Scan(&community); err != nil {
			rows.Close()
			return false, err
		}
	}
	rows.Close()
	if err := rows.Err(); err != nil || community == "" {
		return false, err
	}
	sight, err := SightOf(ctx, s, "community", community, userID)
	return sight.Role == "owner" || sight.Role == "admin", err
}
