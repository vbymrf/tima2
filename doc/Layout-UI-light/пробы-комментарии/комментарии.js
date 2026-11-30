/* Комментарии — поведение пробы (ПЛАН-(КВ), второй макет). Данные — в макете, сети нет; общие для всех телефонов:
 * комментарий, написанный в окне комментариев, меняет число на плашке в ленте.
 * Имена в коде — латиницей (правило репозитория); классы разметки — как в соседних пробах. */
(function () {
  // Комментарии записей: верхний уровень и ответы (одно вложение). who: 'me' — свои.
  var COMMENTS = {
    route: [
      { id: 'a1', who: 'Аня', ava: 'АН', color: '#2f9c8f', t: '12:41', text: 'Отличный маршрут! А обход лестницы по Садовой — он с горки или ровный? С бабушкой пойдём, ей ступени тяжело.',
        replies: [
          { id: 'a1r1', who: 'Олег', ava: 'ОЛ', color: '#7a5cc2', t: '12:50', text: 'Ровный, ходил на прошлой неделе. Минут десять сверху, тротуар широкий.' },
          { id: 'a1r2', who: 'me', t: '12:52', quote: 'Олег: Ровный, ходил на прошлой неделе…', text: 'Спасибо, значит возьмём бабушку.' },
          { id: 'a1r3', who: 'Марина', ava: 'МА', color: '#c2185b', t: '12:58', text: 'На Садовой сейчас ремонт у дома 14 — обход по другой стороне улицы, там узко, но пройти можно.' },
          { id: 'a1r4', who: 'Олег', ava: 'ОЛ', color: '#7a5cc2', t: '13:01', quote: 'Марина: На Садовой сейчас ремонт…', text: 'Точно, забыл. Тогда лучше по Почтовой, она параллельно.' },
          { id: 'a1r5', who: 'Городские прогулки', ava: 'ГП', color: '#8ac44a', t: '13:04', text: 'Добавим обход по Почтовой в схему маршрута — спасибо всем!' },
          { id: 'a1r6', who: 'Аня', ava: 'АН', color: '#2f9c8f', t: '13:06', text: 'Отлично, ждём схему.' },
          { id: 'a1r7', who: 'Ильдар', ava: 'ИЛ', color: '#e07b39', t: '13:15', text: 'Скамейки на Почтовой есть — если что, передохнуть можно.' },
        ] },
      { id: 'a2', who: 'Олег', ava: 'ОЛ', color: '#7a5cc2', t: '12:44', text: 'Схему выложите сюда же?' },
      { id: 'a3', who: 'me', t: '12:46', text: 'Будем у моста в 11:00 👍' },
      { id: 'a4', who: 'Марина', ava: 'МА', color: '#c2185b', t: '13:02', text: 'А с собакой можно?',
        replies: [
          { id: 'a4r1', who: 'Городские прогулки', ava: 'ГП', color: '#8ac44a', t: '13:05', text: 'Можно, на поводке. В собор — нельзя, подождёт в сквере.' },
        ] },
      { id: 'a5', who: 'Ильдар', ava: 'ИЛ', color: '#e07b39', t: '13:10', photo: true, text: 'Вид с Соборной площади — как обещали.' },
      { id: 'a6', who: 'Света', ava: 'СВ', color: '#3b7fc4', t: '13:20', text: 'Я в прошлый раз опоздала — группа ждёт минут десять?' },
    ],
    pier: [],
    gather: [
      { id: 'c1', who: 'Света', ava: 'СВ', color: '#3b7fc4', t: 'вчера', text: 'Перенос понятен, будем.' },
      { id: 'c2', who: 'Олег', ava: 'ОЛ', color: '#7a5cc2', t: 'вчера', text: 'А в воскресенье?',
        replies: [ { id: 'c2r1', who: 'Городские прогулки', ava: 'ГП', color: '#8ac44a', t: 'вчера', text: 'В воскресенье — как обычно, в 10:00.' } ] },
    ],
    poll: [
      { id: 'o1', who: 'Света', ava: 'СВ', color: '#3b7fc4', t: '10:20', text: 'Ботанический!' },
      { id: 'o2', who: 'Ильдар', ava: 'ИЛ', color: '#e07b39', t: '10:31', text: 'Кладбище с экскурсоводом — давно хотел.',
        replies: [ { id: 'o2r1', who: 'Аня', ava: 'АН', color: '#2f9c8f', t: '10:33', text: 'Поддерживаю.' } ] },
    ],
  };

  // Записи канала: эмоции (сколько каждой), моя эмоция, моя оценка (1 — больше такого, -1 — меньше), закрыто ли обсуждение.
  var RECORDS = {
    gather: { t: 'вчера, 18:02', emo: { '👍': 12, '🙄': 2 }, mine: null, vote: 0 },
    pier: { t: '09:15', emo: { '👍': 5 }, mine: null, vote: 0 },
    poll: { t: '10:05', emo: { '😂': 45, '👍': 12, '🔍': 9, '🧘': 7, '😑': 3, '🙄': 1 }, mine: '🔍', vote: -1, closed: true },
    route: { t: '11:30', emo: { '🧘': 24, '🔍': 9, '😂': 4 }, mine: '🧘', vote: 1 },
    quiet: { t: '12:10', emo: {}, mine: null, vote: 0 },
  };
  COMMENTS.quiet = [];

  var THUMB_UP = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 10v12"/><path d="M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88Z"/></svg>';
  var THUMB_DOWN = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 14V2"/><path d="M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88Z"/></svg>';
  var SKELETON = '<div class="грузится"><i></i><i></i><i></i></div>';
  var WIN = '.окно', FEED = '.окно[data-kind="лента"]', CWIN = '.окно[data-kind="комментарии"]';

  function flat(items) {
    var out = [];
    items.forEach(function (c) { out.push(c); (c.replies || []).forEach(function (r) { out.push(r); }); });
    return out;
  }
  function total(items) { return flat(items).length; }
  function plural(n, one, few, many) {
    var d = n % 10, h = n % 100;
    if (d === 1 && h !== 11) return n + ' ' + one;
    if (d >= 2 && d <= 4 && (h < 12 || h > 14)) return n + ' ' + few;
    return n + ' ' + many;
  }
  function commentsWord(n) { return plural(n, 'комментарий', 'комментария', 'комментариев'); }
  function repliesWord(n) { return plural(n, 'ответ', 'ответа', 'ответов'); }
  function nameOf(c) { return c.who === 'me' ? 'Вы' : c.who; }
  function esc(s) { return String(s).replace(/[&<>"]/g, function (x) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[x]; }); }
  function find(key, id) {
    var hit = null;
    COMMENTS[key].forEach(function (c) {
      if (c.id === id) hit = { item: c, root: c };
      (c.replies || []).forEach(function (r) { if (r.id === id) hit = { item: r, root: c }; });
    });
    return hit;
  }

  // ── Плашка откликов: эмоции квадратами с числом в углу, пузырь комментариев, оценка ──
  function drawPlate(el) {
    var key = el.dataset.post, rec = RECORDS[key], inFeed = el.dataset.where === 'лента';
    var kinds = Object.keys(rec.emo).filter(function (e) { return rec.emo[e] > 0; })
      .sort(function (a, b) { return rec.emo[b] - rec.emo[a]; });
    var shown = kinds.slice(0, 3);
    if (rec.mine && shown.indexOf(rec.mine) < 0) shown[shown.length - 1] = rec.mine;   // своя видна всегда
    var more = kinds.length - shown.length;
    var squares = shown.map(function (e) {
      return '<span class="эм-кв' + (e === rec.mine ? ' моя' : '') + '">' + e + '<b>' + rec.emo[e] + '</b></span>';
    }).join('');
    var html = '<a class="эм-стопка" href="#" data-rate title="эмоции — окно «Оценка»">' +
      (squares || '<span class="эм-кв пусто" title="оценить">☺</span>') +
      (more > 0 ? '<span class="эм-ещё">+' + more + '</span>' : '') +
      (inFeed ? '' : '<span class="оценить-т">' + (rec.mine ? 'Изменить' : 'Оценить') + '</span>') + '</a>';
    if (inFeed) {
      html += '<a class="пузырь-к' + (rec.closed ? ' закрыто' : '') + '" href="#" data-comments title="' +
        (rec.closed ? 'обсуждение закрыто' : 'комментарии') + '">💬 ' + total(COMMENTS[key]) + '</a>';
    }
    html += '<div class="оценка пальцы">' +
      '<a class="кн-оценки' + (rec.vote === 1 ? ' да' : '') + '" href="#" data-v="1" title="больше такого в моей ленте">' + THUMB_UP + '</a>' +
      '<a class="кн-оценки' + (rec.vote === -1 ? ' нет' : '') + '" href="#" data-v="-1" title="меньше такого в моей ленте">' + THUMB_DOWN + '</a></div>';
    el.innerHTML = html;
  }
  function drawPlates(key) {
    document.querySelectorAll('.плашка-откликов' + (key ? '[data-post="' + key + '"]' : '')).forEach(drawPlate);
  }

  // ── Пузырь группы ──────────────────────────────────────────────────────
  function bubble(c) {
    var mine = c.who === 'me';
    var html = '<div class="реплика' + (mine ? ' моя' : '') + '" data-c="' + c.id + '"' + (mine ? '' : ' style="--полоса:' + c.color + '"') + '><div class="пузырь">';
    if (!mine) html += '<span class="ава">' + c.ava + '</span><span class="автор">' + esc(c.who) + '</span>';
    if (c.quote) html += '<div class="ветка">' + esc(c.quote) + '</div>';
    if (c.photo) html += '<div class="фото-записи" style="height:120px;margin:4px 0 6px;border-radius:10px">ФОТО</div>';
    html += esc(c.text) + '<div class="низ-пузыря"><span>' + c.t + '</span>' + (mine ? '<span class="галки">✓✓</span>' : '') + '</div></div></div>';
    return html;
  }
  function nestHtml(c) {
    if (!c.replies || !c.replies.length) return '';
    return '<a class="кн-ответы" data-for="' + c.id + '">↳ ' + repliesWord(c.replies.length) + ' ▾</a>' +
      '<div class="вложение" data-for="' + c.id + '" hidden><div class="нить">' +
      '<a class="кн-скрыть" data-for="' + c.id + '" title="скрыть ответы">▴<span class="слова">скрыть ответы</span></a>' +
      '</div><div class="ответы-в"></div></div>';
  }

  // ── Окно комментариев ──────────────────────────────────────────────────
  function scrollerOf(win) { return win.querySelector('.зона-2'); }

  function drawHeader(win) {
    var key = win.dataset.post, rec = RECORDS[key];
    win.querySelector('.счёт-к').textContent = commentsWord(total(COMMENTS[key])) + (rec.closed ? ' · обсуждение закрыто' : '');
    win.querySelector('.зона-4').hidden = !!rec.closed;
    win.querySelector('.закрыто-строка').hidden = !rec.closed;
  }

  function drawStream(win) {
    var key = win.dataset.post, stream = win.querySelector('.поток');
    stream.innerHTML = '';
    // Основное сообщение — первым, как в ленте; ниже — комментарии.
    var main = document.createElement('div');
    main.className = 'основное';
    main.innerHTML = '<span class="трет">Городские прогулки · ' + RECORDS[key].t + '</span>';
    var source = document.querySelector(FEED + ' .запись[data-post="' + key + '"]');
    if (source) source.querySelectorAll('.фото-записи, .текст-записи').forEach(function (n) { main.appendChild(n.cloneNode(true)); });
    stream.appendChild(main);
    var items = COMMENTS[key];
    stream.insertAdjacentHTML('beforeend', items.length ? items.map(function (c) { return bubble(c) + nestHtml(c); }).join('') :
      '<div class="системное">Комментариев пока нет — напишите первым</div>');
  }

  function openNests(win) {
    return Array.prototype.map.call(win.querySelectorAll('.вложение:not([hidden])'), function (n) { return n.dataset.for; });
  }
  function redraw(win) {
    var s = scrollerOf(win), top = s.scrollTop, open = openNests(win);
    drawHeader(win);
    drawStream(win);
    open.forEach(function (id) { if (win.querySelector('.вложение[data-for="' + id + '"]')) toggleNest(win, id, true); });
    s.scrollTop = top;
    updateFolds(win);
  }

  function openWindow(win, key, now) {
    win.dataset.post = key;
    win.querySelector('.плашка-откликов').dataset.post = key;
    drawPlate(win.querySelector('.плашка-откликов'));
    drawHeader(win);
    var bar = win.querySelector('.зона-4'); bar.dataset.target = ''; drawTarget(win);
    if (now) { drawStream(win); return; }
    // Подгрузка в момент открытия: сначала заглушки.
    win.querySelector('.поток').innerHTML = SKELETON;
    scrollerOf(win).scrollTop = 0;
    setTimeout(function () { drawStream(win); }, 500);
  }

  // ── Вложение: раскрыть, свернуть, кнопка на полосе ──────────────────────
  function toggleNest(win, id, now) {
    var key = win.dataset.post, hit = find(key, id), c = hit.root;
    var link = win.querySelector('.кн-ответы[data-for="' + id + '"]');
    var nest = win.querySelector('.вложение[data-for="' + id + '"]');
    if (!nest.hidden && !now) { collapseNest(win, id); return; }
    link.classList.add('открыты');
    link.textContent = '↳ ' + repliesWord(c.replies.length) + ' ▴';
    nest.hidden = false;
    var box = nest.querySelector('.ответы-в');
    var draw = function () { box.innerHTML = c.replies.map(bubble).join(''); updateFolds(win); };
    if (now) { draw(); return; }
    // Ответы подгружаются в момент нажатия.
    box.innerHTML = SKELETON;
    updateFolds(win);
    setTimeout(draw, 450);
  }

  function collapseNest(win, id) {
    var key = win.dataset.post, c = find(key, id).root, s = scrollerOf(win);
    var link = win.querySelector('.кн-ответы[data-for="' + id + '"]');
    var nest = win.querySelector('.вложение[data-for="' + id + '"]');
    nest.hidden = true;
    nest.querySelector('.ответы-в').innerHTML = '';
    link.classList.remove('открыты');
    link.textContent = '↳ ' + repliesWord(c.replies.length) + ' ▾';
    // Свернули снизу — экран возвращается к комментарию, а не остаётся на чужих.
    var bubbleEl = win.querySelector('.реплика[data-c="' + id + '"]');
    if (bubbleEl.getBoundingClientRect().top < s.getBoundingClientRect().top) {
      s.scrollTop += bubbleEl.getBoundingClientRect().top - s.getBoundingClientRect().top - 12;
    }
    updateFolds(win);
  }

  // Кнопка круглая, пока она едет по полосе (конец вложения ниже экрана); дошла до последнего ответа — плашка с текстом.
  function updateFolds(win) {
    var s = scrollerOf(win); if (!s) return;
    var bottom = s.getBoundingClientRect().bottom;
    win.querySelectorAll('.вложение:not([hidden]) .кн-скрыть').forEach(function (btn) {
      var lineEnd = btn.parentElement.getBoundingClientRect().bottom - 5;   // место кнопки в покое
      btn.classList.toggle('круглая', lineEnd > bottom - 12 + 0.5);
    });
  }

  // ── Строка ввода, ответ, меню ──────────────────────────────────────────
  function drawTarget(win) {
    var bar = win.querySelector('.зона-4'), target = bar.querySelector('.цель-ввода');
    var hit = bar.dataset.target && find(win.dataset.post, bar.dataset.target);
    if (!hit) { target.hidden = true; bar.dataset.target = ''; return; }
    target.hidden = false;
    target.innerHTML = '<span class="что">Ответ: <b>' + esc(nameOf(hit.item)) + '</b></span><a href="#" data-unreply title="не отвечать">✕</a>';
  }

  var menuTarget = null;
  function openMenu(win, line) {
    menuTarget = line;
    var sheet = win.querySelector('.лист-поверх.меню-к');
    var copy = line.querySelector('.пузырь').cloneNode(true);
    copy.querySelectorAll('.ава, .автор, .низ-пузыря, .ветка').forEach(function (x) { x.remove(); });
    sheet.querySelector('.цитата').textContent = '«' + copy.textContent.replace(/\s+/g, ' ').trim().slice(0, 90) + '»';
    sheet.querySelector('.удалить').style.display = line.classList.contains('моя') ? '' : 'none';
    sheet.querySelector('[data-reply]').style.display = RECORDS[win.dataset.post].closed ? 'none' : '';
    sheet.classList.add('открыт');
  }

  function afterChange(win, key) {
    drawPlates(key);
    document.querySelectorAll(CWIN).forEach(function (w) { if (w !== win && w.dataset.post === key) drawHeader(w); });
  }

  function send(win) {
    var key = win.dataset.post, bar = win.querySelector('.зона-4'), input = bar.querySelector('input');
    var text = input.value.trim() || 'Новый комментарий';
    input.value = '';
    var fresh = { id: 'n' + Date.now(), who: 'me', t: 'сейчас', text: text };
    var hit = bar.dataset.target && find(key, bar.dataset.target);
    bar.dataset.target = '';
    if (hit) {
      // Ответ — во вложение комментария; ответ на ответ — туда же, с цитатой: вложение одно.
      if (hit.item !== hit.root) fresh.quote = nameOf(hit.item) + ': ' + hit.item.text.slice(0, 40) + '…';
      hit.root.replies = (hit.root.replies || []).concat([fresh]);
    } else {
      COMMENTS[key].push(fresh);
    }
    redraw(win);
    if (hit) toggleNest(win, hit.root.id, true);
    drawTarget(win);
    afterChange(win, key);
    var el = win.querySelector('[data-c="' + fresh.id + '"]');
    if (el) el.scrollIntoView({ block: 'nearest' });
    updateFolds(win);
  }

  function remove(win, id) {
    var key = win.dataset.post, hit = find(key, id);
    if (hit.item === hit.root) COMMENTS[key] = COMMENTS[key].filter(function (c) { return c.id !== id; });
    else hit.root.replies = hit.root.replies.filter(function (r) { return r.id !== id; });
    redraw(win);
    afterChange(win, key);
  }

  // ── Оценка основного сообщения ─────────────────────────────────────────
  var rateKey = null;
  function openRate(win, key) {
    rateKey = key;
    var sheet = win.querySelector('.лист-поверх.оценка-лист'), rec = RECORDS[key];
    sheet.querySelectorAll('.чип-шкалы').forEach(function (c) { c.classList.toggle('выбран', c.dataset.e === rec.mine); });
    sheet.querySelector('.выбор-эмоции').textContent = rec.mine || '—';
    var kinds = Object.keys(rec.emo).filter(function (e) { return rec.emo[e] > 0; }).sort(function (a, b) { return rec.emo[b] - rec.emo[a]; });
    sheet.querySelector('.все-эмоции').innerHTML = kinds.length ? kinds.map(function (e) {
      return '<span class="эм-итог' + (e === rec.mine ? ' моя' : '') + '">' + e + ' ' + rec.emo[e] + '</span>';
    }).join('') : '<span class="эм-итог">пока никто</span>';
    sheet.classList.add('открыт');
  }
  function setMine(key, e) {
    var rec = RECORDS[key];
    if (rec.mine) rec.emo[rec.mine] -= 1;
    if (e && e !== rec.mine) { rec.emo[e] = (rec.emo[e] || 0) + 1; rec.mine = e; } else rec.mine = null;
    drawPlates(key);
  }

  function closeSheets(win) { win.querySelectorAll('.лист-поверх').forEach(function (s) { s.classList.remove('открыт'); }); }
  function keyOf(win, t) { var p = t.closest('.плашка-откликов'); return p ? p.dataset.post : win.dataset.post; }

  // ── Привязка ───────────────────────────────────────────────────────────
  drawPlates();
  document.querySelectorAll(CWIN).forEach(function (win) {
    openWindow(win, win.dataset.post, true);
    var s = scrollerOf(win);
    s.addEventListener('scroll', function () { updateFolds(win); }, { passive: true });
    (win.dataset.openReplies || '').split(',').filter(Boolean).forEach(function (id) { toggleNest(win, id, true); });
    var at = win.dataset.scrollTo && win.querySelector('.реплика[data-c="' + win.dataset.scrollTo + '"]');
    if (at) s.scrollTop += at.getBoundingClientRect().top - s.getBoundingClientRect().top - 18;
    var end = win.dataset.scrollEnd && win.querySelector('.вложение[data-for="' + win.dataset.scrollEnd + '"]');
    if (end) s.scrollTop += end.getBoundingClientRect().bottom - s.getBoundingClientRect().bottom + 70;
    updateFolds(win);
  });
  document.querySelectorAll(FEED).forEach(function (win) {
    var at = win.dataset.scrollTo && win.querySelector('.запись[data-post="' + win.dataset.scrollTo + '"]');
    if (at) { var l = win.querySelector('.лента'); l.scrollTop += at.getBoundingClientRect().top - l.getBoundingClientRect().top - 40; }
  });
  window.addEventListener('resize', function () { document.querySelectorAll(CWIN).forEach(updateFolds); });

  document.addEventListener('click', function (e) {
    var t = e.target, win = t.closest(WIN);
    if (!win) return;
    if (t.closest('[data-close]') || t.classList.contains('лист-поверх')) { e.preventDefault(); closeSheets(win); return; }
    // Оценка: эмоции и пальцы — у основного сообщения, в ленте и в окне комментариев
    if (t.closest('[data-rate]')) { e.preventDefault(); openRate(win, keyOf(win, t)); return; }
    var chip = t.closest('.чип-шкалы');
    if (chip) { e.preventDefault(); setMine(rateKey, chip.dataset.e); closeSheets(win); return; }
    if (t.closest('[data-unset]')) { e.preventDefault(); if (RECORDS[rateKey].mine) setMine(rateKey, RECORDS[rateKey].mine); closeSheets(win); return; }
    var thumb = t.closest('.плашка-откликов .кн-оценки');
    if (thumb) { e.preventDefault(); var rec = RECORDS[keyOf(win, t)], v = Number(thumb.dataset.v); rec.vote = rec.vote === v ? 0 : v; drawPlates(keyOf(win, t)); return; }
    // Лента → окно комментариев
    if (t.closest('[data-comments]')) {
      e.preventDefault();
      var cw = document.querySelector(CWIN);
      openWindow(cw, keyOf(win, t));
      cw.scrollIntoView({ behavior: 'smooth', block: 'center' });
      return;
    }
    if (t.closest('[data-back]')) { e.preventDefault(); document.querySelector(FEED).scrollIntoView({ behavior: 'smooth', block: 'center' }); return; }
    // Вложение
    var more = t.closest('.кн-ответы');
    if (more) { e.preventDefault(); toggleNest(win, more.dataset.for); return; }
    var fold = t.closest('.кн-скрыть');
    if (fold) { e.preventDefault(); collapseNest(win, fold.dataset.for); return; }
    // Ввод и меню
    if (t.closest('[data-unreply]')) { e.preventDefault(); win.querySelector('.зона-4').dataset.target = ''; drawTarget(win); return; }
    if (t.closest('.зона-4 .жив')) { e.preventDefault(); send(win); return; }
    if (t.closest('[data-reply]')) {
      e.preventDefault(); closeSheets(win);
      win.querySelector('.зона-4').dataset.target = menuTarget.dataset.c; drawTarget(win);
      win.querySelector('.зона-4 input').focus();
      return;
    }
    if (t.closest('.удалить')) { e.preventDefault(); closeSheets(win); remove(win, menuTarget.dataset.c); return; }
    if (t.closest('.лист-поверх .пункт-меню')) { e.preventDefault(); closeSheets(win); return; }
    var line = t.closest('.поток.комм .реплика');
    if (line) { e.preventDefault(); openMenu(win, line); return; }
    if (t.closest('a[href="#"]')) e.preventDefault();
  });
  document.addEventListener('keydown', function (e) {
    if (e.key !== 'Enter' || !e.target.matches('.зона-4 input')) return;
    e.preventDefault(); send(e.target.closest(WIN));
  });
})();
