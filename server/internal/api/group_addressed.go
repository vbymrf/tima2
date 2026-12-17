package api

import (
	"context"
	"log"

	"tima/server/internal/store"
)

// maxMentions — сколько людей можно упомянуть одним сообщением (ПЛАН-(УО) §4, 2). «@всем» не заказано, и без предела
// список стал бы им.
const maxMentions = 10

// tellAddressed — «вам ответили» и «вас упомянули» в группе: событие `group.reply` (ПЛАН-(УО) УО1, УО3).
//
// Уходит и тому, у кого уведомления группы отключены: «упоминания и ответы всегда» (заказчик 2026-10-08, 2026-12-17 «1а»).
// Без текста и названия: сообщение телефон возьмёт по номеру и откроет своим ключом. Ответили и упомянули разом —
// событие одно, об ответе: упоминание телефон сверяет с текстом, а ответ подтверждать нечем и незачем.
//
// Не получает: сам отправитель; вышедший; тот, кому уровень сообщения не положен; устройство без `tops` — к нему тело
// пришло целиком.
func tellAddressed(ctx context.Context, deps groupsDeps, msg store.GroupMessage, mentions []string) {
	s, isStore := deps.store.(*store.Store)
	if !isStore || (msg.ReplyTo == 0 && len(mentions) == 0) {
		return
	}
	answered := ""
	if msg.ReplyTo > 0 {
		var err error
		if answered, err = store.GroupMessageAuthor(ctx, s, msg.GroupID, msg.ReplyTo); err != nil {
			log.Printf("tellAddressed: автор сообщения: %v", err)
		}
	}
	asked := mentions
	if answered != "" {
		asked = append([]string{answered}, mentions...)
	}
	readers, err := store.GroupReadersAmong(ctx, s, msg.GroupID, asked)
	if err != nil {
		log.Printf("tellAddressed: участники: %v", err)
		return
	}
	var named []string
	var told []store.GroupReader
	for _, r := range readers {
		if r.UserID == msg.SenderID || (maxLevelFor(r.Role) < msg.Level && r.Granted < msg.Level) {
			continue
		}
		told = append(told, r)
		if r.UserID != answered {
			named = append(named, r.UserID)
		}
	}
	if err := store.SaveGroupMentions(ctx, s, msg.MessageID, named); err != nil {
		log.Printf("tellAddressed: упоминания: %v", err)
	}
	if deps.notifier == nil {
		return
	}
	for _, r := range told {
		event := map[string]any{
			"group_id": msg.GroupID, "message_id": msg.MessageID, "author_id": msg.SenderID,
			"created_at_unix_ms": msg.ReceivedAtUnixMs,
		}
		if r.UserID == answered {
			event["reply_to"] = msg.ReplyTo
		} else {
			event["mention"] = true
		}
		for _, dev := range r.Devices {
			deps.notifier.Device(ctx, dev, "group.reply", event)
		}
	}
}
