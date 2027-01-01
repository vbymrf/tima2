package api

import (
	"crypto/ed25519"
	"encoding/base64"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strconv"
	"testing"

	timacrypto "tima/server/internal/crypto"
)

// ПЛАН-(КВ), КВ2: одно вложение у комментариев, комментарии «Описания» — сообщения с родителем, «ответы мне».

type threadComment struct {
	PostID          uint64 `json:"post_id"`
	CommentID       int64  `json:"comment_id"`
	AuthorID        string `json:"author_id"`
	Text            string `json:"text"`
	ThreadCommentID int64  `json:"thread_comment_id"`
	ReplyTo         int64  `json:"reply_to"`
	Replies         int    `json:"replies"`
}

type threadList struct {
	Comments []threadComment `json:"comments"`
	Allowed  bool            `json:"allowed"`
	PostVia  string          `json:"post_via"`
}

type repliesToMe struct {
	Replies []struct {
		Kind            string `json:"kind"`
		EntityID        string `json:"entity_id"`
		MessageID       int64  `json:"message_id"`
		CommentID       int64  `json:"comment_id"`
		ThreadCommentID int64  `json:"thread_comment_id"`
		ReplyTo         int64  `json:"reply_to"`
		AuthorID        string `json:"author_id"`
		Text            string `json:"text"`
	} `json:"replies"`
}

func TestОтветНаКомментарийКаналаЛожитсяВоВложение(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990299101")
	anna := registerDevice(t, ts, "+79990299102")
	oleg := registerDevice(t, ts, "+79990299103")
	ch, root := channelWithPost(t, ts, owner, levelEveryone)
	base := "/api/v1/channels/" + ch + "/posts/" + uint64s(root) + "/comments"

	var c1, r1, r2, c2 struct {
		PostID          uint64 `json:"post_id"`
		ThreadCommentID uint64 `json:"thread_comment_id"`
	}
	if code := postAuthed(t, ts, anna.token, "POST", base, commentBody("обход ровный?"), &c1); code != 201 || c1.ThreadCommentID != 0 {
		t.Fatalf("комментарий верхнего уровня: %d %+v", code, c1)
	}
	if code := postAuthed(t, ts, oleg.token, "POST", base, map[string]any{"text": "ровный", "reply_to": c1.PostID}, &r1); code != 201 ||
		r1.ThreadCommentID != c1.PostID {
		t.Fatalf("ответ на комментарий: %d %+v", code, r1)
	}
	// Ответ на ответ — в то же вложение: вложение одно.
	if code := postAuthed(t, ts, anna.token, "POST", base, map[string]any{"text": "спасибо", "reply_to": r1.PostID}, &r2); code != 201 ||
		r2.ThreadCommentID != c1.PostID {
		t.Fatalf("ответ на ответ — во вложение верхнего: %d %+v", code, r2)
	}
	if code := postAuthed(t, ts, oleg.token, "POST", base, commentBody("а схема?"), &c2); code != 201 {
		t.Fatalf("второй верхний: %d", code)
	}
	if code := postAuthed(t, ts, oleg.token, "POST", base, map[string]any{"text": "?", "reply_to": 999999}, nil); code != 404 {
		t.Fatalf("ответ на несуществующий комментарий: %d", code)
	}

	var top threadList
	if code := getAuthed(t, ts, anna.token, base+"?top=1", &top); code != 200 || len(top.Comments) != 2 ||
		top.Comments[0].PostID != c1.PostID || top.Comments[0].Replies != 2 || top.Comments[1].Replies != 0 {
		t.Fatalf("верхний уровень с числом ответов: %d %+v", code, top)
	}
	var page threadList
	if code := getAuthed(t, ts, anna.token, base+"?top=1&limit=1&after="+uint64s(c1.PostID), &page); code != 200 ||
		len(page.Comments) != 1 || page.Comments[0].PostID != c2.PostID {
		t.Fatalf("страница верхнего уровня после первого: %d %+v", code, page)
	}
	var nested threadList
	if code := getAuthed(t, ts, anna.token, base+"?thread="+uint64s(c1.PostID), &nested); code != 200 || len(nested.Comments) != 2 ||
		nested.Comments[0].PostID != r1.PostID || nested.Comments[0].ReplyTo != int64(c1.PostID) ||
		nested.Comments[1].ReplyTo != int64(r1.PostID) || nested.Comments[1].ThreadCommentID != int64(c1.PostID) {
		t.Fatalf("ответы вложения: %d %+v", code, nested)
	}
	var all threadList
	if code := getAuthed(t, ts, anna.token, base, &all); code != 200 || len(all.Comments) != 4 {
		t.Fatalf("без параметров — все подряд, как было: %d %d", code, len(all.Comments))
	}
	// Число на плашке — все комментарии вместе с ответами (решение 7).
	var feed feedAnswer
	if code := getAuthed(t, ts, anna.token, "/api/v1/channels/"+ch+"/posts", &feed); code != 200 || len(feed.Posts) != 1 ||
		feed.Posts[0].Comments != 4 {
		t.Fatalf("число комментариев записи: %d %+v", code, feed)
	}

	// «Ответы»: Ане ответил Олег (r1), Олегу ответила Аня (r2); свой ответ себе не приходит.
	var toAnna, toOleg repliesToMe
	if code := getAuthed(t, ts, anna.token, "/api/v1/comments/replies", &toAnna); code != 200 || len(toAnna.Replies) != 1 ||
		toAnna.Replies[0].CommentID != int64(r1.PostID) || toAnna.Replies[0].Kind != "channel" ||
		toAnna.Replies[0].MessageID != int64(root) || toAnna.Replies[0].AuthorID != oleg.userID ||
		toAnna.Replies[0].Text != "ровный" {
		t.Fatalf("ответы Ане: %d %+v", code, toAnna)
	}
	if code := getAuthed(t, ts, oleg.token, "/api/v1/comments/replies", &toOleg); code != 200 || len(toOleg.Replies) != 1 ||
		toOleg.Replies[0].CommentID != int64(r2.PostID) || toOleg.Replies[0].ThreadCommentID != int64(c1.PostID) {
		t.Fatalf("ответы Олегу: %d %+v", code, toOleg)
	}
}

func TestКомментарииОписанияСообществаСВложением(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990299111")
	reader := registerDevice(t, ts, "+79990299112")
	community := makeCommunity(t, ts, owner, "Прогулки")
	linkTo(t, ts, owner, community, "channel", newChannel(t, ts, owner))
	cbase := "/api/v1/communities/" + community
	if code := postAuthed(t, ts, reader.token, "POST", cbase+"/subscribe", nil, nil); code != 200 {
		t.Fatalf("подписка: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", cbase+"/messages", map[string]any{"text": "о нас"}, nil); code != 201 {
		t.Fatalf("описание: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "PUT", cbase+"/showcase-settings", map[string]any{"comments": true}, nil); code != 200 {
		t.Fatalf("включить комментарии: %d", code)
	}
	type showcase struct {
		Messages []struct {
			MessageID int64 `json:"message_id"`
			Comments  int   `json:"comments"`
		} `json:"messages"`
	}
	var page showcase
	if code := getAuthed(t, ts, reader.token, cbase+"/showcase", &page); code != 200 || len(page.Messages) != 1 {
		t.Fatalf("описание: %d %+v", code, page)
	}
	msg := strconv.FormatInt(page.Messages[0].MessageID, 10)
	comments := "/api/v1/level0/community/" + community + "/" + msg + "/comments"
	var c1, r1 struct {
		CommentID       int64 `json:"comment_id"`
		ThreadCommentID int64 `json:"thread_comment_id"`
	}
	if code := postAuthed(t, ts, reader.token, "POST", comments, map[string]any{"text": "здорово"}, &c1); code != 201 || c1.CommentID <= 0 {
		t.Fatalf("комментарий: %d %+v", code, c1)
	}
	if code := postAuthed(t, ts, owner.token, "POST", comments, map[string]any{"text": "спасибо", "reply_to": c1.CommentID}, &r1); code != 201 ||
		r1.ThreadCommentID != c1.CommentID {
		t.Fatalf("ответ владельца: %d %+v", code, r1)
	}
	// Комментарии — сообщения с родителем, но в «Описание» они не попадают и в его счёт не входят.
	if code := getAuthed(t, ts, reader.token, cbase+"/showcase", &page); code != 200 || len(page.Messages) != 1 || page.Messages[0].Comments != 2 {
		t.Fatalf("описание после комментариев: %d %+v", code, page)
	}
	var top, nested threadList
	if code := getAuthed(t, ts, reader.token, comments+"?top=1", &top); code != 200 || len(top.Comments) != 1 ||
		top.Comments[0].Replies != 1 || top.Comments[0].Text != "здорово" {
		t.Fatalf("верхний уровень: %d %+v", code, top)
	}
	if code := getAuthed(t, ts, reader.token, comments+"?thread="+strconv.FormatInt(c1.CommentID, 10), &nested); code != 200 ||
		len(nested.Comments) != 1 || nested.Comments[0].ReplyTo != c1.CommentID {
		t.Fatalf("ответы вложения: %d %+v", code, nested)
	}
	var toReader repliesToMe
	if code := getAuthed(t, ts, reader.token, "/api/v1/comments/replies", &toReader); code != 200 || len(toReader.Replies) != 1 ||
		toReader.Replies[0].Kind != "community" || toReader.Replies[0].CommentID != r1.CommentID {
		t.Fatalf("ответы подписчику: %d %+v", code, toReader)
	}
}

// sendThreadLeveled — подписанное сообщение группы с веткой и ответом (как у клиента: thread_root и reply_to входят в подпись).
func sendThreadLeveled(t *testing.T, ts *httptest.Server, sender *device, groupID, clientMsgID string, level int16,
	payload []byte, threadRoot, replyTo int64) (int, map[string]json.RawMessage) {
	t.Helper()
	const createdAt = 1_750_000_000_000
	cb := timacrypto.GroupMessageCanonicalBytes(timacrypto.GroupMessageMeta{
		GroupID:         groupID,
		SenderID:        sender.userID,
		SenderDevice:    sender.id,
		CreatedAtUnixMs: createdAt,
		ThreadRoot:      uint64(threadRoot),
		ReplyTo:         uint64(replyTo),
	}, payload)
	b64 := base64.RawURLEncoding
	body := map[string]any{
		"client_msg_id":      clientMsgID,
		"level":              level,
		"payload":            b64.EncodeToString(payload),
		"created_at_unix_ms": createdAt,
		"signature":          b64.EncodeToString(ed25519.Sign(sender.signKey, cb)),
		"thread_root":        threadRoot,
		"reply_to":           replyTo,
	}
	var resp map[string]json.RawMessage
	code := authedJSON(t, ts, "POST", "/api/v1/groups/"+groupID+"/messages", sender.token, body, &resp)
	return code, resp
}

func messageIDFrom(t *testing.T, resp map[string]json.RawMessage) int64 {
	t.Helper()
	var id int64
	if err := json.Unmarshal(resp["message_id"], &id); err != nil || id == 0 {
		t.Fatalf("номер сообщения: %v %s", err, resp["message_id"])
	}
	return id
}

func TestКомментарииОписанияГруппыВеткойУровня0(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990299121")
	member := registerDevice(t, ts, "+79990299122")
	outsider := registerDevice(t, ts, "+79990299123")
	groupID := createPublicGroupAPI(t, ts, owner.token)
	addMemberAPI(t, ts, owner.token, groupID, member.userID, "member")

	code, resp := sendLeveled(t, ts, owner, groupID, "c0000000-0000-0000-0000-000000029121", levelPublicShowcase,
		openBody(t, "описание группы"))
	if code != http.StatusCreated {
		t.Fatalf("уровень 0: %d", code)
	}
	root := messageIDFrom(t, resp)
	code, resp = sendLeveled(t, ts, owner, groupID, "c0000000-0000-0000-0000-000000029122", 1, openBody(t, "обычное"))
	if code != http.StatusCreated {
		t.Fatalf("уровень 1: %d", code)
	}
	plain := messageIDFrom(t, resp)

	// Комментарии к описанию выключены — участник уровнем 0 в ветке не пишет.
	if code, _ := sendThreadLeveled(t, ts, member, groupID, "c0000000-0000-0000-0000-000000029123", levelPublicShowcase,
		openBody(t, "рано"), root, 0); code != http.StatusForbidden {
		t.Fatalf("комментарий при выключенной настройке: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "PUT", "/api/v1/groups/"+groupID+"/showcase-settings",
		map[string]any{"comments": true}, nil); code != 200 {
		t.Fatalf("включить комментарии: %d", code)
	}
	code, resp = sendThreadLeveled(t, ts, member, groupID, "c0000000-0000-0000-0000-000000029124", levelPublicShowcase,
		openBody(t, "здорово"), root, 0)
	if code != http.StatusCreated {
		t.Fatalf("комментарий участника: %d %s", code, resp["error"])
	}
	c1 := messageIDFrom(t, resp)
	code, resp = sendThreadLeveled(t, ts, owner, groupID, "c0000000-0000-0000-0000-000000029125", levelPublicShowcase,
		openBody(t, "спасибо"), root, c1)
	if code != http.StatusCreated {
		t.Fatalf("ответ владельца: %d", code)
	}
	r1 := messageIDFrom(t, resp)
	// Уровень 0 в ветке обычного сообщения — не комментарий описания: участнику нельзя.
	if code, _ := sendThreadLeveled(t, ts, member, groupID, "c0000000-0000-0000-0000-000000029126", levelPublicShowcase,
		openBody(t, "мимо"), plain, 0); code != http.StatusForbidden {
		t.Fatalf("уровень 0 в ветке обычного сообщения: %d", code)
	}

	comments := "/api/v1/level0/group/" + groupID + "/" + strconv.FormatInt(root, 10) + "/comments"
	var top, nested threadList
	if code := getAuthed(t, ts, outsider.token, comments+"?top=1", &top); code != 200 || len(top.Comments) != 1 ||
		top.Comments[0].CommentID != c1 || top.Comments[0].Replies != 1 || top.PostVia != "group_message" || top.Allowed {
		t.Fatalf("посторонний читает верхний уровень: %d %+v", code, top)
	}
	if code := getAuthed(t, ts, member.token, comments+"?thread="+strconv.FormatInt(c1, 10), &nested); code != 200 ||
		len(nested.Comments) != 1 || nested.Comments[0].CommentID != r1 || nested.Comments[0].ReplyTo != c1 || !nested.Allowed {
		t.Fatalf("ответы вложения: %d %+v", code, nested)
	}
	// В «Описание» комментарий не попадает, его число — у сообщения.
	var page struct {
		Messages []struct {
			MessageID int64 `json:"message_id"`
			Comments  int   `json:"comments"`
		} `json:"messages"`
	}
	if code := getAuthed(t, ts, outsider.token, "/api/v1/groups/"+groupID+"/showcase", &page); code != 200 ||
		len(page.Messages) != 1 || page.Messages[0].MessageID != root || page.Messages[0].Comments != 2 {
		t.Fatalf("описание группы после комментариев: %d %+v", code, page)
	}
	var toMember repliesToMe
	if code := getAuthed(t, ts, member.token, "/api/v1/comments/replies", &toMember); code != 200 || len(toMember.Replies) != 1 ||
		toMember.Replies[0].Kind != "group" || toMember.Replies[0].CommentID != r1 || toMember.Replies[0].MessageID != root {
		t.Fatalf("ответы участнику: %d %+v", code, toMember)
	}
}
