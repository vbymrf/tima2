-- 0104: Стена — доступ у всей Стены, читательская подписка, запреты, события (ПЛАН-(ОЛ)-ЛЕНТ ОЛ10–ОЛ11).
--
-- СТЕНА — ЭТО ПРЕЖНЯЯ ЛЕНТА ЧЕЛОВЕКА (0036): канал, который ищут по человеку. Новой подсистемы нет —
-- добавляется доступ ко всей Стене, вторая сущность доступа (подписчик) и записи-события.
--
-- ДОСТУП — У ВСЕЙ СТЕНЫ, А НЕ У ЗАПИСИ (заказчик 2026-12-31): «Показывать» — никому (0), друзьям (1,
-- по умолчанию), друзьям и подписчикам (2). Прежде посторонний видел записи «всем»; теперь не видит
-- ничего — «если не разрешил — только друзьям».
ALTER TABLE user_feeds ADD COLUMN IF NOT EXISTS show_to SMALLINT NOT NULL DEFAULT 1;
ALTER TABLE user_feeds DROP CONSTRAINT IF EXISTS chk_user_feeds_show_to;
ALTER TABLE user_feeds ADD CONSTRAINT chk_user_feeds_show_to CHECK (show_to BETWEEN 0 AND 2);

-- ОБСУЖДЕНИЕ СТЕНЫ ПО УМОЛЧАНИЮ ВЫКЛЮЧЕНО (заказчик 2026-12-31: «по умолчанию все выключено»). Новые
-- Стены заводятся выключенными в коде (EnsureFeed); уже заведённые выключаются здесь, при выкатке.
UPDATE channels SET comments_enabled = FALSE
 WHERE comments_enabled AND channel_id IN (SELECT channel_id FROM user_feeds);

-- ПОДПИСЧИК — ВТОРАЯ СУЩНОСТЬ ДОСТУПА (Р5). Друзья остаются подписчиками канала Стены (0040): их
-- ставит владелец. Читательская подписка — отдельной таблицей: смешать два отношения в одной значило
-- бы снова держать одно знание двумя способами. `seen` — владелец посмотрел (число новых, Р13).
CREATE TABLE IF NOT EXISTS wall_followers (
    owner_id    UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    follower_id UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    seen        BOOLEAN     NOT NULL DEFAULT FALSE,
    PRIMARY KEY (owner_id, follower_id)
);
CREATE INDEX IF NOT EXISTS idx_wall_followers_follower ON wall_followers (follower_id);

-- «ЗАПРЕТИТЬ» (Р12): запрещённый не подписывается снова. Только про подписку на Стену; блокировка
-- человека — в книге (Л3).
CREATE TABLE IF NOT EXISTS wall_bans (
    owner_id   UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    banned_id  UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (owner_id, banned_id)
);

-- СОБЫТИЕ «ВСТУПИЛ / СОЗДАЛ ГРУППУ» (ОЛ11): запись Стены без текста, со ссылкой на группу. Пишет
-- сервер в момент события, если человек сам сказал «рассказать». Отбрасывается при выдаче, когда
-- человек больше не в группе или группа удалена либо стала секретной.
ALTER TABLE channel_posts ADD COLUMN IF NOT EXISTS event_kind     TEXT;
ALTER TABLE channel_posts ADD COLUMN IF NOT EXISTS event_group_id UUID;
ALTER TABLE channel_posts DROP CONSTRAINT IF EXISTS chk_cp_event;
ALTER TABLE channel_posts ADD CONSTRAINT chk_cp_event CHECK (
    (event_kind IS NULL AND event_group_id IS NULL)
    OR (event_kind IN ('joined', 'created') AND event_group_id IS NOT NULL)
);

-- «Попроситься» помнит выключатель «Рассказать на Стене»: событие пишется, когда просьбу примут.
ALTER TABLE group_join_requests ADD COLUMN IF NOT EXISTS announce BOOLEAN NOT NULL DEFAULT FALSE;
