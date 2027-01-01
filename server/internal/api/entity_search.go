package api

import (
	"encoding/json"
	"errors"
	"log"
	"net/http"

	"tima/server/internal/auth"
	"tima/server/internal/ratelimit"
	"tima/server/internal/store"
)

// rlEntitySearch — поисков сущностей на устройство за окно: набор с паузой — один запрос, перебор каталога — нет.
const rlEntitySearch = 60

// RegisterEntitySearch — поиск сущностей (doc_mig/ПЛАН-(СЦ)-СОЦИУМА.md §1.22; заказчик 2026-12-09: «П1 а, П2 а, П3 а,
// П4 а»): кнопка поиска «Социума» — по имени, названию и описанию.
func RegisterEntitySearch(mux *http.ServeMux, st *store.Store, limiter func() *ratelimit.Limiter, requireDevice Middleware) {
	mux.HandleFunc("GET /api/v1/entities/search", requireDevice(searchEntities(st, limiter)))
}

// searchEntities — GET /entities/search?q=&kind= → {hits: [{kind, id, title, about, name, count}]}: до 20, лучшие
// первыми. Закрытые — только по точному имени, секретных нет вовсе (свои приложение находит у себя).
func searchEntities(st *store.Store, limiter func() *ratelimit.Limiter) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		me, _ := auth.FromContext(r.Context())
		if limiter != nil && !rateLimit(limiter(), w, r, "entitysearch:"+me.DeviceID, rlEntitySearch) {
			return
		}
		hits, err := store.SearchEntities(r.Context(), st, r.URL.Query().Get("q"), r.URL.Query().Get("kind"), store.MaxEntityHits, me.UserID)
		if errors.Is(err, store.ErrEntityQueryBad) {
			writeErr(w, http.StatusBadRequest, "bad_query", "запрос — от двух до 64 знаков")
			return
		}
		if err != nil {
			log.Printf("searchEntities: %v", err)
			writeErr(w, http.StatusInternalServerError, "internal", "ошибка хранилища")
			return
		}
		out := make([]map[string]any, 0, len(hits))
		for _, h := range hits {
			out = append(out, map[string]any{
				"kind": h.Kind, "id": h.ID, "title": h.Title, "about": h.About, "name": h.Name, "count": h.Count, "public": h.Public,
			})
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"hits": out})
	}
}
