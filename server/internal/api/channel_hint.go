package api

import (
	"context"
	"net/http"
	"strconv"
	"time"
)

// Подсказка о канале — ПЛАН-(СВ) §3 (заказчик 2026-12-18).
//
// Канал событий умирает молча: телефон считает его живым, а подписки на шине уже нет. Запросы при этом проходят — у них
// своё соединение, — и ответ на любой из них может сказать телефону то, чего он сам не видит. 2026-12-17 вызов шёл двенадцать
// секунд при открытом приложении и прошедших запросах, а телефон не зазвонил: сервер знал, что канала нет, и промолчал.
//
// Старый клиент незнакомый заголовок пропускает.
const (
	// channelHeader — «канала этого устройства нет»; есть канал — нет и заголовка.
	channelHeader = "X-Tima-Channel"
	channelNone   = "none"
	// callsHeader — вершина ленты звонков, только вместе с channelNone: живому каналу её приносит сам канал.
	callsHeader = "X-Tima-Calls"

	// channelHintTimeout — сколько ждать шину и базу. Подсказка не стоит задержки ответа: не успели — её просто нет.
	channelHintTimeout = 150 * time.Millisecond
)

// channelListeners — сколько соединений слушает события устройства (events.Bus).
type channelListeners interface {
	Listeners(ctx context.Context, deviceID string) (int64, error)
}

// callTops — вершина ленты звонков человека.
type callTops interface {
	CallTop(ctx context.Context, userID string) (int64, error)
}

// hintChannel ставит заголовки подсказки, если канала у устройства нет.
//
// **Не знаем — молчим.** Шина не ответила — это не «канала нет»: иначе сбой Redis поднял бы заново каналы всех телефонов
// разом, и пришлись бы они на тот же больной Redis.
func hintChannel(r *http.Request, header http.Header, bus channelListeners, calls callTops, userID, deviceID string) {
	ctx, cancel := context.WithTimeout(r.Context(), channelHintTimeout)
	defer cancel()
	n, err := bus.Listeners(ctx, deviceID)
	if err != nil || n > 0 {
		return
	}
	header.Set(channelHeader, channelNone)
	if top, err := calls.CallTop(ctx, userID); err == nil {
		header.Set(callsHeader, strconv.FormatInt(top, 10))
	}
}
