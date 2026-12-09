package api

import (
	"net/url"
	"testing"

	"tima/server/internal/store"
)

// Поиск сущностей (ПЛАН-(СЦ) §1.22, заказчик 2026-12-09: «П1 а, П2 а, П3 а, П4 а»): открытые — по имени, названию и
// описанию; закрытые — только по точному имени; секретные — никогда; транслит и раскладка; порядок — имя, название,
// описание.
func TestEntitySearch(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990089021")
	seeker := registerDevice(t, ts, "+79990089022")

	type made struct {
		ChannelID string `json:"channel_id"`
	}
	create := func(title, about string, public, hidden bool) string {
		var c made
		body := map[string]any{"title": title, "description": about, "is_public": public, "hidden": hidden}
		if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels", body, &c); code != 201 {
			t.Fatalf("канал %q: %d", title, code)
		}
		return c.ChannelID
	}
	walks := create("Городские прогулки", "Маршруты выходного дня", true, false)
	about := create("Выходные", "Здесь про городские прогулки и парки", true, false)
	closed := create("Прогулки для своих", "", false, false)
	secret := create("Тайные прогулки", "", true, true)
	park := create("Park walks weekly", "", true, false)
	if code := postAuthed(t, ts, owner.token, "PUT", "/api/v1/links/name", map[string]any{"kind": "channel", "id": closed, "name": "progulki_dlya_svoikh"}, nil); code != 200 {
		t.Fatalf("имя закрытому: %d", code)
	}

	search := func(q string) []string {
		var got struct {
			Hits []struct {
				ID string `json:"id"`
			} `json:"hits"`
		}
		if code := getAuthed(t, ts, seeker.token, "/api/v1/entities/search?q="+url.QueryEscape(q), &got); code != 200 {
			t.Fatalf("поиск %q: %d", q, code)
		}
		ids := []string{}
		for _, h := range got.Hits {
			ids = append(ids, h.ID)
		}
		return ids
	}
	has := func(ids []string, id string) bool {
		for _, x := range ids {
			if x == id {
				return true
			}
		}
		return false
	}

	got := search("прогулки")
	if len(got) < 2 || got[0] != walks || !has(got, about) {
		t.Fatalf("название первым, описание следом: %v", got)
	}
	if has(got, closed) || has(got, secret) {
		t.Fatalf("закрытый или секретный нашёлся по названию: %v", got)
	}
	if got := search("progulki"); len(got) == 0 || got[0] != walks {
		t.Fatalf("транслит: %v", got)
	}
	if got := search("ghjuekrb"); len(got) == 0 || got[0] != walks {
		t.Fatalf("раскладка: %v", got)
	}
	// Опечатка — латиницей: триграммы pg_trgm считают буквами то, что считает буквами локаль базы; у тестовой базы
	// она C (кириллица — не буквы), у стенда en_US.utf8 — там «прогулкм» находит «Городские прогулки».
	if got := search("parkk"); !has(got, park) {
		t.Fatalf("опечатка: %v", got)
	}
	if got := search("progulki_dlya_svoikh"); len(got) != 1 || got[0] != closed {
		t.Fatalf("закрытый по точному имени: %v", got)
	}
	if got := search("Тайные"); has(got, secret) {
		t.Fatalf("секретный нашёлся: %v", got)
	}
	if code := getAuthed(t, ts, seeker.token, "/api/v1/entities/search?q=п", nil); code != 400 {
		t.Fatalf("одна буква: %d", code)
	}
	if got := store.QueryVariants("Progulki"); len(got) < 2 || got[0] != "progulki" || got[1] != "прогулки" {
		t.Fatalf("варианты: %v", got)
	}
}
