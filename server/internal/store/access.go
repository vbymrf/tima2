// Доступ: одно правило на все сущности (ADR-0054, doc_mig/ПЛАН-(ДС)-ДОСТУПА-И-СИГНАЛОВ.md §3).
//
// ── ДВА ВОПРОСА, ОДИН ЗАПРОС ────────────────────────────────────────────────
//
//   - SightOf — что этот человек видит в этой сущности: до какого круга и кто он в ней;
//   - WhoSees — кто видит запись этого круга. Тот же запрос без отбора по человеку: по нему и рассылаем.
//
// «Кому слать» и «кому отдавать» разойтись не могут: оба читают groupReach, channelReach, communityReach. До 2027-01-01
// проверка была написана в девяти местах, и условия в них разные: секретный канал закрывал ленту, но отдавал запись по
// номеру и поиск; «новое» приходило тому, кому запись не отдадут.
//
// ── КРУГИ ───────────────────────────────────────────────────────────────────
//
//	−1 зашифрованное · 0 «Описание» · 1 всем · 2 своим · 3 по разрешению (ADR-0019)
//
// Граница −1 значит «ничего не видно». Зашифрованное сообщение — только участнику: его открывает ключ, а не круг.
//
// ── ГДЕ ЕЩЁ ЧИТАЮТСЯ ТАБЛИЦЫ СОСТАВА ────────────────────────────────────────
//
// Там, где состав меняют или показывают списком. Полный перечень с причинами держит TestAccessInOnePlace, и расти он не
// может: новое условие доступа пишется здесь.
package store

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
)

// Границы видимости.
const (
	SeesNothing  int16 = -1
	SeesShowcase int16 = 0
	SeesEveryone int16 = 1
	SeesMembers  int16 = 2
	SeesAll      int16 = 3
)

// Sight — что человек видит в сущности и кто он в ней.
type Sight struct {
	// Role — owner, admin, moderator, member; пусто — не участвует (посторонний, приглашённый, читатель Стены).
	Role string
	// Max — до какого круга ему открыто; −1 — ничего.
	Max int16
	// Hidden — сущность секретная.
	Hidden bool
	// Wall — это Стена человека, а не канал; Shut — её «Показывать» стоит в «никому».
	Wall bool
	Shut bool
	// Listed — страница сущности видна и тому, кому закрыто содержимое: закрытый, но не секретный канал.
	Listed bool
}

// Inside — участвует ли: владелец, команда, участник, подписчик; у сообщества — есть хотя бы в одной его сущности.
func (s Sight) Inside() bool { return s.Role != "" }

// Known — можно ли назвать сущность вслух: показать страницу, принять обращение или подписку. Закрытый канал виден
// страницей, но не лентой; секретная сущность, личная группа и чужая Стена постороннему — «нет такой».
func (s Sight) Known() bool { return s.Inside() || s.Max >= SeesShowcase || s.Listed }

// Sees — открыта ли запись этого круга.
func (s Sight) Sees(level int16) bool {
	if level < SeesShowcase {
		return s.Inside() && s.Max >= SeesMembers
	}
	return level <= s.Max
}

// Watcher — кому открыт круг: человек и его роль (пусто — не участвует).
type Watcher struct {
	UserID string
	Role   string
}

// memberNow — действующий участник: не вышел и срок участия не истёк (ADR-0019 §9). Псевдоним строки — m.
const memberNow = `m.left_at IS NULL AND (m.until_epoch IS NULL OR m.until_epoch >= to_char(now(), 'YYYY-MM'))`

// invited — живое приглашение. Псевдоним строки — i.
const invited = `i.state = 'pending' AND i.expires_at > now()`

// groupReach — кому и до какого круга открыта группа [id] (выражение SQL): участники, те, кому открыта карточка,
// приглашённые в секретную и — у личной группы в папке секретного сообщества — те, кто видит папку.
func groupReach(id string) string {
	return `
		SELECT m.user_id, m.role, (CASE WHEN m.role <> 'member' THEN 3 ELSE GREATEST(2, COALESCE((
		           SELECT max(gr.level) FROM group_level_grants gr
		            WHERE gr.group_id = m.target_id AND gr.user_id = m.user_id AND gr.state = 'granted'
		              AND (gr.until_epoch IS NULL OR gr.until_epoch >= to_char(now(), 'YYYY-MM'))), -1)) END)::smallint AS lvl
		  FROM memberships m WHERE m.target_type = 'group' AND m.target_id = ` + id + ` AND ` + memberNow + `
		UNION ALL
		SELECT a.user_id, '', 1::smallint FROM group_card_audience a JOIN groups ag ON ag.group_id = a.group_id
		 WHERE a.group_id = ` + id + ` AND NOT ag.hidden
		UNION ALL
		SELECT i.invitee_id, '', 1::smallint FROM entity_invites i JOIN groups ig ON ig.group_id = i.entity_id
		 WHERE i.entity_kind = 'group' AND i.entity_id = ` + id + ` AND ` + invited + ` AND ig.hidden
		UNION ALL
		SELECT f.user_id, '', 0::smallint FROM groups fg
		  JOIN communities fc ON fc.community_id = fg.community_id AND fc.deleted_at IS NULL AND fc.hidden
		  CROSS JOIN LATERAL (` + communityReach("fc.community_id") + `) f
		 WHERE fg.group_id = ` + id + ` AND fg.kind = 'private' AND NOT fg.hidden`
}

// groupBase — что видит в группе посторонний: публичная — «всем»; личная в папке несекретного сообщества — «Описание»
// (заказчик 2027-01-01, 1а); остальное — ничего. Псевдоним строки — e.
const groupBase = `CASE WHEN e.hidden THEN -1 WHEN e.kind = 'public' THEN 1
	WHEN EXISTS (SELECT 1 FROM communities bc WHERE bc.community_id = e.community_id AND bc.deleted_at IS NULL AND NOT bc.hidden) THEN 0
	ELSE -1 END`

// channelReach — кому и до какого круга открыт канал или Стена [id]: владелец, команда, подписчики (у Стены подписчик
// канала и есть друг), читатели Стены, приглашённые в секретный.
func channelReach(id string) string {
	return `
		SELECT oc.owner_id AS user_id, 'owner' AS role, 3::smallint AS lvl FROM channels oc WHERE oc.channel_id = ` + id + `
		UNION ALL
		SELECT cm.user_id, cm.role, 3::smallint FROM channel_moderators cm WHERE cm.channel_id = ` + id + `
		UNION ALL
		SELECT cs.subscriber_id, 'member', 2::smallint FROM channel_subscriptions cs
		 WHERE cs.channel_id = ` + id + `
		   AND NOT EXISTS (SELECT 1 FROM user_feeds sf WHERE sf.channel_id = cs.channel_id AND sf.show_to = 0)
		UNION ALL
		SELECT wf.follower_id, '', 1::smallint FROM user_feeds ff JOIN wall_followers wf ON wf.owner_id = ff.user_id
		 WHERE ff.channel_id = ` + id + ` AND ff.show_to = 2
		   AND NOT EXISTS (SELECT 1 FROM wall_bans wb WHERE wb.owner_id = ff.user_id AND wb.banned_id = wf.follower_id)
		UNION ALL
		SELECT i.invitee_id, '', 1::smallint FROM entity_invites i JOIN channels ic ON ic.channel_id = i.entity_id
		 WHERE i.entity_kind = 'channel' AND i.entity_id = ` + id + ` AND ` + invited + ` AND ic.hidden`
}

// channelBase — что видит в канале посторонний: открытый — «всем»; закрытый, секретный и Стена — ничего.
const channelBase = `CASE WHEN e.hidden OR NOT e.is_public THEN -1 ELSE 1 END`

// communityReach — кому открыто сообщество [id]: владелец и админы, все, кто есть хотя бы в одной его сущности,
// приглашённые. Своего состава у сообщества нет (ПЛАН-(ДС) §7): оно папка.
func communityReach(id string) string {
	return `
		SELECT yc.owner_id AS user_id, 'owner' AS role, 3::smallint AS lvl FROM communities yc WHERE yc.community_id = ` + id + `
		UNION ALL
		SELECT ya.user_id, 'admin', 3::smallint FROM community_admins ya WHERE ya.community_id = ` + id + `
		UNION ALL
		SELECT m.user_id, 'member', 0::smallint FROM groups yg
		  JOIN memberships m ON m.target_type = 'group' AND m.target_id = yg.group_id AND ` + memberNow + `
		 WHERE yg.community_id = ` + id + ` AND yg.deleted_at IS NULL
		UNION ALL
		SELECT ys.subscriber_id, 'member', 0::smallint FROM channels yh
		  JOIN channel_subscriptions ys ON ys.channel_id = yh.channel_id
		 WHERE yh.community_id = ` + id + ` AND yh.deleted_at IS NULL
		UNION ALL
		SELECT i.invitee_id, '', 0::smallint FROM entity_invites i
		 WHERE i.entity_kind = 'community' AND i.entity_id = ` + id + ` AND ` + invited
}

// communityBase — «Описание» несекретного сообщества открыто каждому.
const communityBase = `CASE WHEN e.hidden THEN -1 ELSE 0 END`

// roleOrder — старшинство ролей при равном круге: владелец канала ещё и подписан на него.
const roleOrder = `array_position(ARRAY['owner', 'admin', 'moderator', 'member', ''], x.role::text)`

// reachOf — запрос состава, таблица, ключ и граница постороннего для вида сущности.
func reachOf(kind, id string) (reach, table, key, base string) {
	switch kind {
	case "channel":
		return channelReach(id), "channels", "channel_id", channelBase
	case "community":
		return communityReach(id), "communities", "community_id", communityBase
	default:
		return groupReach(id), "groups", "group_id", groupBase
	}
}

// entityGone — «нет такой сущности» своего вида.
func entityGone(kind string) error {
	switch kind {
	case "channel":
		return ErrChannelNotFound
	case "community":
		return ErrCommunityNotFound
	default:
		return ErrGroupNotFound
	}
}

// SightOf — что видит человек в сущности. Нет сущности — ошибка её вида; посторонний — Sight с Max −1 и без роли, а не
// ошибка: чем ответить, решает ручка.
func SightOf(ctx context.Context, s *Store, kind, id, userID string) (Sight, error) {
	reach, table, key, base := reachOf(kind, "$1::uuid")
	wall := "FALSE, FALSE"
	if kind == "channel" {
		wall = `EXISTS (SELECT 1 FROM user_feeds w WHERE w.channel_id = e.channel_id),
		        EXISTS (SELECT 1 FROM user_feeds w WHERE w.channel_id = e.channel_id AND w.show_to = 0)`
	}
	out := Sight{Max: SeesNothing}
	err := s.pool.QueryRow(ctx, `
		SELECT COALESCE(r.role, ''), GREATEST((`+base+`), COALESCE(r.lvl, -1))::smallint, e.hidden, `+wall+`
		  FROM `+table+` e
		  LEFT JOIN LATERAL (SELECT x.role, x.lvl FROM (`+reach+`) x WHERE x.user_id = $2::uuid
		                      ORDER BY x.lvl DESC, `+roleOrder+` LIMIT 1) r ON TRUE
		 WHERE e.`+key+` = $1::uuid AND e.deleted_at IS NULL`, id, userID).
		Scan(&out.Role, &out.Max, &out.Hidden, &out.Wall, &out.Shut)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return Sight{Max: SeesNothing}, entityGone(kind)
	}
	out.Listed = kind == "channel" && !out.Hidden && !out.Wall
	return out, err
}

// PostNamed — открыта ли запись Стены этому человеку поимённо (К4): разрешение действует, пока Стену видит хоть кто-то.
func PostNamed(ctx context.Context, s *Store, sight Sight, channelID string, postID uint64, userID string) (bool, error) {
	if !sight.Wall || sight.Shut {
		return false, nil
	}
	return s.FeedGrantActive(ctx, channelID, postID, userID)
}

// needFor — какая граница нужна для записи этого круга: зашифрованное открывается участнику.
func needFor(level int16) int16 {
	if level < SeesShowcase {
		return SeesMembers
	}
	return level
}

// WhoSees — кто видит запись этого круга: участники и те, кому открыто по имени (карточка, приглашение, подписка на
// Стену). Посторонних, которым открыто «всем», перечислить нельзя, и слать им нечего.
func WhoSees(ctx context.Context, s *Store, kind, id string, level int16) ([]Watcher, error) {
	reach, _, _, _ := reachOf(kind, "$1::uuid")
	rows, err := s.pool.Query(ctx, `
		SELECT DISTINCT ON (x.user_id) x.user_id::text, x.role FROM (`+reach+`) x
		 WHERE x.lvl >= $2 ORDER BY x.user_id, x.lvl DESC, `+roleOrder, id, needFor(level))
	if err != nil {
		if isBadUUID(err) {
			return nil, nil
		}
		return nil, err
	}
	defer rows.Close()
	var out []Watcher
	for rows.Next() {
		var w Watcher
		if err := rows.Scan(&w.UserID, &w.Role); err != nil {
			return nil, err
		}
		out = append(out, w)
	}
	return out, rows.Err()
}

// GroupDeliveries — кому и как сообщить о сообщении группы этого круга: устройства по-старому (тело в журнал) и люди, у
// кого есть устройство «вершиной». Только те, кому сообщение откроется (ПЛАН-(ДС) 3а). Человек с двумя устройствами
// разных способов — в обоих списках: каждое получает своим.
func GroupDeliveries(ctx context.Context, s *Store, groupID string, level int16, exceptDevice string) (old []string, tops []string, err error) {
	rows, err := s.pool.Query(ctx, `
		SELECT d.device_id::text, d.user_id::text, d.delivery FROM devices d
		  JOIN (SELECT DISTINCT x.user_id FROM (`+groupReach("$1::uuid")+`) x WHERE x.role <> '' AND x.lvl >= $2) w
		    ON w.user_id = d.user_id
		 WHERE d.revoked_at IS NULL AND d.device_id::text <> $3`, groupID, needFor(level), exceptDevice)
	if err != nil {
		return nil, nil, err
	}
	defer rows.Close()
	seen := map[string]bool{}
	for rows.Next() {
		var dev, user, mode string
		if err := rows.Scan(&dev, &user, &mode); err != nil {
			return nil, nil, err
		}
		if mode == "" {
			old = append(old, dev)
			continue
		}
		if !seen[user] {
			seen[user] = true
			tops = append(tops, user)
		}
	}
	return old, tops, rows.Err()
}

// levelFor — до какого круга человеку [user] открыто по составу [reach]: выражение SQL для запросов, где сущностей много.
// Посторонний — −2, ниже шифра: границу «всем» такие запросы к нему не применяют, они про своё.
func levelFor(reach, user string) string {
	return `COALESCE((SELECT max(x.lvl) FROM (` + reach + `) x WHERE x.user_id = ` + user + `), -2)`
}

// insideOf — участвует ли человек [user] по составу [reach] (выражение SQL).
func insideOf(reach, user string) string {
	return `EXISTS (SELECT 1 FROM (` + reach + `) x WHERE x.user_id = ` + user + ` AND x.role <> '')`
}

// communitiesOf — сообщества, в которых человек [user] есть: communityReach, прочитанный от человека. Отдельным запросом,
// а не перебором всех сообществ; что ответы совпадают, держит TestПапкаТаЖеСОбеихСторон.
func communitiesOf(user string) string {
	return `
		SELECT yc.community_id FROM communities yc WHERE yc.owner_id = ` + user + `
		UNION
		SELECT ya.community_id FROM community_admins ya WHERE ya.user_id = ` + user + `
		UNION
		SELECT yg.community_id FROM memberships m JOIN groups yg ON yg.group_id = m.target_id
		 WHERE m.target_type = 'group' AND m.user_id = ` + user + ` AND ` + memberNow + `
		   AND yg.community_id IS NOT NULL AND yg.deleted_at IS NULL
		UNION
		SELECT yh.community_id FROM channel_subscriptions ys JOIN channels yh ON yh.channel_id = ys.channel_id
		 WHERE ys.subscriber_id = ` + user + ` AND yh.community_id IS NOT NULL AND yh.deleted_at IS NULL`
}

// wallsOf — Стены, открытые человеку [user]: чья, до какого круга и каким путём — друг или подписчик Стены (выражение
// SQL). Круг — по общему правилу; свою Стену лента друзей не показывает.
func wallsOf(user string) string {
	return `
		SELECT w.channel_id, w.owner_id, w.lvl, CASE WHEN w.lvl >= 2 THEN 'friend' ELSE 'follow' END AS via
		  FROM (SELECT uf.channel_id, uf.user_id AS owner_id, ` + levelFor(channelReach("uf.channel_id"), user) + `::smallint AS lvl
		          FROM user_feeds uf
		         WHERE uf.user_id <> ` + user + ` AND uf.channel_id IN (
		               SELECT cs.channel_id FROM channel_subscriptions cs WHERE cs.subscriber_id = ` + user + `
		               UNION
		               SELECT wu.channel_id FROM wall_followers wf JOIN user_feeds wu ON wu.user_id = wf.owner_id
		                WHERE wf.follower_id = ` + user + `)) w
		 WHERE w.lvl >= 1`
}

// linkSourceOpen — открыт ли источник записи, сохранённой на Стену ссылкой (4а): не удалён, не секретный; группа —
// публичная (из личных групп только копии, ОЛ Р10), канал — не чужая Стена. Псевдонимы — g (groups) и sc (channels)
// выборки ленты.
const linkSourceOpen = `(p.ref_container_id IS NULL
		        OR (p.ref_kind = 'group'   AND g.deleted_at  IS NULL AND NOT g.hidden  AND g.kind = 'public')
		        OR (p.ref_kind = 'channel' AND sc.deleted_at IS NULL AND NOT sc.hidden
		            AND NOT EXISTS (SELECT 1 FROM user_feeds lw WHERE lw.channel_id = sc.channel_id)))`

// LinkSourceOpen — можно ли сохранять записи этой сущности ссылкой: то же правило, что при выдаче.
func LinkSourceOpen(ctx context.Context, s *Store, kind, id string) (bool, error) {
	q := `SELECT EXISTS (SELECT 1 FROM groups g
		WHERE g.group_id = $1 AND g.deleted_at IS NULL AND NOT g.hidden AND g.kind = 'public')`
	if kind == "channel" {
		q = `SELECT EXISTS (SELECT 1 FROM channels sc WHERE sc.channel_id = $1 AND sc.deleted_at IS NULL AND NOT sc.hidden
		       AND NOT EXISTS (SELECT 1 FROM user_feeds lw WHERE lw.channel_id = sc.channel_id))`
	}
	var open bool
	err := s.pool.QueryRow(ctx, q, id).Scan(&open)
	if isBadUUID(err) {
		return false, nil
	}
	return open, err
}
