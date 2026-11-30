/* Комментарии плашкой — поведение пробы (ПЛАН-(КВ)). Данные — в макете, сети нет.
 * У каждого телефона своя копия данных: написанное в одном не появляется в другом.
 * Имена в коде — латиницей (правило репозитория); классы разметки — как в соседних пробах. */
(function () {
  // Комментарии к сообщениям: верхний уровень и ответы (одно вложение). who: 'me' — свои.
  var DATA = {
    route: [
      { id: 'a1', who: 'Аня', ava: 'АН', color: '#2f9c8f', t: '12:41', text: 'Отличный маршрут! А обход лестницы по Садовой — он с горки или ровный?',
        replies: [
          { id: 'a1r1', who: 'Олег', ava: 'ОЛ', color: '#7a5cc2', t: '12:50', text: 'Ровный, ходил на прошлой неделе. Минут десять сверху.' },
          { id: 'a1r2', who: 'me', t: '12:52', quote: 'Олег: Ровный, ходил на прошлой неделе…', text: 'Спасибо, значит возьмём бабушку.' },
        ] },
      { id: 'a2', who: 'Олег', ava: 'ОЛ', color: '#7a5cc2', t: '12:44', text: 'Схему выложите сюда же?' },
      { id: 'a3', who: 'me', t: '12:46', text: 'Будем у моста в 11:00 👍' },
      { id: 'a4', who: 'Марина', ava: 'МА', color: '#c2185b', t: '13:02', text: 'А с собакой можно?',
        replies: [
          { id: 'a4r1', who: 'Городские прогулки', ava: 'ГП', color: '#8ac44a', t: '13:05', text: 'Можно, на поводке. В собор — нельзя, подождёт в сквере.' },
        ] },
      { id: 'a5', who: 'Ильдар', ava: 'ИЛ', color: '#e07b39', t: '13:10', photo: true, text: 'Вид с Соборной площади — как обещали.' },
    ],
    pier: [],
    gather: [
      { id: 'c1', who: 'Света', ava: 'СВ', color: '#3b7fc4', t: 'вчера', text: 'Перенос понятен, будем.' },
      { id: 'c2', who: 'Олег', ava: 'ОЛ', color: '#7a5cc2', t: 'вчера', text: 'А в воскресенье?' },
      { id: 'c3', who: 'Городские прогулки', ava: 'ГП', color: '#8ac44a', t: 'вчера', text: 'В воскресенье — как обычно, в 10:00.' },
    ],
    poll: [
      { id: 'o1', who: 'Света', ava: 'СВ', color: '#3b7fc4', t: '10:20', text: 'Ботанический!' },
      { id: 'o2', who: 'Ильдар', ava: 'ИЛ', color: '#e07b39', t: '10:31', text: 'Кладбище с экскурсоводом — давно хотел.',
        replies: [ { id: 'o2r1', who: 'Аня', ava: 'АН', color: '#2f9c8f', t: '10:33', text: 'Поддерживаю.' } ] },
    ],
    plan: [
      { id: 's1', who: 'Пётр', ava: 'ПТ', color: '#e07b39', t: '10:20', text: 'Миграции точно до релиза? Там ещё ревью.',
        replies: [ { id: 's1r1', who: 'Борис Петрович', ava: 'БП', color: '#5b73c9', t: '10:22', text: 'До релиза, ревью в четверг.' } ] },
      { id: 's2', who: 'me', t: '10:25', text: 'Добавлю строку про откат.' },
    ],
  };

  var FINGERS = '<div class="оценка пальцы"><a class="кн-оценки" href="#" title="больше такого в моей ленте"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 10v12"/><path d="M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88Z"/></svg></a><a class="кн-оценки" href="#" title="меньше такого в моей ленте"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 14V2"/><path d="M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88Z"/></svg></a></div>';
  document.querySelectorAll('[data-fingers]').forEach(function (el) { el.outerHTML = FINGERS; });

  var BRANCH = '.ветвь', PLATE = '.плашка-к', BAR = '.зона-4';

  function dataOf(win) {
    if (!win.__data) win.__data = JSON.parse(JSON.stringify(DATA));
    return win.__data;
  }
  function plateOf(el) { return el.classList.contains('плашка-к') ? el : el.closest(BRANCH).previousElementSibling; }
  function itemsOf(el) { var plate = plateOf(el); return dataOf(plate.closest('.окно'))[plate.dataset.post]; }
  function flat(items) {
    var out = [];
    items.forEach(function (c) { out.push(c); (c.replies || []).forEach(function (r) { out.push(r); }); });
    return out;
  }
  function total(items) { return flat(items).length; }
  function lastOf(items) { var all = flat(items); return all[all.length - 1]; }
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
  function plateLook() { var m = document.body.className.match(/р[123]/); return m ? m[0] : 'р1'; }
  function barInput() { return document.body.classList.contains('в2'); }
  function isClosed(plate) { return plate.dataset.closed === '1'; }

  // ── Плашка в трёх видах ────────────────────────────────────────────────
  function drawPlate(plate) {
    var items = itemsOf(plate), n = total(items), look = plateLook();
    var closed = isClosed(plate), open = plate.classList.contains('открыта');
    plate.classList.remove('р1', 'р2', 'р3'); plate.classList.add(look);
    var arrow = '<span class="знак-к">▾</span>';
    if (look === 'р1') {
      var label = open ? 'Комментарии · ' + n : (n ? '💬 ' + commentsWord(n) : '💬 Написать комментарий');
      if (closed && !open) label = '💬 ' + commentsWord(n) + ' · закрыто';
      plate.innerHTML = '<span class="чип-к">' + label + ' ' + arrow + '</span>';
    } else if (look === 'р2') {
      var faces = [];
      flat(items).reverse().forEach(function (c) { var a = c.who === 'me' ? 'ВЫ' : c.ava; if (faces.length < 3 && faces.indexOf(a) < 0) faces.push(a); });
      var last = lastOf(items);
      plate.innerHTML = (n ? '<span class="стопка">' + faces.map(function (a) { return '<i>' + a + '</i>'; }).join('') + '</span>' : '<span>💬</span>') +
        '<span class="сколько">' + (n ? commentsWord(n) : 'Написать первым') + (closed ? ' · закрыто' : '') + '</span>' +
        '<span class="когда">' + (last ? 'последний ' + last.t : '') + '</span>' + arrow;
    } else {
      var last3 = lastOf(items);
      plate.innerHTML = '<span class="последний">' + (last3 ? '<b>' + esc(nameOf(last3)) + ':</b> ' + esc(last3.text) : 'Комментариев нет — написать первым') + '</span>' +
        (n ? '<span class="число-к">💬 ' + n + '</span>' : '') + arrow;
    }
    plate.classList.toggle('закрыто', closed);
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
  function repliesHtml(c) {
    if (!c.replies || !c.replies.length) return '';
    return '<a class="плашка-ответов" data-for="' + c.id + '">↳ ' + repliesWord(c.replies.length) + ' ▾</a>' +
      '<div class="ответы-к" data-for="' + c.id + '" hidden></div>';
  }

  function drawBranch(branch) {
    var plate = branch.previousElementSibling, items = itemsOf(plate);
    var html = items.map(function (c) { return bubble(c) + repliesHtml(c); }).join('');
    html += isClosed(plate) ? '<div class="ввод-к"><div class="закрыто-т">Обсуждение закрыто — читать можно, писать нельзя</div></div>' :
      '<div class="ввод-к"><span class="кому" hidden></span><div class="строка-ввода"><input placeholder="Написать комментарий…"><a class="отпр" href="#">➤</a></div></div>';
    html += '<a class="кн-свернуть" title="свернуть комментарии">▴ Свернуть · <b>' + total(items) + '</b></a>';
    branch.innerHTML = html;
  }

  function expand(plate, now) {
    var win = plate.closest('.окно');
    // Раскрыта одна ветка за раз: открыли другую — прежняя свернулась.
    win.querySelectorAll(PLATE + '.открыта').forEach(function (x) { if (x !== plate) collapse(x, true); });
    var branch = plate.nextElementSibling;
    plate.classList.add('открыта');
    drawPlate(plate);
    branch.hidden = false;
    drawBar(win);
    if (now) { drawBranch(branch); return; }
    // Подгрузка в момент нажатия: сначала заглушки, потом комментарии.
    branch.innerHTML = '<div class="грузится"><i></i><i></i><i></i></div>';
    setTimeout(function () { if (!branch.hidden) drawBranch(branch); }, 550);
  }

  function collapse(plate, quiet) {
    var win = plate.closest('.окно'), branch = plate.nextElementSibling;
    var scroller = plate.closest('.лента, .зона-2');
    var above = scroller && plate.getBoundingClientRect().top < scroller.getBoundingClientRect().top;
    plate.classList.remove('открыта');
    drawPlate(plate);
    branch.hidden = true;
    branch.innerHTML = '';
    if (!quiet) {
      drawBar(win);
      // Свернули снизу ветки — лента возвращается к плашке, а не остаётся на чужой записи.
      if (above) scroller.scrollTop += plate.getBoundingClientRect().top - scroller.getBoundingClientRect().top - 120;
    }
  }

  function toggleReplies(link, now) {
    var branch = link.closest(BRANCH), id = link.dataset.for;
    var c = itemsOf(branch).filter(function (x) { return x.id === id; })[0];
    var box = branch.querySelector('.ответы-к[data-for="' + id + '"]');
    if (!box.hidden && !now) { box.hidden = true; link.classList.remove('открыта'); link.textContent = '↳ ' + repliesWord(c.replies.length) + ' ▾'; return; }
    link.classList.add('открыта');
    link.textContent = '↳ ' + repliesWord(c.replies.length) + ' ▴';
    box.hidden = false;
    var draw = function () { box.innerHTML = c.replies.map(bubble).join('') + '<a class="скрыть-ответы" data-for="' + id + '">▴ скрыть ответы</a>'; };
    if (now) { draw(); return; }
    box.innerHTML = '<div class="грузится"><i></i></div>';
    setTimeout(draw, 400);
  }

  // ── Строка ввода окна (В2) и строка в конце ветки (В1) ───────────────────
  function openBranch(win) { return win.querySelector(BRANCH + ':not([hidden])'); }
  function drawBar(win) {
    var bar = win.querySelector(BAR); if (!bar) return;
    var branch = openBranch(win), channel = win.dataset.kind === 'канал';
    var plate = branch && branch.previousElementSibling, writable = branch && !isClosed(plate);
    if (channel) bar.hidden = !(barInput() && writable);
    var target = bar.querySelector('.цель-ввода');
    if (barInput() && writable) {
      target.hidden = false;
      if (!bar.dataset.target) target.innerHTML = '<span class="что">Комментарий к: <b>' + esc(plate.dataset.title) + '</b></span>';
      bar.querySelector('input').placeholder = 'Написать комментарий…';
    } else {
      target.hidden = true; bar.dataset.target = '';
      bar.querySelector('input').placeholder = 'Сообщение…';
    }
  }

  // ── Меню комментария и ответ ───────────────────────────────────────────
  var menuTarget = null;
  function openMenu(win, line) {
    menuTarget = line;
    var sheet = win.querySelector('.лист-поверх.меню-к');
    var copy = line.querySelector('.пузырь').cloneNode(true);
    copy.querySelectorAll('.ава, .автор, .низ-пузыря, .ветка').forEach(function (x) { x.remove(); });
    sheet.querySelector('.цитата').textContent = '«' + copy.textContent.replace(/\s+/g, ' ').trim().slice(0, 90) + '»';
    sheet.querySelector('.удалить').style.display = line.classList.contains('моя') ? '' : 'none';
    sheet.querySelector('[data-reply]').style.display = isClosed(plateOf(line)) ? 'none' : '';
    sheet.classList.add('открыт');
  }

  function reply(win) {
    if (!menuTarget) return;
    var branch = menuTarget.closest(BRANCH);
    var name = (menuTarget.querySelector('.автор') || {}).textContent || 'Вы';
    if (barInput()) {
      var bar = win.querySelector(BAR);
      bar.dataset.target = menuTarget.dataset.c;
      var target = bar.querySelector('.цель-ввода');
      target.hidden = false;
      target.innerHTML = '<span class="что">Ответ: <b>' + esc(name) + '</b></span><a href="#" data-unreply>✕</a>';
      bar.querySelector('input').focus();
      return;
    }
    var to = branch.querySelector('.кому');
    if (!to) return;
    to.hidden = false;
    to.innerHTML = 'Ответ: ' + esc(name) + '<a href="#" data-unreply>✕</a>';
    to.dataset.target = menuTarget.dataset.c;
    branch.querySelector('input').focus();
  }

  function send(win, branch, input, targetId) {
    var text = input.value.trim() || 'Новый комментарий';
    input.value = '';
    var items = itemsOf(branch);
    var fresh = { id: 'n' + Date.now(), who: 'me', t: 'сейчас', text: text }, root = null;
    if (targetId) {
      // Ответ на комментарий — во вложение; ответ на ответ — туда же, цитатой: вложение одно.
      root = items.filter(function (c) { return c.id === targetId || (c.replies || []).some(function (r) { return r.id === targetId; }); })[0];
      var source = root.id === targetId ? root : root.replies.filter(function (r) { return r.id === targetId; })[0];
      if (source !== root) fresh.quote = nameOf(source) + ': ' + source.text.slice(0, 40) + '…';
      root.replies = (root.replies || []).concat([fresh]);
    } else {
      items.push(fresh);
    }
    drawBranch(branch);
    drawPlate(branch.previousElementSibling);
    var bar = win.querySelector(BAR);
    if (bar) { bar.dataset.target = ''; drawBar(win); }
    if (root) toggleReplies(branch.querySelector('.плашка-ответов[data-for="' + root.id + '"]'), true);
    var mine = branch.querySelector('[data-c="' + fresh.id + '"]');
    if (mine) mine.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  }

  function sendFromBar(win) {
    var bar = win.querySelector(BAR), input = bar.querySelector('input');
    var branch = openBranch(win);
    if (barInput() && branch) { send(win, branch, input, bar.dataset.target || null); return; }
    // Обычное сообщение в переписку группы
    var stream = win.querySelector('.поток'); if (!stream) return;
    var text = input.value.trim() || 'Новое сообщение'; input.value = '';
    stream.insertAdjacentHTML('beforeend', bubble({ id: 'g' + Date.now(), who: 'me', t: 'сейчас', text: text }));
    stream.lastElementChild.scrollIntoView({ block: 'nearest' });
  }

  function sendInline(win, branch, input) {
    var to = branch.querySelector('.кому');
    send(win, branch, input, to && !to.hidden ? to.dataset.target : null);
  }

  // ── Переключатели вида ─────────────────────────────────────────────────
  function pick(group, value) {
    var options = group === 'р' ? ['р1', 'р2', 'р3'] : group === 'с' ? ['с1', 'с2'] : ['в1', 'в2'];
    options.forEach(function (x) { document.body.classList.remove(x); });
    document.body.classList.add(value);
    document.querySelectorAll('[data-pick^="' + group + '"]').forEach(function (a) { a.classList.toggle('выбран', a.dataset.pick === value); });
    document.querySelectorAll(PLATE).forEach(drawPlate);
    document.querySelectorAll('.окно').forEach(drawBar);
  }

  function closeSheets(win) { win.querySelectorAll('.лист-поверх').forEach(function (s) { s.classList.remove('открыт'); }); }

  // ── Привязка ───────────────────────────────────────────────────────────
  document.querySelectorAll(PLATE).forEach(drawPlate);
  document.querySelectorAll(PLATE + '[data-open]').forEach(function (plate) {
    expand(plate, true);
    var branch = plate.nextElementSibling;
    (plate.dataset.openReplies || '').split(',').filter(Boolean).forEach(function (id) {
      toggleReplies(branch.querySelector('.плашка-ответов[data-for="' + id + '"]'), true);
    });
    if (plate.dataset.scroll) {
      var scroller = plate.closest('.лента, .зона-2');
      scroller.scrollTop += branch.getBoundingClientRect().top - scroller.getBoundingClientRect().top + Number(plate.dataset.scroll);
    }
  });
  document.querySelectorAll('.окно').forEach(drawBar);

  document.addEventListener('click', function (e) {
    var t = e.target, win = t.closest('.окно');
    var chosen = t.closest('[data-pick]');
    if (chosen) { e.preventDefault(); pick(chosen.dataset.pick[0], chosen.dataset.pick); return; }
    if (!win) return;
    var plate = t.closest(PLATE);
    if (plate) { e.preventDefault(); plate.classList.contains('открыта') ? collapse(plate) : expand(plate); return; }
    var fold = t.closest('.кн-свернуть');
    if (fold) { e.preventDefault(); collapse(fold.closest(BRANCH).previousElementSibling); return; }
    var more = t.closest('.плашка-ответов');
    if (more) { e.preventDefault(); toggleReplies(more); return; }
    var hide = t.closest('.скрыть-ответы');
    if (hide) { e.preventDefault(); toggleReplies(hide.closest(BRANCH).querySelector('.плашка-ответов[data-for="' + hide.dataset.for + '"]')); return; }
    if (t.closest('[data-unreply]')) {
      e.preventDefault();
      var to = t.closest('.кому');
      if (to) { to.hidden = true; to.dataset.target = ''; } else { win.querySelector(BAR).dataset.target = ''; drawBar(win); }
      return;
    }
    if (t.closest(BRANCH + ' .отпр')) { e.preventDefault(); var b = t.closest(BRANCH); sendInline(win, b, b.querySelector('input')); return; }
    if (t.closest(BAR + ' .жив')) { e.preventDefault(); sendFromBar(win); return; }
    if (t.closest('[data-close]') || t.classList.contains('лист-поверх')) { e.preventDefault(); closeSheets(win); return; }
    if (t.closest('[data-reply]')) { e.preventDefault(); closeSheets(win); reply(win); return; }
    if (t.closest('.лист-поверх .пункт-меню')) { e.preventDefault(); closeSheets(win); return; }
    var line = t.closest(BRANCH + ' .реплика');
    if (line) { e.preventDefault(); openMenu(win, line); return; }
    if (t.closest('a[href="#"]')) e.preventDefault();
  });
  document.addEventListener('keydown', function (e) {
    if (e.key !== 'Enter') return;
    var win = e.target.closest('.окно'); if (!win) return;
    if (e.target.matches(BRANCH + ' .ввод-к input')) { e.preventDefault(); sendInline(win, e.target.closest(BRANCH), e.target); }
    else if (e.target.matches(BAR + ' input')) { e.preventDefault(); sendFromBar(win); }
  });
})();
