package api

import (
	"cmp"
	"context"
	"errors"
	"net/http"
	"net/http/httptest"
	"os"
	"strconv"
	"testing"
	"time"

	"tima/server/internal/events"
	"tima/server/internal/store"
)

// Заголовки подсказки из ответа на обычный запрос устройства.
func channelHint(t *testing.T, ts *httptest.Server, token string) (channel, calls string) {
	t.Helper()
	req, _ := http.NewRequest("GET", ts.URL+"/api/v1/devices", nil)
	req.Header.Set("Authorization", "Bearer "+token)
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatal(err)
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		t.Fatalf("код %d", resp.StatusCode)
	}
	return resp.Header.Get(channelHeader), resp.Header.Get(callsHeader)
}

// Канала нет — сказано; открылся — молчим; закрылся — сказано снова.
func TestChannelHintFollowsTheChannel(t *testing.T) {
	ts, _ := setupWithEvents(t)
	dev := registerDevice(t, ts, "+79993330191")

	if got, calls := channelHint(t, ts, dev.token); got != channelNone || calls != "0" {
		t.Fatalf("канала не было: %q, звонки %q", got, calls)
	}
	conn := dialWS(t, ts, dev.token)
	if got, calls := channelHint(t, ts, dev.token); got != "" || calls != "" {
		t.Fatalf("канал открыт, а сказано %q, звонки %q", got, calls)
	}
	conn.CloseNow()
	for deadline := time.Now().Add(5 * time.Second); ; time.Sleep(20 * time.Millisecond) {
		if got, _ := channelHint(t, ts, dev.token); got == channelNone {
			break
		}
		if time.Now().After(deadline) {
			t.Fatal("канал закрыт, а подсказки нет")
		}
	}
}

// Канал есть у другого устройства того же человека — это устройство всё равно глухо.
func TestChannelHintIsPerDevice(t *testing.T) {
	ts, _ := setupWithEvents(t)
	listening := registerDevice(t, ts, "+79993330192")
	deaf := registerDevice(t, ts, "+79993330193")
	dialWS(t, ts, listening.token)
	if got, _ := channelHint(t, ts, listening.token); got != "" {
		t.Fatalf("слушает, а сказано %q", got)
	}
	if got, _ := channelHint(t, ts, deaf.token); got != channelNone {
		t.Fatalf("не слушает, а сказано %q", got)
	}
}

// Вершина ленты звонков едет вместе с «канала нет»: по ней телефон узнаёт об идущем вызове, не дожидаясь канала.
func TestChannelHintCarriesTheCallLedgerTop(t *testing.T) {
	ts, srv := setupWithEvents(t)
	caller := registerDevice(t, ts, "+79993330194")
	callee := registerDevice(t, ts, "+79993330195")
	if _, err := srv.Store.AppendCallUpdate(context.Background(), callee.userID, callOf(t, srv, caller.userID, callee.userID), "ringing", ""); err != nil {
		t.Fatal(err)
	}
	top, err := srv.Store.CallTop(context.Background(), callee.userID)
	if err != nil || top == 0 {
		t.Fatalf("вершина %d, %v", top, err)
	}
	if _, calls := channelHint(t, ts, callee.token); calls != strconv.FormatInt(top, 10) {
		t.Fatalf("звонки %q, ждали %d", calls, top)
	}
}

// callOf — звонок от одного к другому, строкой в базе: ленте звонков нужен настоящий номер.
func callOf(t *testing.T, srv *Server, from, to string) string {
	t.Helper()
	id, err := srv.Store.CreateCall(context.Background(), store.Call{Room: "call-hint-" + from[:8], Kind: "audio", InitiatorID: from, PeerID: to})
	if err != nil {
		t.Fatal(err)
	}
	return id
}

type fakeListeners struct {
	n   int64
	err error
}

func (f fakeListeners) Listeners(context.Context, string) (int64, error) { return f.n, f.err }

type fakeTops struct{ err error }

func (f fakeTops) CallTop(context.Context, string) (int64, error) { return 7, f.err }

// Шина не ответила — молчим: «не знаю» не равно «нет», иначе её сбой поднял бы все телефоны разом.
func TestChannelHintKeepsSilentWhenTheBusIsDown(t *testing.T) {
	r := httptest.NewRequest("GET", "/", nil)
	down := http.Header{}
	hintChannel(r, down, fakeListeners{err: errors.New("redis лежит")}, fakeTops{}, "u", "d")
	if len(down) != 0 {
		t.Fatalf("сказано %v", down)
	}
	// База звонков не ответила — о канале всё равно говорим.
	half := http.Header{}
	hintChannel(r, half, fakeListeners{}, fakeTops{err: errors.New("база")}, "u", "d")
	if half.Get(channelHeader) != channelNone || half.Get(callsHeader) != "" {
		t.Fatalf("сказано %v", half)
	}
}

// Цена подсказки на каждый запрос: `go test -bench ChannelHint -run ^$ ./internal/api`.
func BenchmarkChannelHint(b *testing.B) {
	bus, err := events.New(context.Background(), cmp.Or(os.Getenv("TIMA_TEST_REDIS_URL"), "redis://localhost:6379"))
	if err != nil {
		b.Skip(err)
	}
	defer bus.Close()
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		if _, err := bus.Listeners(context.Background(), "нет-такого"); err != nil {
			b.Fatal(err)
		}
	}
}
