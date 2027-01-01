-- 0105: вершины Стен, поднятые до починки, — прочитанными (заказчик 2027-01-01).
--
-- Стена человека — внутри канал (0036), и запись на ней поднимала подписчикам «новое в канале». В
-- «Каталоге» Стен нет, открыть и снять нечем: у получившего «Социум» показывал число навсегда.
-- Новых таких вершин сервер больше не заводит (store.RaiseTops); уже заведённые отмечаются
-- прочитанными здесь и получают новый номер ленты состояний — установленные клиенты увидят «непрочитанного
-- нет» и снимут уведомление сами.
--
-- Повторный прогон ничего не меняет: непрочитанных вершин Стен больше нет.
WITH walls AS (
    SELECT t.owner_id, t.entity_id, t.top_id
      FROM entity_tops t
      JOIN user_feeds f ON f.channel_id = t.entity_id
      LEFT JOIN entity_reads r ON r.owner_id = t.owner_id AND r.kind = 'channel' AND r.entity_id = t.entity_id
     WHERE t.kind = 'channel' AND t.top_id > COALESCE(r.read_id, 0)
), reads AS (
    INSERT INTO entity_reads (owner_id, kind, entity_id, read_id)
    SELECT owner_id, 'channel', entity_id, top_id FROM walls
    ON CONFLICT (owner_id, kind, entity_id) DO UPDATE SET read_id = GREATEST(entity_reads.read_id, EXCLUDED.read_id)
), revs AS (
    UPDATE state_tops s SET rev = s.rev + 1
     WHERE s.user_id IN (SELECT owner_id FROM walls)
    RETURNING s.user_id, s.rev
)
UPDATE entity_tops t SET rev = revs.rev, updated_at = now()
  FROM revs, walls
 WHERE t.owner_id = revs.user_id AND walls.owner_id = t.owner_id
   AND t.kind = 'channel' AND t.entity_id = walls.entity_id;
