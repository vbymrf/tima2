package api

// «Новое в канале» один раз у канала (ПЛАН-(ДС) §5) и «новое» только тем, кому открыто (§4).

import (
	"context"
	"encoding/json"
	"fmt"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/coder/websocket"
	"github.com/jackc/pgx/v5"
)

// inbox — кадры живого канала, как их видит телефон: копятся в фоне, чтобы «ничего не пришло» не рвало соединение.
type inbox struct{ frames chan map[string]any }

func listen(t *testing.T, conn *websocket.Conn) inbox {
	t.Helper()
	in := inbox{frames: make(chan map[string]any, 256)}
	ctx, cancel := context.WithCancel(context.Background())
	t.Cleanup(cancel)
	go func() {
		for {
			_, raw, err := conn.Read(ctx)
			if err != nil {
				return
			}
			var m map[string]any
			if json.Unmarshal(raw, &m) == nil {
				in.frames <- m
			}
		}
	}()
	return in
}

// pokes — что пришло о канале за срок: последний номер и сколько записей насчитано; и был ли сигнал ленты состояний.
func (in inbox) pokes(channel string, within time.Duration) (top int64, count int, state bool) {
	deadline := time.After(within)
	for {
		select {
		case m := <-in.frames:
			switch {
			case m["event"] == "state.poke":
				state = true
			case m["event"] == "channel.poke" && m["channel_id"] == channel:
				top, count = int64(m["top_id"].(float64)), count+int(m["count"].(float64))
			}
		case <-deadline:
			return top, count, state
		}
	}
}

// quiet — сколько ждать кадров: вдвое дольше склейки.
const quiet = 700 * time.Millisecond

func declare(t *testing.T, ts *httptest.Server, d *device, mode string) {
	t.Helper()
	if code := postAuthed(t, ts, d.token, "PUT", "/api/v1/devices/me/delivery", map[string]any{"mode": mode}, nil); code != 204 {
		t.Fatalf("способ доставки %s: %d", mode, code)
	}
}

func publish(t *testing.T, ts *httptest.Server, d *device, channel string, body map[string]any) int64 {
	t.Helper()
	var post struct {
		PostID int64 `json:"post_id"`
	}
	if code := postAuthed(t, ts, d.token, "POST", "/api/v1/channels/"+channel+"/posts", body, &post); code != 201 {
		t.Fatalf("запись: %d", code)
	}
	return post.PostID
}

// rowsAbout — сколько личных строк «новое» заведено о сущности.
func rowsAbout(t *testing.T, db *pgx.Conn, entity string) (n int) {
	t.Helper()
	if err := db.QueryRow(t.Context(), `SELECT count(*) FROM entity_tops WHERE entity_id = $1`, entity).Scan(&n); err != nil {
		t.Fatal(err)
	}
	return n
}

func TestНовоеВКаналеОдинСигналНаВсех(t *testing.T) {
	ts, _ := setupWithEvents(t)
	owner, reader, old := registerDevice(t, ts, "+79990332001"), registerDevice(t, ts, "+79990332002"), registerDevice(t, ts, "+79990332003")
	ch := newChannel(t, ts, owner, reader, old)
	declare(t, ts, owner, "channels")
	declare(t, ts, reader, "channels")
	declare(t, ts, old, "tops")
	mine, hers, his := listen(t, dialWS(t, ts, owner.token)), listen(t, dialWS(t, ts, reader.token)), listen(t, dialWS(t, ts, old.token))

	post := publish(t, ts, owner, ch, map[string]any{"text": "первая"})
	if top, count, state := hers.pokes(ch, quiet); top != post || count != 1 || state {
		t.Fatalf("подписчику: до №%d, записей %d, лента %v; ждали №%d, 1, без ленты", top, count, state, post)
	}
	if top, _, _ := mine.pokes(ch, quiet); top != 0 {
		t.Fatal("своя запись пришла автору новой")
	}
	// Прежнее приложение кадра не знает — ему строка в ленте, как раньше.
	if top, _, state := his.pokes(ch, quiet); top != 0 || !state {
		t.Fatalf("прежнему приложению: кадр №%d, лента %v", top, state)
	}
	if n := rowsAbout(t, testDB(t), ch); n != 1 {
		t.Fatalf("личных строк %d, ждали одну — прежнему приложению", n)
	}
	var page statesPage
	getAuthed(t, ts, old.token, "/api/v1/users/me/states?after=0", &page)
	if top := topOf(t, page, ch); top == nil || top.TopID != post || top.Unread != 1 {
		t.Fatalf("строка прежнему приложению: %+v", top)
	}

	// Пачка записей склеена, но число и последний номер не потеряны. «Описание» и «только продолжение» — не новое.
	var last int64
	for i := range 4 {
		last = publish(t, ts, owner, ch, map[string]any{"text": fmt.Sprint("пачка ", i)})
	}
	publish(t, ts, owner, ch, map[string]any{"text": "о канале", "level": 0})
	publish(t, ts, owner, ch, map[string]any{"text": "хвост", "only_continuation": true})
	if top, count, _ := hers.pokes(ch, quiet); top != last || count != 4 {
		t.Fatalf("пачка: до №%d, записей %d; ждали №%d и 4", top, count, last)
	}
}

// Был без связи — забирает каналы тем же ответом ленты; прочитал на одном устройстве — узнаёт другое.
func TestКаналыПриПодключенииИОтметкаПрочтения(t *testing.T) {
	ts, _ := setupWithEvents(t)
	owner, reader := registerDevice(t, ts, "+79990332011"), registerDevice(t, ts, "+79990332012")
	ch, silent := newChannel(t, ts, owner, reader), newChannel(t, ts, owner, reader)
	declare(t, ts, reader, "channels")
	first := publish(t, ts, owner, ch, map[string]any{"text": "раз"})
	last := publish(t, ts, owner, ch, map[string]any{"text": "два"})
	secret := publish(t, ts, owner, ch, map[string]any{"text": "по разрешению", "level": 3})

	var page statesPage
	getAuthed(t, ts, reader.token, "/api/v1/users/me/states?after=0", &page)
	if topOf(t, page, ch) != nil {
		t.Fatal("без `channels=1` канал пришёл строкой")
	}
	getAuthed(t, ts, reader.token, "/api/v1/users/me/states?after=0&channels=1", &page)
	if top := topOf(t, page, ch); top == nil || top.TopID != last || top.Unread != 2 {
		t.Fatalf("канал при подключении: %+v; ждали №%d и 2 (без «по разрешению» №%d)", top, last, secret)
	}
	if topOf(t, page, silent) != nil {
		t.Fatal("канал без записей пришёл новым")
	}

	conn := listen(t, dialWS(t, ts, reader.token))
	read := func(id int64) {
		t.Helper()
		if code := postAuthed(t, ts, reader.token, "PUT", "/api/v1/users/me/reads", map[string]any{"kind": "channel", "entity_id": ch, "read_id": id}, nil); code != 204 {
			t.Fatalf("прочитал: %d", code)
		}
	}
	read(last)
	if _, _, state := conn.pokes(ch, quiet); !state {
		t.Fatal("о прочитанном другим устройствам не сказано")
	}
	after := page.Rev
	page = statesPage{}
	getAuthed(t, ts, reader.token, "/api/v1/users/me/states?after="+itoa64(after), &page)
	if top := topOf(t, page, ch); top == nil || top.Unread != 0 || top.Rev <= after {
		t.Fatalf("прочитанное на другом устройстве: %+v", top)
	}
	// Та же отметка снова или меньшая — не изменение: телефоны не будим.
	read(last)
	read(first)
	if _, _, state := conn.pokes(ch, quiet); state {
		t.Fatal("повтор отметки прочтения разбудил устройства")
	}
}

// Список каналов соединение перечитывает само: подписался, отключил уведомления, исключили.
func TestСоединениеСлушаетСвоиКаналы(t *testing.T) {
	ts, _ := setupWithEvents(t)
	owner, reader := registerDevice(t, ts, "+79990332021"), registerDevice(t, ts, "+79990332022")
	ch := newChannel(t, ts, owner)
	in := listen(t, dialWS(t, ts, reader.token))
	declare(t, ts, reader, "channels") // уже на связи — как после обновления приложения
	heard := func(step string, want bool) {
		t.Helper()
		time.Sleep(150 * time.Millisecond) // соединение перечитывает список по своему кадру
		publish(t, ts, owner, ch, map[string]any{"text": step})
		if top, _, _ := in.pokes(ch, quiet); (top != 0) != want {
			t.Errorf("%s: слышно %v, ждали %v", step, top != 0, want)
		}
	}
	mute := func(off bool) {
		t.Helper()
		if code := postAuthed(t, ts, reader.token, "PUT", "/api/v1/users/me/notify", map[string]any{"kind": "channel", "entity_id": ch, "off": off}, nil); code != 204 {
			t.Fatalf("уведомления: %d", code)
		}
	}
	heard("не подписан", false)
	if code := postAuthed(t, ts, reader.token, "POST", "/api/v1/channels/"+ch+"/subscribe", nil, nil); code != 200 {
		t.Fatalf("подписка: %d", code)
	}
	heard("подписался", true)
	mute(true)
	heard("отключил уведомления", false)
	mute(false)
	heard("включил", true)
	if code := postAuthed(t, ts, owner.token, "DELETE", "/api/v1/channels/"+ch+"/subscribers/"+reader.userID, nil, nil); code != 204 {
		t.Fatalf("исключить: %d", code)
	}
	heard("исключён", false)
}

// Запись «по разрешению» — новое только для команды: подписчик о ней не узнаёт.
func TestПоРазрешениюНеОбъявляетсяОстальным(t *testing.T) {
	ts, srv := setupWithEvents(t)
	owner, mod, reader, old := registerDevice(t, ts, "+79990332031"), registerDevice(t, ts, "+79990332032"),
		registerDevice(t, ts, "+79990332033"), registerDevice(t, ts, "+79990332034")
	ch := newChannel(t, ts, owner, mod, reader, old)
	if code := postAuthed(t, ts, owner.token, "POST", "/api/v1/channels/"+ch+"/moderators", map[string]any{"user_id": mod.userID}, nil); code != 201 {
		t.Fatalf("модератор: %d", code)
	}
	declare(t, ts, mod, "channels")
	declare(t, ts, reader, "channels")
	top := func(d *device, entity string) *stateRow {
		t.Helper()
		var page statesPage
		getAuthed(t, ts, d.token, "/api/v1/users/me/states?after=0", &page)
		return topOf(t, page, entity)
	}
	post := publish(t, ts, owner, ch, map[string]any{"text": "для команды", "level": 3})
	for _, c := range []struct {
		name string
		d    *device
		want bool
	}{{"модератор", mod, true}, {"подписчик", reader, false}, {"подписчик с прежним приложением", old, false}} {
		if got := top(c.d, ch); (got != nil) != c.want || (got != nil && (got.TopID != post || got.Unread != 1)) {
			t.Errorf("%s: %+v, ждали строку: %v", c.name, got, c.want)
		}
	}

	// Группа: сообщение «по разрешению» — модератору; остальным ни тела, ни «нового».
	group := makeGroup(t, ts, owner.token, "public")
	addMemberAPI(t, ts, owner.token, group, mod.userID, "moderator")
	addMemberAPI(t, ts, owner.token, group, reader.userID, "member")
	addMemberAPI(t, ts, owner.token, group, old.userID, "member")
	before := eventsOf(t, srv, old.id, "message.group")
	// Непрочитанное считается с вступления. Время сообщения — по часам Go, на Windows они шагают тиками до 15 мс, время
	// вступления — по часам базы: сообщение следом оказалось бы «раньше» вступления.
	time.Sleep(30 * time.Millisecond)
	id := sendOne(t, ts, owner, group, "aaaaaaaa-0000-0000-0000-0000000000a1", levelByGrant)
	if got := eventsOf(t, srv, old.id, "message.group"); got != before {
		t.Error("тело сообщения «по разрешению» ушло участнику без разрешения")
	}
	if got := top(reader, group); got != nil {
		t.Errorf("участнику без разрешения объявлено «новое»: %+v", got)
	}
	if got := top(mod, group); got == nil || got.TopID != id || got.Unread != 1 {
		t.Errorf("модератору: %+v", got)
	}
	// Следом обычное — в число у участника закрытое не входит.
	sendOne(t, ts, owner, group, "aaaaaaaa-0000-0000-0000-0000000000a2", levelEveryone)
	if got := top(reader, group); got == nil || got.Unread != 1 {
		t.Errorf("участнику после обычного: %+v, ждали 1", got)
	}
	if got := eventsOf(t, srv, old.id, "message.group"); got != before+1 {
		t.Errorf("прежнему приложению тел %d, ждали одно", got-before)
	}
}

// Сколько стоит запись при десяти тысячах подписчиков: личных строк — ни одной. Время печатается для отчёта.
func TestЗаписьНеПлодитСтрокПодписчикам(t *testing.T) {
	ts, _ := setupWithEvents(t)
	owner := registerDevice(t, ts, "+79990332041")
	ch := newChannel(t, ts, owner)
	const people = 10_000
	db := testDB(t)
	if _, err := db.Exec(t.Context(), `
		WITH p AS (INSERT INTO persons (created_at) SELECT now() FROM generate_series(1, $2::int) RETURNING person_id),
		     u AS (INSERT INTO users (person_id) SELECT person_id FROM p RETURNING user_id),
		     d AS (INSERT INTO devices (user_id, encryption_pub, signing_pub, platform, delivery)
		           SELECT user_id, sha256(user_id::text::bytea), sha256(user_id::text::bytea), 'android', 'channels' FROM u)
		INSERT INTO channel_subscriptions (channel_id, subscriber_id) SELECT $1, user_id FROM u`, ch, people); err != nil {
		t.Fatal(err)
	}
	measure := func() time.Duration {
		start := time.Now()
		publish(t, ts, owner, ch, map[string]any{"text": "всем"})
		return time.Since(start)
	}
	measure()
	fresh := measure()
	if n := rowsAbout(t, db, ch); n != 0 {
		t.Fatalf("личных строк %d, ждали ни одной", n)
	}
	// Для сравнения — те же люди с прежним приложением.
	if _, err := db.Exec(t.Context(), `UPDATE devices SET delivery = 'tops' WHERE device_id::text <> $1`, owner.id); err != nil {
		t.Fatal(err)
	}
	was := measure()
	rows := rowsAbout(t, db, ch)
	t.Logf("запись на %d подписчиков: сигналом канала — %v и 0 строк, строкой каждому — %v и %d строк", people, fresh, was, rows)
	if rows != people {
		t.Fatalf("прежним приложениям строк %d, ждали %d", rows, people)
	}
}
