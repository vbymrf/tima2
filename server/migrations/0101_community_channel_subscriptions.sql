-- Подписка на сообщество подписывает на его открытые каналы (doc_mig/ПЛАН-(СП)-СООБЩЕСТВА-ПАПКИ.md; заказчик 2026-12-10:
-- «А2»): строка подписки на канал помнит, через какое сообщество она пришла. NULL — подписался сам. Отписка от
-- сообщества снимает только свои строки; канал, вынутый из сообщества, — тоже. Секретные каналы автоматически не
-- подписываются, забаненные в канале — тоже. Только добавляет: колонку и строки за прежних подписчиков сообществ.
ALTER TABLE channel_subscriptions ADD COLUMN IF NOT EXISTS via_community UUID;

INSERT INTO channel_subscriptions (channel_id, subscriber_id, via_community)
SELECT c.channel_id, cs.subscriber_id, cs.community_id
  FROM community_subscriptions cs
  JOIN channels c ON c.community_id = cs.community_id AND c.deleted_at IS NULL AND c.is_public AND NOT c.hidden
 WHERE NOT EXISTS (SELECT 1 FROM entity_bans b
                    WHERE b.kind = 'channel' AND b.entity_id = c.channel_id AND b.user_id = cs.subscriber_id)
ON CONFLICT DO NOTHING;
