// Package events — доставка realtime-событий устройствам (websocket-events.md).
// Шина — Redis Pub/Sub: канал на устройство; издатель — API-обработчики,
// подписчик — WS-соединение устройства. Офлайн-очередь push (Redis Stream +
// FCM/APNs) — отдельная итерация worker-а.
package events

import (
	"context"
	"encoding/json"
	"fmt"
	"strings"

	"github.com/redis/go-redis/v9"
)

type Bus struct {
	rdb *redis.Client
}

func New(ctx context.Context, redisURL string) (*Bus, error) {
	opts, err := redis.ParseURL(redisURL)
	if err != nil {
		return nil, fmt.Errorf("REDIS_URL: %w", err)
	}
	rdb := redis.NewClient(opts)
	if err := rdb.Ping(ctx).Err(); err != nil {
		rdb.Close()
		return nil, fmt.Errorf("ping Redis: %w", err)
	}
	return &Bus{rdb: rdb}, nil
}

func (b *Bus) Close() error { return b.rdb.Close() }

func channel(deviceID string) string { return "tima:dev:" + deviceID }

// channelTopic — шина канала TIMA: одна публикация на всех, кто его слушает (ПЛАН-(ДС) §5).
func channelTopic(channelID string) string { return "tima:chan:" + channelID }

// PublishChannel шлёт готовый кадр всем соединениям, которые слушают канал.
func (b *Bus) PublishChannel(ctx context.Context, channelID string, frame any) error {
	raw, err := json.Marshal(frame)
	if err != nil {
		return err
	}
	return b.rdb.Publish(ctx, channelTopic(channelID), raw).Err()
}

// Publish шлёт устройству **готовый кадр**, а не собирает его из события и payload.
//
// ── ПОЧЕМУ ШИНА БОЛЬШЕ НЕ ЗНАЕТ, ЧТО ВНУТРИ ─────────────────────────────────
//
// Раньше она складывала кадр сама: `event`, `event_id` и поля payload. С переходом на
// подсказки (П4) тело по шине не едет вовсе — едет «приходи и забери»: `sync.poke` с
// вершинами полос либо `call.poke` с идентификатором звонка. Что именно послать,
// решает уведомитель, потому что решение зависит от вида события; шине остаётся
// доставка.
//
// Побочно это убрало из шины знание о формате кадра — то самое место, где два кода
// однажды разошлись бы: кадр собирался и здесь, и в `sendStored`.
func (b *Bus) Publish(ctx context.Context, deviceID string, frame map[string]any) error {
	raw, err := json.Marshal(frame)
	if err != nil {
		return err
	}
	return b.rdb.Publish(ctx, channel(deviceID), raw).Err()
}

// Listeners — сколько соединений слушает события устройства прямо сейчас; ноль — канала у него нет (ПЛАН-(СВ) §3).
//
// Спрашивается у Redis, а не у памяти процесса: второй экземпляр сервера держал бы часть каналов у себя, и первый
// называл бы их отсутствующими.
func (b *Bus) Listeners(ctx context.Context, deviceID string) (int64, error) {
	name := channel(deviceID)
	n, err := b.rdb.PubSubNumSub(ctx, name).Result()
	return n[name], err
}

// Subscription — подписка устройства; Frames закрывается при Close/обрыве.
type Subscription struct {
	ps *redis.PubSub
}

func (s *Subscription) Frames() <-chan *redis.Message { return s.ps.Channel() }
func (s *Subscription) Close() error                  { return s.ps.Close() }

// Channels — начать слушать каналы add и перестать слушать drop.
func (s *Subscription) Channels(ctx context.Context, add, drop []string) error {
	topics := func(ids []string) []string {
		out := make([]string, len(ids))
		for i, id := range ids {
			out[i] = channelTopic(id)
		}
		return out
	}
	if len(add) > 0 {
		if err := s.ps.Subscribe(ctx, topics(add)...); err != nil {
			return err
		}
	}
	if len(drop) > 0 {
		return s.ps.Unsubscribe(ctx, topics(drop)...)
	}
	return nil
}

// OfChannel — кадр пришёл шиной канала, а не устройства.
func OfChannel(m *redis.Message) bool { return strings.HasPrefix(m.Channel, channelTopic("")) }

// Subscribe возвращает подтверждённую подписку: после возврата Publish не теряется.
func (b *Bus) Subscribe(ctx context.Context, deviceID string) (*Subscription, error) {
	ps := b.rdb.Subscribe(ctx, channel(deviceID))
	if _, err := ps.Receive(ctx); err != nil { // ждём подтверждение SUBSCRIBE
		ps.Close()
		return nil, err
	}
	return &Subscription{ps: ps}, nil
}
