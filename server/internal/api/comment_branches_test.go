package api

import (
	"context"
	"encoding/json"
	"testing"
)

// ПЛАН-(КВ), решение 34: ответ на ответ делает комментарий веткой — она стоит на месте последнего сообщения, и о новом в
// ней узнают все, кто в ней писал.

type branchEvent struct {
	Kind      string `json:"kind"`
	EntityID  string `json:"entity_id"`
	MessageID int64  `json:"message_id"`
	CommentID int64  `json:"comment_id"`
	Thread    int64  `json:"thread_comment_id"`
	AuthorID  string `json:"author_id"`
	AtMs      int64  `json:"created_at_unix_ms"`
}

// commentEvents — события вида eventType в журнале устройства: номер комментария → событие.
func commentEvents(t *testing.T, srv *Server, deviceID, eventType string) map[int64]branchEvent {
	t.Helper()
	events, err := srv.Store.ListDeviceEvents(context.Background(), deviceID, 0, 500)
	if err != nil {
		t.Fatal(err)
	}
	out := map[int64]branchEvent{}
	for _, e := range events {
		if e.EventType != eventType {
			continue
		}
		var b branchEvent
		if err := json.Unmarshal(e.Payload, &b); err != nil {
			t.Fatal(err)
		}
		out[b.CommentID] = b
	}
	return out
}

type branchList struct {
	Branches bool `json:"branches"`
	Comments []struct {
		threadComment
		Last *threadComment `json:"last"`
	} `json:"comments"`
}

func TestВеткаКомментариевНаМестеПоследнегоСообщения(t *testing.T) {
	ts, srv := setup(t)
	owner := registerDevice(t, ts, "+79990299201")
	anna := registerDevice(t, ts, "+79990299202")
	boris := registerDevice(t, ts, "+79990299203")
	vera := registerDevice(t, ts, "+79990299204")
	ch, root := channelWithPost(t, ts, owner, levelEveryone)
	base := "/api/v1/channels/" + ch + "/posts/" + uint64s(root) + "/comments"
	say := func(d *device, text string, replyTo uint64) uint64 {
		t.Helper()
		body := commentBody(text)
		if replyTo != 0 {
			body = map[string]any{"text": text, "reply_to": replyTo}
		}
		var made struct {
			PostID uint64 `json:"post_id"`
		}
		if code := postAuthed(t, ts, d.token, "POST", base, body, &made); code != 201 {
			t.Fatalf("комментарий «%s»: %d", text, code)
		}
		return made.PostID
	}
	list := func(query string) branchList {
		t.Helper()
		var out branchList
		if code := getAuthed(t, ts, vera.token, base+"?top=1&branches=1"+query, &out); code != 200 {
			t.Fatalf("список: %d", code)
		}
		return out
	}

	first := say(anna, "обход ровный?", 0)
	answer := say(boris, "ровный", first)
	second := say(vera, "а схема?", 0)

	// Одиночный ответ — вложение, как было: места не меняет, ветки нет, и о ней никому не говорят.
	plain := list("")
	if !plain.Branches || len(plain.Comments) != 2 || plain.Comments[0].PostID != first || plain.Comments[0].Last != nil ||
		plain.Comments[0].Replies != 1 {
		t.Fatalf("одиночный ответ — не ветка: %+v", plain)
	}
	if got := commentEvents(t, srv, anna.id, "comment.branch"); len(got) != 0 {
		t.Fatalf("ветки ещё нет, а событие есть: %+v", got)
	}

	// Вера ответила на ответ Бориса — разговор стал веткой и встал ниже второго комментария.
	nested := say(vera, "где ровный?", answer)
	now := list("")
	if len(now.Comments) != 2 || now.Comments[0].PostID != second || now.Comments[1].PostID != first {
		t.Fatalf("ветка — на месте последнего сообщения: %+v", now)
	}
	branch := now.Comments[1]
	if branch.Last == nil || branch.Last.PostID != nested || branch.Last.Text != "где ровный?" ||
		branch.Last.ReplyTo != int64(answer) || branch.Last.AuthorID != vera.userID || branch.Replies != 2 {
		t.Fatalf("ветка несёт последнее сообщение и число: %+v", branch)
	}
	// Страница — после места, а не после номера комментария.
	if page := list("&limit=1&after=" + uint64s(second)); len(page.Comments) != 1 || page.Comments[0].PostID != first {
		t.Fatalf("страница после второго комментария: %+v", page)
	}
	if page := list("&after=" + uint64s(nested)); len(page.Comments) != 0 {
		t.Fatalf("после ветки ничего нет: %+v", page)
	}
	// Без параметра — порядок прежний: установленные версии ничего не заметят.
	var old branchList
	if code := getAuthed(t, ts, vera.token, base+"?top=1", &old); code != 200 || old.Branches || len(old.Comments) != 2 ||
		old.Comments[0].PostID != first || old.Comments[0].Last != nil {
		t.Fatalf("прежний вид: %d %+v", code, old)
	}

	// Борису ответили — «вам ответили», и второй раз о том же ему не говорят. Анне — «новое в ветке».
	toAnna := commentEvents(t, srv, anna.id, "comment.branch")
	if e, ok := toAnna[int64(nested)]; !ok || e.Kind != "channel" || e.EntityID != ch || e.MessageID != int64(root) ||
		e.Thread != int64(first) || e.AuthorID != vera.userID || e.AtMs == 0 {
		t.Fatalf("автору первого сообщения — новое в ветке: %+v", toAnna)
	}
	if got := commentEvents(t, srv, boris.id, "comment.branch"); len(got) != 0 {
		t.Fatalf("кому ответили, «новое в ветке» не нужно: %+v", got)
	}
	if got := commentEvents(t, srv, boris.id, "comment.reply"); len(got) != 1 {
		t.Fatalf("Борису — «вам ответили»: %+v", got)
	}

	// Анна отвечает Вере: Борис писал в ветке — ему «новое»; самой Анне и автору записи — нет.
	third := say(anna, "у моста", nested)
	if got := commentEvents(t, srv, boris.id, "comment.branch"); len(got) != 1 || got[int64(third)].AuthorID != anna.userID {
		t.Fatalf("писавшему в ветке — новое: %+v", got)
	}
	if got := commentEvents(t, srv, anna.id, "comment.branch"); len(got) != 1 {
		t.Fatalf("о своём не говорят: %+v", got)
	}
	if got := commentEvents(t, srv, owner.id, "comment.branch"); len(got) != 0 {
		t.Fatalf("автору записи хватает channel.comment: %+v", got)
	}

	// «Общение → Ответы»: с branches=1 — и новое в ветке; без параметра — только ответы.
	type news struct {
		Replies []struct {
			CommentID int64  `json:"comment_id"`
			Thread    int64  `json:"thread_comment_id"`
			Text      string `json:"text"`
			Branch    bool   `json:"branch"`
		} `json:"replies"`
	}
	var mine, before news
	if code := getAuthed(t, ts, boris.token, "/api/v1/comments/replies?branches=1", &mine); code != 200 || len(mine.Replies) != 2 ||
		mine.Replies[0].CommentID != int64(third) || !mine.Replies[0].Branch || mine.Replies[0].Text != "у моста" ||
		mine.Replies[0].Thread != int64(first) || mine.Replies[1].CommentID != int64(nested) || mine.Replies[1].Branch {
		t.Fatalf("список Бориса: %d %+v", code, mine)
	}
	if code := getAuthed(t, ts, boris.token, "/api/v1/comments/replies", &before); code != 200 || len(before.Replies) != 1 || before.Replies[0].Branch {
		t.Fatalf("без параметра — как было: %d %+v", code, before)
	}
	// Вера в ветке с третьего сообщения: написанное до неё — не новое. Ответ Анны ей — ответ, а не «новое».
	var toVera news
	if code := getAuthed(t, ts, vera.token, "/api/v1/comments/replies?branches=1", &toVera); code != 200 || len(toVera.Replies) != 1 || toVera.Replies[0].Branch {
		t.Fatalf("список Веры: %d %+v", code, toVera)
	}
}

func TestВеткаЗаписиКоторуюЧеловекБольшеНеВидитМолчит(t *testing.T) {
	ts, srv := setup(t)
	owner := registerDevice(t, ts, "+79990299211")
	anna := registerDevice(t, ts, "+79990299212")
	boris := registerDevice(t, ts, "+79990299213")
	ch, root := channelWithPost(t, ts, owner, levelMembers)
	for _, d := range []*device{anna, boris} {
		if code := postAuthed(t, ts, d.token, "POST", "/api/v1/channels/"+ch+"/subscribe", nil, nil); code != 200 {
			t.Fatalf("подписка: %d", code)
		}
	}
	base := "/api/v1/channels/" + ch + "/posts/" + uint64s(root) + "/comments"
	var first, answer, nested struct {
		PostID uint64 `json:"post_id"`
	}
	if code := postAuthed(t, ts, anna.token, "POST", base, commentBody("вопрос"), &first); code != 201 {
		t.Fatalf("комментарий: %d", code)
	}
	if code := postAuthed(t, ts, boris.token, "POST", base, map[string]any{"text": "ответ", "reply_to": first.PostID}, &answer); code != 201 {
		t.Fatalf("ответ: %d", code)
	}
	if code := postAuthed(t, ts, anna.token, "DELETE", "/api/v1/channels/"+ch+"/subscribe", nil, nil); code != 200 && code != 204 {
		t.Fatalf("отписка: %d", code)
	}
	if code := postAuthed(t, ts, boris.token, "POST", base, map[string]any{"text": "ещё", "reply_to": answer.PostID}, &nested); code != 201 {
		t.Fatalf("ответ на ответ: %d", code)
	}
	if got := commentEvents(t, srv, anna.id, "comment.branch"); len(got) != 0 {
		t.Fatalf("запись Анне больше не видна, а о ветке говорят: %+v", got)
	}
}
