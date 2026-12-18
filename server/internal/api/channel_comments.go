// Комментарии в каналах и лентах (ADR-0024, ПЛАН-(К)-КАНАЛОВ К1).
//
// ── ОДИН МЕХАНИЗМ, А НЕ ВТОРАЯ СУЩНОСТЬ ─────────────────────────────────────
//
// Комментарий — обычная запись канала, у которой контейнер не канал, а другая запись.
// Отсюда и отсутствие второго набора прав: круг у комментария не свой, он берётся у корня
// в момент выдачи. Скопировать уровень при записи нельзя — корень сужают задним числом
// (ADR-0019 §6), и копия осталась бы прежней.
//
// ── КОММЕНТИРУЕТ ТОТ, КТО ВИДИТ ─────────────────────────────────────────────
//
// Решение заказчика 2026-09-08 (ADR-0024 §8): отдельного права «комментировать» нет.
// Есть индекс видимости, и он отвечает на оба вопроса сразу:
//
//	видит корень  ⇔  может комментировать
//
// Поэтому проверка здесь одна и та же для чтения разговора и для записи в него, а
// «только подписчик» не появляется нигде: в публичном канале запись уровня 1 комментирует
// любой, кто её видит.
package api

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"
	"strconv"
	"time"

	"tima/server/internal/auth"
	"tima/server/internal/store"
)

// subscriptionChecker — минимум, которым считается круг: подписан ли этот человек.
//
// Интерфейс отдельный и узкий, потому что границу считают два потребителя с разными
// хранилищами: маршруты каналов и маршруты ленты. Общий тип связал бы их без нужды.
type subscriptionChecker interface {
	IsSubscribed(ctx context.Context, channelID, userID string) (bool, error)
}

// maxLevelInChannel — граница выдачи в канале или ленте.
//
// Владелец видит всё; подписчик — до «своим»; посторонний — «всем». Для ленты человека
// подписчик и есть друг (подписка = дружба, миграция 0040), поэтому правило одно на оба
// вида контейнера, а не два похожих.
//
// Уровень 3 в канале сегодня достаётся только владельцу: поимённые разрешения у ленты —
// этап К4, до него список пуст.
func maxLevelInChannel(r *http.Request, st subscriptionChecker, ch store.Channel, userID string) int16 {
	// Команда (владелец, админ, модератор — СЦ21) видит все круги: она их и пишет.
	if channelTeamHas(r.Context(), st, ch, userID) {
		return levelByGrant
	}
	if sub, err := st.IsSubscribed(r.Context(), ch.ChannelID, userID); err != nil {
		// Ошибка чтения подписки не должна расширять круг: считаем посторонним.
		log.Printf("maxLevelInChannel: подписка: %v", err)
	} else if sub {
		return levelMembers
	}
	return levelEveryone
}

// rootForComments — корень разговора и проверка, что он показан этому человеку.
//
// Возвращает false, если ответ уже записан. «Не найдено» вместо «нельзя» намеренно: отказ,
// отличающийся от отсутствия, сам сообщал бы, что запись есть.
func rootForComments(w http.ResponseWriter, r *http.Request, st ChannelStore) (store.ChannelPost, bool) {
	channelID := r.PathValue("channelID")
	postID, err := strconv.ParseUint(r.PathValue("postID"), 10, 64)
	if err != nil || postID == 0 {
		writeErr(w, http.StatusBadRequest, "bad_post_id", "post_id — целое число")
		return store.ChannelPost{}, false
	}
	ch, err := st.GetChannel(r.Context(), channelID)
	if errors.Is(err, store.ErrChannelNotFound) {
		writeErr(w, http.StatusNotFound, "not_found", "канал не найден")
		return store.ChannelPost{}, false
	} else if err != nil {
		log.Printf("rootForComments: канал: %v", err)
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return store.ChannelPost{}, false
	}
	root, err := st.GetPost(r.Context(), channelID, postID)
	if errors.Is(err, store.ErrChannelNotFound) {
		writeErr(w, http.StatusNotFound, "post_not_found", "записи нет")
		return store.ChannelPost{}, false
	} else if err != nil {
		log.Printf("rootForComments: запись: %v", err)
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return store.ChannelPost{}, false
	}
	id, _ := auth.FromContext(r.Context())
	if root.Level > maxLevelInChannel(r, st, ch, id.UserID) {
		// Уровень 3 открывается поимённо (К4). Разговор наследует круг корня, значит и
		// разрешение тоже: названному владельцем видна и запись, и то, что под ней.
		granted, err := st.FeedGrantActive(r.Context(), channelID, postID, id.UserID)
		if err != nil {
			log.Printf("rootForComments: разрешение: %v", err)
		}
		if !granted {
			writeErr(w, http.StatusNotFound, "post_not_found", "записи нет")
			return store.ChannelPost{}, false
		}
	}
	// Комментарий к комментарию отклонён: глубина два уровня, дальше — упоминанием
	// (ADR-0024 §7). Для читателя это тоже «записи нет»: разговора под комментарием не
	// существует, а не «существует, но закрыт».
	if root.ParentPostID != 0 {
		writeErr(w, http.StatusNotFound, "post_not_found", "у комментария нет своего разговора")
		return store.ChannelPost{}, false
	}
	return root, true
}

// listComments — GET /channels/{channelID}/posts/{postID}/comments.
func listComments(st ChannelStore) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		root, ok := rootForComments(w, r, st)
		if !ok {
			return
		}
		var after uint64
		if v := r.URL.Query().Get("after"); v != "" {
			after, _ = strconv.ParseUint(v, 10, 64)
		}
		limit, _ := strconv.Atoi(r.URL.Query().Get("limit"))
		// ПЛАН-(КВ): top=1 — только верхний уровень с числом ответов (страницами по 30); thread=N — ответы под
		// комментарием N. Без них — все комментарии подряд, как было: API только расширяется.
		//
		// ПЛАН-(КВ), решение 34: top=1&branches=1 — ветка (кто-то ответил на ответ) стоит на месте последнего сообщения и
		// несёт его в `last`; `after` — место последнего показанного: номер его `last`, а без ветки — свой.
		var comments []store.ChannelPost
		var last map[uint64]store.ChannelPost
		var err error
		q := r.URL.Query()
		s, isStore := st.(*store.Store)
		branched := q.Get("top") == "1" && q.Get("branches") == "1" && q.Get("thread") == "" && isStore
		if v := q.Get("thread"); v != "" && isStore {
			thread, perr := strconv.ParseUint(v, 10, 64)
			if perr != nil || thread == 0 {
				writeErr(w, http.StatusBadRequest, "bad_thread", "thread — номер комментария")
				return
			}
			comments, err = store.ListCommentReplies(r.Context(), s, root.ChannelID, root.PostID, thread)
		} else if branched {
			comments, last, err = store.ListCommentsBranched(r.Context(), s, root.ChannelID, root.PostID, after, limit)
		} else if q.Get("top") == "1" && isStore {
			comments, err = store.ListCommentsTop(r.Context(), s, root.ChannelID, root.PostID, after, limit)
		} else {
			comments, err = st.ListComments(r.Context(), root.ChannelID, root.PostID, after, limit)
		}
		if err != nil {
			log.Printf("listComments: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := make([]map[string]any, 0, len(comments))
		// Последние сообщения веток — в том же запросе тел, что и сами комментарии.
		withLast := make([]map[string]any, 0, len(comments)+len(last))
		for _, c := range comments {
			item := commentJSON(c)
			if l, ok := last[c.PostID]; ok {
				inBranch := commentJSON(l)
				item["last"] = inBranch
				withLast = append(withLast, inBranch)
			}
			out = append(out, item)
			withLast = append(withLast, item)
		}
		attachBodies(r.Context(), st, root.ChannelID, withLast)
		answer := map[string]any{
			"channel_id": root.ChannelID, "post_id": root.PostID,
			// Круг разговора — круг корня, и он назван прямо: клиент показывает его
			// строкой, а не догадывается по контейнеру.
			"level": root.Level, "comments": out,
		}
		if branched {
			answer["branches"] = true
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(answer)
	}
}

// commentJSON — комментарий в выдаче.
func commentJSON(c store.ChannelPost) map[string]any {
	item := map[string]any{
		"post_id": c.PostID, "author_id": c.AuthorID, "text": c.Text,
		"nodes": c.Nodes, "created_at_unix_ms": c.CreatedAtUnixMs,
		"parent_post_id":    c.ParentPostID,
		"thread_comment_id": c.ThreadCommentID, "reply_to": c.ReplyToPostID, "replies": c.Replies,
	}
	if len(c.Markup) > 0 {
		item["markup"] = json.RawMessage(c.Markup)
	}
	return item
}

// tellBranch — «новое в ветке» (ПЛАН-(КВ), решение 34): событие `comment.branch` всем, кто писал в ветке. Без текста.
//
// Не получают: сам написавший; тот, кому ответили (repliedTo) — у него «вам ответили»; автор записи — ему приходит
// `channel.comment` о каждом комментарии; тот, кому сама запись уже не видна.
func tellBranch(r *http.Request, st ChannelStore, n *Notifier, root store.ChannelPost, thread, commentID uint64, sender, repliedTo string, now int64) {
	s, isStore := st.(*store.Store)
	if n == nil || !isStore || thread == 0 {
		return
	}
	people, err := store.BranchPeople(r.Context(), s, root.ChannelID, thread)
	if err != nil {
		log.Printf("tellBranch: участники: %v", err)
		return
	}
	to := make([]string, 0, len(people))
	for _, id := range people {
		if id != sender && id != repliedTo && id != root.AuthorID && mayReadPost(r, st, root, id) {
			to = append(to, id)
		}
	}
	if len(to) == 0 {
		return
	}
	n.Users(r.Context(), to, "comment.branch", map[string]any{
		"kind": "channel", "entity_id": root.ChannelID, "message_id": root.PostID, "comment_id": commentID,
		"thread_comment_id": thread, "author_id": sender, "created_at_unix_ms": now,
	})
}

// mayReadPost — видна ли запись человеку: тем же правилом, что у разговора под ней (rootForComments).
func mayReadPost(r *http.Request, st ChannelStore, root store.ChannelPost, userID string) bool {
	if root.Level <= levelEveryone {
		return true
	}
	ch, err := st.GetChannel(r.Context(), root.ChannelID)
	if err != nil {
		return false
	}
	if root.Level <= maxLevelInChannel(r, st, ch, userID) {
		return true
	}
	granted, err := st.FeedGrantActive(r.Context(), root.ChannelID, root.PostID, userID)
	return err == nil && granted
}

// addComment — POST /channels/{channelID}/posts/{postID}/comments.
func addComment(st ChannelStore, n *Notifier) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		root, ok := rootForComments(w, r, st)
		if !ok {
			return
		}
		// reply_to — необязательный: ответ на комментарий этого корня (ПЛАН-(КВ), решение 5). Ответ ложится во вложение
		// комментария верхнего уровня; ответ на ответ — туда же.
		var req struct {
			openPostBody
			ReplyTo uint64 `json:"reply_to"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 256<<10)).Decode(&req); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_text", "нужен непустой text")
			return
		}
		nodes, markup, body, ok := req.parse(w)
		if !ok {
			return
		}
		// Выключено — новых не принимаем, старые отдаём (ADR-0024 §6). Проверка стоит
		// здесь, а не в чтении: закрытый разговор остаётся видимым.
		if allowed, err := st.CommentsAllowed(r.Context(), root.ChannelID, root.PostID); err != nil {
			log.Printf("addComment: выключатели: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		} else if !allowed {
			writeErr(w, http.StatusForbidden, "comments_closed", "обсуждение закрыто")
			return
		}
		var thread uint64
		var repliedTo string
		if s, isStore := st.(*store.Store); req.ReplyTo != 0 && isStore {
			t, author, err := store.CommentTarget(r.Context(), s, root.ChannelID, root.PostID, req.ReplyTo)
			if errors.Is(err, store.ErrCommentTarget) {
				writeErr(w, http.StatusNotFound, "comment_not_found", "комментария, на который отвечают, нет")
				return
			} else if err != nil {
				log.Printf("addComment: ответ: %v", err)
				writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
				return
			}
			thread, repliedTo = t, author
		}
		id, _ := auth.FromContext(r.Context())
		// Медленный режим комментариев (СЦ21): команда не ждёт, как в группе.
		if s, isStore := st.(*store.Store); isStore {
			if ch, err := st.GetChannel(r.Context(), root.ChannelID); err == nil && !channelTeamHas(r.Context(), st, ch, id.UserID) {
				if sec, err := store.ChannelSlowMode(r.Context(), s, root.ChannelID); err == nil && sec > 0 {
					if recent, err := store.CommentedWithin(r.Context(), s, root.ChannelID, id.UserID, sec); err == nil && recent {
						w.Header().Set("Retry-After", strconv.Itoa(sec))
						writeErr(w, http.StatusTooManyRequests, "slow_mode", "подождите: в канале медленный режим")
						return
					}
				}
			}
		}
		now := time.Now().UnixMilli()
		postID, err := st.CreateComment(r.Context(), store.ChannelPost{
			ChannelID: root.ChannelID, AuthorID: id.UserID, Text: req.Text,
			Nodes: nodes, Markup: markup, MarkupVersion: 1, CreatedAtUnixMs: now,
			ThreadCommentID: thread, ReplyToPostID: req.ReplyTo,
		}, root.PostID)
		if errors.Is(err, store.ErrCommentRoot) {
			// Корень исчез между проверкой и вставкой — для пишущего это то же самое,
			// что его не было.
			writeErr(w, http.StatusNotFound, "post_not_found", "записи нет")
			return
		} else if err != nil {
			log.Printf("addComment: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if s, isStore := st.(*store.Store); isStore {
			if err := store.SetPostBody(r.Context(), s, root.ChannelID, postID, body); err != nil {
				log.Printf("addComment: тело: %v", err)
			}
		}
		// Уведомляем автора корня (ADR-0024, следствие 5): о переносе к себе не
		// уведомляем, потому что автору нечего делать, а на комментарий отвечают.
		// Себе о своём — молчим.
		if n != nil && root.AuthorID != id.UserID {
			n.Users(r.Context(), []string{root.AuthorID}, "channel.comment", map[string]any{
				"channel_id": root.ChannelID, "post_id": root.PostID, "comment_id": postID,
				"author_id": id.UserID, "text": req.Text, "created_at_unix_ms": now,
			})
		}
		// Ответ на комментарий — событие тому, кому ответили (ПЛАН-(КВ), решение 8: «Общение → Ответы»). Себе о своём
		// и автору корня второй раз (он уже получил channel.comment) — молчим.
		if n != nil && repliedTo != "" && repliedTo != id.UserID && repliedTo != root.AuthorID {
			n.Users(r.Context(), []string{repliedTo}, "comment.reply", map[string]any{
				"kind": "channel", "entity_id": root.ChannelID, "message_id": root.PostID, "comment_id": postID,
				"thread_comment_id": thread, "reply_to": req.ReplyTo, "author_id": id.UserID,
				"created_at_unix_ms": now,
			})
		}
		tellBranch(r, st, n, root, thread, postID, id.UserID, repliedTo, now)
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusCreated)
		_ = json.NewEncoder(w).Encode(map[string]any{"post_id": postID, "parent_post_id": root.PostID,
			"thread_comment_id": thread})
	}
}
