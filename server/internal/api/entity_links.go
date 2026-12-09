package api

import (
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"

	"tima/server/internal/store"
)

// RegisterEntityLinks — коды ссылок на сущности (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §1.21; заказчик 2026-12-09: «5.1 а,
// 5.2 а, 5.4 а»). Ссылка — https://tim-a.ru/e/<код>: «Поделиться» берёт код здесь, приложение, открывая ссылку,
// спрашивает здесь же, что за ним. Сайт страниц (5.3) — позже, своим запросом без входа.
func RegisterEntityLinks(mux *http.ServeMux, st *store.Store, requireDevice Middleware) {
	mux.HandleFunc("POST /api/v1/links", requireDevice(entityLinkCode(st)))
	mux.HandleFunc("GET /api/v1/links/{code}", requireDevice(entityByLink(st)))
}

// entityLinkCode — POST /links {kind, id} → {code}: выданный раньше или новый. Код — только другое имя номера, его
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
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"code": code})
	}
}

// entityByLink — GET /links/{code} → {kind, entity_id}; кода нет или сущность удалена — 404.
func entityByLink(st *store.Store) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		code := r.PathValue("code")
		if !store.ValidLinkCode(code) {
			writeErr(w, http.StatusNotFound, "not_found", "не найдено")
			return
		}
		kind, id, err := store.EntityByLinkCode(r.Context(), st, code)
		if errors.Is(err, store.ErrEntityNotFound) {
			writeErr(w, http.StatusNotFound, "not_found", "не найдено")
			return
		}
		if err != nil {
			log.Printf("entityByLink: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"kind": kind, "entity_id": id})
	}
}
