package api

import (
	"net/http/httptest"
	"testing"
)

// Сообщества: связывание готового (ПЛАН-(СО)-СООБЩЕСТВ С1…С3).
//
// Проверяется главное обещание плана: связывание — это одна ссылка, а не переезд.
// Переписка группы после внесения обязана остаться той же строка в строку.

type communityPageAnswer struct {
	Community struct {
		CommunityID string `json:"community_id"`
		Title       string `json:"title"`
		Subscribed  bool   `json:"subscribed"`
		Owner       bool   `json:"owner"`
		Admin       bool   `json:"admin"`
	} `json:"community"`
	Items []struct {
		Kind     string `json:"kind"`
		ID       string `json:"id"`
		Title    string `json:"title"`
		Personal bool   `json:"personal"`
	} `json:"items"`
	Description []struct {
		MessageID int64    `json:"message_id"`
		Nodes     []string `json:"nodes"`
		Level     int16    `json:"level"`
	} `json:"description"`
}

// makeGroup — группа нужного вида: `public` — обычная, `private` — личная.
func makeGroup(t *testing.T, ts *httptest.Server, token, kind string) string {
	t.Helper()
	var resp struct {
		GroupID string `json:"group_id"`
	}
	if code := authedJSON(t, ts, "POST", "/api/v1/groups", token,
		map[string]any{"kind": kind, "title": "группа " + kind}, &resp); code != 201 {
		t.Fatalf("создание группы %s: %d", kind, code)
	}
	return resp.GroupID
}

func makeCommunity(t *testing.T, ts *httptest.Server, owner *device, title string) string {
	t.Helper()
	var created struct {
		CommunityID string `json:"community_id"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities",
		map[string]any{"title": title}, &created); code != 201 {
		t.Fatalf("создание сообщества: %d", code)
	}
	return created.CommunityID
}

func TestСвязываниеНеТрогаетПерепискуГруппы(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000200")

	groupID := makeGroup(t, ts, owner.token, "public")
	if code, _ := sendGroupMessage(t, ts, owner, groupID, groupMsg{
		ClientMsgID: "11111111-0000-0000-0000-000000000001",
		Payload:     []byte("было сказано до сообщества"),
	}, false); code != 201 {
		t.Fatalf("сообщение в группу: %d", code)
	}
	before := fetchGroupMessages(t, ts, owner.token, groupID, "")

	community := makeCommunity(t, ts, owner, "Ядро")
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
		map[string]any{"kind": "group", "id": groupID}, nil); code != 201 {
		t.Fatalf("связывание группы: %d", code)
	}

	after := fetchGroupMessages(t, ts, owner.token, groupID, "")
	if len(before) != len(after) || len(after) == 0 {
		t.Fatalf("переписка изменилась: было %d, стало %d", len(before), len(after))
	}
	// Ни одной строки содержимого связывание не трогает — это и есть смысл сообщества.
	if string(before[0]["message_id"]) != string(after[0]["message_id"]) ||
		string(before[0]["payload"]) != string(after[0]["payload"]) {
		t.Fatalf("сообщение изменилось: %v → %v", before[0], after[0])
	}

	var page communityPageAnswer
	if code := getAuthed(t, ts, owner.token, "/api/v1/communities/"+community, &page); code != 200 {
		t.Fatalf("страница сообщества: %d", code)
	}
	if len(page.Items) != 1 || page.Items[0].ID != groupID || page.Items[0].Kind != "group" {
		t.Fatalf("состав: %+v", page.Items)
	}
	if !page.Community.Owner || !page.Community.Subscribed {
		t.Fatal("владелец обязан быть подписан на своё сообщество со дня основания")
	}
}

func TestЧужуюГруппуСвязатьНельзя(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000201")
	outsider := registerDevice(t, ts, "+79990000202")

	community := makeCommunity(t, ts, owner, "Ядро")
	foreign := makeGroup(t, ts, outsider.token, "public")

	// Право — владелец сообщества И владелец элемента одновременно (развилка С-2).
	// Иначе связывание становится способом присвоить чужую группу.
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
		map[string]any{"kind": "group", "id": foreign}, nil); code != 403 {
		t.Fatalf("чужая группа связана: %d, ожидалось 403", code)
	}
}

func TestЭлементНеБываетВДвухСообществах(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000203")

	first := makeCommunity(t, ts, owner, "Первое")
	second := makeCommunity(t, ts, owner, "Второе")
	groupID := makeGroup(t, ts, owner.token, "public")

	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+first+"/items",
		map[string]any{"kind": "group", "id": groupID}, nil); code != 201 {
		t.Fatalf("первое связывание: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+second+"/items",
		map[string]any{"kind": "group", "id": groupID}, nil); code != 409 {
		t.Fatalf("группа попала во второе сообщество: %d, ожидалось 409", code)
	}

	// Отвязанная возвращается в отдельное состояние и связывается заново.
	if code := postAuthed(t, ts, owner.token, "DELETE",
		"/api/v1/communities/"+first+"/items/group/"+groupID, nil, nil); code != 204 {
		t.Fatalf("отвязывание: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+second+"/items",
		map[string]any{"kind": "group", "id": groupID}, nil); code != 201 {
		t.Fatalf("повторное связывание после отвязывания: %d", code)
	}
}

// Личная группа в папке видна всем, кто видит папку (ПЛАН-(ДС) §7.1, заказчик 2027-01-01: «1а»); открывает её название
// сам владелец, внося. Сообщения закрыты, пока не приняли.
func TestЛичнаяГруппаВПапкеВиднаИЗакрыта(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000204")
	outsider := registerDevice(t, ts, "+79990000205")

	community := makeCommunity(t, ts, owner, "Ядро")
	personal := makeGroup(t, ts, owner.token, "private")
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
		map[string]any{"kind": "group", "id": personal}, nil); code != 201 {
		t.Fatalf("связывание личной группы: %d", code)
	}

	var mine communityPageAnswer
	if code := getAuthed(t, ts, owner.token, "/api/v1/communities/"+community, &mine); code != 200 {
		t.Fatalf("своя страница: %d", code)
	}
	if len(mine.Items) != 1 || !mine.Items[0].Personal {
		t.Fatalf("владелец обязан видеть свой состав: %+v", mine.Items)
	}

	var theirs communityPageAnswer
	if code := getAuthed(t, ts, outsider.token, "/api/v1/communities/"+community, &theirs); code != 200 {
		t.Fatalf("чужая страница: %d", code)
	}
	if len(theirs.Items) != 1 || !theirs.Items[0].Personal {
		t.Fatalf("посторонний не видит личную группу в папке: %+v", theirs.Items)
	}
	var card struct {
		CanAsk bool `json:"can_ask"`
	}
	if code := getAuthed(t, ts, outsider.token, "/api/v1/groups/"+personal, &card); code != 200 || !card.CanAsk {
		t.Fatalf("карточка личной группы из папки: %d %+v", code, card)
	}
	if code := getAuthed(t, ts, outsider.token, "/api/v1/groups/"+personal+"/members", nil); code != 404 {
		t.Fatalf("состав личной группы открыт постороннему: %d", code)
	}
}

func TestОписаниеСообществаЭтоСообщенияУровня0(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000206")
	outsider := registerDevice(t, ts, "+79990000207")
	community := makeCommunity(t, ts, owner, "Ядро")

	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/messages",
		map[string]any{"text": "мы делаем мессенджер"}, nil); code != 201 {
		t.Fatalf("описание: %d", code)
	}
	// Пишет владелец и админы; посторонний — нет.
	if code := postAuthed(t, ts, outsider.token, "POST", "/api/v1/communities/"+community+"/messages",
		map[string]any{"text": "а я тут напишу"}, nil); code != 403 {
		t.Fatalf("посторонний написал описание: %d", code)
	}

	var page communityPageAnswer
	if code := getAuthed(t, ts, outsider.token, "/api/v1/communities/"+community, &page); code != 200 {
		t.Fatalf("страница: %d", code)
	}
	if len(page.Description) != 1 || page.Description[0].Nodes[0] != "мы делаем мессенджер" {
		t.Fatalf("описание: %+v", page.Description)
	}
	// «Всем и всегда» — уровень 0, и он назван прямо.
	if page.Description[0].Level != levelPublicShowcase {
		t.Fatalf("круг описания: %d", page.Description[0].Level)
	}
}

func TestПодпискаНаСообществоИРоли(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000208")
	reader := registerDevice(t, ts, "+79990000209")
	community := makeCommunity(t, ts, owner, "Ядро")
	linkTo(t, ts, owner, community, "channel", newChannel(t, ts, owner))

	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/communities/"+community+"/subscribe", nil, nil); code != 200 {
		t.Fatalf("подписка: %d", code)
	}
	var mine struct {
		Communities []struct {
			CommunityID string `json:"community_id"`
			Admin       bool   `json:"admin"`
		} `json:"communities"`
	}
	if code := getAuthed(t, ts, reader.token, "/api/v1/communities", &mine); code != 200 || len(mine.Communities) != 1 {
		t.Fatalf("свои сообщества: %d, %+v", code, mine.Communities)
	}
	if mine.Communities[0].Admin {
		t.Fatal("подписка не делает админом")
	}

	// Роли раздаёт владелец, и только он.
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/communities/"+community+"/admins",
		map[string]any{"user_id": reader.userID}, nil); code != 403 {
		t.Fatalf("подписчик назначил себя админом: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/admins",
		map[string]any{"user_id": reader.userID}, nil); code != 201 {
		t.Fatalf("назначение админа: %d", code)
	}
	// Админ сообщества пишет описание — и это всё, что даёт ему роль здесь.
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/communities/"+community+"/messages",
		map[string]any{"text": "от админа"}, nil); code != 201 {
		t.Fatalf("админ не смог написать описание: %d", code)
	}
}

// Папка в порядке автора (миграция 0100, заказчик 2026-12-10): внесённое встаёт в конец, порядок задаёт владелец,
// посторонний переставить не может.
func TestСоставСообществаВПорядкеАвтора(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000221")
	outsider := registerDevice(t, ts, "+79990000222")
	community := makeCommunity(t, ts, owner, "Папка")
	first := makeGroup(t, ts, owner.token, "public")
	second := makeGroup(t, ts, owner.token, "public")
	third := makeGroup(t, ts, owner.token, "public")
	for _, g := range []string{first, second, third} {
		if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
			map[string]any{"kind": "group", "id": g}, nil); code != 201 {
			t.Fatalf("внесение: %d", code)
		}
	}
	ids := func() []string {
		var page communityPageAnswer
		if code := getAuthed(t, ts, owner.token, "/api/v1/communities/"+community, &page); code != 200 {
			t.Fatalf("страница: %d", code)
		}
		out := make([]string, 0, len(page.Items))
		for _, it := range page.Items {
			out = append(out, it.ID)
		}
		return out
	}
	if got := ids(); len(got) != 3 || got[0] != first || got[1] != second || got[2] != third {
		t.Fatalf("внесённое — в порядке внесения: %v", got)
	}
	order := map[string]any{"items": []map[string]any{
		{"kind": "group", "id": third}, {"kind": "group", "id": first}, {"kind": "group", "id": second},
	}}
	if code := postAuthed(t, ts, outsider.token, "PUT", "/api/v1/communities/"+community+"/items/order", order, nil); code != 403 {
		t.Fatalf("посторонний переставил: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "PUT", "/api/v1/communities/"+community+"/items/order", order, nil); code != 204 {
		t.Fatalf("порядок владельца: %d", code)
	}
	if got := ids(); got[0] != third || got[1] != first || got[2] != second {
		t.Fatalf("папка не в порядке автора: %v", got)
	}
	fourth := makeGroup(t, ts, owner.token, "public")
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
		map[string]any{"kind": "group", "id": fourth}, nil); code != 201 {
		t.Fatalf("внесение четвёртой: %d", code)
	}
	if got := ids(); len(got) != 4 || got[3] != fourth {
		t.Fatalf("новое внесённое — в конце: %v", got)
	}
}

// «Подписаться» приложений до 331 вводит в открытые каналы сообщества (0101, заказчик 2026-12-10: «А2»): секретный — нет;
// отписка снимает только пришедшие через сообщество; своя подписка остаётся. Внести и вынуть канал — состав не меняется
// (ПЛАН-(ДС) §7.3).
func TestПодпискаНаСообществоПодписываетНаОткрытыеКаналы(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000231")
	reader := registerDevice(t, ts, "+79990000232")
	community := makeCommunity(t, ts, owner, "Район")
	channel := func(title string) string {
		var created struct {
			ChannelID string `json:"channel_id"`
		}
		if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels", map[string]string{"title": title}, &created); code != 201 {
			t.Fatalf("канал %s: %d", title, code)
		}
		return created.ChannelID
	}
	link := func(id string) {
		if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
			map[string]any{"kind": "channel", "id": id}, nil); code != 201 {
			t.Fatalf("внесение канала: %d", code)
		}
	}
	news, own, secret := channel("Новости"), channel("Своя подписка"), channel("Секретный")
	if code := postAuthed(t, ts, owner.token, "PUT", "/api/v1/channels/"+secret+"/hidden", map[string]any{"hidden": true}, nil); code != 200 {
		t.Fatalf("секретный канал: %d", code)
	}
	link(news)
	link(own)
	link(secret)
	mine := func() map[string]bool {
		var out struct {
			Channels []struct {
				ChannelID string `json:"channel_id"`
			} `json:"channels"`
		}
		if code := getAuthed(t, ts, reader.token, "/api/v1/channels", &out); code != 200 {
			t.Fatalf("мои каналы: %d", code)
		}
		m := map[string]bool{}
		for _, c := range out.Channels {
			m[c.ChannelID] = true
		}
		return m
	}
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/channels/"+own+"/subscribe", nil, nil); code != 200 {
		t.Fatalf("своя подписка: %d", code)
	}
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/communities/"+community+"/subscribe", nil, nil); code/100 != 2 {
		t.Fatalf("подписка на сообщество: %d", code)
	}
	if m := mine(); !m[news] || !m[own] || m[secret] {
		t.Fatalf("после подписки на сообщество: новости=%v своя=%v секретный=%v", m[news], m[own], m[secret])
	}
	later := channel("Внесён позже")
	link(later)
	if mine()[later] {
		t.Fatal("внесённый канал получил подписчиков, которых не звал")
	}
	if code := postAuthed(t, ts, owner.token, "DELETE", "/api/v1/communities/"+community+"/items/channel/"+news, nil, nil); code != 204 {
		t.Fatalf("вынуть: %d", code)
	}
	if !mine()[news] {
		t.Fatal("вынутый канал потерял подписчика")
	}
	link(news)
	if code := postAuthed(t, ts, reader.token, "DELETE", "/api/v1/communities/"+community+"/subscribe", nil, nil); code/100 != 2 {
		t.Fatalf("отписка от сообщества: %d", code)
	}
	if !mine()[news] {
		t.Fatal("вынутый и внесённый снова канал — уже своя подписка, а отписка от сообщества её сняла")
	}
	if code := postAuthed(t, ts, reader.token, "DELETE", "/api/v1/channels/"+news+"/subscribe", nil, nil); code != 200 {
		t.Fatalf("отписка от канала: %d", code)
	}
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/communities/"+community+"/subscribe", nil, nil); code/100 != 2 || !mine()[news] {
		t.Fatalf("снова подписаться на сообщество: %d", code)
	}
	if code := postAuthed(t, ts, reader.token, "DELETE", "/api/v1/communities/"+community+"/subscribe", nil, nil); code/100 != 2 {
		t.Fatalf("отписка от сообщества: %d", code)
	}
	if m := mine(); m[news] || !m[own] {
		t.Fatalf("после отписки: новости=%v (должна уйти) своя=%v (должна остаться)", m[news], m[own])
	}
}

// Секретное в папке — только своим (заказчик 2026-12-10, Б1а): админ сообщества, не подписанный на секретный канал, его не
// видит; владелец (подписчик своего канала) видит.
func TestСекретноеВПапкеТолькоСвоим(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000241")
	admin := registerDevice(t, ts, "+79990000242")
	community := makeCommunity(t, ts, owner, "Тайны")
	var created struct {
		ChannelID string `json:"channel_id"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels", map[string]string{"title": "Секретный"}, &created); code != 201 {
		t.Fatalf("канал: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "PUT", "/api/v1/channels/"+created.ChannelID+"/hidden", map[string]any{"hidden": true}, nil); code != 200 {
		t.Fatalf("секретный: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
		map[string]any{"kind": "channel", "id": created.ChannelID}, nil); code != 201 {
		t.Fatalf("внесение: %d", code)
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/admins",
		map[string]any{"user_id": admin.userID}, nil); code != 201 {
		t.Fatalf("админ: %d", code)
	}
	count := func(d *device) int {
		var page communityPageAnswer
		if code := getAuthed(t, ts, d.token, "/api/v1/communities/"+community, &page); code != 200 {
			t.Fatalf("страница: %d", code)
		}
		return len(page.Items)
	}
	if n := count(owner); n != 1 {
		t.Fatalf("владелец-подписчик не видит свой секретный канал: %d", n)
	}
	if n := count(admin); n != 0 {
		t.Fatalf("админ сообщества, не подписанный на секретный канал, его видит: %d", n)
	}
}

// Подписка на сообщество вступает в его группы (0102, «Б2б, Б3б»): публичная — всегда; личная — только у секретного
// сообщества; отписка — выход из вступленного через сообщество. Внесение канала — служебная запись в его ленту («В2а»).
func TestПодпискаНаСообществоВступаетВГруппы(t *testing.T) {
	ts, _ := setup(t)
	owner := registerDevice(t, ts, "+79990000251")
	reader := registerDevice(t, ts, "+79990000252")
	community := makeCommunity(t, ts, owner, "Двор")
	public := makeGroup(t, ts, owner.token, "public")
	private := makeGroup(t, ts, owner.token, "private")
	link := func(kind, id string) {
		if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/communities/"+community+"/items",
			map[string]any{"kind": kind, "id": id}, nil); code != 201 {
			t.Fatalf("внесение %s: %d", kind, code)
		}
	}
	link("group", public)
	link("group", private)
	groups := func() map[string]bool {
		var out struct {
			Groups []struct {
				GroupID string `json:"group_id"`
			} `json:"groups"`
		}
		if code := getAuthed(t, ts, reader.token, "/api/v1/groups", &out); code != 200 {
			t.Fatalf("мои группы: %d", code)
		}
		m := map[string]bool{}
		for _, g := range out.Groups {
			m[g.GroupID] = true
		}
		return m
	}
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/communities/"+community+"/subscribe", nil, nil); code/100 != 2 {
		t.Fatalf("подписка: %d", code)
	}
	if m := groups(); !m[public] || m[private] {
		t.Fatalf("открытое сообщество: публичная=%v (да) личная=%v (нет)", m[public], m[private])
	}
	// Сообщество стало секретным — внесённая теперь личная группа никого не получает: вступают в каждую отдельно или по
	// приглашению от сообщества (ПЛАН-(ДС) §7.3).
	if code := postAuthed(t, ts, owner.token, "PUT", "/api/v1/communities/"+community+"/hidden", map[string]any{"hidden": true}, nil); code != 200 {
		t.Fatalf("секретное сообщество: %d", code)
	}
	private2 := makeGroup(t, ts, owner.token, "private")
	link("group", private2)
	if groups()[private2] {
		t.Fatal("внесённая личная группа получила участника, которого не принимали")
	}
	if code := postAuthed(t, ts, reader.token, "DELETE", "/api/v1/communities/"+community+"/subscribe", nil, nil); code/100 != 2 {
		t.Fatalf("отписка: %d", code)
	}
	if m := groups(); m[public] || m[private2] {
		t.Fatalf("после отписки: публичная=%v личная=%v (обе — нет)", m[public], m[private2])
	}

	var created struct {
		ChannelID string `json:"channel_id"`
	}
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels", map[string]string{"title": "Объявления"}, &created); code != 201 {
		t.Fatalf("канал: %d", code)
	}
	link("channel", created.ChannelID)
	var posts struct {
		Posts []struct {
			System string `json:"system"`
			Text   string `json:"text"`
		} `json:"posts"`
	}
	if code := getAuthed(t, ts, owner.token, "/api/v1/channels/"+created.ChannelID+"/posts", &posts); code != 200 {
		t.Fatalf("лента канала: %d", code)
	}
	if len(posts.Posts) != 1 || posts.Posts[0].System != "community_linked" || posts.Posts[0].Text != "Двор" {
		t.Fatalf("служебная запись о внесении: %+v", posts.Posts)
	}
}
