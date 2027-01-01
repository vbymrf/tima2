package api

// Сообщество — папка (ПЛАН-(ДС) §7, заказчик 2027-01-01): чья она, что в ней видно, откуда число людей, и одно место, из
// которого управляют всем сразу.

import (
	"net/http/httptest"
	"slices"
	"sort"
	"strings"
	"testing"

	"tima/server/internal/store"
)

type folderItem struct {
	Kind     string `json:"kind"`
	ID       string `json:"id"`
	Personal bool   `json:"personal"`
	Hidden   bool   `json:"hidden"`
	Mine     bool   `json:"mine"`
	Members  int    `json:"members"`
}

// folderOf — состав папки глазами человека; код ответа страницы.
func folderOf(t *testing.T, ts *httptest.Server, d *device, community string) (int, map[string]folderItem) {
	t.Helper()
	var page struct {
		Items []folderItem `json:"items"`
	}
	code := getAuthed(t, ts, d.token, "/api/v1/communities/"+community, &page)
	out := map[string]folderItem{}
	for _, it := range page.Items {
		out[it.ID] = it
	}
	return code, out
}

// myFolders — «Каталог»: мои сообщества.
func myFolders(t *testing.T, ts *httptest.Server, d *device) []string {
	t.Helper()
	var mine struct {
		Communities []struct {
			CommunityID string `json:"community_id"`
		} `json:"communities"`
	}
	if code := getAuthed(t, ts, d.token, "/api/v1/communities", &mine); code != 200 {
		t.Fatalf("мои сообщества: %d", code)
	}
	var out []string
	for _, c := range mine.Communities {
		out = append(out, c.CommunityID)
	}
	sort.Strings(out)
	return out
}

// communityCount — число подписчиков сообщества, каким его говорит сервер (поиск, шапка без состава).
func communityCount(t *testing.T, ts *httptest.Server, d *device, community string) int {
	t.Helper()
	var got struct {
		Counts map[string]int `json:"counts"`
	}
	if code := postAuthed(t, ts, d.token, "POST", "/api/v1/entities/counts",
		map[string]any{"kind": "community", "ids": []string{community}}, &got); code != 200 {
		t.Fatalf("числа: %d", code)
	}
	return got.Counts[community]
}

func linkTo(t *testing.T, ts *httptest.Server, owner *device, community, kind, id string) {
	t.Helper()
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
		map[string]any{"kind": kind, "id": id}, nil); code != 201 {
		t.Fatalf("внесение %s: %d", kind, code)
	}
}

// folderWorld — сообщество со всеми видами сущностей: публичная, личная и секретная группы, открытый и секретный каналы.
type folderWorld struct {
	community, public, private, secretGroup, channel, secretChannel string
}

func newFolderWorld(t *testing.T, ts *httptest.Server, owner *device, hidden bool) folderWorld {
	t.Helper()
	w := folderWorld{community: makeCommunity(t, ts, owner, "dvor")}
	w.public, w.private, w.secretGroup = makeGroup(t, ts, owner.token, "public"), makeGroup(t, ts, owner.token, "private"), makeGroup(t, ts, owner.token, "private")
	w.channel, w.secretChannel = newChannel(t, ts, owner), newChannel(t, ts, owner)
	if code := postAuthed(t, ts, owner.token, "PATCH", "/api/v1/groups/"+w.secretGroup, map[string]any{"hidden": true}, nil); code != 200 {
		t.Fatalf("секретная группа: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "PUT", "/api/v1/channels/"+w.secretChannel+"/hidden", map[string]any{"hidden": true}, nil); code != 200 {
		t.Fatalf("секретный канал: %d", code)
	}
	for _, g := range []string{w.public, w.private, w.secretGroup} {
		linkTo(t, ts, owner, w.community, "group", g)
	}
	for _, c := range []string{w.channel, w.secretChannel} {
		linkTo(t, ts, owner, w.community, "channel", c)
	}
	if hidden {
		if code := postAuthed(t, ts, owner.token, "PUT", "/api/v1/communities/"+w.community+"/hidden", map[string]any{"hidden": true}, nil); code != 200 {
			t.Fatalf("секретное сообщество: %d", code)
		}
	}
	return w
}

func TestПапкаУТогоКтоЕстьВнутри(t *testing.T) {
	ts, srv := setup(t)
	owner, reader, stranger := registerDevice(t, ts, "+79990331001"), registerDevice(t, ts, "+79990331002"), registerDevice(t, ts, "+79990331003")
	w := newFolderWorld(t, ts, owner, false)
	if got := myFolders(t, ts, reader); len(got) != 0 {
		t.Fatalf("папка у постороннего: %v", got)
	}
	// Посторонний открывает папку по ссылке и видит всё, кроме секретного; личную — с «Попроситься».
	code, items := folderOf(t, ts, stranger, w.community)
	if code != 200 || len(items) != 3 || !items[w.private].Personal || items[w.private].Mine || items[w.secretGroup].ID != "" || items[w.secretChannel].ID != "" {
		t.Fatalf("папка глазами постороннего: %d %+v", code, items)
	}
	// Закрытый канал так и назван: «публичным» он звался у всех, кто не подписан (живая проверка 331).
	if items[w.channel].Personal {
		t.Fatal("открытый канал назван закрытым")
	}
	var closed struct {
		ChannelID string `json:"channel_id"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels", map[string]any{"title": "Закрытый", "is_public": false}, &closed); code != 201 {
		t.Fatalf("закрытый канал: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+w.community+"/items",
		map[string]any{"kind": "channel", "id": closed.ChannelID}, nil); code != 201 {
		t.Fatalf("внести закрытый канал: %d", code)
	}
	if _, items := folderOf(t, ts, stranger, w.community); !items[closed.ChannelID].Personal {
		t.Fatal("закрытый канал назван публичным")
	}
	if code := postAuthed(t, ts, stranger.token, "POST", "/api/v1/groups/"+w.private+"/join-requests", nil, nil); code != 201 {
		t.Fatalf("«Попроситься» в личную из папки: %d", code)
	}
	asked := eventsOf(t, srv, owner.id, "group.rotation_needed")
	if code := postAuthed(t, ts, owner.token, "PATCH", "/api/v1/groups/"+w.private+"/join-requests/"+stranger.userID, map[string]any{"accept": true}, nil); code != 200 && code != 204 {
		t.Fatalf("принять просьбу: %d", code)
	}
	if got := eventsOf(t, srv, owner.id, "group.rotation_needed") - asked; got != 1 {
		t.Fatalf("приняли в личную группу, а смену ключа попросили %d раз", got)
	}
	if code := postAuthed(t, ts, stranger.token, "POST", "/api/v1/groups/"+w.secretGroup+"/join-requests", nil, nil); code != 404 {
		t.Fatalf("секретная группа открылась постороннему: %d", code)
	}
	// Подписался на один канал — папка в «Каталоге»; вышел — её нет.
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/channels/"+w.channel+"/subscribe", nil, nil); code != 200 {
		t.Fatalf("подписка: %d", code)
	}
	if got := myFolders(t, ts, reader); !slices.Equal(got, []string{w.community}) {
		t.Fatalf("папки нет у подписчика канала: %v", got)
	}
	if _, items := folderOf(t, ts, reader, w.community); !items[w.channel].Mine || items[w.public].Mine || items[w.channel].Members != 2 {
		t.Fatalf("состав у подписчика канала: %+v", items)
	}
	if code := postAuthed(t, ts, reader.token, "DELETE", "/api/v1/channels/"+w.channel+"/subscribe", nil, nil); code != 200 {
		t.Fatalf("отписка: %d", code)
	}
	if got := myFolders(t, ts, reader); len(got) != 0 {
		t.Fatalf("папка осталась у вышедшего из последней сущности: %v", got)
	}
	// У владельца папка есть и пустая.
	empty := makeCommunity(t, ts, owner, "Пустое")
	if got := myFolders(t, ts, owner); !slices.Contains(got, empty) {
		t.Fatalf("пустой папки нет у владельца: %v", got)
	}
	// Внести и вынуть — состав сущности не меняется.
	late := newChannel(t, ts, owner, reader)
	linkTo(t, ts, owner, w.community, "channel", late)
	if code := postAuthed(t, ts, owner.token, "DELETE", "/api/v1/communities/"+w.community+"/items/channel/"+late, nil, nil); code != 204 {
		t.Fatalf("вынуть: %d", code)
	}
	if code := getAuthed(t, ts, reader.token, "/api/v1/channels/"+late+"/posts", nil); code != 200 {
		t.Fatalf("канал вынули, а подписчик его потерял: %d", code)
	}
}

// Число подписчиков — сумма по тому, что человек видит: у того, кто есть в секретной, она в сумме, у постороннего — нет.
// Сумма по составу на устройстве и число сервера — одно и то же.
func TestЧислоСообществаУКаждогоСвоё(t *testing.T) {
	ts, srv := setup(t)
	owner, insider, stranger := registerDevice(t, ts, "+79990331011"), registerDevice(t, ts, "+79990331012"), registerDevice(t, ts, "+79990331013")
	w := newFolderWorld(t, ts, owner, false)
	addMemberAPI(t, ts, owner.token, w.secretGroup, insider.userID, "member")
	addMemberAPI(t, ts, owner.token, w.public, insider.userID, "member")
	for _, c := range []struct {
		name string
		d    *device
		want int
	}{{"владелец", owner, 7}, {"есть в секретной группе", insider, 6}, {"посторонний", stranger, 4}} {
		_, items := folderOf(t, ts, c.d, w.community)
		sum := 0
		for _, it := range items {
			sum += it.Members
		}
		if got := communityCount(t, ts, c.d, w.community); got != c.want || sum != c.want {
			t.Errorf("%s: сервер %d, сумма по составу %d, ждали %d", c.name, got, sum, c.want)
		}
	}
	// Секретной сущности, которой человек не видит, в числах нет вовсе.
	var got struct {
		Counts map[string]int `json:"counts"`
	}
	if code := postAuthed(t, ts, stranger.token, "POST", "/api/v1/entities/counts",
		map[string]any{"kind": "group", "ids": []string{w.secretGroup, w.public}}, &got); code != 200 || got.Counts[w.public] != 2 || len(got.Counts) != 1 {
		t.Fatalf("числа групп постороннему: %d %+v", code, got)
	}
	hits, err := store.SearchEntities(t.Context(), srv.Store, "dvor", "community", 20, insider.userID)
	if err != nil || len(hits) != 1 || hits[0].Count != 6 {
		t.Fatalf("число в поиске: %v %+v", err, hits)
	}
}

func TestПриглашениеОтСообществаВводитВоВсё(t *testing.T) {
	ts, srv := setup(t)
	owner, admin, guest, banned := registerDevice(t, ts, "+79990331021"), registerDevice(t, ts, "+79990331022"),
		registerDevice(t, ts, "+79990331023"), registerDevice(t, ts, "+79990331024")
	w := newFolderWorld(t, ts, owner, true)
	base := "/api/v1/communities/" + w.community
	if code := postAuthed(t, ts, owner.token, "POST", base+"/admins", map[string]any{"user_id": admin.userID}, nil); code != 201 {
		t.Fatalf("админ: %d", code)
	}
	enter := func(by, who *device) {
		t.Helper()
		var inv struct {
			InviteID string `json:"invite_id"`
		}
		if code := postAuthed(t, ts, by.token, "POST", base+"/invites", map[string]any{"user_id": who.userID}, &inv); code != 201 {
			t.Fatalf("приглашение: %d", code)
		}
		if code := postAuthed(t, ts, who.token, "PUT", "/api/v1/invites/"+inv.InviteID, map[string]any{"accept": true}, nil); code != 200 {
			t.Fatalf("принять: %d", code)
		}
	}
	if code := getAuthed(t, ts, guest.token, base, nil); code != 404 {
		t.Fatalf("секретное сообщество открылось без приглашения: %d", code)
	}
	// Человек уже есть в одной сущности — позвать во всё сообщество всё равно можно.
	addMemberAPI(t, ts, owner.token, w.public, guest.userID, "member")
	// Ключ личных групп вошедшему выдают участники: сервер просит о смене ключа в любой день месяца, а не только когда
	// сменилась эпоха, — иначе вошедший видит «Не расшифровано» (живая проверка 331).
	asked := eventsOf(t, srv, owner.id, "group.rotation_needed")
	enter(admin, guest)
	if got := eventsOf(t, srv, owner.id, "group.rotation_needed") - asked; got != 2 {
		t.Fatalf("смену ключа при входе попросили %d раз, личных групп — 2", got)
	}
	_, items := folderOf(t, ts, guest, w.community)
	if len(items) != 5 {
		t.Fatalf("после приглашения от сообщества видно %d сущностей из 5: %+v", len(items), items)
	}
	for id, it := range items {
		if !it.Mine {
			t.Errorf("не вошёл в %s %s", it.Kind, id)
		}
	}
	if code := postAuthed(t, ts, owner.token, "POST", base+"/invites", map[string]any{"user_id": guest.userID}, nil); code != 409 {
		t.Fatalf("того, кто есть везде, позвали снова: %d", code)
	}
	// Забаненный в одном канале туда и не попадает, а в остальное — да.
	if err := store.BanUser(t.Context(), srv.Store, "channel", w.channel, banned.userID, owner.userID); err != nil {
		t.Fatal(err)
	}
	enter(owner, banned)
	if _, items := folderOf(t, ts, banned, w.community); items[w.channel].Mine || !items[w.private].Mine || !items[w.secretChannel].Mine {
		t.Fatalf("забаненный в канале: %+v", items)
	}
	// Участник без роли от имени сообщества не зовёт.
	if code := postAuthed(t, ts, guest.token, "POST", base+"/invites", map[string]any{"user_id": admin.userID}, nil); code != 403 {
		t.Fatalf("приглашение участником: %d", code)
	}
}

// Одно место на всё: исключить и забанить из сообщества — сразу из всех сущностей; личные группы просят сменить ключ.
func TestСообществоУправляетВсемиСразу(t *testing.T) {
	ts, srv := setup(t)
	owner, admin, reader, member := registerDevice(t, ts, "+79990331031"), registerDevice(t, ts, "+79990331032"),
		registerDevice(t, ts, "+79990331033"), registerDevice(t, ts, "+79990331034")
	w := newFolderWorld(t, ts, owner, false)
	base := "/api/v1/communities/" + w.community
	if code := postAuthed(t, ts, owner.token, "POST", base+"/admins", map[string]any{"user_id": admin.userID}, nil); code != 201 {
		t.Fatalf("админ: %d", code)
	}
	fill := func() {
		for _, g := range []string{w.public, w.private, w.secretGroup} {
			addMemberAPI(t, ts, owner.token, g, reader.userID, "member")
		}
		for _, c := range []string{w.channel, w.secretChannel} {
			if err := srv.Store.Subscribe(t.Context(), c, reader.userID); err != nil {
				t.Fatal(err)
			}
		}
	}
	fill()
	addMemberAPI(t, ts, owner.token, w.secretGroup, member.userID, "member")

	// Список людей — из того, что видит сам распоряжающийся: в секретной группе админа нет, и её участника он не узнаёт.
	var people subscribersReply
	if code := getAuthed(t, ts, admin.token, base+"/subscribers", &people); code != 200 || !listHas(people.Subscribers, reader.userID) || listHas(people.Subscribers, member.userID) {
		t.Fatalf("люди глазами админа: %d %+v", code, people)
	}
	people = subscribersReply{}
	if code := getAuthed(t, ts, owner.token, base+"/subscribers", &people); code != 200 || !listHas(people.Subscribers, member.userID) {
		t.Fatalf("люди глазами владельца: %d %+v", code, people)
	}
	// Тот же список устройство складывает само: составы открытых сущностей админу видны, личной и секретной — нет.
	for id, want := range map[string]int{w.public: 200, w.private: 404, w.secretGroup: 404} {
		if code := getAuthed(t, ts, admin.token, "/api/v1/groups/"+id+"/members", nil); code != want {
			t.Errorf("состав группы админу сообщества: %d, ждали %d", code, want)
		}
	}
	if code := getAuthed(t, ts, admin.token, "/api/v1/channels/"+w.channel+"/subscribers", nil); code != 200 {
		t.Errorf("подписчики канала админу сообщества: %d", code)
	}

	before := eventsOf(t, srv, owner.id, "group.rotation_needed")
	if code := postAuthed(t, ts, admin.token, "DELETE", base+"/subscribers/"+reader.userID, nil, nil); code != 204 {
		t.Fatalf("исключить: %d", code)
	}
	if got := myFolders(t, ts, reader); len(got) != 0 {
		t.Fatalf("исключённый остался в сообществе: %v", got)
	}
	if got := eventsOf(t, srv, owner.id, "group.rotation_needed") - before; got != 2 {
		t.Fatalf("смену ключа попросили %d раз, личных групп — 2", got)
	}
	fill()
	if code := postAuthed(t, ts, owner.token, "POST", base+"/subscribers/"+reader.userID+"/ban", nil, nil); code != 204 {
		t.Fatalf("забанить: %d", code)
	}
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/channels/"+w.channel+"/subscribe", nil, nil); code != 403 {
		t.Fatalf("забаненный в сообществе вошёл в канал: %d", code)
	}
	// Забаненный читает открытое, как посторонний, но вступить ему некуда: просьба принимается, вступление — нет.
	if code, items := folderOf(t, ts, reader, w.community); code != 200 || items[w.public].Mine {
		t.Fatalf("папка забаненному: %d %+v", code, items)
	}
}

// «Мои папки» и SightOf спрашивают одно и то же с двух сторон: от человека и от сообщества.
func TestПапкаТаЖеСОбеихСторон(t *testing.T) {
	ts, srv := setup(t)
	people := make([]*device, 6)
	for i := range people {
		people[i] = registerDevice(t, ts, "+7999033104"+string(rune('0'+i)))
	}
	owner := people[0]
	var all []string
	for i, hidden := range []bool{false, true} {
		w := newFolderWorld(t, ts, owner, hidden)
		all = append(all, w.community)
		if err := srv.Store.SetCommunityAdmin(t.Context(), w.community, owner.userID, people[1].userID, true); err != nil {
			t.Fatal(err)
		}
		if i == 0 {
			addMemberAPI(t, ts, owner.token, w.private, people[2].userID, "member")
			if err := srv.Store.Subscribe(t.Context(), w.secretChannel, people[3].userID); err != nil {
				t.Fatal(err)
			}
		} else {
			// Срок участия вышел — и папки нет.
			addMemberAPI(t, ts, owner.token, w.private, people[4].userID, "member")
			if err := srv.Store.SetMembershipTerm(t.Context(), w.private, people[4].userID, "2020-01"); err != nil {
				t.Fatal(err)
			}
		}
	}
	seen := 0
	for i, p := range people {
		mine := myFolders(t, ts, p)
		seen += len(mine)
		for _, c := range all {
			sight, err := store.SightOf(t.Context(), srv.Store, "community", c, p.userID)
			if err != nil {
				t.Fatal(err)
			}
			if sight.Inside() != slices.Contains(mine, c) {
				t.Errorf("человек %d, сообщество %s: в «моих» %v, по правилу %v", i, c, slices.Contains(mine, c), sight.Inside())
			}
		}
	}
	if seen != 6 {
		t.Fatalf("папок всего %d, ждали 6: %s", seen, strings.Join(all, " "))
	}
}
