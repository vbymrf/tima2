package store

// «Новое в канале» один раз у канала (ПЛАН-(ДС) §5; миграция 0106).

import "context"

// DeliveryTops и DeliveryChannels — что умеет устройство: строка «новое до №N» вместо тела; сверх того — сигнал канала,
// общий для всех подписчиков. Пусто — ни того ни другого.
const (
	DeliveryTops     = "tops"
	DeliveryChannels = "channels"
)

// RaiseChannelTop — в канале новая запись: номер и время, один раз на всех. Номер только растёт.
func RaiseChannelTop(ctx context.Context, s *Store, channelID string, postID, atMs int64) error {
	_, err := s.pool.Exec(ctx, `
		UPDATE channels SET top_id = $2, top_at_ms = $3 WHERE channel_id = $1 AND top_id < $2`, channelID, postID, atMs)
	return err
}

// ChannelRowOwners — кому о записи канала положена личная строка: подписчики, у которых есть устройство, не умеющее
// сигнал канала. Запись «по разрешению» видит только команда — ей строка в любом случае: общий номер о ней молчит.
func ChannelRowOwners(ctx context.Context, s *Store, channelID string, level int16, authorID string) ([]string, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT DISTINCT x.user_id::text FROM (`+channelReach("$1::uuid")+`) x
		 WHERE x.lvl >= $2 AND x.role <> '' AND x.user_id::text <> $3
		   AND ($2 > 2 OR EXISTS (SELECT 1 FROM devices d
		        WHERE d.user_id = x.user_id AND d.revoked_at IS NULL AND d.delivery <> 'channels'))`,
		channelID, needFor(level), authorID)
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

// SignalChannels — каналы, о новом в которых говорить этому устройству: свои, без Стен и без отключённых. Устройство так не
// умеет — ни одного.
func SignalChannels(ctx context.Context, s *Store, deviceID string) ([]string, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT cs.channel_id::text FROM devices d
		  JOIN channel_subscriptions cs ON cs.subscriber_id = d.user_id
		  JOIN channels c ON c.channel_id = cs.channel_id AND c.deleted_at IS NULL
		 WHERE d.device_id = $1 AND d.delivery = 'channels' AND d.revoked_at IS NULL
		   AND NOT EXISTS (SELECT 1 FROM user_feeds f WHERE f.channel_id = cs.channel_id)
		   AND NOT EXISTS (SELECT 1 FROM notify_settings n
		        WHERE n.owner_id = d.user_id AND n.kind = 'channel' AND n.entity_id = cs.channel_id AND n.off)`, deviceID)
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

// channelUnread — непрочитанного в канале [channel] у человека $1 после записи [read] (выражения SQL), не больше 100.
// Только то, что ему открыто.
func channelUnread(channel, read string) string {
	return `(SELECT count(*) FROM (SELECT 1 FROM channel_posts p
		              WHERE p.channel_id = ` + channel + ` AND p.post_id > ` + read + `
		                AND NOT p.deleted AND p.author_id <> $1
		                AND p.parent_post_id IS NULL AND NOT p.only_continuation AND p.level <> 0
		                AND p.level <= ` + levelFor(channelReach(channel), "$1::uuid") + `
		                AND p.created_at >= COALESCE((SELECT s.created_at FROM channel_subscriptions s
		                      WHERE s.channel_id = ` + channel + ` AND s.subscriber_id = $1), '-infinity'::timestamptz)
		              LIMIT 100) x)`
}

// channelStateRows — строки «новое в канале» по номеру самого канала, вид `top`. Устройству, которое слушает каналы
// (devices.delivery), — те, что дочитаны на другом своём устройстве; с $4 (подключился) — все его каналы.
var channelStateRows = `
		SELECT 'top', CASE WHEN r.rev > $2 THEN r.rev ELSE 0 END, c.channel_id::text, '', 0, 0, 0, false, 0, 'channel',
		       GREATEST(c.top_id, COALESCE(t.top_id, 0)), GREATEST(c.top_at_ms, COALESCE(t.top_at_ms, 0)),
		       ` + channelUnread("c.channel_id", "COALESCE(r.read_id, 0)") + `, false,
		       COALESCE((SELECT left(p.text, 120) FROM channel_posts p
		              WHERE p.channel_id = c.channel_id AND p.post_id = c.top_id AND NOT p.deleted), '')
		  FROM channel_subscriptions cs
		  JOIN channels c ON c.channel_id = cs.channel_id AND c.deleted_at IS NULL AND c.top_id > 0
		  LEFT JOIN entity_reads r ON r.owner_id = $1 AND r.kind = 'channel' AND r.entity_id = c.channel_id
		  LEFT JOIN entity_tops t ON t.owner_id = $1 AND t.kind = 'channel' AND t.entity_id = c.channel_id
		 WHERE cs.subscriber_id = $1
		   AND NOT EXISTS (SELECT 1 FROM user_feeds f WHERE f.channel_id = c.channel_id)
		   AND ($4 OR (r.rev > $2
		        AND EXISTS (SELECT 1 FROM devices d WHERE d.device_id::text = $3 AND d.delivery = 'channels')))`
