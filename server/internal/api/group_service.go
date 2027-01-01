// Group Service (api-overview.md §Группы (переписка)): CRUD групп и участников
// поверх подсистемы membership (data-model.md §3). Здесь права и составы;
// криптография групп — groups.go (API групповых ключей).
//
// MVP-границы: участников добавляет админ напрямую (инвайты/QR — подсистема
// invites, позже); сообщения групп — итерация Message Service для групп;
// передача владения и привязка к сообществу — с модулем communities.
package api

import (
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

// roleRank — owner > admin > moderator > member. Действия над участником
// разрешены только при строгом превосходстве ранга действующего.
var roleRank = map[string]int{"member": 0, "moderator": 1, "admin": 2, "owner": 3}

const (
	rankModerator = 1
	rankAdmin     = 2
	rankOwner     = 3
)

// groupAndRole достаёт группу и роль запрашивающего ("" — не участник).
// При false ответ (404/500) уже записан.
func groupAndRole(deps groupsDeps, w http.ResponseWriter, r *http.Request) (store.Group, string, bool) {
	groupID := r.PathValue("groupID")
	g, err := deps.store.GetGroup(r.Context(), groupID)
	if errors.Is(err, store.ErrGroupNotFound) {
		writeErr(w, http.StatusNotFound, "group_not_found", "группа не найдена")
		return g, "", false
	} else if err != nil {
		log.Printf("group %s: %v", groupID, err)
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return g, "", false
	}
	id, _ := auth.FromContext(r.Context())
	role, err := deps.store.GroupRole(r.Context(), groupID, id.UserID)
	if err != nil && !errors.Is(err, store.ErrNotMember) {
		log.Printf("group role %s: %v", groupID, err)
		writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		return g, "", false
	}
	return g, role, true
}

// createGroup — POST /groups.
func createGroup(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		var req struct {
			Kind          string `json:"kind"`
			Title         string `json:"title"`
			Description   string `json:"description"`
			SlowModeSec   int32  `json:"slow_mode_sec"`
			Premoderation bool   `json:"premoderation"`
			ThreadsOnly   bool   `json:"threads_only"`
			// CallTemp — временная группа звонка (ПЛАН-(ГЗ)-ГРУППОВЫХ-ЗВОНКОВ ГЗ1): живёт срок
			// от последнего звонка и удаляется вместе с перепиской. Только личная.
			CallTemp bool `json:"call_temp"`
			// Hidden — секретная (ПЛАН-(СЦ) СЦ2): не находится нигде, вход по приглашению.
			Hidden bool `json:"hidden"`
			// Announce — «Рассказать на Стене» (ПЛАН-(ОЛ) ОЛ11): событие «создал группу». Нет поля
			// (прежний клиент) — события нет: без слова человека на его Стене ничего не появляется.
			Announce bool `json:"announce"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 64<<10)).Decode(&req); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_json", "тело не парсится")
			return
		}
		if req.Kind == "" {
			req.Kind = "private"
		}
		if req.Kind != "private" && req.Kind != "public" {
			writeErr(w, http.StatusBadRequest, "bad_kind", "kind — private или public")
			return
		}
		if req.Title == "" || len(req.Title) > 200 {
			writeErr(w, http.StatusBadRequest, "bad_title", "title обязателен, до 200 байт")
			return
		}
		id, _ := auth.FromContext(r.Context())
		var ttlUntil *time.Time
		if req.CallTemp {
			if req.Kind != "private" {
				writeErr(w, http.StatusBadRequest, "bad_kind", "временная группа звонка — только личная")
				return
			}
			ttl := 12 * time.Hour
			if deps.callTTL != nil {
				ttl = deps.callTTL()
			}
			until := time.Now().Add(ttl).UTC()
			ttlUntil = &until
		}
		groupID, err := deps.store.CreateGroup(r.Context(), store.Group{
			Kind: req.Kind, Title: req.Title, Description: req.Description, OwnerID: id.UserID,
			SlowModeSec: req.SlowModeSec, Premoderation: req.Premoderation, ThreadsOnly: req.ThreadsOnly,
			CallTTLUntil: ttlUntil, Hidden: req.Hidden,
		})
		if err != nil {
			log.Printf("createGroup: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		// Событие на Стене создателя: секретная и временная группа звонка его не дают.
		if req.Announce && !req.Hidden && !req.CallTemp {
			announceOnWall(r, deps.store, id.UserID, groupID, "created")
		}
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusCreated)
		answer := map[string]any{"group_id": groupID}
		if ttlUntil != nil {
			answer["call_ttl_until"] = ttlUntil.Format(time.RFC3339)
		}
		_ = json.NewEncoder(w).Encode(answer)
	}
}

// listMyGroups — GET /groups: активные членства пользователя (клиентский список групп).
func listMyGroups(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		groups, err := deps.store.ListGroupsForUser(r.Context(), id.UserID)
		if err != nil {
			log.Printf("listMyGroups: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := make([]map[string]any, 0, len(groups))
		for _, g := range groups {
			out = append(out, groupJSON(g.Group, g.MyRole))
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"groups": out})
	}
}

func groupJSON(g store.Group, myRole string) map[string]any {
	m := map[string]any{
		"group_id": g.GroupID, "kind": g.Kind, "title": g.Title, "description": g.Description,
		"owner_id": g.OwnerID, "slow_mode_sec": g.SlowModeSec,
		"premoderation": g.Premoderation, "threads_only": g.ThreadsOnly, "my_role": myRole,
		// Сообщество, с которым группа связана; пусто — отдельная. Клиенту нужно ровно
		// для того, чтобы не предлагать внести уже внесённое.
		"community_id": g.CommunityID,
		// Секретная (ПЛАН-(СЦ) СЦ2).
		"hidden": g.Hidden,
	}
	// Срок удаления (СЦ14): у всех участников полоса «Будет удалена …», владельцу — «Отменить удаление».
	if g.DeleteAt != nil {
		m["delete_at"] = g.DeleteAt.UTC().Format(time.RFC3339)
	}
	// Временная группа звонка: когда удалится (решение 11 — «удалится через N ч»).
	// Поле новое и только у временной: строка обычной группы не меняется.
	if g.CallTTLUntil != nil {
		m["call_ttl_until"] = g.CallTTLUntil.UTC().Format(time.RFC3339)
	}
	return m
}

// getGroup — GET /groups/{groupID}. Ответ участнику прежний, поле в поле.
//
// Не-участнику с 2026-09-04 отвечает ДВУМЯ видами (ADR-0018 п. 6, ПЛАН-(Г)-СОЦИУМА Г2):
// карточкой, если она ему открыта, и 404 иначе. Личная группа без карточки по-прежнему
// неотличима от несуществующей; публичная видна любому аутентифицированному.
func getGroup(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		g, role, ok := groupAndRole(deps, w, r)
		if !ok {
			return
		}
		// Не-участник видит карточку, если она ему открыта, и 404 иначе (ADR-0018 п. 6).
		// Публичной группе список получателей не нужен: её и так находят поиском.
		if role == "" {
			answerWithCard(deps, w, r, groupCard{
				GroupID: g.GroupID, Kind: g.Kind, Title: g.Title, Description: g.Description,
			})
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(groupJSON(g, role))
	}
}

// patchGroup — PATCH /groups/{groupID}: настройки, owner|admin.
func patchGroup(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		g, role, ok := groupAndRole(deps, w, r)
		if !ok {
			return
		}
		if roleRank[role] < rankAdmin {
			writeErr(w, http.StatusForbidden, "forbidden", "настройки меняют owner и admin")
			return
		}
		var req struct {
			Title         *string `json:"title"`
			Description   *string `json:"description"`
			SlowModeSec   *int32  `json:"slow_mode_sec"`
			Premoderation *bool   `json:"premoderation"`
			ThreadsOnly   *bool   `json:"threads_only"`
			// Hidden — «секретная»: ставят и снимают владелец и админ (СЦ2).
			Hidden *bool `json:"hidden"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 64<<10)).Decode(&req); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_json", "тело не парсится")
			return
		}
		if req.Hidden != nil {
			g.Hidden = *req.Hidden
		}
		if req.Title != nil {
			if *req.Title == "" || len(*req.Title) > 200 {
				writeErr(w, http.StatusBadRequest, "bad_title", "title непустой, до 200 байт")
				return
			}
			g.Title = *req.Title
		}
		if req.Description != nil {
			g.Description = *req.Description
		}
		if req.SlowModeSec != nil {
			g.SlowModeSec = *req.SlowModeSec
		}
		if req.Premoderation != nil {
			g.Premoderation = *req.Premoderation
		}
		if req.ThreadsOnly != nil {
			g.ThreadsOnly = *req.ThreadsOnly
		}
		if err := deps.store.UpdateGroup(r.Context(), g); err != nil {
			log.Printf("patchGroup: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(groupJSON(g, role))
	}
}

// deleteGroup — DELETE /groups/{groupID}: soft delete, только owner.
func deleteGroup(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		_, role, ok := groupAndRole(deps, w, r)
		if !ok {
			return
		}
		if role != "owner" {
			writeErr(w, http.StatusForbidden, "forbidden", "группу удаляет только owner")
			return
		}
		// С месяцем на отмену (ПЛАН-(СЦ) СЦ14): ответ прежний, но назначается срок, а удаляет работник по сроку.
		if _, err := deps.deletion.Schedule(r.Context(), "group", r.PathValue("groupID"), entityDeletionDelay); err != nil {
			log.Printf("deleteGroup: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// listGroupMembers — GET /groups/{groupID}/members: только активным участникам.
func listGroupMembers(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		_, role, ok := groupAndRole(deps, w, r)
		if !ok {
			return
		}
		if role == "" && !listsPeople(r, deps.store, "group", r.PathValue("groupID")) {
			writeErr(w, http.StatusNotFound, "group_not_found", "группа не найдена")
			return
		}
		members, err := deps.store.ListGroupMembers(r.Context(), r.PathValue("groupID"))
		if err != nil {
			log.Printf("listGroupMembers: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		type item struct {
			UserID      string  `json:"user_id"`
			Role        string  `json:"role"`
			JoinedAt    string  `json:"joined_at"`
			BannedUntil *string `json:"banned_until,omitempty"`
			// Номер оттенка полосы 0…99; нет — не выбирал (миграция 0053).
			Hue *int16 `json:"hue,omitempty"`
		}
		out := make([]item, 0, len(members))
		for _, m := range members {
			it := item{UserID: m.UserID, Role: m.Role, JoinedAt: m.JoinedAt.UTC().Format("2006-01-02T15:04:05Z"), Hue: m.Hue}
			if m.BannedUntil != nil {
				v := m.BannedUntil.UTC().Format("2006-01-02T15:04:05Z")
				it.BannedUntil = &v
			}
			out = append(out, it)
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"members": out})
	}
}

// addGroupMember — POST /groups/{groupID}/members {user_id, role?}.
// Добавляют owner|admin; назначаемая роль строго ниже роли действующего.
// После добавления клиент-админ обязан ротировать GK (crypto-protocol §4.2).
func addGroupMember(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		_, role, ok := groupAndRole(deps, w, r)
		if !ok {
			return
		}
		var req struct {
			UserID string `json:"user_id"`
			Role   string `json:"role"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 64<<10)).Decode(&req); err != nil || req.UserID == "" {
			writeErr(w, http.StatusBadRequest, "bad_json", "нужен user_id")
			return
		}
		if req.Role == "" {
			req.Role = "member"
		}
		newRank, known := roleRank[req.Role]
		if !known || req.Role == "owner" {
			writeErr(w, http.StatusBadRequest, "bad_role", "роль — admin, moderator или member")
			return
		}
		// ПЛАН-(СЦ) §3, §4а 15: добавляет и модератор — роль строго ниже своей, то есть участника.
		if roleRank[role] < rankModerator || newRank >= roleRank[role] {
			writeErr(w, http.StatusForbidden, "forbidden", "добавляют owner|admin|moderator, роль — строго ниже своей")
			return
		}
		// Забаненный в сообществе группы не входит в неё (СЦ23).
		if refuseBanned(w, r, deps.store, "group", r.PathValue("groupID"), req.UserID) {
			return
		}
		err := deps.store.AddGroupMember(r.Context(), r.PathValue("groupID"), req.UserID, req.Role)
		if errors.Is(err, store.ErrUserUnknown) {
			writeErr(w, http.StatusNotFound, "user_not_found", "пользователь не существует")
			return
		} else if err != nil {
			log.Printf("addGroupMember: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		noteRole(r, deps, "add", req.UserID, req.Role)
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusCreated)
		_ = json.NewEncoder(w).Encode(map[string]any{"user_id": req.UserID, "role": req.Role})
	}
}

// removeGroupMember — DELETE /groups/{groupID}/members/{userID}: сам (выход)
// или owner|admin над участником строго ниже рангом. Owner не выходит —
// передача владения появится с модулем communities.
// После исключения клиент-админ обязан ротировать GK (crypto-protocol §4.2).
func removeGroupMember(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		_, role, ok := groupAndRole(deps, w, r)
		if !ok {
			return
		}
		targetID := r.PathValue("userID")
		targetRole, err := deps.store.GroupRole(r.Context(), r.PathValue("groupID"), targetID)
		if errors.Is(err, store.ErrNotMember) {
			writeErr(w, http.StatusNotFound, "member_not_found", "участник не найден")
			return
		} else if err != nil {
			log.Printf("removeGroupMember: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if targetRole == "owner" {
			writeErr(w, http.StatusConflict, "owner_locked", "owner не покидает группу: сначала передача владения")
			return
		}
		id, _ := auth.FromContext(r.Context())
		self := id.UserID == targetID
		// ПЛАН-(СЦ) §3, §4а 15: исключает и модератор — того, кто ниже.
		if !self && (roleRank[role] < rankModerator || roleRank[targetRole] >= roleRank[role]) {
			writeErr(w, http.StatusForbidden, "forbidden", "исключают owner|admin|moderator участника ниже рангом")
			return
		}
		if err := deps.store.RemoveGroupMember(r.Context(), r.PathValue("groupID"), targetID); err != nil {
			log.Printf("removeGroupMember: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if !self {
			noteRole(r, deps, "remove", targetID, "")
		}
		w.WriteHeader(http.StatusNoContent)
	}
}

// setGroupRole — PUT /groups/{groupID}/members/{userID}/role {role}.
// Меняют owner|admin; и текущая, и новая роль цели — строго ниже своей.
func setGroupRole(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		_, role, ok := groupAndRole(deps, w, r)
		if !ok {
			return
		}
		var req struct {
			Role string `json:"role"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil {
			writeErr(w, http.StatusBadRequest, "bad_json", "тело не парсится")
			return
		}
		newRank, known := roleRank[req.Role]
		if !known || req.Role == "owner" {
			writeErr(w, http.StatusBadRequest, "bad_role", "роль — admin, moderator или member")
			return
		}
		targetID := r.PathValue("userID")
		targetRole, err := deps.store.GroupRole(r.Context(), r.PathValue("groupID"), targetID)
		if errors.Is(err, store.ErrNotMember) {
			writeErr(w, http.StatusNotFound, "member_not_found", "участник не найден")
			return
		} else if err != nil {
			log.Printf("setGroupRole: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if roleRank[role] < rankAdmin || roleRank[targetRole] >= roleRank[role] || newRank >= roleRank[role] {
			writeErr(w, http.StatusForbidden, "forbidden", "роль меняют owner|admin, обе роли — строго ниже своей")
			return
		}
		if err := deps.store.SetGroupRole(r.Context(), r.PathValue("groupID"), targetID, req.Role); err != nil {
			log.Printf("setGroupRole: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		noteRole(r, deps, "role", targetID, req.Role)
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"user_id": targetID, "role": req.Role})
	}
}

// banGroupMember — POST /groups/{groupID}/members/{userID}/ban {seconds}.
// Банят admin и выше (ПЛАН-(СЦ) §3: модератор — без бана), цель — строго ниже рангом; членство сохраняется.
func banGroupMember(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		_, role, ok := groupAndRole(deps, w, r)
		if !ok {
			return
		}
		var req struct {
			Seconds int64 `json:"seconds"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil || req.Seconds <= 0 {
			writeErr(w, http.StatusBadRequest, "bad_seconds", "нужен seconds > 0")
			return
		}
		targetID := r.PathValue("userID")
		targetRole, err := deps.store.GroupRole(r.Context(), r.PathValue("groupID"), targetID)
		if errors.Is(err, store.ErrNotMember) {
			writeErr(w, http.StatusNotFound, "member_not_found", "участник не найден")
			return
		} else if err != nil {
			log.Printf("banGroupMember: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		if roleRank[role] < rankAdmin || roleRank[targetRole] >= roleRank[role] {
			writeErr(w, http.StatusForbidden, "forbidden", "банят owner|admin участника ниже рангом")
			return
		}
		if err := deps.store.BanGroupMember(r.Context(), r.PathValue("groupID"), targetID, req.Seconds); err != nil {
			log.Printf("banGroupMember: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		noteRole(r, deps, "ban", targetID, strconv.FormatInt(req.Seconds, 10))
		w.WriteHeader(http.StatusNoContent)
	}
}

// setMyHue — PUT /groups/{groupID}/members/me/color {hue}: мой цвет полосы в этой группе;
// DELETE — сбросить на автоматический. Решение заказчика 2026-09-19: только свой цвет;
// совпадения запрещены (409 hue_taken), пока участников не больше 80 % оттенков.
func setMyHue(deps groupsDeps) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		id, _ := auth.FromContext(r.Context())
		groupID := r.PathValue("groupID")
		var hue *int16
		if r.Method != http.MethodDelete {
			var req struct {
				Hue *int16 `json:"hue"`
			}
			if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil || req.Hue == nil {
				writeErr(w, http.StatusBadRequest, "bad_json", "нужен hue 0…99")
				return
			}
			if *req.Hue < 0 || *req.Hue > 99 {
				writeErr(w, http.StatusBadRequest, "bad_hue", "hue — от 0 до 99")
				return
			}
			hue = req.Hue
		}
		switch err := deps.store.SetMemberHue(r.Context(), groupID, id.UserID, hue); {
		case errors.Is(err, store.ErrNotMember):
			writeErr(w, http.StatusNotFound, "group_not_found", "группа не найдена")
			return
		case errors.Is(err, store.ErrHueTaken):
			writeErr(w, http.StatusConflict, "hue_taken", "этот цвет уже у другого участника")
			return
		case err != nil:
			log.Printf("setMyHue: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.WriteHeader(http.StatusNoContent)
	}
}
