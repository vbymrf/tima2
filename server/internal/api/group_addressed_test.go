package api

import (
	"context"
	"crypto/ed25519"
	"encoding/base64"
	"encoding/json"
	"fmt"
	"net/http/httptest"
	"testing"

	timacrypto "tima/server/internal/crypto"
)

// ПЛАН-(УО): «вам ответили» и «вас упомянули» в группах.

type groupReply struct {
	GroupID   string `json:"group_id"`
	MessageID int64  `json:"message_id"`
	ReplyTo   int64  `json:"reply_to"`
	AuthorID  string `json:"author_id"`
	AtMs      int64  `json:"created_at_unix_ms"`
	Mention   bool   `json:"mention"`
}

// groupReplies — все события `group.reply` в журнале устройства.
func groupReplies(t *testing.T, srv *Server, deviceID string) []groupReply {
	t.Helper()
	events, err := srv.Store.ListDeviceEvents(context.Background(), deviceID, 0, 500)
	if err != nil {
		t.Fatal(err)
	}
	var out []groupReply
	for _, e := range events {
		if e.EventType != "group.reply" {
			continue
		}
		var r groupReply
		if err := json.Unmarshal(e.Payload, &r); err != nil {
			t.Fatal(err)
		}
		out = append(out, r)
	}
	return out
}

type openSay struct {
	n        int
	replyTo  int64
	editOf   int64
	level    int16
	mentions []string
}

// sayOpen — открытое сообщение публичной группы, подписанное как у клиента.
func sayOpen(t *testing.T, ts *httptest.Server, sender *device, groupID string, s openSay) (int, int64) {
	t.Helper()
	payload := openBody(t, fmt.Sprintf("сообщение %d", s.n))
	meta := timacrypto.GroupMessageMeta{GroupID: groupID, SenderID: sender.userID, SenderDevice: sender.id,
		CreatedAtUnixMs: 1_750_000_000_000, ReplyTo: uint64(s.replyTo)}
	cb := timacrypto.GroupMessageCanonicalBytes(meta, payload)
	if s.editOf > 0 {
		cb = timacrypto.GroupMessageCanonicalBytesV3(meta, uint64(s.editOf), payload, nil)
	}
	b64 := base64.RawURLEncoding
	body := map[string]any{
		"client_msg_id": fmt.Sprintf("d0000000-0000-0000-0000-%012d", s.n), "level": s.level,
		"payload": b64.EncodeToString(payload), "created_at_unix_ms": meta.CreatedAtUnixMs,
		"signature": b64.EncodeToString(ed25519.Sign(sender.signKey, cb)), "reply_to": s.replyTo, "edit_of": s.editOf,
	}
	if s.mentions != nil {
		body["mentions"] = s.mentions
	}
	var resp map[string]json.RawMessage
	code := authedJSON(t, ts, "POST", "/api/v1/groups/"+groupID+"/messages", sender.token, body, &resp)
	if code != 201 {
		return code, 0
	}
	return code, messageIDFrom(t, resp)
}

// mustSay — то же, но отказ — провал проверки: «событий нет» от непринятого сообщения ничего не доказывает.
func mustSay(t *testing.T, ts *httptest.Server, sender *device, groupID string, s openSay) int64 {
	t.Helper()
	code, id := sayOpen(t, ts, sender, groupID, s)
	if code != 201 {
		t.Fatalf("сообщение %d: %d", s.n, code)
	}
	return id
}

func wantTops(t *testing.T, ts *httptest.Server, who ...*device) {
	t.Helper()
	for _, d := range who {
		if code := jsonAuth(t, ts, "PUT", "/api/v1/devices/me/delivery", d.token, map[string]any{"mode": "tops"}, nil); code != 204 {
			t.Fatalf("способ доставки: %d", code)
		}
	}
}

func TestОтветВГруппеСобытиемТомуКомуОтветили(t *testing.T) {
	ts, srv := setup(t)
	owner := registerDevice(t, ts, "+79990310101")
	anna := registerDevice(t, ts, "+79990310102")
	boris := registerDevice(t, ts, "+79990310103")
	old := registerDevice(t, ts, "+79990310104")
	g := createPublicGroupAPI(t, ts, owner.token)
	for _, d := range []*device{anna, boris, old} {
		addMemberAPI(t, ts, owner.token, g, d.userID, "member")
	}
	wantTops(t, ts, owner, anna, boris)
	first := mustSay(t, ts, anna, g, openSay{n: 310101, level: 2})

	// Уведомления группы отключены — ответ всё равно приходит («1а»).
	if code := jsonAuth(t, ts, "PUT", "/api/v1/users/me/notify", anna.token, map[string]any{"kind": "group", "entity_id": g, "off": true}, nil); code >= 300 {
		t.Fatalf("отключить уведомления: %d", code)
	}
	answer := mustSay(t, ts, boris, g, openSay{n: 310102, level: 2, replyTo: first})
	got := groupReplies(t, srv, anna.id)
	if len(got) != 1 || got[0].GroupID != g || got[0].MessageID != answer || got[0].ReplyTo != first || got[0].AuthorID != boris.userID ||
		got[0].Mention || got[0].AtMs < 1_760_000_000_000 {
		t.Fatalf("ответ Анне: %+v", got)
	}
	if n := len(groupReplies(t, srv, owner.id)) + len(groupReplies(t, srv, boris.id)); n != 0 {
		t.Fatalf("ответ пришёл не тому: %d", n)
	}

	// Себе, правкой, из «Описания» и прежнему устройству — нет.
	mustSay(t, ts, anna, g, openSay{n: 310103, level: 2, replyTo: first})
	mustSay(t, ts, boris, g, openSay{n: 310104, level: 2, replyTo: first, editOf: answer})
	if n := len(groupReplies(t, srv, anna.id)); n != 1 {
		t.Fatalf("себе или правкой: %d", n)
	}
	olds := mustSay(t, ts, old, g, openSay{n: 310105, level: 2})
	mustSay(t, ts, boris, g, openSay{n: 310106, level: 2, replyTo: olds})
	if n := len(groupReplies(t, srv, old.id)); n != 0 {
		t.Fatalf("прежнему устройству тело пришло и так: %d", n)
	}
	mustSay(t, ts, owner, g, openSay{n: 310107, level: 0, mentions: []string{anna.userID}})
	if n := len(groupReplies(t, srv, anna.id)); n != 1 {
		t.Fatalf("«Описание» — не сюда: %d", n)
	}

	// Уровень 3 участнику не положен — и знать о нём не положено.
	mustSay(t, ts, owner, g, openSay{n: 310109, level: 3, replyTo: first, mentions: []string{anna.userID}})
	if n := len(groupReplies(t, srv, anna.id)); n != 1 {
		t.Fatalf("ответ закрытым уровнем: %d", n)
	}

	// Вышел — не получает.
	if code := authedJSON(t, ts, "DELETE", "/api/v1/groups/"+g+"/members/"+anna.userID, owner.token, nil, nil); code != 204 {
		t.Fatalf("исключить: %d", code)
	}
	mustSay(t, ts, boris, g, openSay{n: 310110, level: 2, replyTo: first})
	if n := len(groupReplies(t, srv, anna.id)); n != 1 {
		t.Fatalf("исключённому: %d", n)
	}
}

func TestУпоминаниеТолькоУчастникамИНеБольшеДесяти(t *testing.T) {
	ts, srv := setup(t)
	owner := registerDevice(t, ts, "+79990310201")
	anna := registerDevice(t, ts, "+79990310202")
	boris := registerDevice(t, ts, "+79990310203")
	stranger := registerDevice(t, ts, "+79990310204")
	g := createPublicGroupAPI(t, ts, owner.token)
	addMemberAPI(t, ts, owner.token, g, anna.userID, "member")
	addMemberAPI(t, ts, owner.token, g, boris.userID, "member")
	wantTops(t, ts, owner, anna, boris, stranger)

	said := mustSay(t, ts, anna, g, openSay{n: 310201, level: 2})
	// Чужой, не номер, сам отправитель и повтор — отброшены молча.
	m1 := mustSay(t, ts, boris, g, openSay{n: 310202, level: 2,
		mentions: []string{anna.userID, anna.userID, stranger.userID, boris.userID, "не номер"}})
	got := groupReplies(t, srv, anna.id)
	if len(got) != 1 || !got[0].Mention || got[0].MessageID != m1 || got[0].ReplyTo != 0 {
		t.Fatalf("упоминание Анны: %+v", got)
	}
	if n := len(groupReplies(t, srv, stranger.id)) + len(groupReplies(t, srv, boris.id)); n != 0 {
		t.Fatalf("упоминание чужому или себе: %d", n)
	}

	// Ответили и упомянули разом — событие одно, об ответе; упомянутый рядом получает своё.
	m2 := mustSay(t, ts, boris, g, openSay{n: 310203, level: 2, replyTo: said, mentions: []string{anna.userID, owner.userID}})
	got = groupReplies(t, srv, anna.id)
	if len(got) != 2 || got[1].Mention || got[1].ReplyTo != said || got[1].MessageID != m2 {
		t.Fatalf("ответ с упоминанием: %+v", got)
	}
	if toOwner := groupReplies(t, srv, owner.id); len(toOwner) != 1 || !toOwner[0].Mention || toOwner[0].ReplyTo != 0 {
		t.Fatalf("упоминание рядом с ответом: %+v", toOwner)
	}

	many := make([]string, maxMentions+1)
	for i := range many {
		many[i] = anna.userID
	}
	if code, _ := sayOpen(t, ts, boris, g, openSay{n: 310204, level: 2, mentions: many}); code != 400 {
		t.Fatalf("больше десяти: %d", code)
	}

	// «Общение → Ответы»: без groups=1 — как прежде, с ним — обе строки, новые сверху, по одной на сообщение.
	type list struct {
		Replies []struct {
			Kind      string `json:"kind"`
			EntityID  string `json:"entity_id"`
			MessageID int64  `json:"message_id"`
			CommentID int64  `json:"comment_id"`
			ReplyTo   int64  `json:"reply_to"`
			Mention   bool   `json:"mention"`
		} `json:"replies"`
	}
	ask := func(query string) list {
		t.Helper()
		var l list
		if code := getAuthed(t, ts, anna.token, "/api/v1/comments/replies"+query, &l); code != 200 {
			t.Fatalf("список ответов: %d", code)
		}
		return l
	}
	if l := ask(""); len(l.Replies) != 0 {
		t.Fatalf("прежний клиент: %+v", l)
	}
	now := ask("?groups=1")
	if len(now.Replies) != 2 {
		t.Fatalf("ответы с группами: %+v", now)
	}
	a, b := now.Replies[0], now.Replies[1]
	if a.CommentID != m2 || a.Mention || a.ReplyTo != said || a.Kind != "group" || a.EntityID != g || a.MessageID != 0 ||
		b.CommentID != m1 || !b.Mention {
		t.Fatalf("строки ответов: %+v", now)
	}
	if l := ask("?groups=1&limit=1"); len(l.Replies) != 1 || l.Replies[0].CommentID != m2 {
		t.Fatalf("предел: %+v", l)
	}

	// Удалили сообщение — строки нет; вышел — нет ни одной.
	if code := authedJSON(t, ts, "DELETE", fmt.Sprintf("/api/v1/groups/%s/messages/%d", g, m1), boris.token, nil, nil); code >= 300 {
		t.Fatalf("удалить: %d", code)
	}
	if l := ask("?groups=1"); len(l.Replies) != 1 {
		t.Fatalf("после удаления: %+v", l)
	}
	if code := authedJSON(t, ts, "DELETE", "/api/v1/groups/"+g+"/members/"+anna.userID, owner.token, nil, nil); code != 204 {
		t.Fatalf("исключить: %d", code)
	}
	if l := ask("?groups=1"); len(l.Replies) != 0 {
		t.Fatalf("после выхода: %+v", l)
	}
}

// Закрытая группа: сервер текста не видит, а событие — то же.
func TestОтветВЗакрытойГруппе(t *testing.T) {
	ts, srv := setup(t)
	owner := registerDevice(t, ts, "+79990310301")
	anna := registerDevice(t, ts, "+79990310302")
	g := createGroupAPI(t, ts, owner.token)
	addMemberAPI(t, ts, owner.token, g, anna.userID, "member")
	wantTops(t, ts, anna)
	gk, code := doRotate(t, ts, owner.token, g, 1, "periodic", []*device{owner, anna})
	if code != 201 {
		t.Fatalf("ротация: %d", code)
	}
	code, resp := sendGroupMessage(t, ts, anna, g, groupMsg{ClientMsgID: "d0000000-0000-0000-0000-000000310301", Kind: 1, GKVersion: 1,
		Key: &gk, Payload: sealGK(t, gk, []byte("кто идёт?"))}, false)
	if code != 201 {
		t.Fatalf("сообщение: %d", code)
	}
	said := messageIDFrom(t, resp)
	if code, _ = sendGroupMessage(t, ts, owner, g, groupMsg{ClientMsgID: "d0000000-0000-0000-0000-000000310302", Kind: 1, GKVersion: 1,
		Key: &gk, ReplyTo: said, Payload: sealGK(t, gk, []byte("я"))}, false); code != 201 {
		t.Fatalf("ответ: %d", code)
	}
	if got := groupReplies(t, srv, anna.id); len(got) != 1 || got[0].ReplyTo != said {
		t.Fatalf("ответ в закрытой: %+v", got)
	}
	if n := eventsOf(t, srv, anna.id, "message.group"); n != 0 {
		t.Fatalf("тело само прийти не должно: %d", n)
	}
}
