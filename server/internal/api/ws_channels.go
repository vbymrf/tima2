package api

// «Новое в канале» живому соединению (ПЛАН-(ДС) §5).
//
// Запись в канал — одна публикация в шину на всех подписчиков. Соединение слушает свои каналы само и отдаёт телефону
// кадр, в котором уже всё, что нужно: `channel.poke {channel_id, top_id, at_ms, count}`. Спрашивать «что нового» следом
// телефону незачем. Пропущенное (связь рвалась) он получает при подключении, тем же ответом ленты состояний (`channels=1`).

import (
	"context"
	"encoding/json"
	"log"
	"net/http"
	"time"

	"github.com/coder/websocket"

	"tima/server/internal/auth"
	"tima/server/internal/events"
	"tima/server/internal/store"
)

// channelPoke — «в канале новое до №top_id». Count — сколько записей склеено в кадр.
type channelPoke struct {
	Event     string `json:"event"`
	ChannelID string `json:"channel_id"`
	TopID     int64  `json:"top_id"`
	AtMs      int64  `json:"at_ms"`
	Count     int    `json:"count"`
}

// channelNews — то же в шине: с автором, чтобы своё ему не показывать. Телефону автор не называется.
type channelNews struct {
	channelPoke
	Author string `json:"author"`
}

// channelsChanged — кадр своему же соединению: список каналов человека изменился, перечитай. Телефону не уходит.
const channelsChanged = `"event":"channels.changed"`

// channelSignals — каналы, которые слушает одно соединение, и склейка сигналов: не чаще раза в [statePokeGap], но последний
// номер каждого канала сохраняется.
type channelSignals struct {
	st               *store.Store
	sub              *events.Subscription
	deviceID, userID string

	on    map[string]bool
	held  map[string]channelPoke
	last  time.Time
	flush *time.Timer
}

func newChannelSignals(st *store.Store, sub *events.Subscription, deviceID, userID string) *channelSignals {
	c := &channelSignals{st: st, sub: sub, deviceID: deviceID, userID: userID,
		on: map[string]bool{}, held: map[string]channelPoke{}, flush: time.NewTimer(time.Hour)}
	c.flush.Stop()
	return c
}

// reload — слушать ровно те каналы, что у человека сейчас. Беда хранилища — остаются прежние: новое телефон увидит при
// следующем подключении.
func (c *channelSignals) reload(ctx context.Context) {
	now, err := store.SignalChannels(ctx, c.st, c.deviceID)
	if err != nil {
		log.Printf("ws %s: каналы: %v", c.deviceID, err)
		return
	}
	want := make(map[string]bool, len(now))
	var add, drop []string
	for _, id := range now {
		want[id] = true
		if !c.on[id] {
			add = append(add, id)
		}
	}
	for id := range c.on {
		if !want[id] {
			drop = append(drop, id)
			delete(c.held, id)
		}
	}
	if err := c.sub.Channels(ctx, add, drop); err != nil {
		log.Printf("ws %s: подписка на каналы: %v", c.deviceID, err)
		return
	}
	c.on = want
}

// take — сигнал канала из шины. Возвращает, что отдать телефону сейчас; пусто — придержано или не ему.
func (c *channelSignals) take(raw string) []channelPoke {
	var news channelNews
	if json.Unmarshal([]byte(raw), &news) != nil || !c.on[news.ChannelID] || news.Author == c.userID {
		return nil
	}
	poke := news.channelPoke
	if was, held := c.held[poke.ChannelID]; held {
		poke.Count += was.Count
		if was.TopID > poke.TopID {
			poke.TopID, poke.AtMs = was.TopID, was.AtMs
		}
	}
	c.held[poke.ChannelID] = poke
	if wait := statePokeGap - time.Since(c.last); wait > 0 {
		if len(c.held) == 1 {
			c.flush.Reset(wait)
		}
		return nil
	}
	return c.release()
}

// release — отдать придержанное.
func (c *channelSignals) release() []channelPoke {
	out := make([]channelPoke, 0, len(c.held))
	for id, p := range c.held {
		out = append(out, p)
		delete(c.held, id)
	}
	c.last = time.Now()
	return out
}

// writePokes — кадры каналов в сокет; пишет только главный цикл соединения.
func writePokes(ctx context.Context, conn *websocket.Conn, pokes []channelPoke) error {
	for _, p := range pokes {
		wctx, cancel := context.WithTimeout(ctx, wsWriteTimeout)
		err := writeJSON(wctx, conn, p)
		cancel()
		if err != nil {
			return err
		}
	}
	return nil
}

// thenChannels — ручка меняет, какие каналы человек слушает: после неё его соединения перечитывают список.
func thenChannels(n *Notifier, h http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		h(w, r)
		if me, ok := auth.FromContext(r.Context()); ok {
			n.ChannelsChanged(r.Context(), me.UserID)
		}
	}
}

// ChannelNews — «в канале новое» всем, кто его слушает: одна публикация.
func (n *Notifier) ChannelNews(ctx context.Context, channelID string, postID, atMs int64, authorID string) {
	bus := n.bus()
	if bus == nil {
		return
	}
	if err := bus.PublishChannel(ctx, channelID, channelNews{
		channelPoke{Event: "channel.poke", ChannelID: channelID, TopID: postID, AtMs: atMs, Count: 1}, authorID,
	}); err != nil {
		log.Printf("channel poke %s: publish: %v", channelID, err)
	}
}

// ChannelsChanged — подписался, отписался, исключили, отключил уведомления: соединения человека перечитывают каналы.
func (n *Notifier) ChannelsChanged(ctx context.Context, userID string) {
	if n == nil {
		return
	}
	bus := n.bus()
	if bus == nil {
		return
	}
	devices, err := n.store.ListDevices(ctx, userID)
	if err != nil {
		log.Printf("каналы %s: устройства: %v", userID, err)
		return
	}
	for _, d := range devices {
		if err := bus.Publish(ctx, d.DeviceID, map[string]any{"event": "channels.changed"}); err != nil {
			log.Printf("каналы %s: publish: %v", d.DeviceID, err)
		}
	}
}

// announcePost — запись канала объявлена: номер у канала и один сигнал; личная строка — только тем, кому иначе не узнать.
//
// «Описание» (уровень 0) новым не бывает: его забирают окном «Описание» (ПЛАН-(ЗО) ЗО2). Автору своё новым не бывает тоже.
func announcePost(ctx context.Context, st *store.Store, n *Notifier, channelID string, postID, atMs int64, level int16, authorID string) {
	if level < levelByGrant {
		if err := store.RaiseChannelTop(ctx, st, channelID, postID, atMs); err != nil {
			log.Printf("вершина канала %s: %v", channelID, err)
		}
		n.ChannelNews(ctx, channelID, postID, atMs, authorID)
	}
	owners, err := store.ChannelRowOwners(ctx, st, channelID, level, authorID)
	if err != nil {
		log.Printf("вершина канала %s: кому: %v", channelID, err)
		return
	}
	raiseTops(ctx, st, n, "channel", channelID, owners, postID, atMs)
}
