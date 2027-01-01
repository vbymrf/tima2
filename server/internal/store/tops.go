// «Зашли, забрали» и уведомления по настройке на сервере (ПЛАН-(ОУ)-ОПТИМИЗАЦИИ-УВЕДОМЛЕНИЙ;
// миграция 0073). Строки — в ленте состояний 0072.
package store

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
)

// RaisedTop — вершина сущности поднялась у человека: номер его ленты и отключены ли у него
// уведомления этой сущности (тогда сигнал не шлётся — решение 6).
type RaisedTop struct {
	OwnerID string
	Rev     int64
	Off     bool
}

// RaiseTops — новое сообщение или пост в сущности «зашли, забрали»: вершина у каждого из
// owners одним запросом. Вершина только растёт.
//
// СТЕНА ЧЕЛОВЕКА ВЕРШИНЫ НЕ ПОДНИМАЕТ (заказчик 2027-01-01): внутри она канал, но «новое в канале»
// о ней открыть негде — в «Каталоге» Стен нет, и число на «Социуме» не снималось никогда. Новое на
// Стенах показывает вкладка «Друзья» своим запросом (`/users/me/feed/friends?count=1`).
func (s *Store) RaiseTops(ctx context.Context, kind, entityID string, owners []string, topID, topAtMs int64) ([]RaisedTop, error) {
	if len(owners) == 0 {
		return nil, nil
	}
	rows, err := s.pool.Query(ctx, `
		WITH top AS (
			INSERT INTO state_tops (user_id, rev)
			SELECT o, 1 FROM unnest($3::uuid[]) AS o
			 WHERE $1 <> 'channel' OR NOT EXISTS (SELECT 1 FROM user_feeds f WHERE f.channel_id = $2::uuid)
			ON CONFLICT (user_id) DO UPDATE SET rev = state_tops.rev + 1
			RETURNING user_id, rev
		), up AS (
			INSERT INTO entity_tops (owner_id, kind, entity_id, top_id, top_at_ms, rev)
			SELECT user_id, $1, $2, $4, $5, rev FROM top
			ON CONFLICT (owner_id, kind, entity_id) DO UPDATE SET
				top_id = GREATEST(entity_tops.top_id, EXCLUDED.top_id),
				top_at_ms = GREATEST(entity_tops.top_at_ms, EXCLUDED.top_at_ms),
				rev = EXCLUDED.rev, updated_at = now()
			RETURNING owner_id, rev
		)
		SELECT up.owner_id::text, up.rev, COALESCE(n.off, false)
		  FROM up LEFT JOIN notify_settings n
		    ON n.owner_id = up.owner_id AND n.kind = $1 AND n.entity_id = $2`,
		kind, entityID, owners, topID, topAtMs)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []RaisedTop
	for rows.Next() {
		var r RaisedTop
		if err := rows.Scan(&r.OwnerID, &r.Rev, &r.Off); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

// SetEntityRead — человек дочитал сущность до readID (только вверх). Вершина получает новый
// номер ленты — число непрочитанного на других устройствах пересчитается. 0 — говорить не о чем: вершины нет или дочитано и
// так не меньше.
func (s *Store) SetEntityRead(ctx context.Context, ownerID, kind, entityID string, readID int64) (int64, error) {
	var rev int64
	err := s.pool.QueryRow(ctx, `
		WITH grown AS (
			SELECT $1::uuid AS owner WHERE NOT EXISTS (SELECT 1 FROM entity_reads r
			  WHERE r.owner_id = $1 AND r.kind = $2 AND r.entity_id = $3 AND r.read_id >= $4)
		), top AS (
			INSERT INTO state_tops (user_id, rev) SELECT owner, 1 FROM grown
			ON CONFLICT (user_id) DO UPDATE SET rev = state_tops.rev + 1
			RETURNING rev
		), seen AS (
			INSERT INTO entity_reads (owner_id, kind, entity_id, read_id, rev) SELECT $1, $2, $3, $4, rev FROM top
			ON CONFLICT (owner_id, kind, entity_id) DO UPDATE
			   SET read_id = GREATEST(entity_reads.read_id, EXCLUDED.read_id), rev = EXCLUDED.rev
		), marked AS (
			UPDATE entity_tops t SET rev = top.rev, updated_at = now() FROM top
			 WHERE t.owner_id = $1 AND t.kind = $2 AND t.entity_id = $3
			RETURNING t.rev
		)
		SELECT rev FROM top WHERE $2 = 'channel' OR EXISTS (SELECT 1 FROM marked)`,
		ownerID, kind, entityID, readID).Scan(&rev)
	if errors.Is(err, pgx.ErrNoRows) || isBadUUID(err) {
		return 0, nil
	}
	return rev, err
}

// SetNotify — «Отключить уведомления» у сущности (off) или включить обратно.
func (s *Store) SetNotify(ctx context.Context, ownerID, kind, entityID string, off bool) (int64, error) {
	var rev int64
	err := s.pool.QueryRow(ctx, bumpState+`
		INSERT INTO notify_settings (owner_id, kind, entity_id, off, rev)
		SELECT $1, $2, $3, $4, rev FROM top
		ON CONFLICT (owner_id, kind, entity_id) DO UPDATE SET off = EXCLUDED.off, rev = EXCLUDED.rev, updated_at = now()
		RETURNING rev`, ownerID, kind, entityID, off).Scan(&rev)
	return rev, err
}

// SetDeviceDelivery — способ доставки, заявленный устройством: пусто, «tops» или «channels» (всё, что «tops», и сигнал
// канала — channel_signals.go).
func (s *Store) SetDeviceDelivery(ctx context.Context, deviceID, mode string) error {
	_, err := s.pool.Exec(ctx, `UPDATE devices SET delivery = $2 WHERE device_id = $1`, deviceID, mode)
	return err
}
