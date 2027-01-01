package api

// Стена (ПЛАН-(ОЛ)-ЛЕНТ ОЛ10–ОЛ12): доступ у всей Стены, читательская подписка, запрет, события и
// лента друзей. Решения заказчика 2026-12-31 — в плане, §0.

import (
	"context"
	"net/http"
	"net/http/httptest"
	"testing"

	"tima/server/migrations"
)

type wallItem struct {
	PostID        uint64 `json:"post_id"`
	Level         int16  `json:"level"`
	EventKind     string `json:"event_kind"`
	EventGroupID  string `json:"event_group_id"`
	EventTitle    string `json:"event_group_title"`
	EventKindName string `json:"event_group_kind"`
	EventMembers  int    `json:"event_group_members"`
	EventMember   bool   `json:"event_viewer_member"`
	WallOwner     string `json:"wall_owner"`
	Via           string `json:"via"`
	Closed        bool   `json:"comments_closed"`
}

type wallFeed struct {
	Items     []wallItem `json:"items"`
	Friend    bool       `json:"friend"`
	Following bool       `json:"following"`
	Access    string     `json:"access"`
	CanFollow bool       `json:"can_follow"`
	Followers int        `json:"followers"`
}

func стенаЧужая(t *testing.T, ts *httptest.Server, token, ownerID string) wallFeed {
	t.Helper()
	var f wallFeed
	if code := authedJSON(t, ts, "GET", "/api/v1/users/"+ownerID+"/feed", token, nil, &f); code != http.StatusOK {
		t.Fatalf("чужая Стена: %d", code)
	}
	return f
}

func стенаСвоя(t *testing.T, ts *httptest.Server, token string) []wallItem {
	t.Helper()
	var f wallFeed
	if code := authedJSON(t, ts, "GET", "/api/v1/users/me/feed", token, nil, &f); code != http.StatusOK {
		t.Fatalf("своя Стена: %d", code)
	}
	return f.Items
}

type wallSettings struct {
	ShowTo          int16 `json:"show_to"`
	CommentsEnabled bool  `json:"comments_enabled"`
	Followers       int   `json:"followers"`
	FollowersNew    int   `json:"followers_new"`
}

func листСтены(t *testing.T, ts *httptest.Server, token string) wallSettings {
	t.Helper()
	var s wallSettings
	if code := authedJSON(t, ts, "GET", "/api/v1/users/me/wall", token, nil, &s); code != http.StatusOK {
		t.Fatalf("лист Стены: %d", code)
	}
	return s
}

func показывать(t *testing.T, ts *httptest.Server, token string, showTo int16) {
	t.Helper()
	if code := authedJSON(t, ts, "PATCH", "/api/v1/users/me/wall", token, map[string]any{"show_to": showTo}, nil); code != http.StatusOK {
		t.Fatalf("показывать %d: %d", showTo, code)
	}
}

func подписатьсяНаСтену(t *testing.T, ts *httptest.Server, token, ownerID string) int {
	t.Helper()
	return authedJSON(t, ts, "POST", "/api/v1/users/"+ownerID+"/wall/follow", token, nil, nil)
}

func событияСтены(items []wallItem) []wallItem {
	var out []wallItem
	for _, it := range items {
		if it.EventKind != "" {
			out = append(out, it)
		}
	}
	return out
}

// Умолчания: Стена видна только друзьям, обсуждение выключено. Посторонний не видит ничего — прежде
// он видел записи «всем» (правило снято решением заказчика 2026-12-31).
func TestСтенаПоУмолчаниюТолькоДрузьям(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000461")
	пётр := registerDevice(t, ts, "+79990000462")
	положиНаСтраницу(t, ts, анна,
		"dddddddd-0000-0000-0000-000000000001",
		"dddddddd-0000-0000-0000-000000000002")

	if s := листСтены(t, ts, анна.token); s.ShowTo != 1 || s.CommentsEnabled {
		t.Fatalf("умолчания: показывать=%d, обсуждение=%v — ждали 1 и false", s.ShowTo, s.CommentsEnabled)
	}
	f := стенаЧужая(t, ts, пётр.token, анна.userID)
	if len(f.Items) != 0 || f.Access != "friends_only" || f.Friend || f.CanFollow {
		t.Fatalf("посторонний: %d записей, доступ %q, друг=%v, можно подписаться=%v", len(f.Items), f.Access, f.Friend, f.CanFollow)
	}
	if code := открытьЛенту(t, ts, анна.token, пётр.userID); code != http.StatusCreated {
		t.Fatalf("открыть Стену: %d", code)
	}
	f = стенаЧужая(t, ts, пётр.token, анна.userID)
	if len(f.Items) != 2 || f.Access != "open" || !f.Friend {
		t.Fatalf("друг: %d записей, доступ %q, друг=%v", len(f.Items), f.Access, f.Friend)
	}
}

// «Никому» закрывает Стену и от друзей.
func TestНикомуСкрываетИОтДрузей(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000463")
	пётр := registerDevice(t, ts, "+79990000464")
	положиНаСтраницу(t, ts, анна,
		"dddddddd-0000-0000-0000-000000000003",
		"dddddddd-0000-0000-0000-000000000004")
	открытьЛенту(t, ts, анна.token, пётр.userID)
	показывать(t, ts, анна.token, 0)
	f := стенаЧужая(t, ts, пётр.token, анна.userID)
	if len(f.Items) != 0 || f.Access != "hidden" {
		t.Fatalf("скрытая Стена у друга: %d записей, доступ %q", len(f.Items), f.Access)
	}
}

// Подписка — только когда владелец разрешил; подписчик видит до «всем», не «своим». Сужение
// «Показывать» оставляет подписчика в списке, но закрывает ему Стену (Р4).
func TestПодпискаТолькоКогдаРазрешена(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000465")
	игорь := registerDevice(t, ts, "+79990000466")
	положиНаСтраницу(t, ts, анна,
		"dddddddd-0000-0000-0000-000000000005",
		"dddddddd-0000-0000-0000-000000000006")

	if code := подписатьсяНаСтену(t, ts, игорь.token, анна.userID); code != http.StatusForbidden {
		t.Fatalf("подписка на закрытую Стену: %d, ждали 403", code)
	}
	показывать(t, ts, анна.token, 2)
	if f := стенаЧужая(t, ts, игорь.token, анна.userID); !f.CanFollow || len(f.Items) != 0 {
		t.Fatalf("до подписки: можно=%v, записей %d", f.CanFollow, len(f.Items))
	}
	if code := подписатьсяНаСтену(t, ts, игорь.token, анна.userID); code != http.StatusCreated {
		t.Fatalf("подписка: %d", code)
	}
	f := стенаЧужая(t, ts, игорь.token, анна.userID)
	if len(f.Items) != 1 || !f.Following || f.Followers != 1 {
		t.Fatalf("подписчик: %d записей (ждали 1 — «всем»), подписан=%v, подписчиков %d", len(f.Items), f.Following, f.Followers)
	}
	if s := листСтены(t, ts, анна.token); s.Followers != 1 || s.FollowersNew != 1 {
		t.Fatalf("у владельца: подписчиков %d, новых %d", s.Followers, s.FollowersNew)
	}
	// То же число — в ответе, который приложение спрашивает раз в минуту (ПЛАН-(ДС) 5а): второй запрос не нужен.
	var news struct {
		Count        *int `json:"count"`
		FollowersNew int  `json:"followers_new"`
	}
	if code := getAuthed(t, ts, анна.token, "/api/v1/users/me/feed/friends?count=1&after=0", &news); code != 200 || news.Count == nil || news.FollowersNew != 1 {
		t.Fatalf("числа одним ответом: %d %+v", code, news)
	}
	if code := authedJSON(t, ts, "POST", "/api/v1/users/me/wall/followers/seen", анна.token, nil, nil); code != http.StatusNoContent {
		t.Fatalf("посмотрел: %d", code)
	}
	if s := листСтены(t, ts, анна.token); s.FollowersNew != 0 {
		t.Fatalf("новых после просмотра: %d", s.FollowersNew)
	}
	var mine struct {
		Following []struct {
			UserID string `json:"user_id"`
		} `json:"following"`
	}
	if code := authedJSON(t, ts, "GET", "/api/v1/users/me/following", игорь.token, nil, &mine); code != http.StatusOK ||
		len(mine.Following) != 1 || mine.Following[0].UserID != анна.userID {
		t.Fatalf("свои подписки: %d %+v", code, mine.Following)
	}

	показывать(t, ts, анна.token, 1)
	if f := стенаЧужая(t, ts, игорь.token, анна.userID); len(f.Items) != 0 || !f.Following {
		t.Fatalf("после сужения: %d записей, подписан=%v — подписчик остаётся, Стену не видит", len(f.Items), f.Following)
	}
	показывать(t, ts, анна.token, 2)
	if f := стенаЧужая(t, ts, игорь.token, анна.userID); len(f.Items) != 1 {
		t.Fatalf("после возврата подписки: %d записей", len(f.Items))
	}
}

// «Убрать» — может подписаться снова; «Запретить» — не может, пока запрет не сняли (Р12).
func TestЗапретПодписки(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000467")
	игорь := registerDevice(t, ts, "+79990000468")
	показывать(t, ts, анна.token, 2)
	if code := подписатьсяНаСтену(t, ts, игорь.token, анна.userID); code != http.StatusCreated {
		t.Fatalf("подписка: %d", code)
	}
	if code := authedJSON(t, ts, "DELETE", "/api/v1/users/me/wall/followers/"+игорь.userID, анна.token, nil, nil); code != http.StatusNoContent {
		t.Fatalf("убрать: %d", code)
	}
	if code := подписатьсяНаСтену(t, ts, игорь.token, анна.userID); code != http.StatusCreated {
		t.Fatalf("после «Убрать» подписка: %d", code)
	}
	if code := authedJSON(t, ts, "DELETE", "/api/v1/users/me/wall/followers/"+игорь.userID+"?ban=1", анна.token, nil, nil); code != http.StatusNoContent {
		t.Fatalf("запретить: %d", code)
	}
	if code := подписатьсяНаСтену(t, ts, игорь.token, анна.userID); code != http.StatusForbidden {
		t.Fatalf("запрещённый подписался: %d", code)
	}
	if f := стенаЧужая(t, ts, игорь.token, анна.userID); f.CanFollow || f.Following {
		t.Fatalf("запрещённому: можно=%v, подписан=%v", f.CanFollow, f.Following)
	}
	if code := authedJSON(t, ts, "DELETE", "/api/v1/users/me/wall/bans/"+игорь.userID, анна.token, nil, nil); code != http.StatusNoContent {
		t.Fatalf("снять запрет: %d", code)
	}
	if code := подписатьсяНаСтену(t, ts, игорь.token, анна.userID); code != http.StatusCreated {
		t.Fatalf("после снятия запрета: %d", code)
	}
}

// Мои друзья — кому открыта моя Стена, и взаимно ли.
func TestМоиДрузьяИВзаимность(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000469")
	пётр := registerDevice(t, ts, "+79990000470")
	игорь := registerDevice(t, ts, "+79990000471")
	открытьЛенту(t, ts, анна.token, пётр.userID)
	открытьЛенту(t, ts, пётр.token, анна.userID)
	открытьЛенту(t, ts, анна.token, игорь.userID)
	var resp struct {
		Friends []struct {
			UserID string `json:"user_id"`
			Mutual bool   `json:"mutual"`
		} `json:"friends"`
	}
	if code := authedJSON(t, ts, "GET", "/api/v1/users/me/wall/friends", анна.token, nil, &resp); code != http.StatusOK || len(resp.Friends) != 2 {
		t.Fatalf("друзья: %d, %+v", code, resp.Friends)
	}
	for _, f := range resp.Friends {
		if (f.UserID == пётр.userID) != f.Mutual {
			t.Fatalf("взаимность: %+v", f)
		}
	}
}

// Лента друзей: Стены тех, кто добавил меня (до «своим»), и тех, на кого я подписан (до «всем»);
// «after» — только новее, count=1 — число новых.
func TestЛентаДрузей(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000472")
	борис := registerDevice(t, ts, "+79990000473")
	пётр := registerDevice(t, ts, "+79990000474")
	положиНаСтраницу(t, ts, анна,
		"dddddddd-0000-0000-0000-000000000011",
		"dddddddd-0000-0000-0000-000000000012")
	положиНаСтраницу(t, ts, борис,
		"dddddddd-0000-0000-0000-000000000013",
		"dddddddd-0000-0000-0000-000000000014")
	открытьЛенту(t, ts, анна.token, пётр.userID)
	показывать(t, ts, борис.token, 2)
	if code := подписатьсяНаСтену(t, ts, пётр.token, борис.userID); code != http.StatusCreated {
		t.Fatalf("подписка на Бориса: %d", code)
	}

	var feed wallFeed
	if code := authedJSON(t, ts, "GET", "/api/v1/users/me/feed/friends", пётр.token, nil, &feed); code != http.StatusOK {
		t.Fatalf("лента друзей: %d", code)
	}
	from := map[string]int{}
	var newest, oldest uint64
	for _, it := range feed.Items {
		from[it.WallOwner+"/"+it.Via]++
		if it.PostID > newest {
			newest = it.PostID
		}
		if oldest == 0 || it.PostID < oldest {
			oldest = it.PostID
		}
	}
	if from[анна.userID+"/friend"] != 2 || from[борис.userID+"/follow"] != 1 || len(feed.Items) != 3 {
		t.Fatalf("состав ленты друзей: %v (ждали 2 от Анны как друга и 1 от Бориса по подписке)", from)
	}
	for i := 1; i < len(feed.Items); i++ {
		if feed.Items[i].PostID >= feed.Items[i-1].PostID {
			t.Fatalf("порядок: новые первыми, %d после %d", feed.Items[i].PostID, feed.Items[i-1].PostID)
		}
	}
	var after wallFeed
	authedJSON(t, ts, "GET", "/api/v1/users/me/feed/friends?after="+itoa(oldest), пётр.token, nil, &after)
	if len(after.Items) != 2 || after.Items[0].PostID > after.Items[1].PostID {
		t.Fatalf("after: %d записей, ждали 2 по возрастанию", len(after.Items))
	}
	var count struct {
		Count int `json:"count"`
	}
	authedJSON(t, ts, "GET", "/api/v1/users/me/feed/friends?count=1&after="+itoa(newest), пётр.token, nil, &count)
	if count.Count != 0 {
		t.Fatalf("новых после последней: %d", count.Count)
	}
	authedJSON(t, ts, "GET", "/api/v1/users/me/feed/friends?count=1&after="+itoa(oldest), пётр.token, nil, &count)
	if count.Count != 2 {
		t.Fatalf("новых после старейшей: %d", count.Count)
	}
}

// Запись на Стене не поднимает подписчикам «новое в канале» (заказчик 2027-01-01): внутри Стена — канал, но в
// «Каталоге» её нет, и такое уведомление негде открыть. Обычный канал того же человека — поднимает.
func TestЗаписьНаСтенеНеУведомляетКакКанал(t *testing.T) {
	ts, srv := setup(t)
	анна := registerDevice(t, ts, "+79990000475")
	пётр := registerDevice(t, ts, "+79990000476")
	if code := открытьЛенту(t, ts, анна.token, пётр.userID); code != http.StatusCreated && code != http.StatusOK {
		t.Fatalf("открыть Стену: %d", code)
	}
	ctx := context.Background()
	стена, err := srv.Store.FeedOf(ctx, анна.userID)
	if err != nil || стена == "" {
		t.Fatalf("Стена Анны: %q %v", стена, err)
	}
	if code := postAuthed(t, ts, анна.token, "POST", "/api/v1/channels/"+стена+"/posts",
		map[string]string{"text": "первый снег"}, nil); code != http.StatusCreated {
		t.Fatalf("запись на Стене: %d", code)
	}
	var page statesPage
	getAuthed(t, ts, пётр.token, "/api/v1/users/me/states?after=0", &page)
	if top := topOf(t, page, стена); top != nil {
		t.Fatalf("Стена подняла вершину канала: %+v", top)
	}
	var count struct {
		Count int `json:"count"`
	}
	authedJSON(t, ts, "GET", "/api/v1/users/me/feed/friends?count=1&after=0", пётр.token, nil, &count)
	if count.Count != 1 {
		t.Fatalf("на вкладке «Друзья» новых %d, ждали 1", count.Count)
	}
}

// Вершина Стены, поднятая до починки: миграция 0105 отмечает её прочитанной и даёт новый номер ленты — клиент
// увидит «непрочитанного нет» и снимет уведомление сам. Вершина обычного канала не трогается.
func TestМиграцияГаситВершиныСтен(t *testing.T) {
	ts, srv := setup(t)
	анна := registerDevice(t, ts, "+79990000477")
	пётр := registerDevice(t, ts, "+79990000478")
	открытьЛенту(t, ts, анна.token, пётр.userID)
	ctx := context.Background()
	стена, _ := srv.Store.FeedOf(ctx, анна.userID)
	var канал struct {
		ChannelID string `json:"channel_id"`
	}
	postAuthed(t, ts, анна.token, "POST", "/api/v1/channels", map[string]string{"title": "Анонсы"}, &канал)
	postAuthed(t, ts, пётр.token, "POST", "/api/v1/channels/"+канал.ChannelID+"/subscribe", nil, nil)
	for _, id := range []string{стена, канал.ChannelID} {
		if code := postAuthed(t, ts, анна.token, "POST", "/api/v1/channels/"+id+"/posts",
			map[string]string{"text": "запись"}, nil); code != http.StatusCreated {
			t.Fatalf("запись: %d", code)
		}
	}
	db := testDB(t)
	var postID int64
	if err := db.QueryRow(ctx, `SELECT max(post_id) FROM channel_posts WHERE channel_id = $1`, стена).Scan(&postID); err != nil {
		t.Fatal(err)
	}
	// Так вершину заводил сервер до починки.
	if _, err := db.Exec(ctx, `
		WITH top AS (INSERT INTO state_tops (user_id, rev) VALUES ($1, 1)
		             ON CONFLICT (user_id) DO UPDATE SET rev = state_tops.rev + 1 RETURNING rev)
		INSERT INTO entity_tops (owner_id, kind, entity_id, top_id, top_at_ms, rev)
		SELECT $1, 'channel', $2, $3, 5, rev FROM top`, пётр.userID, стена, postID); err != nil {
		t.Fatal(err)
	}
	var before statesPage
	getAuthed(t, ts, пётр.token, "/api/v1/users/me/states?after=0", &before)
	if top := topOf(t, before, стена); top == nil || top.Unread != 1 {
		t.Fatalf("до миграции: %+v", top)
	}
	sql, err := migrations.FS.ReadFile("0105_walls_without_tops.sql")
	if err != nil {
		t.Fatal(err)
	}
	for i := 0; i < 2; i++ {
		if _, err := db.Exec(ctx, string(sql)); err != nil {
			t.Fatalf("миграция, прогон %d: %v", i+1, err)
		}
		var page statesPage
		getAuthed(t, ts, пётр.token, "/api/v1/users/me/states?after="+itoa(uint64(before.Rev)), &page)
		if top := topOf(t, page, стена); top == nil || top.Unread != 0 {
			t.Fatalf("прогон %d: вершина Стены не погашена или не дошла: %+v", i+1, top)
		}
		if page.Rev != before.Rev+1 {
			t.Fatalf("прогон %d: номер ленты %d, ждали %d", i+1, page.Rev, before.Rev+1)
		}
		var all statesPage
		getAuthed(t, ts, пётр.token, "/api/v1/users/me/states?after=0", &all)
		if top := topOf(t, all, канал.ChannelID); top == nil || top.Unread != 1 {
			t.Fatalf("прогон %d: задета вершина обычного канала: %+v", i+1, top)
		}
	}
}

// События «создал / вступил»: только по слову человека, секретная группа их не даёт, о личной —
// только друзьям; вышел из группы — событие пропало (7а).
func TestСобытияСтены(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000475")
	пётр := registerDevice(t, ts, "+79990000476")
	игорь := registerDevice(t, ts, "+79990000477")

	создать := func(kind string, hidden, announce bool) string {
		var resp struct {
			GroupID string `json:"group_id"`
		}
		if code := authedJSON(t, ts, "POST", "/api/v1/groups", анна.token,
			map[string]any{"kind": kind, "title": "Группа " + kind, "hidden": hidden, "announce": announce}, &resp); code != http.StatusCreated {
			t.Fatalf("создание группы: %d", code)
		}
		return resp.GroupID
	}
	публичная := создать("public", false, true)
	создать("public", false, false)
	создать("private", true, true)
	личная := создать("private", false, true)

	события := событияСтены(стенаСвоя(t, ts, анна.token))
	if len(события) != 2 {
		t.Fatalf("событий на Стене %d, ждали 2 (публичная и личная, без секретной и без «не рассказывать»)", len(события))
	}
	for _, e := range события {
		if e.EventKind != "created" || e.EventMembers < 1 || !e.EventMember {
			t.Fatalf("событие: %+v", e)
		}
		if (e.EventGroupID == личная) != (e.Level == 2) {
			t.Fatalf("событие личной — только друзьям (круг 2): %+v", e)
		}
	}

	// Друг видит оба события, подписчик — только о публичной.
	открытьЛенту(t, ts, анна.token, пётр.userID)
	показывать(t, ts, анна.token, 2)
	подписатьсяНаСтену(t, ts, игорь.token, анна.userID)
	if n := len(событияСтены(стенаЧужая(t, ts, пётр.token, анна.userID).Items)); n != 2 {
		t.Fatalf("друг видит событий %d", n)
	}
	подписчику := событияСтены(стенаЧужая(t, ts, игорь.token, анна.userID).Items)
	if len(подписчику) != 1 || подписчику[0].EventGroupID != публичная || подписчику[0].EventMember {
		t.Fatalf("подписчик видит события: %+v", подписчику)
	}

	// Просьба с «рассказать» — событие, когда примут; вышел — пропало.
	if code := authedJSON(t, ts, "POST", "/api/v1/groups/"+публичная+"/join-requests", пётр.token,
		map[string]any{"announce": true}, nil); code != http.StatusCreated {
		t.Fatalf("просьба: %d", code)
	}
	if code := authedJSON(t, ts, "PATCH", "/api/v1/groups/"+публичная+"/join-requests/"+пётр.userID, анна.token,
		map[string]any{"accept": true}, nil); code != http.StatusOK {
		t.Fatalf("принять просьбу: %d", code)
	}
	if e := событияСтены(стенаСвоя(t, ts, пётр.token)); len(e) != 1 || e[0].EventKind != "joined" {
		t.Fatalf("после принятой просьбы события Петра: %+v", e)
	}
	if code := authedJSON(t, ts, "DELETE", "/api/v1/groups/"+публичная+"/members/"+пётр.userID, пётр.token, nil, nil); code >= 300 {
		t.Fatalf("выход из группы: %d", code)
	}
	if e := событияСтены(стенаСвоя(t, ts, пётр.token)); len(e) != 0 {
		t.Fatalf("вышел — событие осталось: %+v", e)
	}

	// Вышел и вступил снова, сказав «не рассказывать», — прежнее событие не возвращается; сказал
	// «рассказать» — снова одно. Назначили роль — событие на месте.
	for _, шаг := range []struct {
		рассказать bool
		событий    int
	}{{false, 0}, {true, 1}} {
		if code := authedJSON(t, ts, "POST", "/api/v1/groups/"+публичная+"/join-requests", пётр.token,
			map[string]any{"announce": шаг.рассказать}, nil); code != http.StatusCreated {
			t.Fatalf("просьба снова: %d", code)
		}
		if code := authedJSON(t, ts, "PATCH", "/api/v1/groups/"+публичная+"/join-requests/"+пётр.userID, анна.token,
			map[string]any{"accept": true}, nil); code != http.StatusOK {
			t.Fatalf("принять снова: %d", code)
		}
		if e := событияСтены(стенаСвоя(t, ts, пётр.token)); len(e) != шаг.событий {
			t.Fatalf("вступил снова, рассказать=%v: событий %d, надо %d", шаг.рассказать, len(e), шаг.событий)
		}
		if code := authedJSON(t, ts, "POST", "/api/v1/groups/"+публичная+"/members", анна.token,
			map[string]any{"user_id": пётр.userID, "role": "moderator"}, nil); code != http.StatusCreated {
			t.Fatalf("роль: %d", code)
		}
		if e := событияСтены(стенаСвоя(t, ts, пётр.token)); len(e) != шаг.событий {
			t.Fatalf("после назначения роли событий %d, надо %d", len(e), шаг.событий)
		}
		if code := authedJSON(t, ts, "DELETE", "/api/v1/groups/"+публичная+"/members/"+пётр.userID, пётр.token, nil, nil); code >= 300 {
			t.Fatalf("выход снова: %d", code)
		}
	}

	// Приглашение, принятое с «рассказать» — событие; добавил другой — события нет.
	var inv struct {
		InviteID string `json:"invite_id"`
	}
	if code := authedJSON(t, ts, "POST", "/api/v1/groups/"+личная+"/invites", анна.token,
		map[string]any{"user_id": игорь.userID}, &inv); code != http.StatusCreated {
		t.Fatalf("приглашение: %d", code)
	}
	if code := authedJSON(t, ts, "PUT", "/api/v1/invites/"+inv.InviteID, игорь.token,
		map[string]any{"accept": true, "announce": true}, nil); code != http.StatusOK {
		t.Fatalf("принять приглашение: %d", code)
	}
	if e := событияСтены(стенаСвоя(t, ts, игорь.token)); len(e) != 1 || e[0].EventGroupID != личная {
		t.Fatalf("после приглашения события Игоря: %+v", e)
	}
	if code := authedJSON(t, ts, "POST", "/api/v1/groups/"+публичная+"/members", анна.token,
		map[string]any{"user_id": игорь.userID}, nil); code != http.StatusCreated {
		t.Fatalf("добавить участника: %d", code)
	}
	if e := событияСтены(стенаСвоя(t, ts, игорь.token)); len(e) != 1 {
		t.Fatalf("добавил другой — появилось событие: %+v", e)
	}
}

// Обсуждение Стены — выключатель листа; по умолчанию выключено.
func TestОбсуждениеСтены(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000478")
	// Выключено (по умолчанию) — запись закрыта для новых комментариев: так это видит и лента друзей.
	положиНаСтраницу(t, ts, анна, "dddddddd-0000-0000-0000-000000000031", "dddddddd-0000-0000-0000-000000000032")
	if items := стенаСвоя(t, ts, анна.token); len(items) == 0 || !items[0].Closed {
		t.Fatalf("обсуждение выключено, а запись открыта: %+v", items)
	}
	var s wallSettings
	if code := authedJSON(t, ts, "PATCH", "/api/v1/users/me/wall", анна.token, map[string]any{"comments_enabled": true}, &s); code != http.StatusOK || !s.CommentsEnabled {
		t.Fatalf("включить обсуждение: %d %+v", code, s)
	}
	var feed struct {
		CommentsEnabled bool `json:"comments_enabled"`
	}
	authedJSON(t, ts, "GET", "/api/v1/users/me/feed", анна.token, nil, &feed)
	if !feed.CommentsEnabled {
		t.Fatalf("лента не знает, что обсуждение включено")
	}
	if items := стенаСвоя(t, ts, анна.token); len(items) == 0 || items[0].Closed {
		t.Fatalf("обсуждение включено, а запись закрыта: %+v", items)
	}
	if code := authedJSON(t, ts, "PATCH", "/api/v1/users/me/wall", анна.token, map[string]any{"show_to": 5}, nil); code != http.StatusBadRequest {
		t.Fatalf("показывать=5: %d", code)
	}
}

func itoa(v uint64) string {
	if v == 0 {
		return "0"
	}
	var b [20]byte
	i := len(b)
	for v > 0 {
		i--
		b[i] = byte('0' + v%10)
		v /= 10
	}
	return string(b[i:])
}

// «Рассказать на Стене» после действия (ОЛ15): о своей группе — да, о чужой — нет, о секретной — молча ничего.
func TestРассказатьПослеДействия(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000479")
	пётр := registerDevice(t, ts, "+79990000480")
	var g struct {
		GroupID string `json:"group_id"`
	}
	authedJSON(t, ts, "POST", "/api/v1/groups", анна.token, map[string]any{"kind": "public", "title": "Без события"}, &g)
	if n := len(событияСтены(стенаСвоя(t, ts, анна.token))); n != 0 {
		t.Fatalf("без announce событий %d", n)
	}
	if code := authedJSON(t, ts, "POST", "/api/v1/users/me/wall/events", пётр.token,
		map[string]any{"group_id": g.GroupID, "kind": "created"}, nil); code != http.StatusForbidden {
		t.Fatalf("о чужой группе: %d", code)
	}
	if code := authedJSON(t, ts, "POST", "/api/v1/users/me/wall/events", анна.token,
		map[string]any{"group_id": g.GroupID, "kind": "created"}, nil); code != http.StatusNoContent {
		t.Fatalf("о своей группе: %d", code)
	}
	authedJSON(t, ts, "POST", "/api/v1/users/me/wall/events", анна.token, map[string]any{"group_id": g.GroupID, "kind": "created"}, nil)
	if e := событияСтены(стенаСвоя(t, ts, анна.token)); len(e) != 1 || e[0].EventKind != "created" {
		t.Fatalf("после «рассказать» (дважды) события: %+v — ждали одно", e)
	}
}

// Комментарии к записям своей Стены — строками «Общение → Ответы» (ПЛАН-(ОЛ) Р23): с wall=1, без своих, без двойников.
func TestКомментарииКЗаписямСвоейСтены(t *testing.T) {
	ts, _ := setup(t)
	анна := registerDevice(t, ts, "+79990000481")
	пётр := registerDevice(t, ts, "+79990000482")
	вера := registerDevice(t, ts, "+79990000483")
	положиНаСтраницу(t, ts, анна, "dddddddd-0000-0000-0000-000000000041", "dddddddd-0000-0000-0000-000000000042")
	открытьЛенту(t, ts, анна.token, пётр.userID)
	открытьЛенту(t, ts, анна.token, вера.userID)
	if code := authedJSON(t, ts, "PATCH", "/api/v1/users/me/wall", анна.token, map[string]any{"comments_enabled": true}, nil); code != http.StatusOK {
		t.Fatalf("включить обсуждение: %d", code)
	}
	var лента struct {
		ChannelID string     `json:"channel_id"`
		Items     []wallItem `json:"items"`
	}
	authedJSON(t, ts, "GET", "/api/v1/users/me/feed", анна.token, nil, &лента)
	if лента.ChannelID == "" || len(лента.Items) == 0 {
		t.Fatalf("своя Стена: %+v", лента)
	}
	запись := лента.Items[0].PostID
	сказать := func(d *device, text string, replyTo uint64) uint64 {
		t.Helper()
		body := commentBody(text)
		if replyTo != 0 {
			body = map[string]any{"text": text, "reply_to": replyTo}
		}
		var made struct {
			PostID uint64 `json:"post_id"`
		}
		if code := authedJSON(t, ts, "POST", "/api/v1/channels/"+лента.ChannelID+"/posts/"+itoa(запись)+"/comments", d.token, body, &made); code != http.StatusCreated {
			t.Fatalf("комментарий «%s»: %d", text, code)
		}
		return made.PostID
	}
	type строка struct {
		Kind      string `json:"kind"`
		EntityID  string `json:"entity_id"`
		MessageID uint64 `json:"message_id"`
		CommentID uint64 `json:"comment_id"`
		AuthorID  string `json:"author_id"`
		Text      string `json:"text"`
		Wall      bool   `json:"wall"`
		Branch    bool   `json:"branch"`
	}
	ответы := func(d *device, query string) map[uint64]строка {
		t.Helper()
		var out struct {
			Replies []строка `json:"replies"`
		}
		if code := authedJSON(t, ts, "GET", "/api/v1/comments/replies?limit=200"+query, d.token, nil, &out); code != http.StatusOK {
			t.Fatalf("ответы: %d", code)
		}
		rows := map[uint64]строка{}
		for _, r := range out.Replies {
			if _, twice := rows[r.CommentID]; twice {
				t.Fatalf("один комментарий двумя строками: %+v", out.Replies)
			}
			rows[r.CommentID] = r
		}
		return rows
	}

	первый := сказать(пётр, "красиво", 0)
	мой := сказать(анна, "спасибо", первый)
	// Вера отвечает Петру (новое в ветке, где писала Анна), потом — самой Анне.
	ветка := сказать(вера, "где это?", первый)
	мне := сказать(вера, "а когда?", мой)

	все := ответы(анна, "&groups=1&branches=1&wall=1")
	if r := все[первый]; !r.Wall || r.Kind != "channel" || r.EntityID != лента.ChannelID || r.MessageID != запись ||
		r.AuthorID != пётр.userID || r.Text != "красиво" {
		t.Fatalf("комментарий к моей записи: %+v", все)
	}
	if r, есть := все[ветка]; !есть || !r.Wall || r.Branch {
		t.Fatalf("новое в ветке под моей записью — одной строкой Стены: %+v", все)
	}
	if r, есть := все[мне]; !есть || r.Wall {
		t.Fatalf("ответ мне остаётся ответом: %+v", все)
	}
	if _, есть := все[мой]; есть || len(все) != 3 {
		t.Fatalf("своё в ответы не входит: %+v", все)
	}
	// Без параметра — как было: прежний клиент назвал бы комментарий ответом на ваш комментарий.
	if _, есть := ответы(анна, "&groups=1&branches=1")[первый]; есть {
		t.Fatalf("без wall=1 строк Стены быть не должно")
	}
	// Чужая Стена в мои ответы не попадает.
	if r, есть := ответы(пётр, "&wall=1")[мой]; !есть || r.Wall {
		t.Fatalf("Петру ответили — это ответ, а не его Стена: %+v", r)
	}
}
