-- Имя сущности для ссылки (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §1.21; заказчик 2026-12-09: «Нужно создать возможность задавать
-- имя — т.е. имя от 15 символов как ник — при создании сущности»).
--
-- Ссылка — https://tim-a.ru/e/<имя>, рядом с постоянным кодом из 8 знаков (0097). Имя — как ник человека: латиница,
-- цифры, подчёркивание; короче 15 — в резерве, длиннее 32 — нет. Занятость — без учёта регистра, хранится как введено.
-- Задаётся владельцем один раз (при создании); коды имени не мешают — они короче.
CREATE TABLE IF NOT EXISTS entity_names (
    name       TEXT        NOT NULL CHECK (name ~ '^[A-Za-z0-9_]{15,32}$'),
    kind       TEXT        NOT NULL CHECK (kind IN ('group', 'channel', 'community')),
    entity_id  TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (kind, entity_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS entity_names_lower ON entity_names (lower(name));
