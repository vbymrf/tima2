// Доступ у ручек: что человек видит в сущности, спрашивают только отсюда (ADR-0054). Само правило — store/access.go.
//
// Чего не видно, того нет: ответ тот же, что у несуществующего. Исключение одно — закрытый, но не секретный канал
// отвечает 403 `not_subscribed`: установленные приложения показывают по этому коду «подпишитесь».
package api

import (
	"context"
	"errors"
	"log"
	"net/http"

	"tima/server/internal/auth"
	"tima/server/internal/store"
)

// errNoAccessStore — за интерфейсом не настоящее хранилище: правило спросить не у кого, и открывать нечего.
var errNoAccessStore = errors.New("доступ: хранилище без правила")

// listsPeople — видит ли просящий людей сущности как владелец или админ её сообщества (ПЛАН-(ДС) §7.3).
func listsPeople(r *http.Request, st any, kind, id string) bool {
	s, ok := st.(*store.Store)
	if !ok {
		return false
	}
	me, _ := auth.FromContext(r.Context())
	over, err := store.ListsPeople(r.Context(), s, kind, id, me.UserID)
	if err != nil {
		log.Printf("люди сущности: %v", err)
	}
	return err == nil && over
}

// channelGetter — минимум, которым находят канал.
type channelGetter interface {
	GetChannel(ctx context.Context, channelID string) (store.Channel, error)
}

// sightOf — что человек видит в сущности. Хранилище — интерфейсом, как его держат ручки.
func sightOf(ctx context.Context, st any, kind, id, userID string) (store.Sight, error) {
	s, ok := st.(*store.Store)
	if !ok {
		return store.Sight{Max: store.SeesNothing}, errNoAccessStore
	}
	return store.SightOf(ctx, s, kind, id, userID)
}

// sightFor — что просящий видит в сущности; нет её или ничего не видно — 404 уже записан, и ответ один на оба случая.
func sightFor(w http.ResponseWriter, r *http.Request, st any, kind, id, code, words string) (store.Sight, bool) {
	me, _ := auth.FromContext(r.Context())
	sight, err := sightOf(r.Context(), st, kind, id, me.UserID)
	if err != nil && !entityMissing(err) {
		log.Printf("доступ %s: %v", kind, err)
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return sight, false
	}
	if err != nil || sight.Max < store.SeesShowcase {
		writeErr(w, http.StatusNotFound, code, words)
		return sight, false
	}
	return sight, true
}

// channelFor — канал, который просящему открыт, и до какого круга; false — ответ записан. Секретный постороннему —
// «нет такого», закрытый — 403 `not_subscribed`.
func channelFor(w http.ResponseWriter, r *http.Request, st channelGetter) (store.Channel, store.Sight, bool) {
	ch, err := st.GetChannel(r.Context(), r.PathValue("channelID"))
	if errors.Is(err, store.ErrChannelNotFound) {
		writeErr(w, http.StatusNotFound, "not_found", "канал не найден")
		return ch, store.Sight{Max: store.SeesNothing}, false
	} else if err != nil {
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return ch, store.Sight{Max: store.SeesNothing}, false
	}
	me, _ := auth.FromContext(r.Context())
	sight, err := sightOf(r.Context(), st, "channel", ch.ChannelID, me.UserID)
	switch {
	case err != nil && !entityMissing(err):
		log.Printf("доступ к каналу: %v", err)
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return ch, sight, false
	case err != nil || (sight.Hidden && sight.Max < store.SeesShowcase):
		writeErr(w, http.StatusNotFound, "not_found", "канал не найден")
		return ch, sight, false
	case sight.Max < store.SeesShowcase:
		writeErr(w, http.StatusForbidden, "not_subscribed", "лента приватного канала — для подписчиков")
		return ch, sight, false
	}
	return ch, sight, true
}

// groupDeliveries — кому и как сообщить о сообщении группы этого круга.
func groupDeliveries(ctx context.Context, st any, groupID string, level int16, exceptDevice string) (old, tops []string, err error) {
	s, ok := st.(*store.Store)
	if !ok {
		return nil, nil, errNoAccessStore
	}
	return store.GroupDeliveries(ctx, s, groupID, level, exceptDevice)
}

// postOpen — открыта ли запись канала или Стены человеку: по кругу или поимённо.
func postOpen(ctx context.Context, st any, sight store.Sight, p store.ChannelPost, userID string) bool {
	if sight.Sees(p.Level) {
		return true
	}
	s, ok := st.(*store.Store)
	if !ok {
		return false
	}
	open, err := store.PostNamed(ctx, s, sight, p.ChannelID, p.PostID, userID)
	if err != nil {
		log.Printf("доступ к записи: %v", err)
	}
	return err == nil && open
}
