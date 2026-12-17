// Адресованное человеку в группе: ответ на его сообщение и упоминание (ПЛАН-(УО)).
//
// Группа — «зашли, забрали»: тело сообщения телефон сам не получает. Поэтому об ответе и упоминании узнаёт только от
// сервера. Текста сервер при этом не читает: на что ответили — открытое поле reply_to, кого упомянули — называет
// отправитель (group_mentions, 0103).
package store

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
)

// GroupMessageAuthor — автор живого сообщения группы; пусто — нет такого или удалено.
func GroupMessageAuthor(ctx context.Context, s *Store, groupID string, messageID int64) (string, error) {
	var author string
	err := s.pool.QueryRow(ctx, `SELECT sender_id::text FROM group_messages
		WHERE group_id::text = $1 AND message_id = $2 AND NOT deleted`, groupID, messageID).Scan(&author)
	if errors.Is(err, pgx.ErrNoRows) {
		return "", nil
	}
	return author, err
}

// GroupReader — нынешний участник: роль и поимённое разрешение (-1 — нет). Положено ли ему сообщение этого уровня,
// решает API: право — его предмет, а не хранилища.
type GroupReader struct {
	UserID  string
	Role    string
	Granted int16
	// Devices — действующие устройства «зашли, забрали» (`tops`). Прочим тело сообщения уже пришло целиком.
	Devices []string
}

// GroupReadersAmong — кто из перечисленных сейчас участник группы. Вышедшие, исключённые и те, чей срок участия истёк,
// сюда не попадают, как и номера, которые ничьи.
func GroupReadersAmong(ctx context.Context, s *Store, groupID string, users []string) ([]GroupReader, error) {
	if len(users) == 0 {
		return nil, nil
	}
	rows, err := s.pool.Query(ctx, `
		SELECT m.user_id::text, m.role,
		       COALESCE((SELECT max(gr.level) FROM group_level_grants gr
		                  WHERE gr.group_id = m.target_id AND gr.user_id = m.user_id AND gr.state = 'granted'
		                    AND (gr.until_epoch IS NULL OR gr.until_epoch >= to_char(now(), 'YYYY-MM'))), -1)::smallint,
		       ARRAY(SELECT d.device_id::text FROM devices d
		              WHERE d.user_id = m.user_id AND d.revoked_at IS NULL AND d.delivery = 'tops')
		  FROM memberships m
		 WHERE m.target_type = 'group' AND m.target_id::text = $1 AND m.user_id::text = ANY($2) AND m.left_at IS NULL
		   AND (m.until_epoch IS NULL OR m.until_epoch >= to_char(now(), 'YYYY-MM'))`, groupID, users)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []GroupReader
	for rows.Next() {
		var r GroupReader
		if err := rows.Scan(&r.UserID, &r.Role, &r.Granted, &r.Devices); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

// SaveGroupMentions — кого упомянули в сообщении.
func SaveGroupMentions(ctx context.Context, s *Store, messageID int64, users []string) error {
	if len(users) == 0 {
		return nil
	}
	_, err := s.pool.Exec(ctx, `INSERT INTO group_mentions (user_id, message_id)
		SELECT u::uuid, $1 FROM unnest($2::text[]) u ON CONFLICT DO NOTHING`, messageID, users)
	return err
}

// GroupAddressedTo — последние ответы на сообщения человека и его упоминания в группах, где он сейчас состоит, новые
// сверху: строки «Общение → Ответы». Комментарии «Описания» (уровень 0) сюда не входят — они в CommentRepliesTo.
//
// Ответ, в котором человека ещё и упомянули, — одна строка: ответ. Время — когда принял сервер. Уровень — тот,
// что человек и так читает: границы те же, что у истории группы (maxLevelFor и поимённое разрешение).
func GroupAddressedTo(ctx context.Context, s *Store, userID string, limit int) ([]CommentReply, error) {
	if limit <= 0 || limit > 200 {
		limit = 50
	}
	rows, err := s.pool.Query(ctx, `
		WITH mine AS (
		    SELECT m.target_id AS group_id,
		           CASE WHEN m.role <> 'member' THEN 3 ELSE GREATEST(2, COALESCE((
		               SELECT max(gr.level) FROM group_level_grants gr
		                WHERE gr.group_id = m.target_id AND gr.user_id = m.user_id AND gr.state = 'granted'
		                  AND (gr.until_epoch IS NULL OR gr.until_epoch >= to_char(now(), 'YYYY-MM'))), -1)) END AS reach
		      FROM memberships m JOIN groups g ON g.group_id = m.target_id AND g.deleted_at IS NULL
		     WHERE m.target_type = 'group' AND m.user_id::text = $1 AND m.left_at IS NULL
		       AND (m.until_epoch IS NULL OR m.until_epoch >= to_char(now(), 'YYYY-MM'))
		), hit AS (
		    SELECT r.message_id, false AS mention
		      FROM mine
		      JOIN group_messages t ON t.group_id = mine.group_id AND t.sender_id::text = $1
		      JOIN group_messages r ON r.group_id = t.group_id AND r.reply_to = t.message_id
		    UNION ALL
		    SELECT gm.message_id, true FROM group_mentions gm WHERE gm.user_id::text = $1
		)
		SELECT r.group_id::text, r.message_id, COALESCE(r.reply_to, 0), r.sender_id::text,
		       (extract(epoch from r.created_at) * 1000)::bigint, bool_and(hit.mention), left(r.search_text, 200)
		  FROM hit
		  JOIN group_messages r ON r.message_id = hit.message_id
		  JOIN mine ON mine.group_id = r.group_id
		 WHERE NOT r.deleted AND r.edit_of = 0 AND r.level <> 0 AND r.sender_id::text <> $1
		   AND r.level <= mine.reach
		 GROUP BY r.message_id
		 ORDER BY r.message_id DESC LIMIT $2`, userID, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []CommentReply
	for rows.Next() {
		c := CommentReply{Kind: "group"}
		if err := rows.Scan(&c.EntityID, &c.CommentID, &c.ReplyTo, &c.AuthorID, &c.CreatedAtUnixMs, &c.Mention, &c.Text); err != nil {
			return nil, err
		}
		out = append(out, c)
	}
	return out, rows.Err()
}
