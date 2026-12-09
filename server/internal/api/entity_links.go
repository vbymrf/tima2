package api

import (
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"

	"tima/server/internal/auth"
	"tima/server/internal/store"
)

// RegisterEntityLinks — коды ссылок на сущности (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §1.21; заказчик 2026-12-09: «5.1 а,
// 5.2 а, 5.4 а»). Ссылка — https://tim-a.ru/e/<код>: «Поделиться» берёт код здесь, приложение, открывая ссылку,
// спрашивает здесь же, что за ним. Сайт страниц (5.3) — позже, своим запросом без входа.
func RegisterEntityLinks(mux *http.ServeMux, st *store.Store, requireDevice Middleware) {
	mux.HandleFunc("POST /api/v1/links", requireDevice(entityLinkCode(st)))
	// Имя для ссылки (0098): владелец, один раз — при создании. GET ниже понимает и имя.
	mux.HandleFunc("PUT /api/v1/links/name", requireDevice(setEntityName(st)))
	mux.HandleFunc("GET /api/v1/links/{code}", requireDevice(entityByLink(st)))
}

// entityLinkCode — POST /links {kind, id} → {code, name?}: код выданный раньше или новый; name — если имя задано
// (поле добавлено 2026-12-09, «Поделиться» берёт имя, а без него код). Код — только другое имя номера, его
// получает любой, кто знает номер; что показать по ссылке, решает тот, кто её открывает.
func entityLinkCode(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		var req struct {
			Kind string `json:"kind"`
			ID   string `json:"id"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil ||
			(req.Kind != "group" && req.Kind != "channel" && req.Kind != "community") || req.ID == "" {
			writeErr(w, http.StatusBadRequest, "bad_json", "нужны kind (group|channel|community) и id")
			return
		}
		code, err := store.EntityLinkCode(r.Context(), st, req.Kind, req.ID)
		if errors.Is(err, store.ErrEntityNotFound) {
			writeErr(w, http.StatusNotFound, "not_found", "не найдено")
			return
		}
		if err != nil {
			log.Printf("entityLinkCode: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := map[string]any{"code": code}
		if name, has, err := store.EntityName(r.Context(), st, req.Kind, req.ID); err != nil {
			log.Printf("entityLinkCode: имя: %v", err)
		} else if has {
			out["name"] = name
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(out)
	}
}

// setEntityName — PUT /links/name {kind, id, name}: имя для ссылки. Только владелец, один раз. 400 name_bad — не те
// знаки или длина; 409 name_taken — занято; 409 name_locked — у сущности имя уже есть.
func setEntityName(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		me, _ := auth.FromContext(r.Context())
		var req struct {
			Kind string `json:"kind"`
			ID   string `json:"id"`
			Name string `json:"name"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 4<<10)).Decode(&req); err != nil ||
			(req.Kind != "group" && req.Kind != "channel" && req.Kind != "community") || req.ID == "" {
			writeErr(w, http.StatusBadRequest, "bad_json", "нужны kind (group|channel|community), id и name")
			return
		}
		if !store.ValidEntityName(req.Name) {
			writeErr(w, http.StatusBadRequest, "name_bad", "имя: 15–32 знака, латиница, цифры, подчёркивание")
			return
		}
		owner, err := entityOwner(r.Context(), st, req.Kind, req.ID)
		if err != nil || owner != me.UserID {
			writeErr(w, http.StatusForbidden, "forbidden", "имя задаёт владелец")
			return
		}
		switch err := store.SetEntityName(r.Context(), st, req.Kind, req.ID, req.Name); {
		case err == nil:
			w.Header().Set("Content-Type", "application/json")
			_ = json.NewEncoder(w).Encode(map[string]any{"name": req.Name})
		case errors.Is(err, store.ErrEntityNotFound):
			writeErr(w, http.StatusNotFound, "not_found", "не найдено")
		case errors.Is(err, store.ErrEntityNameTaken):
			writeErr(w, http.StatusConflict, "name_taken", "имя занято")
		case errors.Is(err, store.ErrEntityNameLocked):
			writeErr(w, http.StatusConflict, "name_locked", "имя уже задано")
		case errors.Is(err, store.ErrEntityNameBad):
			writeErr(w, http.StatusBadRequest, "name_bad", "имя: 15–32 знака, латиница, цифры, подчёркивание")
		default:
			log.Printf("setEntityName: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
		}
	}
}

// entityByLink — GET /links/{key} → {kind, entity_id, title, public, secret}: key — код или имя (2026-12-09); title,
// public, secret — для кнопки ссылки «вид + название» (поля добавлены тем же днём, у секретной названия нет). Нет такого, не тот вид или
// сущность удалена — 404. Свободно ли имя, приложение узнаёт этим же запросом: 404 — свободно.
func entityByLink(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		kind, id, err := store.EntityByLinkKey(r.Context(), st, r.PathValue("code"))
		if errors.Is(err, store.ErrEntityNotFound) {
			writeErr(w, http.StatusNotFound, "not_found", "не найдено")
			return
		}
		if err != nil {
			log.Printf("entityByLink: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := map[string]any{"kind": kind, "entity_id": id}
		if title, public, secret, err := store.EntityLinkInfo(r.Context(), st, kind, id); err == nil {
			out["title"], out["public"], out["secret"] = title, public, secret
		} else {
			log.Printf("entityByLink: сведения: %v", err)
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(out)
	}
}
