// Поиск сущностей (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §1.22; заказчик 2026-12-09: «П1 а, П2 а, П3 а, П4 а»). Отдельными
// функциями, а не методами `*Store`: у хранилища бюджет методов (architecture_test).
package store

import (
	"context"
	"errors"
	"strings"
	"unicode/utf8"
)

// MaxEntityHits — предел выдачи: «нашлось много» — повод дописать букву, а не листать.
const MaxEntityHits = 20

// MinEntityQuery — запрос от двух знаков: одна буква — это перебор каталога, а не поиск.
const MinEntityQuery = 2

// ErrEntityQueryBad — запрос короче двух знаков или длиннее 64.
var ErrEntityQueryBad = errors.New("запрос поиска сущностей не проходит границы")

// EntityHit — найденная сущность: что показать в строке и чем она нашлась.
type EntityHit struct {
	Kind  string // group | channel | community
	ID    string
	Title string
	About string
	Name   string // имя для ссылки; пусто — нет
	Count  int    // участников или подписчиков
	Public bool   // в каталоге; закрытая находится только по точному имени
}

// SearchEntities — сущности по имени, названию и описанию (П1 а): открытые — по всем трём полям, закрытые (вне
// каталога) — только по точному имени, секретные — никогда. «Похожее» (П2 а): кусок слова, опечатка (триграммы),
// латиница вместо кириллицы и наоборот, не та раскладка. Порядок (П4 а): точное имя, начало имени, начало слова в
// названии, кусок названия, похожее название, описание или кусок имени; при равенстве — у кого больше подписчиков.
// kind — пусто или один вид. Опечатки в кириллице (триграммы) работают при локали базы с кириллицей (стенд —
// en_US.utf8); при локали C кириллица для pg_trgm не буквы, остаются куски слов, транслит и раскладка.
func SearchEntities(ctx context.Context, s *Store, q, kind string, limit int) ([]EntityHit, error) {
	q = strings.TrimSpace(q)
	if n := utf8.RuneCountInString(q); n < MinEntityQuery || n > 64 {
		return nil, ErrEntityQueryBad
	}
	if limit <= 0 || limit > MaxEntityHits {
		limit = MaxEntityHits
	}
	if kind != "group" && kind != "channel" && kind != "community" {
		kind = ""
	}
	variants := QueryVariants(q)
	like := make([]string, len(variants))
	for i, v := range variants {
		like[i] = escapeLike(v)
	}
	rows, err := s.pool.Query(ctx, `
		WITH e AS (
		    SELECT 'group' AS kind, g.group_id::text AS id, g.title, COALESCE(g.description, '') AS about,
		           (g.kind = 'public') AS open,
		           (SELECT count(*) FROM memberships m
		             WHERE m.target_type = 'group' AND m.target_id = g.group_id AND m.left_at IS NULL) AS n
		      FROM groups g WHERE g.deleted_at IS NULL AND NOT g.hidden
		    UNION ALL
		    SELECT 'channel', c.channel_id::text, c.title, c.description, c.is_public,
		           (SELECT count(*) FROM channel_subscriptions cs WHERE cs.channel_id = c.channel_id)
		      FROM channels c WHERE c.deleted_at IS NULL AND NOT c.hidden
		    UNION ALL
		    SELECT 'community', m.community_id::text, m.title, COALESCE(m.about, ''), m.is_public,
		           (SELECT count(*) FROM community_subscriptions cs WHERE cs.community_id = m.community_id)
		      FROM communities m WHERE m.deleted_at IS NULL AND NOT m.hidden
		), r AS (
		    SELECT e.kind, e.id, e.title, e.about, COALESCE(nm.name, '') AS name, e.n, e.open,
		           CASE
		             WHEN lower(nm.name) = ANY($1) THEN 0
		             WHEN NOT e.open THEN 99
		             WHEN EXISTS (SELECT 1 FROM unnest($2::text[]) v WHERE lower(nm.name) LIKE v || '%' ESCAPE '\') THEN 1
		             WHEN EXISTS (SELECT 1 FROM unnest($2::text[]) v
		                           WHERE lower(e.title) LIKE v || '%' ESCAPE '\' OR lower(e.title) LIKE '% ' || v || '%' ESCAPE '\') THEN 2
		             WHEN EXISTS (SELECT 1 FROM unnest($2::text[]) v WHERE lower(e.title) LIKE '%' || v || '%' ESCAPE '\') THEN 3
		             WHEN EXISTS (SELECT 1 FROM unnest($1::text[]) v WHERE word_similarity(v, lower(e.title)) >= 0.5) THEN 4
		             WHEN EXISTS (SELECT 1 FROM unnest($2::text[]) v
		                           WHERE lower(e.about) LIKE '%' || v || '%' ESCAPE '\' OR lower(nm.name) LIKE '%' || v || '%' ESCAPE '\') THEN 5
		             ELSE 99
		           END AS rank
		      FROM e LEFT JOIN entity_names nm ON nm.kind = e.kind AND nm.entity_id = e.id
		     WHERE $3 = '' OR e.kind = $3
		)
		SELECT kind, id, title, about, name, n, open FROM r WHERE rank < 99
		 ORDER BY rank, n DESC, lower(title) LIMIT $4`, variants, like, kind, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := make([]EntityHit, 0, limit)
	for rows.Next() {
		var h EntityHit
		if err := rows.Scan(&h.Kind, &h.ID, &h.Title, &h.About, &h.Name, &h.Count, &h.Public); err != nil {
			return nil, err
		}
		out = append(out, h)
	}
	return out, rows.Err()
}

func escapeLike(s string) string {
	return strings.NewReplacer(`\`, `\\`, `%`, `\%`, `_`, `\_`).Replace(s)
}

// QueryVariants — запрос в нижнем регистре и его «похожие» написания (П2 а): транслит латиницей ↔ кириллицей
// («progulki» → «прогулки») и не та раскладка («ghjuekrb» → «прогулки», «зкщпгдлш» → «progulki»). Без повторов.
func QueryVariants(q string) []string {
	q = strings.ToLower(strings.TrimSpace(q))
	seen := map[string]bool{}
	out := []string{}
	add := func(v string) {
		if v != "" && !seen[v] {
			seen[v] = true
			out = append(out, v)
		}
	}
	add(q)
	add(translitToCyr(q))
	add(translitToLat(q))
	add(swapLayout(q))
	return out
}

var latToCyr = []struct{ from, to string }{
	{"shch", "щ"}, {"sch", "щ"}, {"yo", "ё"}, {"zh", "ж"}, {"kh", "х"}, {"ts", "ц"}, {"ch", "ч"}, {"sh", "ш"},
	{"yu", "ю"}, {"ya", "я"}, {"ye", "е"},
	{"a", "а"}, {"b", "б"}, {"v", "в"}, {"g", "г"}, {"d", "д"}, {"e", "е"}, {"z", "з"}, {"i", "и"}, {"y", "ы"},
	{"j", "й"}, {"k", "к"}, {"l", "л"}, {"m", "м"}, {"n", "н"}, {"o", "о"}, {"p", "п"}, {"r", "р"}, {"s", "с"},
	{"t", "т"}, {"u", "у"}, {"f", "ф"}, {"h", "х"}, {"c", "ц"}, {"w", "в"}, {"x", "кс"}, {"q", "к"},
}

// translitToCyr — латиница → кириллица; в запросе нет латиницы — пусто.
func translitToCyr(q string) string {
	if !strings.ContainsAny(q, "abcdefghijklmnopqrstuvwxyz") {
		return ""
	}
	var b strings.Builder
	for i := 0; i < len(q); {
		matched := false
		for _, p := range latToCyr {
			if strings.HasPrefix(q[i:], p.from) {
				b.WriteString(p.to)
				i += len(p.from)
				matched = true
				break
			}
		}
		if !matched {
			r, size := utf8.DecodeRuneInString(q[i:])
			b.WriteRune(r)
			i += size
		}
	}
	return b.String()
}

var cyrToLat = map[rune]string{
	'а': "a", 'б': "b", 'в': "v", 'г': "g", 'д': "d", 'е': "e", 'ё': "yo", 'ж': "zh", 'з': "z", 'и': "i", 'й': "y",
	'к': "k", 'л': "l", 'м': "m", 'н': "n", 'о': "o", 'п': "p", 'р': "r", 'с': "s", 'т': "t", 'у': "u", 'ф': "f",
	'х': "kh", 'ц': "ts", 'ч': "ch", 'ш': "sh", 'щ': "shch", 'ъ': "", 'ы': "y", 'ь': "", 'э': "e", 'ю': "yu", 'я': "ya",
}

// translitToLat — кириллица → латиница; в запросе нет кириллицы — пусто.
func translitToLat(q string) string {
	var b strings.Builder
	had := false
	for _, r := range q {
		if l, ok := cyrToLat[r]; ok {
			b.WriteString(l)
			had = true
		} else {
			b.WriteRune(r)
		}
	}
	if !had {
		return ""
	}
	return b.String()
}

// Раскладки ЙЦУКЕН и QWERTY — клавиша к клавише.
const (
	layoutLat = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`"
	layoutCyr = "йцукенгшщзхъфывапролджэячсмитьбюё"
)

// swapLayout — набрано не в той раскладке: каждая буква — на соседку по клавише. Нечего менять — пусто.
func swapLayout(q string) string {
	lat := []rune(layoutLat)
	cyr := []rune(layoutCyr)
	toCyr := map[rune]rune{}
	toLat := map[rune]rune{}
	for i := range lat {
		toCyr[lat[i]] = cyr[i]
		toLat[cyr[i]] = lat[i]
	}
	var b strings.Builder
	changed := false
	for _, r := range q {
		if c, ok := toCyr[r]; ok {
			b.WriteRune(c)
			changed = true
		} else if l, ok := toLat[r]; ok {
			b.WriteRune(l)
			changed = true
		} else {
			b.WriteRune(r)
		}
	}
	if !changed {
		return ""
	}
	return b.String()
}
