package store

// Стена (ПЛАН-(ОЛ)-ЛЕНТ ОЛ10–ОЛ12): доступ у всей Стены, читательская подписка, запреты, события и
// лента друзей. Сама Стена — прежняя лента человека (user_feeds, канал); здесь — то, что к ней
// добавилось 2026-12-31.

import (
	"context"
	"errors"
	"time"

	"github.com/jackc/pgx/v5"
)

// Положения «Показывать» (user_feeds.show_to): кому видна вся Стена.
const (
	WallShowNobody      int16 = 0
	WallShowFriends     int16 = 1
	WallShowSubscribers int16 = 2
)

// ErrWallClosed — Стена не принимает подписчиков: «Показывать» не «друзьям и подписчикам».
var ErrWallClosed = errors.New("стена не принимает подписчиков")

// ErrWallBanned — владелец запретил этому человеку подписываться (Р12).
var ErrWallBanned = errors.New("подписка запрещена владельцем")

// WallSettings — лист Стены владельца.
type WallSettings struct {
	ChannelID       string
	ShowTo          int16
	CommentsEnabled bool
	Followers       int
	FollowersNew    int
}

// WallSettingsOf — настройки своей Стены. Стену заводит вызывающий (EnsureFeed).
func WallSettingsOf(ctx context.Context, s *Store, ownerID string) (WallSettings, error) {
	var w WallSettings
	err := s.pool.QueryRow(ctx, `
		SELECT uf.channel_id, uf.show_to, c.comments_enabled,
		       (SELECT count(*) FROM wall_followers f WHERE f.owner_id = uf.user_id),
		       (SELECT count(*) FROM wall_followers f WHERE f.owner_id = uf.user_id AND NOT f.seen)
		  FROM user_feeds uf JOIN channels c ON c.channel_id = uf.channel_id
		 WHERE uf.user_id = $1`, ownerID).Scan(&w.ChannelID, &w.ShowTo, &w.CommentsEnabled, &w.Followers, &w.FollowersNew)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return w, ErrNoFeed
	}
	return w, err
}

// SetWallShowTo — «Показывать»: никому, друзьям, друзьям и подписчикам. Подписчики при сужении
// остаются в списке и Стену не видят, пока подписку не включат снова (Р4) — поэтому здесь ничего
// не удаляется.
func SetWallShowTo(ctx context.Context, s *Store, ownerID string, showTo int16) error {
	if showTo < WallShowNobody || showTo > WallShowSubscribers {
		return errors.New("show_to вне 0…2")
	}
	ct, err := s.pool.Exec(ctx, `UPDATE user_feeds SET show_to = $2 WHERE user_id = $1`, ownerID, showTo)
	if err != nil {
		return err
	}
	if ct.RowsAffected() == 0 {
		return ErrNoFeed
	}
	return nil
}

// SetWallComments — выключатель обсуждения всей Стены (тот же, что у канала: Стена и есть канал).
func SetWallComments(ctx context.Context, s *Store, ownerID string, enabled bool) error {
	ct, err := s.pool.Exec(ctx, `
		UPDATE channels SET comments_enabled = $2
		 WHERE channel_id = (SELECT channel_id FROM user_feeds WHERE user_id = $1)`, ownerID, enabled)
	if err != nil {
		return err
	}
	if ct.RowsAffected() == 0 {
		return ErrNoFeed
	}
	return nil
}

// WallAccess — что смотрящему видно на чужой Стене.
type WallAccess struct {
	ChannelID string
	ShowTo    int16
	// Friend — владелец добавил смотрящего: он подписчик канала Стены (0040).
	Friend bool
	// Following — смотрящий подписан на Стену сам (wall_followers).
	Following bool
	// Banned — владелец запретил ему подписываться.
	Banned bool
	// Followers — число подписчиков; видно всем (Р14).
	Followers int
	// MaxLevel — до какого круга записей ему видно; -1 — ничего.
	MaxLevel int16
}

// WallAccessFor — доступ смотрящего к Стене владельца. Друг видит до «своим» (2), подписчик — до
// «всем» (1), и только пока «Показывать» его пускает; остальным — ничего.
func WallAccessFor(ctx context.Context, s *Store, ownerID, viewerID string) (WallAccess, error) {
	var a WallAccess
	err := s.pool.QueryRow(ctx, `
		SELECT uf.channel_id, uf.show_to,
		       EXISTS (SELECT 1 FROM channel_subscriptions cs
		                WHERE cs.channel_id = uf.channel_id AND cs.subscriber_id::text = $2::text),
		       EXISTS (SELECT 1 FROM wall_followers f
		                WHERE f.owner_id = uf.user_id AND f.follower_id::text = $2::text),
		       EXISTS (SELECT 1 FROM wall_bans b
		                WHERE b.owner_id = uf.user_id AND b.banned_id::text = $2::text),
		       (SELECT count(*) FROM wall_followers f WHERE f.owner_id = uf.user_id)
		  FROM user_feeds uf WHERE uf.user_id = $1`, ownerID, viewerID).
		Scan(&a.ChannelID, &a.ShowTo, &a.Friend, &a.Following, &a.Banned, &a.Followers)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return a, ErrNoFeed
	}
	if err != nil {
		return a, err
	}
	a.MaxLevel = -1
	switch {
	case a.ShowTo >= WallShowFriends && a.Friend:
		a.MaxLevel = 2
	case a.ShowTo == WallShowSubscribers && a.Following && !a.Banned:
		a.MaxLevel = 1
	}
	return a, nil
}

// FollowWall — подписаться на чужую Стену. Только когда владелец разрешил («друзьям и подписчикам»)
// и не запретил этому человеку. Повтор — не ошибка.
func FollowWall(ctx context.Context, s *Store, ownerID, followerID string) error {
	var showTo int16
	var banned bool
	err := s.pool.QueryRow(ctx, `
		SELECT uf.show_to,
		       EXISTS (SELECT 1 FROM wall_bans b WHERE b.owner_id = uf.user_id AND b.banned_id = $2)
		  FROM user_feeds uf WHERE uf.user_id = $1`, ownerID, followerID).Scan(&showTo, &banned)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return ErrNoFeed
	}
	if err != nil {
		return err
	}
	if banned {
		return ErrWallBanned
	}
	if showTo != WallShowSubscribers {
		return ErrWallClosed
	}
	_, err = s.pool.Exec(ctx, `
		INSERT INTO wall_followers (owner_id, follower_id) VALUES ($1, $2)
		ON CONFLICT DO NOTHING`, ownerID, followerID)
	if isForeignKey(err) {
		return ErrUserUnknown
	}
	return err
}

// UnfollowWall — отписаться. Что уже пришло на устройство — остаётся там (ОЛ, §3.6).
func UnfollowWall(ctx context.Context, s *Store, ownerID, followerID string) error {
	_, err := s.pool.Exec(ctx, `DELETE FROM wall_followers WHERE owner_id = $1 AND follower_id = $2`, ownerID, followerID)
	if isBadUUID(err) {
		return nil
	}
	return err
}

// WallFollower — строка списка подписчиков владельца.
type WallFollower struct {
	UserID string
	Since  time.Time
	New    bool
}

// WallFollowers — свои подписчики, новые сверху.
func WallFollowers(ctx context.Context, s *Store, ownerID string) ([]WallFollower, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT follower_id::text, created_at, NOT seen
		  FROM wall_followers WHERE owner_id = $1
		 ORDER BY seen, created_at DESC`, ownerID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []WallFollower
	for rows.Next() {
		var f WallFollower
		if err := rows.Scan(&f.UserID, &f.Since, &f.New); err != nil {
			return nil, err
		}
		out = append(out, f)
	}
	return out, rows.Err()
}

// MarkWallFollowersSeen — владелец посмотрел список: новых больше нет (Р13).
func MarkWallFollowersSeen(ctx context.Context, s *Store, ownerID string) error {
	_, err := s.pool.Exec(ctx, `UPDATE wall_followers SET seen = TRUE WHERE owner_id = $1 AND NOT seen`, ownerID)
	return err
}

// RemoveWallFollower — «Убрать» (сможет подписаться снова) или «Запретить» (ban: не сможет).
func RemoveWallFollower(ctx context.Context, s *Store, ownerID, followerID string, ban bool) error {
	tx, err := s.pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx) //nolint:errcheck — no-op после Commit
	if _, err := tx.Exec(ctx, `DELETE FROM wall_followers WHERE owner_id = $1 AND follower_id = $2`, ownerID, followerID); err != nil {
		if isBadUUID(err) {
			return ErrUserUnknown
		}
		return err
	}
	if ban {
		if _, err := tx.Exec(ctx, `
			INSERT INTO wall_bans (owner_id, banned_id) VALUES ($1, $2) ON CONFLICT DO NOTHING`,
			ownerID, followerID); err != nil {
			if isForeignKey(err) {
				return ErrUserUnknown
			}
			return err
		}
	}
	return tx.Commit(ctx)
}

// UnbanWallFollower — снять запрет.
func UnbanWallFollower(ctx context.Context, s *Store, ownerID, userID string) error {
	_, err := s.pool.Exec(ctx, `DELETE FROM wall_bans WHERE owner_id = $1 AND banned_id = $2`, ownerID, userID)
	if isBadUUID(err) {
		return nil
	}
	return err
}

// WallFollowing — на чью Стену подписан смотрящий («Подписки» → «Люди»).
type WallFollowing struct {
	OwnerID string
	Since   time.Time
}

// WallFollowingOf — свои подписки на Стены людей.
func WallFollowingOf(ctx context.Context, s *Store, followerID string) ([]WallFollowing, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT owner_id::text, created_at FROM wall_followers
		 WHERE follower_id = $1 ORDER BY created_at`, followerID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []WallFollowing
	for rows.Next() {
		var f WallFollowing
		if err := rows.Scan(&f.OwnerID, &f.Since); err != nil {
			return nil, err
		}
		out = append(out, f)
	}
	return out, rows.Err()
}

// WallFriend — мой друг («Подписки» → «Друзья») и взаимно ли: добавил ли он меня.
type WallFriend struct {
	UserID string
	Mutual bool
}

// WallFriendsOf — мои друзья: кому открыта моя Стена (подписчики её канала, 0040), с признаком
// взаимности. Мой список и только мой: чужой не отдаётся никому (Д1б).
func WallFriendsOf(ctx context.Context, s *Store, ownerID string) ([]WallFriend, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT cs.subscriber_id::text,
		       EXISTS (SELECT 1 FROM user_feeds theirs
		                 JOIN channel_subscriptions back
		                   ON back.channel_id = theirs.channel_id AND back.subscriber_id = uf.user_id
		                WHERE theirs.user_id = cs.subscriber_id)
		  FROM user_feeds uf
		  JOIN channel_subscriptions cs ON cs.channel_id = uf.channel_id AND cs.subscriber_id <> uf.user_id
		 WHERE uf.user_id = $1
		 ORDER BY cs.created_at`, ownerID)
	if err != nil {
		if isBadUUID(err) {
			return nil, nil
		}
		return nil, err
	}
	defer rows.Close()
	var out []WallFriend
	for rows.Next() {
		var f WallFriend
		if err := rows.Scan(&f.UserID, &f.Mutual); err != nil {
			return nil, err
		}
		out = append(out, f)
	}
	return out, rows.Err()
}

// PostWallEvent — событие «вступил / создал группу» на Стене человека (ОЛ11). Секретная группа
// события не даёт; о личной — только друзьям (Р3): круг записи 2 «своим», подписчик видит до 1.
// Одно событие на группу и вид: второе вступление после выхода прежнюю запись оживляет, а не
// множит.
func PostWallEvent(ctx context.Context, s *Store, userID, groupID, kind string) error {
	if kind != "joined" && kind != "created" {
		return errors.New("событие — joined или created")
	}
	var groupKind string
	var hidden bool
	err := s.pool.QueryRow(ctx, `
		SELECT kind, hidden FROM groups WHERE group_id = $1 AND deleted_at IS NULL`, groupID).Scan(&groupKind, &hidden)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return ErrGroupNotFound
	}
	if err != nil {
		return err
	}
	if hidden {
		return nil
	}
	channelID, err := s.EnsureFeed(ctx, userID, "Лента")
	if err != nil {
		return err
	}
	level := int16(1)
	if groupKind == "private" {
		level = 2
	}
	// Время — часами базы, как у вступления: по нему feedLive отличает нынешнее вступление от прежнего.
	const dbNow = `floor(extract(epoch FROM clock_timestamp()) * 1000)::bigint`
	ct, err := s.pool.Exec(ctx, `
		UPDATE channel_posts SET deleted = FALSE, created_at_unix_ms = `+dbNow+`, level = $4
		 WHERE channel_id = $1 AND event_kind = $3 AND event_group_id = $2`,
		channelID, groupID, kind, level)
	if err != nil {
		return err
	}
	if ct.RowsAffected() > 0 {
		return nil
	}
	_, err = s.pool.Exec(ctx, `
		INSERT INTO channel_posts (channel_id, author_id, text, nodes, level, created_at_unix_ms, event_kind, event_group_id)
		VALUES ($1, $2, '', '{}', $3, `+dbNow+`, $4, $5)`,
		channelID, userID, level, kind, groupID)
	return err
}

// ListFriendsFeed — лента друзей (ОЛ12): записи Стен тех, кто добавил меня (до «своим»), и тех, на
// кого я подписан (до «всем»), пока их «Показывать» пускает. Одна запись с двух путей — с
// большим кругом. Порциями: before — старше (по убыванию), after — новее (по возрастанию, для
// догрузки базы устройства). Номер записи — общая последовательность таблицы, поэтому порядок
// по нему и есть порядок добавления.
func ListFriendsFeed(ctx context.Context, s *Store, viewerID string, before, after uint64, limit int) ([]FeedItem, error) {
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	order, cmp, cursor := "DESC", "<", before
	if after > 0 {
		order, cmp, cursor = "ASC", ">", after
	} else if before == 0 {
		cursor = ^uint64(0) >> 1
	}
	q := `WITH reach AS (
		SELECT uf.channel_id, uf.user_id AS owner_id, 2::smallint AS lvl, 'friend' AS via
		  FROM user_feeds uf
		  JOIN channel_subscriptions cs ON cs.channel_id = uf.channel_id AND cs.subscriber_id::text = $1::text
		 WHERE uf.user_id::text <> $1::text AND uf.show_to >= 1
		UNION ALL
		SELECT uf.channel_id, uf.user_id, 1::smallint, 'follow'
		  FROM user_feeds uf
		  JOIN wall_followers f ON f.owner_id = uf.user_id AND f.follower_id::text = $1::text
		 WHERE uf.show_to = 2
		   AND NOT EXISTS (SELECT 1 FROM wall_bans b WHERE b.owner_id = uf.user_id AND b.banned_id::text = $1::text)
	), walls AS (
		SELECT DISTINCT ON (channel_id) channel_id, owner_id, lvl, via
		  FROM reach ORDER BY channel_id, lvl DESC
	)` + feedSelect("$1", "w.owner_id::text", "w.via") + `
		  JOIN walls w ON w.channel_id = p.channel_id
		 WHERE p.post_id ` + cmp + ` $2
		   AND (p.level <= w.lvl OR fg.user_id IS NOT NULL)
		   AND ` + feedLive + `
		   AND ` + feedAvailable + `
		 ORDER BY p.post_id ` + order + `
		 LIMIT $3`
	rows, err := s.pool.Query(ctx, q, viewerID, cursor, limit)
	if err != nil {
		return nil, err
	}
	return scanFeed(rows)
}

// FriendsFeedNewCount — сколько записей в ленте друзей новее after (число на «Друзьях», 11а).
func FriendsFeedNewCount(ctx context.Context, s *Store, viewerID string, after uint64) (int, error) {
	items, err := ListFriendsFeed(ctx, s, viewerID, 0, after, 100)
	return len(items), err
}

// SetJoinAnnounce — запомнить у просьбы о вступлении выключатель «Рассказать на Стене» (ОЛ15):
// событие пишется, когда просьбу примут.
func SetJoinAnnounce(ctx context.Context, s *Store, groupID, userID string, announce bool) error {
	_, err := s.pool.Exec(ctx, `
		UPDATE group_join_requests SET announce = $3 WHERE group_id = $1 AND user_id = $2`,
		groupID, userID, announce)
	return err
}

// JoinAnnounce — сказал ли просивший «рассказать».
func JoinAnnounce(ctx context.Context, s *Store, groupID, userID string) (bool, error) {
	var announce bool
	err := s.pool.QueryRow(ctx, `
		SELECT announce FROM group_join_requests WHERE group_id = $1 AND user_id = $2`,
		groupID, userID).Scan(&announce)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return false, nil
	}
	return announce, err
}
