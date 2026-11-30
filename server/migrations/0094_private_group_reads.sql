-- 0094: «прочитано до последнего» участникам личных (закрытых) групп (ПЛАН-(СЦ) §1.19, 3а; заказчик 2026-11-30).
--
-- С этой выкатки личная группа работает «зашли, забрали», как открытая: число в строке «Социума» — из вершины
-- сервера, а непрочитанное считается от отметки «прочитал до». У личных групп отметок на сервере не было —
-- первая же вершина показала бы всю историю непрочитанной («99+»). Счёт начинается с нуля.
--
-- Только добавляет строки: где отметка уже есть (кто-то открывал группу), она не трогается.
INSERT INTO entity_reads (owner_id, kind, entity_id, read_id)
SELECT m.user_id, 'group', g.group_id,
       COALESCE((SELECT max(gm.message_id) FROM group_messages gm WHERE gm.group_id = g.group_id), 0)
  FROM groups g
  JOIN memberships m ON m.target_type = 'group' AND m.target_id = g.group_id AND m.left_at IS NULL
 WHERE g.kind <> 'public' AND g.deleted_at IS NULL
ON CONFLICT (owner_id, kind, entity_id) DO NOTHING;
