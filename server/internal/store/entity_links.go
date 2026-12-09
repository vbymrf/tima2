// Коды ссылок на сущности (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §1.21; заказчик 2026-12-09). Отдельными функциями, а не
// методами `*Store`: у хранилища бюджет методов (architecture_test).
package store

import (
	"context"
	"crypto/rand"
	"errors"
	"math/big"
	"regexp"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
)

// LinkCodeLength — длина кода: 62^8 ≈ 2·10^14 — перебором не находится, в ссылке короткий.
const LinkCodeLength = 8

const linkAlphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"

// ValidLinkCode — код того вида, что выдаём: 8 знаков из латиницы и цифр. Остальное до хранилища не доходит.
func ValidLinkCode(code string) bool {
	if len(code) != LinkCodeLength {
		return false
	}
	for _, c := range code {
		if !(c >= '0' && c <= '9' || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z') {
			return false
		}
	}
	return true
}

func newLinkCode() (string, error) {
	out := make([]byte, LinkCodeLength)
	max := big.NewInt(int64(len(linkAlphabet)))
	for i := range out {
		n, err := rand.Int(rand.Reader, max)
		if err != nil {
			return "", err
		}
		out[i] = linkAlphabet[n.Int64()]
	}
	return string(out), nil
}

// entityAlive — сущность есть и не удалена.
func entityAlive(ctx context.Context, s *Store, kind, id string) (bool, error) {
	table, key := entityTable(kind)
	var alive bool
	err := s.pool.QueryRow(ctx, `SELECT EXISTS (SELECT 1 FROM `+table+` WHERE `+key+`::text = $1 AND deleted_at IS NULL)`, id).Scan(&alive)
	return alive, err
}

// EntityLinkCode — код ссылки на сущность: выдан — тот же, нет — новый. Нет сущности — ErrEntityNotFound.
func EntityLinkCode(ctx context.Context, s *Store, kind, id string) (string, error) {
	alive, err := entityAlive(ctx, s, kind, id)
	if err != nil {
		return "", err
	}
	if !alive {
		return "", ErrEntityNotFound
	}
	existing := func() (string, error) {
		var code string
		err := s.pool.QueryRow(ctx, `SELECT code FROM entity_links WHERE kind = $1 AND entity_id = $2`, kind, id).Scan(&code)
		return code, err
	}
	if code, err := existing(); err == nil {
		return code, nil
	} else if !errors.Is(err, pgx.ErrNoRows) {
		return "", err
	}
	// Совпадение кода или одновременная выдача той же сущности — ON CONFLICT молчит; тогда перечитываем.
	for range 5 {
		code, err := newLinkCode()
		if err != nil {
			return "", err
		}
		tag, err := s.pool.Exec(ctx, `
			INSERT INTO entity_links (code, kind, entity_id) VALUES ($1, $2, $3) ON CONFLICT DO NOTHING`, code, kind, id)
		if err != nil {
			return "", err
		}
		if tag.RowsAffected() == 1 {
			return code, nil
		}
		if got, err := existing(); err == nil {
			return got, nil
		} else if !errors.Is(err, pgx.ErrNoRows) {
			return "", err
		}
	}
	return "", errors.New("код ссылки не выдан за 5 попыток")
}

// Имя сущности для ссылки (0098; заказчик 2026-12-09: «имя от 15 символов как ник»): тот же набор знаков, что у ника;
// короче 15 — в резерве. С кодом (8 знаков) не путается по длине.
var entityNameRe = regexp.MustCompile(`^[A-Za-z0-9_]{15,32}$`)

// ValidEntityName — годится ли имя: 15–32 знака, латиница, цифры, подчёркивание.
func ValidEntityName(name string) bool { return entityNameRe.MatchString(name) }

var (
	// ErrEntityNameBad — имя не проходит границы.
	ErrEntityNameBad = errors.New("имя сущности не проходит границы")
	// ErrEntityNameTaken — имя занято другой сущностью (без учёта регистра).
	ErrEntityNameTaken = errors.New("имя сущности занято")
	// ErrEntityNameLocked — у сущности имя уже есть: задаётся один раз.
	ErrEntityNameLocked = errors.New("имя сущности уже задано")
)

// SetEntityName — занять имя за сущностью. Один раз; права проверяет вызывающий.
func SetEntityName(ctx context.Context, s *Store, kind, id, name string) error {
	if !ValidEntityName(name) {
		return ErrEntityNameBad
	}
	alive, err := entityAlive(ctx, s, kind, id)
	if err != nil {
		return err
	}
	if !alive {
		return ErrEntityNotFound
	}
	_, err = s.pool.Exec(ctx, `INSERT INTO entity_names (name, kind, entity_id) VALUES ($1, $2, $3)`, name, kind, id)
	var pgErr *pgconn.PgError
	if errors.As(err, &pgErr) && pgErr.Code == "23505" {
		// Два уникальных ключа: своя сущность уже названа — замок; иначе имя чужое.
		if _, has, e := EntityName(ctx, s, kind, id); e == nil && has {
			return ErrEntityNameLocked
		}
		return ErrEntityNameTaken
	}
	return err
}

// EntityName — имя сущности для ссылки; нет — has=false.
func EntityName(ctx context.Context, s *Store, kind, id string) (name string, has bool, err error) {
	err = s.pool.QueryRow(ctx, `SELECT name FROM entity_names WHERE kind = $1 AND entity_id = $2`, kind, id).Scan(&name)
	if errors.Is(err, pgx.ErrNoRows) {
		return "", false, nil
	}
	return name, err == nil, err
}

// EntityByLinkKey — сущность по тому, что стоит в ссылке после /e/: код (8 знаков) или имя (15–32, без учёта
// регистра). Ни то ни другое, нет такого или удалена — ErrEntityNotFound.
func EntityByLinkKey(ctx context.Context, s *Store, key string) (kind, id string, err error) {
	switch {
	case ValidLinkCode(key):
		return EntityByLinkCode(ctx, s, key)
	case ValidEntityName(key):
		err = s.pool.QueryRow(ctx, `SELECT kind, entity_id FROM entity_names WHERE lower(name) = lower($1)`, key).Scan(&kind, &id)
		if errors.Is(err, pgx.ErrNoRows) {
			return "", "", ErrEntityNotFound
		}
		if err != nil {
			return "", "", err
		}
		alive, err := entityAlive(ctx, s, kind, id)
		if err != nil {
			return "", "", err
		}
		if !alive {
			return "", "", ErrEntityNotFound
		}
		return kind, id, nil
	default:
		return "", "", ErrEntityNotFound
	}
}

// EntityLinkInfo — что показать на кнопке ссылки (2026-12-09: «Перейти» → вид и название): название (у секретной —
// пусто: его знают только свои), открыта ли (в каталоге) и секретная ли.
func EntityLinkInfo(ctx context.Context, s *Store, kind, id string) (title string, public, secret bool, err error) {
	q := `SELECT title, kind = 'public', hidden FROM groups WHERE group_id::text = $1`
	switch kind {
	case "channel":
		q = `SELECT title, is_public, hidden FROM channels WHERE channel_id::text = $1`
	case "community":
		q = `SELECT title, is_public, hidden FROM communities WHERE community_id::text = $1`
	}
	err = s.pool.QueryRow(ctx, q, id).Scan(&title, &public, &secret)
	if errors.Is(err, pgx.ErrNoRows) {
		return "", false, false, ErrEntityNotFound
	}
	if secret {
		title = ""
	}
	return title, public, secret, err
}

// EntityByLinkCode — вид и номер сущности по коду. Кода нет или сущность удалена — ErrEntityNotFound.
func EntityByLinkCode(ctx context.Context, s *Store, code string) (kind, id string, err error) {
	err = s.pool.QueryRow(ctx, `SELECT kind, entity_id FROM entity_links WHERE code = $1`, code).Scan(&kind, &id)
	if errors.Is(err, pgx.ErrNoRows) {
		return "", "", ErrEntityNotFound
	}
	if err != nil {
		return "", "", err
	}
	alive, err := entityAlive(ctx, s, kind, id)
	if err != nil {
		return "", "", err
	}
	if !alive {
		return "", "", ErrEntityNotFound
	}
	return kind, id, nil
}
