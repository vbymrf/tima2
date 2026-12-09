-- Поиск сущностей (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §1.22; заказчик 2026-12-09: «П1 а, П2 а, П3 а, П4 а»): по имени,
-- названию и описанию; «похожее» — куски слов и опечатки. Триграммы pg_trgm (в поставке Postgres, доверенное
-- расширение) и индексы по названию и описанию в нижнем регистре. Только добавляет — данных не трогает.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX IF NOT EXISTS groups_title_trgm      ON groups      USING gin (lower(title) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS channels_title_trgm    ON channels    USING gin (lower(title) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS communities_title_trgm ON communities USING gin (lower(title) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS groups_about_trgm      ON groups      USING gin (lower(COALESCE(description, '')) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS channels_about_trgm    ON channels    USING gin (lower(description) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS communities_about_trgm ON communities USING gin (lower(COALESCE(about, '')) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS entity_names_trgm      ON entity_names USING gin (lower(name) gin_trgm_ops);
