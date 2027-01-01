// Число участников и подписчиков сущности (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §4б п. 9, СЦ4): шапка страницы. Отдельной
// функцией: у `*Store` бюджет методов (architecture_test).
package store

import "context"

// EntityCounts — номер → число для смотрящего: у группы участники (не вышедшие), у канала подписчики, у сообщества — сумма
// по его сущностям, которые смотрящий видит (ПЛАН-(ДС) §7.1). Секретной, которой он не видит, в ответе нет: число выдало бы
// её.
func EntityCounts(ctx context.Context, s *Store, kind string, ids []string, viewerID string) (map[string]int, error) {
	out := map[string]int{}
	if len(ids) == 0 {
		return out, nil
	}
	number := `(SELECT count(*) FROM memberships pm
	             WHERE pm.target_type = 'group' AND pm.target_id = e.group_id AND pm.left_at IS NULL)`
	_, table, key, _ := reachOf(kind, "")
	reach, _, _, _ := reachOf(kind, "e."+key)
	switch kind {
	case "channel":
		number = `(SELECT count(*) FROM channel_subscriptions ps WHERE ps.channel_id = e.channel_id)`
	case "community":
		number = communityPeopleCount("e.community_id", "$2::uuid")
	}
	rows, err := s.pool.Query(ctx, `SELECT e.`+key+`::text, `+number+` FROM `+table+` e
		WHERE e.`+key+`::text = ANY($1) AND e.deleted_at IS NULL
		  AND (NOT e.hidden OR `+levelFor(reach, "$2::uuid")+` >= 0)`, ids, viewerID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	for rows.Next() {
		var id string
		var n int
		if err := rows.Scan(&id, &n); err != nil {
			return nil, err
		}
		out[id] = n
	}
	return out, rows.Err()
}
