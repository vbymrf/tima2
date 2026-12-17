-- Упоминания в группах (doc_mig/ПЛАН-(УО)-УПОМИНАНИЙ-И-ОТВЕТОВ.md, УО3; заказчик 2026-12-17: «1а, 2а, 3а»).
--
-- Кого упомянули, называет телефон отправителя: текст закрытой группы серверу не виден, да и в открытой он его не читает.
-- Список открытый — «кого», но не «что» (УО-В2). В подпись сообщения он не входит, поэтому получатель сверяет сам: есть ли
-- в тексте его ник.
--
-- Ответы таблицы не требуют: на что ответили, лежит в group_messages.reply_to с 0006. Указатель ниже — под них: «кто
-- ответил на мои сообщения» иначе перебирало бы группу целиком. Только добавляет.
CREATE TABLE IF NOT EXISTS group_mentions (
    user_id    UUID   NOT NULL,
    message_id BIGINT NOT NULL REFERENCES group_messages (message_id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, message_id)
);
CREATE INDEX IF NOT EXISTS idx_group_mentions_message ON group_mentions (message_id);

CREATE INDEX IF NOT EXISTS idx_gm_reply ON group_messages (group_id, reply_to) WHERE reply_to IS NOT NULL;
