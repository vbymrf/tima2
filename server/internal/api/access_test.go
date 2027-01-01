package api

// Доступ одним правилом (ADR-0054, ПЛАН-(ДС) ДС0–ДС3): каждая сущность × кто смотрит × круг × дверь выдачи.
//
// Дверь — любой запрос, которым запись можно получить: лента, по номеру, поиск, «Описание», закреплённое, комментарии.
// До 2027-01-01 двери сверяли доступ каждая по-своему, и то, что закрывала лента, отдавала соседняя.

import (
	"context"
	"fmt"
	"net/http/httptest"
	"sort"
	"strings"
	"testing"
	"time"

	"tima/server/internal/store"
)

// viewer — смотрящий в таблице: кто и до какого круга ему должно быть открыто (−1 — ничего).
type viewer struct {
	name string
	d    *device
	max  int16
}

type accessWorld struct {
	t   *testing.T
	ts  *httptest.Server
	st  *store.Store
	ctx context.Context
	n   int
}

func newAccessWorld(t *testing.T) *accessWorld {
	t.Helper()
	ts, srv := setup(t)
	return &accessWorld{t: t, ts: ts, st: srv.Store, ctx: context.Background()}
}

func (a *accessWorld) person() *device {
	a.t.Helper()
	a.n++
	return registerDevice(a.t, a.ts, fmt.Sprintf("+7999000%04d", 7000+a.n))
}

func (a *accessWorld) must(err error) {
	a.t.Helper()
	if err != nil {
		a.t.Fatal(err)
	}
}

func (a *accessWorld) invite(kind, id string, from, to *device) {
	a.t.Helper()
	_, err := a.st.CreateInvite(a.ctx, kind, id, from.userID, to.userID, time.Hour)
	a.must(err)
}

// channel — канал с записями кругов 0…3, под каждой — комментарий владельца.
func (a *accessWorld) channel(owner *device, public, hidden bool) (string, map[int16]uint64) {
	a.t.Helper()
	id, err := a.st.CreateChannel(a.ctx, store.Channel{Title: "канал", OwnerID: owner.userID, IsPublic: public, Hidden: hidden, CommentsEnabled: true})
	a.must(err)
	return id, a.posts(id, owner)
}

func (a *accessWorld) posts(channelID string, owner *device) map[int16]uint64 {
	a.t.Helper()
	out := map[int16]uint64{}
	for level := int16(0); level <= 3; level++ {
		p, err := a.st.CreatePost(a.ctx, store.ChannelPost{ChannelID: channelID, AuthorID: owner.userID, Text: fmt.Sprintf("zapis %d", level),
			Nodes: []string{fmt.Sprintf("zapis %d", level)}, CreatedAtUnixMs: time.Now().UnixMilli(), Level: level, MarkupVersion: 1})
		a.must(err)
		out[level] = p
		_, err = a.st.CreateComment(a.ctx, store.ChannelPost{ChannelID: channelID, AuthorID: owner.userID, Text: "разговор",
			Nodes: []string{"разговор"}, CreatedAtUnixMs: time.Now().UnixMilli(), MarkupVersion: 1}, p)
		a.must(err)
	}
	return out
}

func levelsIn(list []map[string]any) string {
	var out []string
	for _, p := range list {
		out = append(out, fmt.Sprint(p["level"]))
	}
	sort.Strings(out)
	return strings.Join(out, ",")
}

func upTo(max int16) string {
	var out []string
	for l := int16(0); l <= max; l++ {
		out = append(out, fmt.Sprint(l))
	}
	return strings.Join(out, ",")
}

// channelDoors — все двери канала одному смотрящему.
func (a *accessWorld) channelDoors(what, id string, posts map[int16]uint64, v viewer) {
	t, ts, token := a.t, a.ts, v.d.token
	t.Helper()
	path := "/api/v1/channels/" + id
	where := what + ", " + v.name
	var list struct {
		Posts []map[string]any `json:"posts"`
	}
	code := getAuthed(t, ts, token, path+"/posts", &list)
	if got := levelsIn(list.Posts); (code == 200) != (v.max >= 0) || got != upTo(v.max) {
		t.Errorf("%s: лента — код %d, круги «%s», нужны «%s»", where, code, got, upTo(v.max))
	}
	var found struct {
		Hits []map[string]any `json:"hits"`
	}
	code = getAuthed(t, ts, token, path+"/search?q=zapis", &found)
	if len(found.Hits) != int(v.max)+1 {
		t.Errorf("%s: поиск — код %d, найдено %d, нужно %d", where, code, len(found.Hits), v.max+1)
	}
	for _, door := range []string{"/showcase", "/pin"} {
		if code := getAuthed(t, ts, token, path+door, nil); (code == 200) != (v.max >= 0) {
			t.Errorf("%s: %s — код %d", where, door, code)
		}
	}
	for level, post := range posts {
		open := level <= v.max
		one := map[string]any{}
		getAuthed(t, ts, token, path+"/posts/"+uint64s(post), &one)
		if _, gives := one["message"]; gives != open {
			t.Errorf("%s: круг %d по номеру — отдано %v", where, level, gives)
		}
		talk := path + "/posts/" + uint64s(post) + "/comments"
		if code := getAuthed(t, ts, token, talk, nil); (code == 200) != open {
			t.Errorf("%s: круг %d, комментарии — код %d", where, level, code)
		}
		if code := postAuthed(t, ts, token, "POST", talk, map[string]any{"text": "слово"}, nil); (code == 201) != open {
			t.Errorf("%s: круг %d, свой комментарий — код %d", where, level, code)
		}
	}
}

func TestДоступККаналуОдинУВсехДверей(t *testing.T) {
	a := newAccessWorld(t)
	owner, moder, sub, asked, stranger, banned := a.person(), a.person(), a.person(), a.person(), a.person(), a.person()
	for _, c := range []struct {
		what           string
		public, hidden bool
		invited, other int16
	}{
		{"открытый канал", true, false, 1, 1},
		{"закрытый канал", false, false, -1, -1},
		{"секретный канал", true, true, 1, -1},
		{"секретный закрытый канал", false, true, 1, -1},
	} {
		id, posts := a.channel(owner, c.public, c.hidden)
		a.must(a.st.Subscribe(a.ctx, id, sub.userID))
		a.must(store.SetChannelStaffRole(a.ctx, a.st, id, moder.userID, "moderator"))
		a.invite("channel", id, owner, asked)
		a.must(a.st.Subscribe(a.ctx, id, banned.userID))
		a.must(store.BanUser(a.ctx, a.st, "channel", id, banned.userID, owner.userID))
		for _, v := range []viewer{{"владелец", owner, 3}, {"модератор", moder, 3}, {"подписчик", sub, 2},
			{"приглашённый", asked, c.invited}, {"посторонний", stranger, c.other}, {"забаненный", banned, c.other}} {
			a.channelDoors(c.what, id, posts, v)
		}
	}
}

func TestДоступКСтенеОдинУВсехДверей(t *testing.T) {
	a := newAccessWorld(t)
	owner, friend, reader, refused, stranger := a.person(), a.person(), a.person(), a.person(), a.person()
	открытьЛенту(t, a.ts, owner.token, friend.userID)
	wall, err := a.st.FeedOf(a.ctx, owner.userID)
	a.must(err)
	a.must(store.SetWallComments(a.ctx, a.st, owner.userID, true))
	posts := a.posts(wall, owner)
	a.must(store.SetWallShowTo(a.ctx, a.st, owner.userID, store.WallShowSubscribers))
	a.must(store.FollowWall(a.ctx, a.st, owner.userID, reader.userID))
	a.must(store.FollowWall(a.ctx, a.st, owner.userID, refused.userID))
	a.must(store.RemoveWallFollower(a.ctx, a.st, owner.userID, refused.userID, true))
	for _, c := range []struct {
		what           string
		show           int16
		friend, reader int16
	}{
		{"Стена «друзьям и подписчикам»", store.WallShowSubscribers, 2, 1},
		{"Стена «друзьям»", store.WallShowFriends, 2, -1},
		{"Стена «никому»", store.WallShowNobody, -1, -1},
	} {
		a.must(store.SetWallShowTo(a.ctx, a.st, owner.userID, c.show))
		for _, v := range []viewer{{"владелец", owner, 3}, {"друг", friend, c.friend}, {"подписчик Стены", reader, c.reader},
			{"запрещённый", refused, -1}, {"посторонний", stranger, -1}} {
			a.channelDoors(c.what, wall, posts, v)
		}
	}
	// Названный поимённо видит свою запись сверх круга, пока Стена не «никому».
	a.must(a.st.SetFeedGrant(a.ctx, wall, posts[3], owner.userID, stranger.userID, nil, true))
	for _, c := range []struct {
		show int16
		open bool
	}{{store.WallShowFriends, true}, {store.WallShowNobody, false}} {
		a.must(store.SetWallShowTo(a.ctx, a.st, owner.userID, c.show))
		one := map[string]any{}
		getAuthed(t, a.ts, stranger.token, "/api/v1/channels/"+wall+"/posts/"+uint64s(posts[3]), &one)
		if _, gives := one["message"]; gives != c.open {
			t.Errorf("названный по имени, «Показывать» %d: отдано %v", c.show, gives)
		}
		if code := getAuthed(t, a.ts, stranger.token, "/api/v1/channels/"+wall+"/posts/"+uint64s(posts[3])+"/comments", nil); (code == 200) != c.open {
			t.Errorf("названный по имени, «Показывать» %d: комментарии — код %d", c.show, code)
		}
	}
}

// group — группа с открытыми сообщениями кругов 0…3 и, у личной, зашифрованным.
func (a *accessWorld) group(owner *device, kind string, hidden bool) (string, map[int16]int64) {
	a.t.Helper()
	id, err := a.st.CreateGroup(a.ctx, store.Group{Kind: kind, Title: "группа", OwnerID: owner.userID, Hidden: hidden})
	a.must(err)
	out := map[int16]int64{}
	from := int16(0)
	if kind == "private" {
		from = -1
	}
	for level := from; level <= 3; level++ {
		a.n++
		m, _, err := a.st.SaveGroupMessage(a.ctx, store.GroupMessage{GroupID: id, ClientMsgID: fmt.Sprintf("d0000000-0000-0000-0000-%012d", a.n),
			SenderID: owner.userID, SenderDevice: owner.id, Payload: []byte("x"), Signature: make([]byte, 64),
			CreatedAtUnixMs: time.Now().UnixMilli(), Level: level, SearchText: fmt.Sprintf("zapis %d", level)})
		a.must(err)
		out[level] = m
	}
	return id, out
}

func (a *accessWorld) groupDoors(what, id string, msgs map[int16]int64, v viewer, member bool) {
	t, ts, token := a.t, a.ts, v.d.token
	t.Helper()
	path := "/api/v1/groups/" + id
	where := what + ", " + v.name
	want := upTo(v.max)
	if _, has := msgs[-1]; has && member {
		want = "-1," + want
	}
	var list struct {
		Messages []map[string]any `json:"messages"`
	}
	code := getAuthed(t, ts, token, path+"/messages", &list)
	if got := levelsIn(list.Messages); (code == 200) != (v.max >= 0) || got != want {
		t.Errorf("%s: история — код %d, круги «%s», нужны «%s»", where, code, got, want)
	}
	var found struct {
		Hits []map[string]any `json:"hits"`
	}
	code = getAuthed(t, ts, token, path+"/search?q=zapis", &found)
	if len(found.Hits) != int(v.max)+1 {
		t.Errorf("%s: поиск — код %d, найдено %d, нужно %d", where, code, len(found.Hits), v.max+1)
	}
	if code := getAuthed(t, ts, token, path+"/showcase", nil); (code == 200) != (v.max >= 0) {
		t.Errorf("%s: «Описание» — код %d", where, code)
	}
	if code := getAuthed(t, ts, token, path, nil); (code == 200) != (v.max >= 0) {
		t.Errorf("%s: карточка — код %d", where, code)
	}
	if code := getAuthed(t, ts, token, path+"/pin", nil); (code == 200) != member {
		t.Errorf("%s: закреплённое — код %d", where, code)
	}
	for level, m := range msgs {
		one := map[string]any{}
		getAuthed(t, ts, token, path+"/messages/"+uint64s(uint64(m)), &one)
		open := level <= v.max && (level >= 0 || member)
		if _, gives := one["message"]; gives != open {
			t.Errorf("%s: круг %d по номеру — отдано %v", where, level, gives)
		}
	}
	// Обращение к команде и просьба о вступлении — всякому, кому группа показана.
	if !member {
		if code := postAuthed(t, ts, token, "POST", path+"/join-requests", map[string]any{}, nil); (code == 201) != (v.max >= 0) {
			t.Errorf("%s: «Попроситься» — код %d", where, code)
		}
	}
}

func TestДоступКГруппеОдинУВсехДверей(t *testing.T) {
	a := newAccessWorld(t)
	owner, moder, member, named, late, card, asked, stranger, inFolder :=
		a.person(), a.person(), a.person(), a.person(), a.person(), a.person(), a.person(), a.person(), a.person()
	folder := func(hidden bool, groupID string) {
		id, err := a.st.CreateCommunity(a.ctx, store.Community{Title: "папка", OwnerID: owner.userID, IsPublic: true, Hidden: hidden})
		a.must(err)
		a.must(a.st.LinkItem(a.ctx, id, "group", groupID, owner.userID))
		ch, _ := a.channel(owner, true, false)
		a.must(a.st.LinkItem(a.ctx, id, "channel", ch, owner.userID))
		a.must(a.st.Subscribe(a.ctx, ch, inFolder.userID))
	}
	for _, c := range []struct {
		what                          string
		kind                          string
		hidden                        bool
		folder                        string
		card, asked, other, folderMax int16
	}{
		{"публичная группа", "public", false, "", 1, 1, 1, 1},
		{"личная группа", "private", false, "", 1, -1, -1, -1},
		{"секретная группа", "private", true, "", -1, 1, -1, -1},
		{"личная в папке", "private", false, "открытая", 1, 0, 0, 0},
		{"личная в секретной папке", "private", false, "секретная", 1, -1, -1, 0},
		{"секретная в папке", "private", true, "открытая", -1, 1, -1, -1},
	} {
		id, msgs := a.group(owner, c.kind, c.hidden)
		if c.folder != "" {
			folder(c.folder == "секретная", id)
		}
		a.must(a.st.AddGroupMember(a.ctx, id, moder.userID, "moderator"))
		for _, d := range []*device{member, named, late} {
			a.must(a.st.AddGroupMember(a.ctx, id, d.userID, "member"))
		}
		a.must(a.st.GrantLevel(a.ctx, id, named.userID, 3, "", owner.userID, true))
		a.must(a.st.GrantLevel(a.ctx, id, late.userID, 3, "2020-01", owner.userID, true)) // разрешение истекло
		a.must(a.st.SetGroupCardAudience(a.ctx, id, []string{card.userID}))
		a.invite("group", id, owner, asked)
		for _, v := range []viewer{{"владелец", owner, 3}, {"модератор", moder, 3}, {"участник", member, 2},
			{"названный по имени", named, 3}, {"разрешение истекло", late, 2}} {
			a.groupDoors(c.what, id, msgs, v, true)
		}
		for _, v := range []viewer{{"с карточкой", card, c.card}, {"приглашённый", asked, c.asked},
			{"посторонний", stranger, c.other}, {"свой в папке", inFolder, c.folderMax}} {
			a.groupDoors(c.what, id, msgs, v, false)
		}
		// Срок участия вышел — человек больше не участник, хотя строка ещё есть.
		a.must(a.st.SetMembershipTerm(a.ctx, id, member.userID, "2020-01"))
		a.groupDoors(c.what, id, msgs, viewer{"срок вышел", member, c.other}, false)
	}
}

func TestДоступКСообществуОдинУВсехДверей(t *testing.T) {
	a := newAccessWorld(t)
	owner, admin, inside, asked, stranger := a.person(), a.person(), a.person(), a.person(), a.person()
	for _, c := range []struct {
		what   string
		hidden bool
		other  bool
	}{{"сообщество", false, true}, {"секретное сообщество", true, false}} {
		id, err := a.st.CreateCommunity(a.ctx, store.Community{Title: "сообщество", OwnerID: owner.userID, IsPublic: true, Hidden: c.hidden})
		a.must(err)
		_, err = a.st.AddCommunityMessage(a.ctx, store.CommunityMessage{CommunityID: id, Nodes: []string{"описание"},
			CreatedAtUnixMs: time.Now().UnixMilli(), MarkupVersion: 1}, owner.userID)
		a.must(err)
		ch, _ := a.channel(owner, true, false)
		a.must(a.st.LinkItem(a.ctx, id, "channel", ch, owner.userID))
		a.must(a.st.SetCommunityAdmin(a.ctx, id, owner.userID, admin.userID, true))
		a.must(a.st.Subscribe(a.ctx, ch, inside.userID))
		a.invite("community", id, owner, asked)
		for _, v := range []struct {
			name string
			d    *device
			open bool
		}{{"владелец", owner, true}, {"админ", admin, true}, {"есть в канале", inside, true},
			{"приглашённый", asked, true}, {"посторонний", stranger, c.other}} {
			for _, door := range []string{"", "/messages", "/showcase", "/admins", "/voice-rooms"} {
				if code := getAuthed(t, a.ts, v.d.token, "/api/v1/communities/"+id+door, nil); (code == 200) != v.open {
					t.Errorf("%s, %s: «%s» — код %d", c.what, v.name, door, code)
				}
			}
			// «Написать сообществу» может всякий, кто видит страницу; команда себе не пишет.
			if v.d == owner || v.d == admin {
				continue
			}
			code := postAuthed(t, a.ts, v.d.token, "POST", "/api/v1/communities/"+id+"/thread/messages", map[string]any{"body": "d29yZA"}, nil)
			if (code == 200 || code == 201) != v.open {
				t.Errorf("%s, %s: обращение — код %d", c.what, v.name, code)
			}
		}
	}
}

// Стена подпиской на канал не открывается: её подписчик — друг, а друзей выбирает владелец. До 2027-01-01 знающий номер
// канала подписывался сам и читал записи «друзьям».
func TestВДрузьяСамНеЗапишешься(t *testing.T) {
	a := newAccessWorld(t)
	owner, friend, stranger := a.person(), a.person(), a.person()
	открытьЛенту(t, a.ts, owner.token, friend.userID)
	wall, err := a.st.FeedOf(a.ctx, owner.userID)
	a.must(err)
	for _, show := range []int16{store.WallShowNobody, store.WallShowFriends, store.WallShowSubscribers} {
		a.must(store.SetWallShowTo(a.ctx, a.st, owner.userID, show))
		if code := postAuthed(t, a.ts, stranger.token, "POST", "/api/v1/channels/"+wall+"/subscribe", nil, nil); code != 404 {
			t.Errorf("«Показывать» %d: подписка постороннего на канал Стены — %d", show, code)
		}
	}
	if got := комуОткрыта(t, a.ts, owner.token); len(got) != 1 || got[0] != friend.userID {
		t.Fatalf("друзья: %v", got)
	}
}

// Ссылка на Стене живёт, пока источник открыт (4а): стал секретным — записи нет у всех, у владельца заглушка; открыли —
// вернулась. Из закрытого от других не сохраняют вовсе.
func TestСсылкаНаСтенеЖивётПокаИсточникОткрыт(t *testing.T) {
	a := newAccessWorld(t)
	owner, friend, author, stranger := a.person(), a.person(), a.person(), a.person()
	открытьЛенту(t, a.ts, owner.token, friend.userID)
	показывать(t, a.ts, owner.token, store.WallShowFriends)
	save := func(d *device, kind, id string, message int64) int {
		return postAuthed(t, a.ts, d.token, "POST", "/api/v1/users/me/feed/items",
			map[string]any{"kind": kind, "container_id": id, "message_id": message, "level": 1}, nil)
	}
	type row struct {
		Unavailable bool `json:"unavailable"`
	}
	seen := func(path, token string) (live, stubs int) {
		var got struct {
			Items []struct {
				Unavailable any `json:"unavailable"`
			} `json:"items"`
		}
		getAuthed(t, a.ts, token, path, &got)
		for _, it := range got.Items {
			if it.Unavailable != nil && it.Unavailable != false {
				stubs++
			} else {
				live++
			}
		}
		return live, stubs
	}
	check := func(step string, want int) {
		t.Helper()
		if live, _ := seen("/api/v1/users/"+owner.userID+"/feed?stubs=1", friend.token); live != want {
			t.Errorf("%s: друг видит на Стене %d, ждали %d", step, live, want)
		}
		if live, _ := seen("/api/v1/users/me/feed/friends", friend.token); live != want {
			t.Errorf("%s: в «Друзьях» %d, ждали %d", step, live, want)
		}
		if live, stubs := seen("/api/v1/users/me/feed?stubs=1", owner.token); live != want || live+stubs != 2 {
			t.Errorf("%s: у владельца живых %d и заглушек %d, ждали живых %d из 2", step, live, stubs, want)
		}
	}
	group, msgs := a.group(author, "public", false)
	channel, posts := a.channel(author, true, false)
	a.must(a.st.AddGroupMember(a.ctx, group, owner.userID, "member"))
	a.must(a.st.Subscribe(a.ctx, channel, owner.userID))
	if g, c := save(owner, "group", group, msgs[1]), save(owner, "channel", channel, int64(posts[1])); g != 201 || c != 201 {
		t.Fatalf("сохранить из открытых: %d, %d", g, c)
	}
	check("источники открыты", 2)
	a.must(a.st.SetChannelHidden(a.ctx, channel, true))
	check("канал стал секретным", 1)
	secretGroup := func(hidden bool) {
		if code := postAuthed(t, a.ts, author.token, "PATCH", "/api/v1/groups/"+group, map[string]any{"hidden": hidden}, nil); code != 200 {
			t.Fatalf("секретность группы: %d", code)
		}
	}
	secretGroup(true)
	check("и группа стала секретной", 0)
	if g, c := save(owner, "group", group, msgs[2]), save(owner, "channel", channel, int64(posts[2])); g != 403 || c != 403 {
		t.Errorf("сохранить из секретных: группа %d, канал %d, ждали 403", g, c)
	}
	a.must(a.st.SetChannelHidden(a.ctx, channel, false))
	secretGroup(false)
	check("секретность сняли", 2)

	// Закрытый канал от постороннего и личная группа — и от участника тоже: из неё только копия.
	closed, closedPosts := a.channel(author, false, false)
	if code := save(stranger, "channel", closed, int64(closedPosts[1])); code != 404 {
		t.Errorf("из закрытого канала посторонним: %d", code)
	}
	personal, personalMsgs := a.group(author, "private", false)
	a.must(a.st.AddGroupMember(a.ctx, personal, owner.userID, "member"))
	if code := save(owner, "group", personal, personalMsgs[1]); code != 403 {
		t.Errorf("ссылкой из личной группы: %d", code)
	}
}

// Ответ на мой комментарий несёт текст: исключённому из канала он больше не отдаётся.
func TestОтветыИзЗакрытогоНеОтдаются(t *testing.T) {
	a := newAccessWorld(t)
	owner, reader := a.person(), a.person()
	channel, posts := a.channel(owner, false, false)
	a.must(a.st.Subscribe(a.ctx, channel, reader.userID))
	talk := "/api/v1/channels/" + channel + "/posts/" + uint64s(posts[2]) + "/comments"
	var mine struct {
		PostID uint64 `json:"post_id"`
	}
	if code := postAuthed(t, a.ts, reader.token, "POST", talk, map[string]any{"text": "вопрос"}, &mine); code != 201 {
		t.Fatalf("комментарий: %d", code)
	}
	if code := postAuthed(t, a.ts, owner.token, "POST", talk, map[string]any{"text": "ответ", "reply_to": mine.PostID}, nil); code != 201 {
		t.Fatalf("ответ: %d", code)
	}
	replies := func() int {
		var got struct {
			Replies []map[string]any `json:"replies"`
		}
		if code := getAuthed(t, a.ts, reader.token, "/api/v1/comments/replies?groups=1&branches=1&wall=1", &got); code != 200 {
			t.Fatalf("ответы: %d", code)
		}
		return len(got.Replies)
	}
	if n := replies(); n != 1 {
		t.Fatalf("подписчику — %d ответов", n)
	}
	a.must(store.BanUser(a.ctx, a.st, "channel", channel, reader.userID, owner.userID))
	if n := replies(); n != 0 {
		t.Fatalf("исключённому — %d ответов из закрытого канала", n)
	}
}

// Оценить можно только то, что открыто: запись «по разрешению» для подписчика — как несуществующая.
func TestЭмоцияТолькоНаОткрытое(t *testing.T) {
	a := newAccessWorld(t)
	owner, reader := a.person(), a.person()
	channel, posts := a.channel(owner, true, false)
	a.must(a.st.Subscribe(a.ctx, channel, reader.userID))
	for level, post := range posts {
		want := 200
		if level == 3 {
			want = 404
		}
		if code := postAuthed(t, a.ts, reader.token, "PUT", "/api/v1/votes/channel/"+channel+"/"+uint64s(post), map[string]any{"vote": 1}, nil); code != want {
			t.Errorf("палец, круг %d: %d, ждали %d", level, code, want)
		}
		if code := postAuthed(t, a.ts, reader.token, "PUT", "/api/v1/reactions/channel/"+channel+"/"+uint64s(post), map[string]any{"emotion": "interest"}, nil); level == 3 && code != 404 {
			t.Errorf("эмоция, круг 3: %d, ждали 404", code)
		}
	}
}

func TestЛичнаяПерепискаПостороннемуНеОткрывается(t *testing.T) {
	a := newAccessWorld(t)
	stranger := a.person()
	chat := "c0000000-0000-0000-0000-000000000001"
	one := map[string]any{}
	getAuthed(t, a.ts, stranger.token, "/api/v1/chats/"+chat+"/messages/1", &one)
	if _, gives := one["message"]; gives {
		t.Error("чужое сообщение отдано по номеру")
	}
	if code := getAuthed(t, a.ts, stranger.token, "/api/v1/chats/"+chat+"/pin", nil); code == 200 {
		t.Error("закреплённое чужой переписки отдано")
	}
}

// TestКомуСлатьИКомуОтдаватьОдно — WhoSees и SightOf обязаны отвечать одинаково: по всем сущностям, людям и кругам.
func TestКомуСлатьИКомуОтдаватьОдно(t *testing.T) {
	a := newAccessWorld(t)
	people := make([]*device, 9)
	for i := range people {
		people[i] = a.person()
	}
	owner, moder, member, named, card, asked, reader, folder := people[0], people[1], people[2], people[3], people[4], people[5], people[6], people[7]
	type entity struct{ kind, id, what string }
	var all []entity
	for _, hiddenFolder := range []bool{false, true} {
		community, err := a.st.CreateCommunity(a.ctx, store.Community{Title: "папка", OwnerID: owner.userID, IsPublic: true, Hidden: hiddenFolder})
		a.must(err)
		a.must(a.st.SetCommunityAdmin(a.ctx, community, owner.userID, moder.userID, true))
		a.invite("community", community, owner, asked)
		all = append(all, entity{"community", community, fmt.Sprintf("сообщество, секретное %v", hiddenFolder)})
		for _, hidden := range []bool{false, true} {
			for _, open := range []bool{false, true} {
				kind := "private"
				if open {
					kind = "public"
				}
				g, _ := a.group(owner, kind, hidden)
				a.must(a.st.LinkItem(a.ctx, community, "group", g, owner.userID))
				a.must(a.st.AddGroupMember(a.ctx, g, moder.userID, "moderator"))
				a.must(a.st.AddGroupMember(a.ctx, g, member.userID, "member"))
				a.must(a.st.AddGroupMember(a.ctx, g, named.userID, "member"))
				a.must(a.st.GrantLevel(a.ctx, g, named.userID, 3, "", owner.userID, true))
				a.must(a.st.SetGroupCardAudience(a.ctx, g, []string{card.userID}))
				a.invite("group", g, owner, asked)
				c, _ := a.channel(owner, open, hidden)
				a.must(a.st.LinkItem(a.ctx, community, "channel", c, owner.userID))
				a.must(store.SetChannelStaffRole(a.ctx, a.st, c, moder.userID, "admin"))
				a.must(a.st.Subscribe(a.ctx, c, member.userID))
				a.must(a.st.Subscribe(a.ctx, c, folder.userID))
				a.invite("channel", c, owner, asked)
				what := fmt.Sprintf("открытая %v, секретная %v, папка секретная %v", open, hidden, hiddenFolder)
				all = append(all, entity{"group", g, "группа: " + what}, entity{"channel", c, "канал: " + what})
			}
		}
	}
	for i, show := range []int16{0, 1, 2} {
		host := people[i]
		открытьЛенту(t, a.ts, host.token, member.userID)
		if host == member {
			открытьЛенту(t, a.ts, host.token, named.userID)
		}
		wall, err := a.st.FeedOf(a.ctx, host.userID)
		a.must(err)
		a.must(store.SetWallShowTo(a.ctx, a.st, host.userID, store.WallShowSubscribers))
		a.must(store.FollowWall(a.ctx, a.st, host.userID, reader.userID))
		a.must(store.SetWallShowTo(a.ctx, a.st, host.userID, show))
		all = append(all, entity{"channel", wall, fmt.Sprintf("Стена, показывать %d", show)})
	}
	nobody := people[8]
	cells := 0
	for _, e := range all {
		// Что открыто «всем», открыто и тому, кого сущность не знает: в WhoSees его нет и быть не может.
		base, err := store.SightOf(a.ctx, a.st, e.kind, e.id, nobody.userID)
		a.must(err)
		for level := int16(-1); level <= 3; level++ {
			seen := map[string]bool{}
			list, err := store.WhoSees(a.ctx, a.st, e.kind, e.id, level)
			a.must(err)
			for _, w := range list {
				seen[w.UserID] = true
			}
			for i, p := range people {
				sight, err := store.SightOf(a.ctx, a.st, e.kind, e.id, p.userID)
				a.must(err)
				cells++
				if seen[p.userID] && !sight.Sees(level) && level >= 0 {
					t.Errorf("%s, круг %d, человек %d: слать — да, отдавать — нет", e.what, level, i)
				}
				if sight.Sees(level) && !base.Sees(level) && !seen[p.userID] {
					t.Errorf("%s, круг %d, человек %d: отдавать — да, слать — нет", e.what, level, i)
				}
			}
		}
	}
	if cells < 800 {
		t.Fatalf("проверено всего %d клеток — таблица не собралась", cells)
	}
}
