-- Короткие постоянные коды ссылок на сущности (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §1.21; заказчик 2026-12-09: «5.1 а, 5.2 а»).
--
-- Ссылка — https://tim-a.ru/e/<код>: адреса сервера в ней нет, домен ссылок постоянный, сервер может переезжать.
-- Код выдаётся при первом «Поделиться» и потом не меняется: переименование сущности его не трогает. Номер сущности —
-- текстом, как его отдают остальные запросы (у всех трёх видов это uuid).
CREATE TABLE IF NOT EXISTS entity_links (
    code       TEXT        PRIMARY KEY,
    kind       TEXT        NOT NULL CHECK (kind IN ('group', 'channel', 'community')),
    entity_id  TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (kind, entity_id)
);
