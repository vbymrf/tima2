package api

import (
	"context"
	"encoding/json"
	"fmt"
	"testing"
	"time"
)

// «Зашли, забрали» и уведомления по настройке на сервере (ПЛАН-(ОУ)).

func eventsOf(t *testing.T, srv *Server, deviceID, eventType string) int {
	t.Helper()
	events, err := srv.Store.ListDeviceEvents(context.Background(), deviceID, 0, 500)
	if err != nil {
		t.Fatal(err)
	}
	n := 0
	for _, e := range events {
		if e.EventType == eventType {
			n++
		}
	}
	return n
}

func topOf(t *testing.T, page statesPage, entity string) *stateRow {
	t.Helper()
	var found *stateRow
	for i := range page.States {
		s := page.States[i]
		if s.Kind == "top" && s.EntityID == entity {
			found = &s
		}
	}
	return found
}

// TestПостКаналаВершинойАНеКопией — пост не заводит событий в журналах подписчиков (ОУ1); у
// подписчика вершина канала и число непрочитанного; отметка «прочитал до» гасит число; отключённые
// уведомления — строкой ленты (ОУ2, ОУ3).
func TestПостКаналаВершинойАНеКопией(t *testing.T) {
	ts, srv := setup(t)
	owner := registerDevice(t, ts, "+79990000720")
	reader := registerDevice(t, ts, "+79990000721")
	var created struct {
		ChannelID string `json:"channel_id"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels",
		map[string]string{"title": "Анонсы"}, &created); code != 201 {
		t.Fatalf("канал: %d", code)
	}
	ch := created.ChannelID
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/channels/"+ch+"/subscribe", nil, nil); code != 200 {
		t.Fatalf("подписка: %d", code)
	}
	var post struct {
		PostID int64 `json:"post_id"`
	}
	for i := 0; i < 3; i++ {
		if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels/"+ch+"/posts",
			map[string]string{"text": "пост " + string(rune('А'+i))}, &post); code != 201 {
			t.Fatalf("пост: %d", code)
		}
	}
	if n := eventsOf(t, srv, reader.id, "channel.post"); n != 0 {
		t.Fatalf("пост скопирован в журнал подписчика: %d", n)
	}
	var page statesPage
	getAuthed(t, ts, reader.token, "/api/v1/users/me/states?after=0", &page)
	top := topOf(t, page, ch)
	if top == nil || top.EntityKind != "channel" || top.TopID != post.PostID || top.Unread != 3 {
		t.Fatalf("вершина канала не та: %+v", top)
	}
	// Текст последнего — до входа в канал (ПЛАН-(СЦ) СЦ3).
	if top.Preview != "пост В" {
		t.Fatalf("текст последнего у вершины: %q", top.Preview)
	}
	// `preview=0` (ПЛАН-(ВС) 9): вершина та же, текста нет — Социум не просит последнее до входа.
	var bare statesPage
	getAuthed(t, ts, reader.token, "/api/v1/users/me/states?after=0&preview=0", &bare)
	if b := topOf(t, bare, ch); b == nil || b.TopID != post.PostID || b.Unread != 3 || b.Preview != "" {
		t.Fatalf("вершина без текста не та: %+v", b)
	}
	// У автора своё новым не считается — вершины нет вовсе.
	var mine statesPage
	getAuthed(t, ts, owner.token, "/api/v1/users/me/states?after=0", &mine)
	if topOf(t, mine, ch) != nil {
		t.Fatal("автору заведена вершина своего канала")
	}

	if code := jsonAuth(t, ts, "PUT", "/api/v1/users/me/reads", reader.token,
		map[string]any{"kind": "channel", "entity_id": ch, "read_id": post.PostID}, nil); code != 204 {
		t.Fatalf("прочитал: %d", code)
	}
	getAuthed(t, ts, reader.token, "/api/v1/users/me/states?after=0", &page)
	if top := topOf(t, page, ch); top == nil || top.Unread != 0 {
		t.Fatalf("отметка не погасила число: %+v", top)
	}

	if code := jsonAuth(t, ts, "PUT", "/api/v1/users/me/notify", reader.token,
		map[string]any{"kind": "channel", "entity_id": ch, "off": true}, nil); code != 204 {
		t.Fatalf("отключить: %d", code)
	}
	getAuthed(t, ts, reader.token, "/api/v1/users/me/states?after=0", &page)
	off := false
	for _, s := range page.States {
		if s.Kind == "notify" && s.EntityID == ch && s.Off {
			off = true
		}
	}
	if !off {
		t.Fatalf("отключение не легло в ленту: %+v", page.States)
	}
	if code := jsonAuth(t, ts, "PUT", "/api/v1/users/me/notify", reader.token,
		map[string]any{"kind": "planet", "entity_id": ch, "off": true}, nil); code != 400 {
		t.Fatalf("неизвестный вид принят: %d", code)
	}
}

// TestОткрытаяГруппаПоСпособуДоставки — устройство, заявившее «зашли, забрали», получает
// вершину, а не тело; прежнее устройство — тело, как раньше (ОУ4).
func TestОткрытаяГруппаПоСпособуДоставки(t *testing.T) {
	ts, srv := setup(t)
	owner := registerDevice(t, ts, "+79990000730")
	fresh := registerDevice(t, ts, "+79990000731")
	old := registerDevice(t, ts, "+79990000732")
	var created struct {
		GroupID string `json:"group_id"`
	}
	if code := jsonAuth(t, ts, "POST", "/api/v1/groups", owner.token,
		map[string]any{"title": "Открытая", "kind": "public"}, &created); code != 201 {
		t.Fatalf("группа: %d", code)
	}
	g := created.GroupID
	for _, m := range []*device{fresh, old} {
		if code := jsonAuth(t, ts, "POST", "/api/v1/groups/"+g+"/members", owner.token,
			map[string]any{"user_id": m.userID}, nil); code != 201 && code != 200 {
			t.Fatalf("участник: %d", code)
		}
	}
	if code := jsonAuth(t, ts, "PUT", "/api/v1/devices/me/delivery", fresh.token, map[string]any{"mode": "tops"}, nil); code != 204 {
		t.Fatalf("способ доставки: %d", code)
	}
	afterJoin()
	code, _ := sendGroupMessage(t, ts, owner, g, groupMsg{
		ClientMsgID: "cccccccc-0000-0000-0000-000000000731", Payload: []byte("открыто"),
	}, false)
	if code != 201 {
		t.Fatalf("сообщение: %d", code)
	}
	if n := eventsOf(t, srv, fresh.id, "message.group"); n != 0 {
		t.Fatalf("новому устройству тело в журнал: %d", n)
	}
	if n := eventsOf(t, srv, old.id, "message.group"); n != 1 {
		t.Fatalf("прежнему устройству тела нет: %d", n)
	}
	var page statesPage
	getAuthed(t, ts, fresh.token, "/api/v1/users/me/states?after=0", &page)
	if top := topOf(t, page, g); top == nil || top.EntityKind != "group" || top.Unread != 1 {
		t.Fatalf("вершина открытой группы не та: %+v", top)
	}
}

// Личная (закрытая) группа — «зашли, забрали», как открытая (ПЛАН-(СЦ) §1.19, 3; заказчик 2026-11-30): устройству с
// заявкой `tops` — вершина, а не тело; прежнему — тело, как раньше.
func TestЛичнаяГруппаПоСпособуДоставки(t *testing.T) {
	ts, srv := setup(t)
	owner := registerDevice(t, ts, "+79990000740")
	fresh := registerDevice(t, ts, "+79990000741")
	old := registerDevice(t, ts, "+79990000742")
	g := createGroupAPI(t, ts, owner.token)
	addMemberAPI(t, ts, owner.token, g, fresh.userID, "member")
	addMemberAPI(t, ts, owner.token, g, old.userID, "member")
	gk1, code := doRotate(t, ts, owner.token, g, 1, "periodic", []*device{owner, fresh, old})
	if code != 201 {
		t.Fatalf("ротация: %d", code)
	}
	if code := jsonAuth(t, ts, "PUT", "/api/v1/devices/me/delivery", fresh.token, map[string]any{"mode": "tops"}, nil); code != 204 {
		t.Fatalf("способ доставки: %d", code)
	}
	code, _ = sendGroupMessage(t, ts, owner, g, groupMsg{
		ClientMsgID: "cccccccc-0000-0000-0000-000000000741", Kind: 1, GKVersion: 1, Key: &gk1, Payload: sealGK(t, gk1, []byte("закрыто")),
	}, false)
	if code != 201 {
		t.Fatalf("сообщение: %d", code)
	}
	if n := eventsOf(t, srv, fresh.id, "message.group"); n != 0 {
		t.Fatalf("устройству с заявкой тело в журнал: %d", n)
	}
	if n := eventsOf(t, srv, old.id, "message.group"); n != 1 {
		t.Fatalf("прежнему устройству тела нет: %d", n)
	}
	var page statesPage
	getAuthed(t, ts, fresh.token, "/api/v1/users/me/states?after=0", &page)
	if top := topOf(t, page, g); top == nil || top.EntityKind != "group" || top.Unread != 1 {
		t.Fatalf("вершина личной группы не та: %+v", top)
	}
	// Забирает запросом — тело на месте, зашифрованным.
	if msgs := fetchGroupMessages(t, ts, fresh.token, g, ""); len(msgs) != 1 {
		t.Fatalf("запрос не отдал сообщение: %d", len(msgs))
	}
}

// Непрочитанное группы — с момента вступления и без удалённых (2026-11-30): новому участнику история до него не новость,
// а удалённое — не сообщение.
func TestНепрочитанноеГруппыСоВступленияБезУдалённых(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000750")
	late := registerDevice(t, ts, "+79990000751")
	var created struct {
		GroupID string `json:"group_id"`
	}
	if code := jsonAuth(t, ts, "POST", "/api/v1/groups", owner.token, map[string]any{"title": "Старая", "kind": "public"}, &created); code != 201 {
		t.Fatalf("группа: %d", code)
	}
	g := created.GroupID
	for i := 0; i < 2; i++ {
		if code, _ := sendGroupMessage(t, ts, owner, g, groupMsg{ClientMsgID: fmt.Sprintf("cccccccc-0000-0000-0000-00000000075%d", i), Payload: []byte("до")}, false); code != 201 {
			t.Fatalf("до вступления: %d", code)
		}
	}
	if code := jsonAuth(t, ts, "POST", "/api/v1/groups/"+g+"/members", owner.token, map[string]any{"user_id": late.userID}, nil); code != 201 && code != 200 {
		t.Fatalf("участник: %d", code)
	}
	afterJoin()
	if code := jsonAuth(t, ts, "PUT", "/api/v1/devices/me/delivery", late.token, map[string]any{"mode": "tops"}, nil); code != 204 {
		t.Fatalf("способ доставки: %d", code)
	}
	var sent map[string]json.RawMessage
	var code int
	if code, sent = sendGroupMessage(t, ts, owner, g, groupMsg{ClientMsgID: "cccccccc-0000-0000-0000-000000000759", Payload: []byte("после")}, false); code != 201 {
		t.Fatalf("после вступления: %d", code)
	}
	unread := func() int64 {
		var page statesPage
		getAuthed(t, ts, late.token, "/api/v1/users/me/states?after=0", &page)
		top := topOf(t, page, g)
		if top == nil {
			t.Fatalf("вершины нет")
		}
		return top.Unread
	}
	if n := unread(); n != 1 {
		t.Fatalf("непрочитанное с историей до вступления: %d", n)
	}
	var id int64
	_ = json.Unmarshal(sent["message_id"], &id)
	if code := jsonAuth(t, ts, "DELETE", fmt.Sprintf("/api/v1/groups/%s/messages/%d", g, id), owner.token, nil, nil); code != 200 && code != 204 {
		t.Fatalf("удаление: %d", code)
	}
	if n := unread(); n != 0 {
		t.Fatalf("удалённое считается непрочитанным: %d", n)
	}
}

// Непрочитанное канала — записи ленты с момента подписки: без комментариев и «Описания» (2026-11-30).
func TestНепрочитанноеКаналаТолькоЛента(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000760")
	reader := registerDevice(t, ts, "+79990000761")
	var ch struct {
		ChannelID string `json:"channel_id"`
	}
	if code := jsonAuth(t, ts, "POST", "/api/v1/channels", owner.token, map[string]any{"title": "Лента"}, &ch); code != 201 {
		t.Fatalf("канал: %d", code)
	}
	base := "/api/v1/channels/" + ch.ChannelID
	if code := jsonAuth(t, ts, "POST", base+"/posts", owner.token, map[string]any{"text": "до подписки"}, nil); code != 201 {
		t.Fatalf("запись до подписки: %d", code)
	}
	if code := jsonAuth(t, ts, "POST", base+"/subscribe", reader.token, nil, nil); code != 200 {
		t.Fatalf("подписка: %d", code)
	}
	if code := jsonAuth(t, ts, "PUT", "/api/v1/devices/me/delivery", reader.token, map[string]any{"mode": "tops"}, nil); code != 204 {
		t.Fatalf("способ доставки: %d", code)
	}
	var post struct {
		PostID int64 `json:"post_id"`
	}
	if code := jsonAuth(t, ts, "POST", base+"/posts", owner.token, map[string]any{"text": "после подписки"}, &post); code != 201 {
		t.Fatalf("запись: %d", code)
	}
	if code := jsonAuth(t, ts, "POST", base+"/posts", owner.token, map[string]any{"text": "описание", "level": 0}, nil); code != 201 {
		t.Fatalf("описание: %d", code)
	}
	if code := jsonAuth(t, ts, "POST", fmt.Sprintf("%s/posts/%d/comments", base, post.PostID), owner.token, map[string]any{"text": "комментарий"}, nil); code != 201 && code != 200 {
		t.Fatalf("комментарий: %d", code)
	}
	var page statesPage
	getAuthed(t, ts, reader.token, "/api/v1/users/me/states?after=0", &page)
	if top := topOf(t, page, ch.ChannelID); top == nil || top.Unread != 1 {
		t.Fatalf("непрочитанное канала не только лента после подписки: %+v", top)
	}
}

// afterJoin — пауза между вступлением и сообщением «после него».
//
// Время приёма берёт программа, время вступления — база, а часы Go в Windows стоят до 15 мс: без паузы сообщение
// «после» получало время раньше вступления (7 раз из 60, замер 2027-01-01). На Linux такого шага нет.
func afterJoin() { time.Sleep(40 * time.Millisecond) }
