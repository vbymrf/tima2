-- Комментарии: одно вложение и перенос комментариев «Описания» в сообщения (doc_mig/ПЛАН-(КВ)-КОММЕНТАРИЕВ-И-ВЕТОК.md, КВ2).
--
-- КАНАЛ. Комментарий — запись с parent_post_id = корень (ADR-0024). Ответ на комментарий остаётся комментарием того же
-- корня: parent_post_id не меняется, поэтому число комментариев записи само включает ответы (решение 7), а все прежние
-- выборки «комментарии корня» продолжают работать. Вложение одно (решение 5): thread_comment_id — комментарий
-- верхнего уровня, под которым лежит ответ; ответ на ответ ложится туда же. reply_to_post_id — на что ответили
-- (для цитаты): верхний комментарий или другой ответ того же вложения.
ALTER TABLE channel_posts ADD COLUMN IF NOT EXISTS thread_comment_id BIGINT;
ALTER TABLE channel_posts ADD COLUMN IF NOT EXISTS reply_to_post_id  BIGINT;
CREATE INDEX IF NOT EXISTS idx_channel_posts_thread
    ON channel_posts (channel_id, thread_comment_id) WHERE thread_comment_id IS NOT NULL;

-- СООБЩЕСТВО. Комментарий к сообщению «Описания» — сообщение сообщества, у которого контейнер — сообщение (ADR-0024):
-- parent_message_id — корень, thread_comment_id и reply_to_message_id — как у канала. В «Описание» сообщения с
-- родителем не попадают: его выдача и счёт берут только parent_message_id IS NULL. Содержимое — как у сообщения
-- сообщества: узлы и тело открытым (уровень 0 читает каждый, кто видит «Описание»).
ALTER TABLE community_messages ADD COLUMN IF NOT EXISTS parent_message_id   BIGINT;
ALTER TABLE community_messages ADD COLUMN IF NOT EXISTS thread_comment_id   BIGINT;
ALTER TABLE community_messages ADD COLUMN IF NOT EXISTS reply_to_message_id BIGINT;
CREATE INDEX IF NOT EXISTS idx_cm_parent
    ON community_messages (community_id, parent_message_id, message_id) WHERE parent_message_id IS NOT NULL;

-- Перенос прежних комментариев «Описания» сообщества — со старыми вместе (решение 9). Строки в level0_comments
-- остаются: удаление данных — отдельной выкаткой (КВ4), сервер их для сообщества больше не читает.
INSERT INTO community_messages (community_id, author_id, nodes, level, created_at_unix_ms, deleted,
                                parent_message_id, body)
SELECT c.entity_id, c.author_id, CASE WHEN c.text = '' THEN '{}'::text[] ELSE ARRAY[c.text] END, 0,
       c.created_at_unix_ms, c.deleted, c.message_id, c.body
  FROM level0_comments c
 WHERE c.kind = 'community'
   AND EXISTS (SELECT 1 FROM communities m WHERE m.community_id = c.entity_id);

-- ГРУППА. Комментарий к сообщению «Описания» группы — ответ в его ветке (group_messages.thread_root), уровня 0 и
-- подписанный устройством, как любое сообщение группы. Прежние строки level0_comments группы подписи не имеют и в
-- сообщения группы перейти не могут: сервер отдаёт их вместе с ответами ветки, пока таблицу не уберут (КВ4).
