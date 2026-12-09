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

// Имя сущности для ссылки (0098, заказчик 2026-12-09: «имя от 15 символов как ник»): задаёт владелец один раз;
// 15–32 знака; занятость без учёта регистра; ссылка понимает и имя, и код; «Поделиться» получает имя.
func TestEntityNames(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990089011")
	stranger := registerDevice(t, ts, "+79990089012")

	var ch, other struct {
		ChannelID string `json:"channel_id"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels", map[string]any{"title": "Прогулки"}, &ch); code != 201 {
		t.Fatalf("канал: %d", code)
	}
	if code := postAuthed(t, ts, stranger.token, "POST", "/api/v1/channels", map[string]any{"title": "Чужой"}, &other); code != 201 {
		t.Fatalf("второй канал: %d", code)
	}
	set := func(token, id, name string) int {
		return postAuthed(t, ts, token, "PUT", "/api/v1/links/name", map[string]any{"kind": "channel", "id": id, "name": name}, nil)
	}
	// Свободно — GET отвечает 404.
	if code := getAuthed(t, ts, owner.token, "/api/v1/links/gorodskie_progulki", nil); code != 404 {
		t.Fatalf("свободное имя: %d", code)
	}
	if code := set(owner.token, ch.ChannelID, "short_name"); code != 400 {
		t.Fatalf("короче 15 прошло: %d", code)
	}
	if code := set(owner.token, ch.ChannelID, "gorodskie-progulki"); code != 400 {
		t.Fatalf("дефис прошёл: %d", code)
	}
	if code := set(stranger.token, ch.ChannelID, "gorodskie_progulki"); code != 403 {
		t.Fatalf("чужой задал имя: %d", code)
	}
	if code := set(owner.token, ch.ChannelID, "Gorodskie_Progulki"); code != 200 {
		t.Fatalf("владелец не задал имя: %d", code)
	}
	if code := set(owner.token, ch.ChannelID, "drugoe_imya_kanala"); code != 409 {
		t.Fatalf("второе имя той же сущности: %d", code)
	}
	if code := set(stranger.token, other.ChannelID, "gorodskie_PROGULKI"); code != 409 {
		t.Fatalf("занятое имя в другом регистре: %d", code)
	}
	var got struct {
		Kind     string `json:"kind"`
		EntityID string `json:"entity_id"`
	}
	if code := getAuthed(t, ts, stranger.token, "/api/v1/links/gorodskie_progulki", &got); code != 200 || got.EntityID != ch.ChannelID {
		t.Fatalf("по имени: %d %+v", code, got)
	}
	var link struct {
		Code string `json:"code"`
		Name string `json:"name"`
	}
	if code := postAuthed(t, ts, stranger.token, "POST", "/api/v1/links", map[string]any{"kind": "channel", "id": ch.ChannelID}, &link); code != 200 ||
		len(link.Code) != 8 || link.Name != "Gorodskie_Progulki" {
		t.Fatalf("код и имя: %d %+v", code, link)
	}
	if code := getAuthed(t, ts, stranger.token, "/api/v1/links/"+link.Code, &got); code != 200 || got.EntityID != ch.ChannelID {
		t.Fatalf("код рядом с именем: %d %+v", code, got)
	}
	// Для кнопки ссылки — название, открытость и «секретная».
	var info struct {
		Title  string `json:"title"`
		Public bool   `json:"public"`
		Secret bool   `json:"secret"`
	}
	if code := getAuthed(t, ts, stranger.token, "/api/v1/links/gorodskie_progulki", &info); code != 200 || info.Title != "Прогулки" || !info.Public || info.Secret {
		t.Fatalf("сведения для кнопки: %d %+v", code, info)
	}
}
