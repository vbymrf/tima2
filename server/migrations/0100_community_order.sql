-- Авторский порядок состава сообщества (doc_mig/ПЛАН-(СП)-СООБЩЕСТВА-ПАПКИ.md; заказчик 2026-12-10: «Само сообщество — это
-- папка, в которой сущности лежат автором в порядке, что он их положил»). Место элемента в папке: 1, 2, 3…; 0 — до
-- этой миграции (такие идут первыми в прежнем порядке — по виду и названию). Только добавляет — данных не трогает.
ALTER TABLE groups   ADD COLUMN IF NOT EXISTS community_pos INTEGER NOT NULL DEFAULT 0;
ALTER TABLE channels ADD COLUMN IF NOT EXISTS community_pos INTEGER NOT NULL DEFAULT 0;
