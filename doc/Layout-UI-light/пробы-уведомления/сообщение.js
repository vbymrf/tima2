// Сообщение внутри приложения (ПЛАН-(ВУ), заказчик 2026-12-17).
// Живой телефон, неподвижные примеры и ПК рисуют одни и те же функции: пример не разойдётся с тем, что нажимается.
// Правила — в NoticeBox, без экрана: те же, что в плане §3, по ним пишется код и тесты клиента.

const WHO = {
  petr: { name: "Пётр Громов", ini: "ПГ", face: "ф-п", photo: true },
  olya: { name: "Оля Мерц", ini: "ОМ", face: "ф-о", photo: true },
  mama: { name: "Мама", ini: "М", face: "ф-м", photo: false },
  anya: { name: "Аня Ветрова", ini: "АВ", face: "ф-а", photo: true },
};
const MISSED = `<span class="проп">📞<u>↙</u></span>`;
const SIGNS = {
  1: { personal: "📞", missed: MISSED, reply: "💬", group: "👥" },
  2: { personal: "✉️", missed: "📞", reply: "💬", group: "👥" },
};
const TEXTS = {
  petr: ["Встречаемся в семь у входа, билеты у меня. Если опоздаешь — звони, выйду встретить.", "Взял ещё один билет, для Ани", "Ты где?"],
  mama: ["Купи хлеба по дороге, и молока, если будет свежее", "И позвони, как доедешь"],
  olya: ["Рассада готова, забирай в субботу", "Только до обеда, потом уеду"],
};

// ── Правила ─────────────────────────────────────────────────────────────────
const FRESH = 2000, BAN = 10000, SPIN = 5000;
const personal = m => m.kind === "personal" || m.kind === "missed";
/** Видно ли сообщение и без нас: свой чат, «Телефон» для личных и звонков, «Общение» для ответов. */
const visibleAt = (m, place) => (place === "phone" && personal(m)) || (place === "talk" && !personal(m)) || (m.kind === "personal" && place === "chat:" + m.who);
const chatOf = m => (personal(m) ? "chat:" + m.who : m.kind + ":" + m.place);

class NoticeBox {
  constructor(clock, cfg) {
    Object.assign(this, { clock, cfg, shown: [], waiting: [], open: false, active: true, busy: false, banUntil: 0, spinUntil: 0, mutedAll: false, muted: new Set() });
  }
  banned() { return this.clock() < this.banUntil; }
  spinning() { return this.clock() < this.spinUntil; }
  /** Пришло. Возвращает, что с ним сделали: слово для журнала. */
  arrive(m, place) {
    if (!this.active) return "окно не на экране — не показываем";
    if (m.kind === "reply" && !this.cfg.replies) return "ответы выключены в настройках";
    if (m.kind === "group" && !this.cfg.groups) return "группы выключены в настройках";
    if (visibleAt(m, place)) return "видно и так — не показываем";
    if (this.mutedAll) return "закрыли — не показываем до следующего открытия приложения";
    if (this.muted.has(chatOf(m))) return "закрыли — этот чат не показываем";
    if (this.busy || this.banned()) { this.waiting.push(m); return this.busy ? "экран занят — ждёт" : "после закрытия — ждёт конца 10 секунд"; }
    this.show([m]);
    return "показано, всего " + this.shown.length;
  }
  show(list) {
    const at = this.clock();
    list.forEach(m => this.shown.push(Object.assign({}, m, { shownAt: at })));
    if (list.length) this.spinUntil = at + SPIN;
  }
  /** Время идёт: кончился запрет или освободился экран — показать то, что ждало. */
  tick() {
    if (!this.waiting.length || this.busy || this.banned()) return 0;
    const n = this.waiting.length;
    this.show(this.waiting.splice(0));
    return n;
  }
  /**
   * Переход: показанное больше 2 секунд назад гаснет, свежее и ещё не показанное — с нами. Исключение (заказчик 2026-12-17) — переход
   * по самому уведомлению и «назад» оттуда (stay): список остаётся, уходит только открытое.
   */
  move(place, stay) {
    const at = this.clock(), keep = this.shown.filter(m => stay || at - m.shownAt < FRESH), gone = this.shown.length - keep.length;
    this.shown = keep.filter(m => !visibleAt(m, place));
    this.waiting = this.waiting.filter(m => !visibleAt(m, place));
    this.open = false;
    return gone;
  }
  /** Крестик или смахнули. */
  close() {
    if (this.cfg.after === "chat") this.shown.forEach(m => this.muted.add(chatOf(m)));
    if (this.cfg.after === "app") this.mutedAll = true;
    this.shown = []; this.open = false; this.banUntil = this.clock() + BAN;
  }
  /** Окно ушло с экрана: копить нечего. Вернулось — запреты сняты. */
  leave() { Object.assign(this, { active: false, shown: [], waiting: [], open: false, banUntil: 0 }); }
  enter() { this.active = true; this.mutedAll = false; this.muted.clear(); }
}

// ── Части ───────────────────────────────────────────────────────────────────
const title = m => WHO[m.who].name + (m.place ? " · " + m.place : "");
const textOf = m => (m.kind === "missed" ? `<span class="крас">Пропущенный звонок</span>` : m.text);
const clockText = at => new Date(at).toLocaleTimeString("ru", { hour: "2-digit", minute: "2-digit" });
const sign = (s, m) => SIGNS[s.sign][m.kind];
const CROSS = `<button class="крест" data-act="close" aria-label="Закрыть уведомление">✕</button>`;

/** Один человек — его фото (и число со второго); разные — знак последнего и сколько всего. */
function emblem(s) {
  const list = s.shown, last = list[list.length - 1], w = WHO[last.who], n = list.length;
  const same = w.photo && list.every(m => m.who === last.who);
  const inside = same ? `<span class="фото ${w.face}">${w.ini}</span>` : `<span class="зн">${sign(s, last)}</span><span class="чс">${n}</span>`;
  return `<button class="эмб${same ? " один" : ""}${s.spin === false ? "" : " крутит"}" data-act="unfold" aria-label="Новых: ${n}. ${s.open ? "Свернуть" : "Показать все"}">
    <span class="нутро">${inside}</span>${same && n > 1 ? `<span class="уг">${n}</span>` : ""}</button>`;
}
function words(s, m) {
  const label = s.open ? `<span class="ярл">${sign(s, m)}</span>` : "", text = s.text === "name" ? "" : textOf(m);
  const inside = s.lines === 2
    ? `<span class="кто">${label}${title(m)}</span>${text ? `<span class="что">${text}</span>` : ""}`
    : `<span class="одна">${label}<b>${title(m)}${text ? "." : ""}</b> ${text}</span>`;
  return `<button class="слова" data-act="go">${inside}</button>`;
}
function rows(s, skipLast) {
  const all = s.shown.map((m, i) => ({ m, i })), list = (skipLast ? all.slice(0, -1) : all).reverse();
  const one = ({ m, i }, k) => `<div class="стр-н"><button class="стр-к" data-act="row" data-i="${i}">
    <span class="ф ${WHO[m.who].face}">${WHO[m.who].ini}</span>
    <span class="т"><span class="кто-н"><span class="ярл">${sign(s, m)}</span>${title(m)}</span>${s.text === "name" ? "" : `<span class="что-н">${textOf(m)}</span>`}</span>
    <span class="час">${clockText(m.at)}</span></button>${!skipLast && k === 0 ? CROSS : ""}</div>`;
  return `<div class="список-н">${list.map(one).join("")}</div>`;
}
/** Карточка под шапкой подокна; раскрыта — под последним все остальные, крестик один — верхний. */
function card(s, where) {
  if (!s.shown.length) return "";
  return `<div class="накл ${where || ""}${s.open ? " раскрыт" : ""}${s.lines === 1 ? " тонк" : ""}">
    <div class="обл">${emblem(s)}${words(s, s.shown[s.shown.length - 1])}${CROSS}</div>${s.open ? rows(s, true) : ""}</div>`;
}
const fromHeader = s => (s.shown.length && s.open ? `<div class="накл из-шапки">${rows(s, false)}</div>` : "");

// ── Телефон ─────────────────────────────────────────────────────────────────
const WINDOWS = [["phone", "📞", "Телефон"], ["social", "📰", "Социум"], ["talk", "💬", "Общение"], ["page", "👤", "Страница"]];
const TABS = { phone: ["Чаты", "Контакты", "Звонки"], social: ["Каталог", "Общая", "Друзья"], talk: ["Ответы", "Отметки"], page: ["Лента"] };
const row = (face, ini, name, about, to) =>
  `<button class="с-к"${to ? ` data-go="${to}"` : ""}><span class="ф ${face}">${ini}</span><span class="т"><span class="кто-н">${name}</span><span class="что-н">${about}</span></span></button>`;
const bubble = (t, mine, who) => `<div class="реплика${mine ? " моя" : ""}"><div class="пузырь">` +
  (mine ? "" : `<span class="ава">${WHO[who].ini}</span><span class="автор">${WHO[who].name}</span>`) + `${t}<div class="низ-пузыря">14:0${t.length % 10}</div></div></div>`;
const CHATS = {
  olya: [["Привет! Рассада как?", 1], ["Стоит на окне, крепкая", 0], ["Помидоры тоже?", 1], ["И помидоры, и перец. Приезжай смотреть", 0]],
  petr: [["Идём в субботу?", 0], ["Идём. Во сколько?", 1]],
  mama: [["Как доехал?", 0], ["Хорошо, уже дома", 1]],
  anya: [["Привет", 0]],
};
const LISTS = {
  phone: s => row("ф-о", "ОМ", "Оля Мерц", s.seen.olya || "До субботы!", "chat:olya") + row("ф-п", "ПГ", "Пётр Громов", s.seen.petr || "Ок", "chat:petr") +
    row("ф-м", "М", "Мама", s.seen.mama || "Целую", "chat:mama"),
  social: () => row("ф-м", "НР", "📢 Новости района", "Перекрытие Садовой с понедельника", "channel") + row("ф-м", "СР", "👥 Садоводы района", "Оля: рассада томатов готова") +
    row("ф-м", "АВ", "📢 Афиша выходных", "Концерт в парке, суббота"),
  talk: () => row("ф-м", "НР", "💬 Новости района", "Ответ на ваш комментарий") + row("ф-м", "СР", "👥 Садоводы района", "Ответ вам"),
  page: () => `<div class="зап" style="padding-top:14px">Моя лента</div>`,
};
const POSTS = [["12:40", "С понедельника перекроют Садовую от рынка до школы. Автобусы 4 и 11 пойдут по Лесной."],
  ["13:15", "На Лесной временно запретят стоянку по чётной стороне — с восьми утра до восьми вечера."],
  ["14:02", "Схему объезда повесили на остановках и на сайте района. Вопросы — в комментариях, отвечаем до вечера."]]
  .map(([t, text]) => `<div class="черта">сегодня, ${t}</div><div class="зап">${text}</div>`).join("");

function mainWindow(s) {
  const tabs = TABS[s.place].map((t, i) => `<span class="таб${i ? "" : " тек"}">${t}</span>`).join("");
  const bottom = WINDOWS.map(([k, icon, n]) =>
    `<button class="${k === s.place ? "тек" : ""}" data-go="${k}" data-tab="1"><span>${icon}</span>${n}${s.unread[k] ? `<em>${s.unread[k]}</em>` : ""}</button>`).join("");
  return `<div class="зона-1">${s.shown.length ? emblem(s) : `<span class="лого">Т</span>`}<span class="имя-окна тянуть">${WINDOWS.find(w => w[0] === s.place)[2]}</span>
      <span class="икона">🔍</span><span class="икона">⚙</span></div>
    <div class="тело">${fromHeader(s)}<div class="табы">${tabs}</div><div class="прокр">${LISTS[s.place](s)}</div></div><div class="низ-ок">${bottom}</div>`;
}
const BACK = `<button class="икона" data-act="back" aria-label="Назад">‹</button>`;
const channel = s => `<div class="зона-1 подокно">${BACK}<span class="ава мал">НР</span>
    <div class="тянуть"><div class="имя обрез" style="font-size:13px">Новости района</div><div class="трет">публичный канал</div></div><span class="икона">⋮</span></div>
  <div class="закр"><span><b>Закреплено</b>Телефоны аварийных служб</span></div>
  <div class="тело">${card(s)}<div class="прокр">${POSTS}</div></div><div class="дом-полоса"></div>`;
function chat(s) {
  const id = s.place.slice(5), w = WHO[id];
  return `<div class="зона-1 подокно">${BACK}<span class="ава мал ${w.face}" style="color:#fff">${w.ini}</span>
      <div class="тянуть"><div class="имя обрез" style="font-size:13px">${w.name}</div><div class="трет">в сети</div></div><span class="икона">📞</span><span class="икона">⋮</span></div>
    ${id === "olya" ? `<div class="закр"><span><b>Закреплено</b>Адрес дачи: Лесная, 14</span></div>` : ""}
    <div class="тело">${card(s)}<div class="прокр"><div class="поток" style="padding-top:26px">${CHATS[id].map(([t, mine]) => bubble(t, mine, id)).join("")}${(s.chat[id] || []).map(t => bubble(t, 0, id)).join("")}</div></div></div>
    <div class="зона-4"><span class="ввод">Сообщение</span><span class="икона жив">↑</span></div><div class="дом-полоса"></div>`;
}
function phone(s) {
  const inside = s.place === "channel" ? channel(s) : s.place.startsWith("chat:") ? chat(s) : mainWindow(s);
  return `<div class="окно${s.theme === "dark" ? " ночь" : ""}"><div class="статус"><span>14:05</span><span></span></div>${inside}</div>`;
}

// ── Живой макет ─────────────────────────────────────────────────────────────
const cfg = { lines: 2, text: "all", replies: 1, groups: 1, after: "ten", sign: 2, theme: "light" };
const notice = new NoticeBox(() => Date.now(), cfg);
const live = { place: "social", stack: [], unread: { social: 2 }, seen: {}, chat: {} };
const box = document.getElementById("live"), log = document.getElementById("log"), clockLine = document.getElementById("ban");
const NAMES = { phone: "окно «Телефон»", social: "окно «Социум»", talk: "окно «Общение»", page: "окно «Страница»", channel: "канал «Новости района»" };
const placeName = p => NAMES[p] || "чат «" + WHO[p.slice(5)].name + "»";
const plus = k => { live.unread[k] = (live.unread[k] || 0) + 1; };
function note(text) { const d = document.createElement("div"); d.textContent = text; log.prepend(d); }
function draw() {
  box.innerHTML = notice.active ? phone(Object.assign({}, live, cfg, { shown: notice.shown, open: notice.open, spin: notice.spinning() }))
    : `<div class="окно"><div class="нет-окна">Приложение свёрнуто.<br>Сообщения идут в шторку, как сейчас.</div></div>`;
  if (notice.busy && notice.active) box.firstElementChild.insertAdjacentHTML("beforeend", `<div class="занят">фото на весь экран<br>(или звонок, запись голосового)</div>`);
}
const turn = {};
function receive(key) {
  const at = Date.now(), n = turn[key] = (turn[key] || 0) + 1;
  if (key === "post") { plus("social"); note("Запись в канале: адресована не вам — не показываем никогда"); return draw(); }
  const m = key === "missed" ? { who: "petr", kind: "missed", at } : key === "voice" ? { who: "petr", kind: "personal", text: "Голосовое, 0:12", at }
    : key === "reply" ? { who: "anya", kind: "reply", place: "Новости района", text: "Согласна, перекроют надолго", at }
    : key === "group" ? { who: "olya", kind: "group", place: "Садоводы района", text: "Да, томаты тоже есть", at }
    : { who: key, kind: "personal", text: TEXTS[key][(n - 1) % TEXTS[key].length], at };
  if (m.kind === "personal") { (live.chat[m.who] = live.chat[m.who] || []).push(m.text); live.seen[m.who] = m.text; }
  if (!(m.kind === "personal" && live.place === "chat:" + m.who)) plus(personal(m) ? "phone" : "talk");
  note(`${title(m)}: ${notice.arrive(m, live.place)}`);
  draw();
}
let trips = [];
function move(to, why, how) {
  const back = how === "back" && trips[trips.length - 1] === live.place;
  trips = how === "entry" ? trips.concat(to) : back ? trips.slice(0, -1) : [];
  const gone = notice.move(to, how === "entry" || back);
  live.place = to;
  if (to === "phone" || to.startsWith("chat:")) live.unread.phone = 0;
  if (to === "talk") live.unread.talk = 0;
  note(why + ": " + placeName(to) + (gone ? `; погасло — ${gone}` : "") + (notice.shown.length ? `; переехало с нами — ${notice.shown.length}` : ""));
  draw();
}
function enter(to, why, how) { if (to !== live.place) { live.stack.push(live.place); move(to, why, how); } }
const target = m => (m.kind === "personal" ? "chat:" + m.who : m.kind === "missed" ? "phone" : m.kind === "reply" ? "channel" : "talk");
function shut(how) {
  notice.close();
  note(how + ": закрыто; новые — " + { ten: "через 10 секунд", chat: "через 10 секунд, из закрытых чатов — нет", app: "после следующего открытия приложения" }[cfg.after]);
  draw();
}
let dragged = false;
box.addEventListener("click", e => {
  if (dragged) { dragged = false; return; }
  const act = e.target.closest("[data-act]"), go = e.target.closest("[data-go]");
  if (act) {
    const a = act.dataset.act, list = notice.shown;
    if (a === "unfold") { notice.open = !notice.open; note(notice.open ? "Эмблема: раскрыто, не больше половины экрана" : "Эмблема: свёрнуто"); return draw(); }
    if (a === "close") return shut("Крестик");
    if (a === "go" || a === "row") {
      const m = a === "go" ? list[list.length - 1] : list[+act.dataset.i];
      notice.shown = list.filter(x => x !== m);
      return enter(target(m), a === "go" ? "Нажатие на текст" : "Нажатие на строку", "entry");
    }
    if (a === "back") return move(live.stack.pop() || "social", "«Назад», откуда ушли", "back");
  }
  if (go && go.dataset.tab) { if (go.dataset.go !== live.place) { live.stack = []; move(go.dataset.go, "Переход"); } return; }
  if (go) enter(go.dataset.go, "Переход");
});
// Смахнуть в любую сторону; в раскрытом списке вверх и вниз — прокрутка, закрывают вправо, влево и верхняя строка.
let from = null;
box.addEventListener("pointerdown", e => { const c = e.target.closest(".накл"); dragged = false; from = c && { x: e.clientX, y: e.clientY, list: !!e.target.closest(".список-н") }; });
window.addEventListener("pointerup", e => {
  if (!from) return;
  const dx = Math.abs(e.clientX - from.x), dy = Math.abs(e.clientY - from.y), far = from.list ? dx > 40 && dx > dy : Math.max(dx, dy) > 30;
  from = null;
  if (far && notice.shown.length) { dragged = true; setTimeout(() => { dragged = false; }, 0); shut("Смахнули"); }
});
document.querySelectorAll("[data-in]").forEach(b => b.addEventListener("click", () => receive(b.dataset.in)));
function marks() {
  document.querySelectorAll("[data-set]").forEach(g => g.querySelectorAll("button").forEach(b => b.classList.toggle("тек", String(cfg[g.dataset.set]) === b.dataset.v)));
  document.querySelector('[data-env="busy"]').classList.toggle("тек", notice.busy);
  document.querySelector('[data-env="away"]').classList.toggle("тек", !notice.active);
}
document.querySelectorAll("[data-set] button").forEach(b => b.addEventListener("click", () => {
  const v = b.dataset.v;
  cfg[b.parentElement.dataset.set] = /^\d+$/.test(v) ? +v : v;
  marks(); draw();
}));
document.querySelectorAll("[data-env]").forEach(b => b.addEventListener("click", () => {
  if (b.dataset.env === "busy") { notice.busy = !notice.busy; note(notice.busy ? "Экран занят: новые копятся" : "Экран освободился"); }
  else if (notice.active) { notice.leave(); note("Приложение свёрнуто: показанное погасло, новые идут в шторку"); }
  else { notice.enter(); note("Приложение открыто: пришедшее без него не показываем, запреты сняты"); }
  marks(); draw();
}));
let spun = false;
setInterval(() => {
  const n = notice.tick(), left = Math.ceil((notice.banUntil - Date.now()) / 1000);
  if (n) { note(`Показано то, что ждало: ${n}`); draw(); }
  if (spun && !notice.spinning()) draw();
  spun = notice.spinning();
  clockLine.textContent = left > 0 && notice.active ? `Закрыто: новые ждут ещё ${left} с` + (notice.waiting.length ? `, ждёт ${notice.waiting.length}` : "") : "";
}, 250);

// ── Неподвижные примеры ─────────────────────────────────────────────────────
const noon = new Date(); noon.setHours(14, 5, 0, 0);
const ago = n => noon.getTime() - n * 60000;
const M = {
  anya: { who: "anya", kind: "personal", text: "Фото", at: ago(4) },
  olya: { who: "olya", kind: "personal", text: TEXTS.olya[0], at: ago(3) },
  mama: { who: "mama", kind: "personal", text: TEXTS.mama[0], at: ago(2) },
  petr: { who: "petr", kind: "personal", text: TEXTS.petr[0], at: ago(1) },
  petr2: { who: "petr", kind: "personal", text: TEXTS.petr[1], at: ago(0) },
  missed: { who: "mama", kind: "missed", at: ago(1) },
  reply: { who: "anya", kind: "reply", place: "Новости района", text: "Согласна, перекроют надолго", at: ago(2) },
  group: { who: "olya", kind: "group", place: "Садоводы района", text: "Да, томаты тоже есть", at: ago(0) },
};
const state = o => Object.assign({ shown: [], open: false, text: "all", lines: 2, sign: 2, theme: "light", unread: { social: 2, phone: 3 }, seen: {}, chat: {} }, o);
const mixed = [M.anya, M.olya, M.reply, M.mama, M.missed, M.petr, M.petr2];
const put = (id, html) => { document.getElementById(id).innerHTML = html; };
const shot = (s, caption, text) => `<div class="тел">${phone(state(s))}<div class="подпись">${caption}</div><div class="замечание">${text}</div></div>`;
put("states",
  shot({ place: "chat:olya", shown: [M.petr] }, "2а · чат с Олей, пишет Пётр", "Под закреплённым, поверх ленты: лента не сдвигается. Один человек с фото — в рамке фото.") +
  shot({ place: "channel", shown: mixed, open: true }, "2б · канал, раскрыто", "Нажали на эмблему. Ярлычок вида — перед именем, в тексте только само сообщение. Крестик один, у верхней строки. Не больше половины экрана.") +
  shot({ place: "social", shown: [M.olya, M.mama, M.petr] }, "2в · окно «Социум»", "Эмблема на месте логотипа: ярлычок последнего и сколько всего. Текста в основном окне нет.") +
  shot({ place: "social", shown: mixed, open: true }, "2г · «Социум», раскрыто", "Из-под шапки, те же строки. Повторное нажатие на эмблему сворачивает — так везде.") +
  shot({ place: "chat:olya", shown: [M.mama, M.petr], theme: "dark" }, "2д · тёмная тема", "Карточка тёмная, чуть светлее фона, с рамкой: на чёрном тень не видна.") +
  shot({ place: "channel", shown: mixed, open: true, theme: "dark" }, "2е · тёмная тема, раскрыто", "Те же строки и границы."));

const FEED = `<div class="под">С понедельника перекроют Садовую от рынка до школы. Автобусы 4 и 11 пойдут по Лесной.<br>Схему объезда повесили на остановках.</div>`;
const piece = (s, low) => `<div class="кусок лента${low ? " низкий" : ""}">${FEED}${card(state(s))}</div>`;
const cell = (h, body, text, rec) => `<div class="ячейка"><h3 class="${rec ? "рек" : ""}">${h}</h3>${body}<p>${text}</p></div>`;
put("forms",
  cell("Один человек", piece({ shown: [M.petr] }) + piece({ shown: [M.petr, M.petr2] }), "Одно сообщение — фото. Два подряд от него же — фото и число.") +
  cell("Разные люди и виды", piece({ shown: [M.olya, M.petr] }) + piece({ shown: [M.mama, M.petr, M.reply] }), "Ярлычок — вида последнего, число — всего. Снизу: два личных и ответ, последним пришёл ответ.") +
  cell("Одна строка и «только имя»", piece({ shown: [M.olya, M.petr], lines: 1 }, true) + piece({ shown: [M.petr], lines: 1, text: "name" }, true), "Настройки «Строк» и «Что видно». Карточка ниже: 40 точек вместо 54."));

const kinds = [["personal", "личное сообщение"], ["missed", "пропущенный звонок"], ["reply", "ответ на комментарий, ответ сущности"], ["group", "ответ или упоминание в группе"]];
const legend = n => kinds.map(([k, t]) => `<div class="лег"><span>${SIGNS[n][k]}</span>${t}</div>`).join("");
const noPhoto = k => Object.assign({}, M.mama, { kind: k });
put("signs",
  cell("Я1 — личное трубкой", legend(1) + piece({ shown: [noPhoto("personal")], sign: 1 }, true) + piece({ shown: [noPhoto("missed")], sign: 1 }, true),
    "Как было: знак окна «Телефон». Сообщение и звонок различает только маленькая стрелка — при 12 точках её почти не видно.") +
  cell("Я2 — личное конвертом", legend(2) + piece({ shown: [noPhoto("personal")], sign: 2 }, true) + piece({ shown: [noPhoto("missed")], sign: 2 }, true),
    "Трубка остаётся звонку, у сообщения свой знак. Во всех примерах ниже и выше — Я2.", true));

// ── ПК ──────────────────────────────────────────────────────────────────────
function desktop(v, open, dark) {
  const s = state({ shown: mixed, open });
  const rail = WINDOWS.map(([k, icon, n]) => `<span class="окно-рейки${k === "social" ? " тек" : ""}">${icon}<span class="подпись-рейки">${n}</span>${s.unread[k] ? `<span class="счёт">${s.unread[k]}</span>` : ""}</span>`).join("");
  return `<div class="пк-рамка"><div class="окно пк${dark ? " ночь" : ""}"><div class="стан">
    <div class="рейка"><div class="шапка-рейки">${v === 3 ? emblem(s) : `<span class="лого">Т</span>`}<span class="имя-приложения">TIMa</span></div>${rail}</div>
    <div class="колонка-списка"><div class="зона-1"><span class="имя-окна тянуть">Социум</span><span class="икона">🔍</span><span class="икона">⚙</span></div>
      <div class="табы"><span class="таб тек">Каталог</span><span class="таб">Общая</span><span class="таб">Друзья</span></div><div class="прокр">${LISTS.social(s)}</div>${v === 2 ? card(s, "пк2") : ""}</div>
    <div class="главная" style="position:relative"><div class="зона-1 подокно"><span class="ава мал">НР</span><div class="тянуть"><div class="имя">Новости района</div><div class="трет">публичный канал</div></div><span class="икона">⋮</span></div>
      ${v === 1 ? card(s, "пк1") : v === 3 ? card(s, "пк3") : ""}<div class="прокр"><div class="в-центре">${POSTS}${POSTS}</div></div></div>
  </div></div></div>`;
}
const wide = (h, rec, body, text) => `<div class="широкая"><h3 class="${rec ? "рек" : ""}">${h}</h3>${body}<p>${text}</p></div>`;
put("pc",
  wide("ПК1 — карточка справа сверху", false, `<div class="пара">${desktop(1, false)}${desktop(1, true)}</div>`,
    "Под шапкой правой колонки, 360 точек, с текстом и во всех окнах: места хватает, логотип не трогаем. Список слева и строка ввода открыты; из ленты закрыт правый край верхних строк. Подсказка Windows — справа снизу, друг друга не закрывают. Раскрывается вниз до половины окна.") +
  wide("ПК2 — внизу колонки списка", false, desktop(2, false), "Рядом со списком чатов, переписку не трогает совсем. Но закрывает низ списка и кнопки внизу колонки, и глаз туда смотрит реже.") +
  wide("ПК3 — как на телефоне", true, desktop(3, false), "Эмблема на месте логотипа и карточка во всю правую колонку. В приложении логотип стоит в шапке колонки списка, а не на рейке, — эмблема там же."));

// ── Настройки ───────────────────────────────────────────────────────────────
const opt = (n, o, z, cls) => `<div class="наст${cls === "new" ? " новое" : ""}"><span class="т"><span class="н">${n}</span><span class="о">${o}</span></span><span class="з${z === "Нет" || z === "Выключен" || z === "Выключено" ? " нет" : ""}">${z}</span></div>`;
put("setts", `<div class="тел"><div class="окно высокое"><div class="статус"><span>14:05</span><span></span></div>
  <div class="зона-1 подокно"><span class="икона">‹</span><div class="тянуть"><div class="имя" style="font-size:13px">Уведомления</div><div class="трет">Настройки</div></div></div>
  <div class="прокр"><div class="загол-с">Звуки</div>${opt("Мелодия звонка", "Общая", "Системная")}${opt("Звук уведомления", "Новое сообщение и пропущенный звонок", "Системный")}
  <div class="загол-с">Режимы</div>${opt("Не беспокоить, в часы:", "Что глушить: звонки, сообщения", "Выключено")}${opt("Экономичный режим", "Реже проверять связь — меньше расход", "Выключен")}
  <div class="загол-с">Показывать уведомления</div>${opt("В шторке телефона", "Кто написал или звонит. Текста там нет", "")}
  ${opt("Внутри приложения", "Когда TIMA открыта, а вы в другом месте", "Да", "new")}
  ${opt("Строк", "Имя и сообщение в две строки или в одну", "2", "new")}
  ${opt("Что видно внутри", "Имя и текст или только имя", "Имя и текст", "new")}
  ${opt("Ответы вам", "На комментарии и от каналов, групп, сообществ", "Нет", "new")}
  ${opt("Группы", "Только ответ вам или упоминание", "Нет", "new")}
  ${opt("После закрытия", "Через 10 секунд · Не показывать этот чат · Не показывать до следующего открытия", "Через 10 секунд", "new")}
  </div><div class="дом-полоса"></div></div><div class="подпись">5 · «Настройки → Уведомления»</div></div>
  <div class="замечание" style="max-width:380px;width:auto">Зелёная полоска слева — новое. «Не беспокоить» и «Экономичный режим» вынесены выше, в свой раздел «Режимы»; «Звуки» — как есть.
  Заглушённые чаты, заблокированные и «Не беспокоить» действуют и внутри приложения: отдельных переключателей нет. Настройки — у каждого устройства свои.</div>`);

marks(); draw(); note("Вы в окне «Социум». Пришлите сообщение кнопкой сверху.");
