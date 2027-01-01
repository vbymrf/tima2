package api

// Сторож одного правила доступа (ПЛАН-(ДС) ДС9, ADR-0054).
//
// Расхождения завелись так: каждый новый запрос сам решал, кому отдавать, и писал своё «подписан ли», «не секретный ли». Теперь
// это решает store/access.go (SightOf, WhoSees и выражения levelFor, insideOf, wallsOf, communitiesOf). Тест считает, сколько раз
// каждый файл читает таблицы состава, ролей, запретов и приглашений сам: число только уменьшается.

import (
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"testing"
)

// accessReads — кто и зачем читает таблицы состава мимо правила. Стало меньше — число снижает тот же коммит.
var accessReads = map[string]struct {
	reads int
	why   string
}{
	"access.go":              {18, "само правило"},
	"channel_moderation.go":  {3, "кто удаляет и правит запись канала — право команды, а не просмотра; список модераторов"},
	"channel_signals.go":     {3, "какие каналы слушает устройство и с какой записи считать непрочитанное"},
	"channels.go":            {6, "«мои каналы», каталог без своих, список подписчиков, записи, открытые поимённо"},
	"communities.go":         {8, "числа людей у сущностей папки, админы, «Подписаться» приложений до 331"},
	"community_folder.go":    {6, "люди сообщества: список, число, вход во все сущности"},
	"entity_counts.go":       {2, "сколько людей в сущности"},
	"entity_invites.go":      {2, "сами приглашения"},
	"entity_search.go":       {2, "сколько людей в найденном"},
	"feed_grants.go":         {2, "сами поимённые разрешения записи"},
	"group_addressed.go":     {2, "лента ответов: упоминания из групп, где я есть"},
	"group_card_audience.go": {2, "кому открыта карточка личной группы — сам список"},
	"group_keys.go":          {5, "кому завёрнут ключ группы — устройства участников"},
	"group_level_grants.go":  {2, "сами разрешения круга"},
	"group_messages.go":      {2, "писать в группу: участник, не запрещён; устройства участников"},
	"groups.go":              {7, "состав группы и роль — основа управления"},
	"identity_cancel.go":     {1, "передача участия при отказе от личности"},
	"showcase.go":            {3, "кто правит «Описание» — право команды"},
	"social_round.go":        {9, "ранг в сущности, команда, баны"},
	"states.go":              {1, "с какого сообщения считать непрочитанное в группе"},
	"user_feeds.go":          {5, "друзья Стены, событие «вступил» и число людей в карточке"},
	"walls.go":               {11, "подписчики и запреты Стены — сам список"},
}

func TestAccessInOnePlace(t *testing.T) {
	reads := regexp.MustCompile(`(DELETE\s+)?(?:FROM|JOIN)\s+(?:memberships|channel_subscriptions|community_subscriptions|community_admins|` +
		`channel_moderators|entity_bans|entity_invites|group_card_audience|group_level_grants|wall_followers|wall_bans|feed_level_grants)\b`)
	count := func(path string) int {
		raw, err := os.ReadFile(path)
		if err != nil {
			t.Fatal(err)
		}
		n := 0
		for _, m := range reads.FindAllSubmatch(raw, -1) {
			if len(m[1]) == 0 {
				n++
			}
		}
		return n
	}
	seen := 0
	for _, dir := range []string{"../store", ".", "../worker", "../calls"} {
		files, err := filepath.Glob(dir + "/*.go")
		if err != nil {
			t.Fatal(err)
		}
		for _, f := range files {
			if strings.HasSuffix(f, "_test.go") {
				continue
			}
			name, n := filepath.Base(f), count(f)
			allowed := accessReads[name]
			if dir != "../store" {
				allowed.reads = 0
			} else if allowed.reads > 0 {
				seen++
			}
			switch {
			case n > allowed.reads:
				t.Errorf("%s читает таблицы состава %d раз, можно %d. «Кому открыто» и «кому слать» решает store/access.go: "+
					"спросите SightOf или WhoSees, а в большом запросе — levelFor, insideOf, wallsOf, communitiesOf", f, n, allowed.reads)
			case n < allowed.reads:
				t.Errorf("%s читает таблицы состава %d раз, записано %d — снизьте число: оно только уменьшается", f, n, allowed.reads)
			}
		}
	}
	if seen != len(accessReads) {
		t.Errorf("файлов в списке %d, на диске %d — уберите исчезнувшие", len(accessReads), seen)
	}
}
