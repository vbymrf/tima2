-- 0106: «новое в канале» — один раз у канала, а не строкой у каждого подписчика (ПЛАН-(ДС) §5, заказчик 2027-01-01: «6б»).
--
-- Номер и время последней записи хранит сам канал; соединение подписчика слушает канал в шине, и запись — это одно
-- обновление и один сигнал при любом числе подписчиков. Личная строка (entity_tops) остаётся у приложений, которые так
-- ещё не умеют, и у команды — о записи «по разрешению».
ALTER TABLE channels ADD COLUMN IF NOT EXISTS top_id BIGINT NOT NULL DEFAULT 0;
ALTER TABLE channels ADD COLUMN IF NOT EXISTS top_at_ms BIGINT NOT NULL DEFAULT 0;

-- «Прочитано» — изменение ленты состояний: своей строки «новое в канале» у человека больше нет, и номер ленты несёт сама
-- отметка. 0 — отметка старше этой миграции.
ALTER TABLE entity_reads ADD COLUMN IF NOT EXISTS rev BIGINT NOT NULL DEFAULT 0;
CREATE INDEX IF NOT EXISTS entity_reads_rev ON entity_reads (owner_id, rev);

-- Последняя запись «всем» или «своим» у заведённых каналов. «Описание» (0) новым не бывает, «по разрешению» (3) — не всем.
UPDATE channels c SET top_id = p.post_id, top_at_ms = p.created_at_unix_ms
  FROM (SELECT DISTINCT ON (channel_id) channel_id, post_id, created_at_unix_ms FROM channel_posts
         WHERE parent_post_id IS NULL AND NOT deleted AND NOT only_continuation AND level IN (1, 2)
         ORDER BY channel_id, post_id DESC) p
 WHERE p.channel_id = c.channel_id AND c.top_id = 0;

-- О ком сервер «нового в канале» ни разу не говорил — тому прежние записи новыми и не станут.
INSERT INTO entity_reads (owner_id, kind, entity_id, read_id)
SELECT s.subscriber_id, 'channel', s.channel_id, c.top_id
  FROM channel_subscriptions s JOIN channels c ON c.channel_id = s.channel_id
 WHERE c.top_id > 0
   AND NOT EXISTS (SELECT 1 FROM entity_tops t
        WHERE t.owner_id = s.subscriber_id AND t.kind = 'channel' AND t.entity_id = s.channel_id)
ON CONFLICT (owner_id, kind, entity_id) DO NOTHING;
