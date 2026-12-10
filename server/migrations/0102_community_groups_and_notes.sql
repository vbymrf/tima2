-- Подписка на сообщество вступает в его группы (doc_mig/ПЛАН-(СП)-СООБЩЕСТВА-ПАПКИ.md, решения 10–11; заказчик 2026-12-10:
-- «Б2б, Б3б, В2а»): публичные — всегда, личные — только у секретного сообщества (подписка на него — по приглашению),
-- секретные — никогда. Участие помнит, через какое сообщество пришло (NULL — само). Запись канала может быть служебной:
-- «внесён в сообщество», «вынут» (system — вид, text — название сообщества). Только добавляет: колонки и участие прежних
-- подписчиков сообществ.
ALTER TABLE memberships   ADD COLUMN IF NOT EXISTS via_community UUID;
ALTER TABLE channel_posts ADD COLUMN IF NOT EXISTS system TEXT;

INSERT INTO memberships (target_type, target_id, user_id, role, via_community)
SELECT 'group', g.group_id, cs.subscriber_id, 'member', cs.community_id
  FROM community_subscriptions cs
  JOIN communities c ON c.community_id = cs.community_id AND c.deleted_at IS NULL
  JOIN groups g ON g.community_id = cs.community_id AND g.deleted_at IS NULL AND NOT g.hidden
               AND (g.kind = 'public' OR c.hidden)
ON CONFLICT DO NOTHING;
