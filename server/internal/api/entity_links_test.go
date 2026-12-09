package api

import "testing"

// Коды ссылок (ПЛАН-(СЦ) §1.21, заказчик 2026-12-09): у сущности один постоянный код из 8 знаков; по коду — вид и
// номер; чужой номер и выдуманный код — 404.
func TestEntityLinks(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990089001")
	stranger := registerDevice(t, ts, "+79990089002")

	var ch struct {
		ChannelID string `json:"channel_id"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels", map[string]any{"title": "Прогулки"}, &ch); code != 201 {
		t.Fatalf("канал: %d", code)
	}
	var group struct {
		GroupID string `json:"group_id"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/groups", map[string]any{"title": "Дача", "kind": "public"}, &group); code != 201 {
		t.Fatalf("группа: %d", code)
	}

	var first, again, other struct {
		Code string `json:"code"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/links", map[string]any{"kind": "channel", "id": ch.ChannelID}, &first); code != 200 || len(first.Code) != 8 {
		t.Fatalf("код канала: %d %q", code, first.Code)
	}
	// Тот же код и другому человеку: код — имя сущности, а не приглашение.
	if code := postAuthed(t, ts, stranger.token, "POST", "/api/v1/links", map[string]any{"kind": "channel", "id": ch.ChannelID}, &again); code != 200 || again.Code != first.Code {
		t.Fatalf("второй раз код другой: %d %q и %q", code, first.Code, again.Code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/links", map[string]any{"kind": "group", "id": group.GroupID}, &other); code != 200 || other.Code == first.Code {
		t.Fatalf("код группы: %d %q", code, other.Code)
	}

	var got struct {
		Kind     string `json:"kind"`
		EntityID string `json:"entity_id"`
	}
	if code := getAuthed(t, ts, stranger.token, "/api/v1/links/"+first.Code, &got); code != 200 || got.Kind != "channel" || got.EntityID != ch.ChannelID {
		t.Fatalf("по коду: %d %+v", code, got)
	}
	if code := getAuthed(t, ts, stranger.token, "/api/v1/links/"+other.Code, &got); code != 200 || got.Kind != "group" || got.EntityID != group.GroupID {
		t.Fatalf("по коду группы: %d %+v", code, got)
	}

	// Нет такой сущности, не тот вид, выдуманный и кривой код — отказ.
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/links", map[string]any{"kind": "channel", "id": "00000000-0000-0000-0000-000000000000"}, nil); code != 404 {
		t.Fatalf("код чужого номера: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/links", map[string]any{"kind": "chat", "id": ch.ChannelID}, nil); code != 400 {
		t.Fatalf("неизвестный вид: %d", code)
	}
	if code := getAuthed(t, ts, owner.token, "/api/v1/links/ZZZZZZZZ", nil); code != 404 {
		t.Fatalf("выдуманный код: %d", code)
	}
	if code := getAuthed(t, ts, owner.token, "/api/v1/links/bad-code!", nil); code != 404 {
		t.Fatalf("кривой код: %d", code)
	}
}
