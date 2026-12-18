package api

import (
	"bytes"
	"context"
	"encoding/json"
	"log"
	"net/http"
	"net/http/httptest"
	"os"
	"strconv"
	"strings"
	"testing"
	"time"

	"github.com/coder/websocket"
)

func askAs(t *testing.T, ts *httptest.Server, token, method, path, body string) *http.Response {
	t.Helper()
	req, _ := http.NewRequest(method, ts.URL+path, strings.NewReader(body))
	req.Header.Set("Authorization", "Bearer "+token)
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatal(err)
	}
	resp.Body.Close()
	return resp
}

// Сверх предела — отказ со сроком; звонки и сообщения проходят; соседнее устройство ничего не замечает.
func TestDevicePaceHoldsTheStormAndLetsCallsThrough(t *testing.T) {
	ts, srv := setupWithLimiter(t)
	noisy, quiet := registerDevice(t, ts, "+79993330291"), registerDevice(t, ts, "+79993330292")
	srv.DevicePerMin = 5

	var lines bytes.Buffer
	log.SetOutput(&lines)
	defer log.SetOutput(os.Stderr)
	for i := 1; i <= 5; i++ {
		if code := askAs(t, ts, noisy.token, "GET", "/api/v1/devices", "").StatusCode; code != http.StatusOK {
			t.Fatalf("запрос %d в пределе: %d", i, code)
		}
	}
	over := askAs(t, ts, noisy.token, "GET", "/api/v1/devices", "")
	wait, _ := strconv.Atoi(over.Header.Get("Retry-After"))
	if over.StatusCode != http.StatusTooManyRequests || over.Header.Get(deviceLimitHeader) != deviceLimitValue || wait < 1 || wait > 61 {
		t.Fatalf("сверх предела: код %d, предел %q, ждать %d", over.StatusCode, over.Header.Get(deviceLimitHeader), wait)
	}
	for _, r := range [][2]string{
		{"GET", "/api/v1/calls/updates"}, {"POST", "/api/v1/calls"}, {"POST", "/api/v1/messages"},
		{"POST", "/api/v1/groups/" + newUUID() + "/messages"}, {"GET", "/api/v1/keys/devices"}, {"GET", "/api/v1/escrow/key"},
	} {
		if code := askAs(t, ts, noisy.token, r[0], r[1], "{}").StatusCode; code == http.StatusTooManyRequests {
			t.Errorf("%s %s: звонок или сообщение остановлены пределом", r[0], r[1])
		}
	}
	if code := askAs(t, ts, quiet.token, "GET", "/api/v1/devices", "").StatusCode; code != http.StatusOK {
		t.Errorf("соседнее устройство: %d", code)
	}
	// Двенадцать запросов при пределе пять: строки — на шестом и на одиннадцатом.
	if n := strings.Count(lines.String(), "ШКВАЛ"); n != 2 {
		t.Errorf("строк о шквале %d, ждали 2:\n%s", n, lines.String())
	}
	if strings.Contains(lines.String(), noisy.id) {
		t.Error("номер устройства в журнале целиком")
	}
}

// Предел защищает сервер, а не решает, работает ли он: шины нет — пускаем.
func TestDevicePaceStaysOpenWithoutRedis(t *testing.T) {
	ts, srv := setupWithLimiter(t)
	dev := registerDevice(t, ts, "+79993330293")
	srv.DevicePerMin = 1
	srv.Limit.Close()
	for i := 1; i <= 4; i++ {
		if code := askAs(t, ts, dev.token, "GET", "/api/v1/devices", "").StatusCode; code != http.StatusOK {
			t.Fatalf("запрос %d без шины: %d", i, code)
		}
	}
}

// Ровно шквал 2026-09-30: токена нет, подпись просрочена, и так сотни раз в минуту. Другой адрес с тем же номером — не заперт.
func TestTokenRenewalStormIsHeld(t *testing.T) {
	ts, _ := setupWithLimiter(t)
	id := newUUID()
	renew := func(from string) int {
		body, _ := json.Marshal(map[string]any{"user_id": newUUID(), "device_id": id, "issued_at": time.Now().Add(-time.Hour).Unix(), "signature": "AA=="})
		req, _ := http.NewRequest("POST", ts.URL+"/api/v1/auth/device/token", bytes.NewReader(body))
		req.Header.Set("X-Forwarded-For", from)
		resp, err := http.DefaultClient.Do(req)
		if err != nil {
			t.Fatal(err)
		}
		resp.Body.Close()
		return resp.StatusCode
	}
	for i := 1; i <= rlTokenPerMin; i++ {
		if code := renew("10.0.0.1"); code != http.StatusUnauthorized {
			t.Fatalf("попытка %d: %d, ждали 401", i, code)
		}
	}
	if code := renew("10.0.0.1"); code != http.StatusTooManyRequests {
		t.Errorf("сверх предела: %d", code)
	}
	if code := renew("10.0.0.2"); code != http.StatusUnauthorized {
		t.Errorf("чужой адрес запер обновление: %d", code)
	}
}

func TestChannelStormIsHeld(t *testing.T) {
	ts, srv := setupWithEvents(t)
	withLimiter(t, srv)
	dev := registerDevice(t, ts, "+79993330294")
	for i := 0; i < rlDeviceWSPerMin; i++ {
		dialWS(t, ts, dev.token).CloseNow()
	}
	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	conn, _, err := websocket.Dial(ctx, "ws"+strings.TrimPrefix(ts.URL, "http")+"/ws", nil)
	if err != nil {
		t.Fatal(err)
	}
	defer conn.CloseNow()
	if err := writeJSON(ctx, conn, map[string]any{"token": dev.token}); err != nil {
		t.Fatal(err)
	}
	if _, _, err = conn.Read(ctx); websocket.CloseStatus(err) != websocket.StatusTryAgainLater {
		t.Errorf("сверх предела канал закрыт с %v", err)
	}
}

func TestStormStepGrowsTwice(t *testing.T) {
	var at []int64
	for n := int64(1); n <= 5000; n++ {
		if stormStep(n, 300) {
			at = append(at, n)
		}
	}
	want := []int64{301, 601, 1201, 2401, 4801}
	if len(at) != len(want) {
		t.Fatalf("строки на %v, ждали %v", at, want)
	}
	for i := range want {
		if at[i] != want[i] {
			t.Fatalf("строки на %v, ждали %v", at, want)
		}
	}
}
