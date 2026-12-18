package api

import (
	"context"
	"log"
	"net/http"
	"strconv"
	"strings"
	"time"

	"tima/server/internal/ratelimit"
)

// Предел запросов с одного устройства — ПЛАН-(ЗШ) (заказчик 2026-12-18: «не допустить массовых запросов по ошибке»).
//
// Ошибка в приложении превращает отказ в шквал: 2026-09-30 ПК со сбитыми часами просил новый токен 687 раз в минуту, другая
// сборка — около 740. Исправленное приложение этого не делает, но на телефонах стоят и прежние: их сдержит только сервер.
//
// Число — из журналов 122 отчётов о проблеме: самая занятая минута человека — 144 запроса, ошибки начинались с 221.
const (
	rlDevicePerMin    = 300
	rlDeviceWSPerMin  = 60
	rlTokenPerMin     = 30
	rlDeviceWindow    = time.Minute
	deviceLimitHeader = "X-Tima-Limit"
	deviceLimitValue  = "device"
)

// devicePace считает запрос устройства и говорит, пускать ли его; false — ответ 429 уже записан.
//
// Звонки и отправка сообщений проходят и сверх предела (заказчик, 2а): сбой в одной части приложения не должен лишать человека
// связи. Но считаются и они, и шквал из них в журнале виден так же.
//
// Шина не ответила — пускаем: предел защищает сервер, а не решает, работает ли он.
func devicePace(lim *ratelimit.Limiter, limit int64, w http.ResponseWriter, r *http.Request, deviceID string) bool {
	n, left, ok := countDevice(lim, r, "device:"+deviceID)
	if !ok || n <= limit {
		return true
	}
	urgent := urgentRequest(r)
	if stormStep(n, limit) {
		log.Printf("ШКВАЛ устройство=%s за минуту=%d запрос=%s %s пропущен=%t", shortID(deviceID), n, r.Method, r.URL.Path, urgent)
	}
	if urgent {
		return true
	}
	// Заголовок отличает этот отказ от частных («в группе медленный режим»): он про всё устройство сразу.
	w.Header().Set(deviceLimitHeader, deviceLimitValue)
	tooOften(w, left)
	return false
}

// countDevice — сколько раз за минуту; ok=false — считать нечем или шина не ответила.
func countDevice(lim *ratelimit.Limiter, r *http.Request, key string) (n int64, left time.Duration, ok bool) {
	if lim == nil {
		return 0, 0, false
	}
	ctx, cancel := context.WithTimeout(r.Context(), channelHintTimeout)
	defer cancel()
	n, left, err := lim.Count(ctx, key, rlDeviceWindow)
	return n, left, err == nil
}

func tooOften(w http.ResponseWriter, left time.Duration) {
	w.Header().Set("Retry-After", strconv.FormatInt(int64(left/time.Second)+1, 10))
	writeErr(w, http.StatusTooManyRequests, "rate_limited", "слишком часто — попробуйте позже")
}

// urgentRequest — звонок, отправка сообщения и то, без чего сообщение не зашифровать.
func urgentRequest(r *http.Request) bool {
	path, found := strings.CutPrefix(r.URL.Path, "/api/v1/")
	if !found {
		return false
	}
	switch {
	case path == "calls" || strings.HasPrefix(path, "calls/"):
		return true
	case r.Method == http.MethodPost:
		return path == "messages" || strings.HasSuffix(path, "/messages")
	case r.Method == http.MethodGet:
		return path == "keys/devices" || path == "escrow/key" || strings.HasPrefix(path, "groups/") && strings.HasSuffix(path, "/keys")
	}
	return false
}

// stormStep — писать ли в журнал: первый сверх предела, дальше вдвое реже. Шквал запросов не должен стать шквалом строк.
func stormStep(n, limit int64) bool {
	over := n - 1
	if limit <= 0 || over < limit || over%limit != 0 {
		return false
	}
	times := over / limit
	return times&(times-1) == 0
}

func shortID(id string) string {
	if len(id) > 8 {
		return id[:8]
	}
	return id
}
