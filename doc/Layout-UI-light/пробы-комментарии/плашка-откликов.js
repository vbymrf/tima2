/* Плашка откликов (ПЛАН-(КВ), решения 10, 11, 17–20) — общая для пробы комментариев, «Ленты» и «Статьи» канала.
 *
 * Плашка с данными в разметке рисуется отсюда сама:
 *   <div class="плашка-откликов" data-emo="🧘 24|🔍 9" data-mine="🧘">
 *     <a class="эм-стопка" href="#"></a><a class="пузырь-к" data-n="8" href="…"></a><div class="оценка пальцы">…</div>
 *   </div>
 * Эмоции — по убыванию числа; нет ни одной — «😊 0» с пунктиром. Не помещаются в ширину — наезжают одна на другую
 * (раскладку пересчитывает при любом изменении разметки и размера окна). Плашка с классом «переносом» не сжимается:
 * эмоции переносятся на новую строку. Имена в коде — латиницей (правило репозитория).
 */
(function () {
  var MIN_STEP = 13;   // меньше — числа в углах соседних квадратов наезжают друг на друга

  function parse(s) {
    return (s || '').split('|').filter(Boolean).map(function (p) {
      var i = p.lastIndexOf(' ');
      return { e: p.slice(0, i), n: +p.slice(i + 1) };
    }).filter(function (x) { return x.n > 0; });
  }
  function format(list) {
    return list.filter(function (x) { return x.n > 0; }).map(function (x) { return x.e + ' ' + x.n; }).join('|');
  }
  function squares(list, mine) {
    list = list.filter(function (x) { return x.n > 0; }).sort(function (a, b) { return b.n - a.n; });
    if (!list.length) return '<span class="эм-кв ноль" title="эмоций нет — оценить">😊<b>0</b></span>';
    return list.map(function (x) {
      return '<span class="эм-кв' + (x.e === mine ? ' моя' : '') + '">' + x.e + '<b>' + x.n + '</b></span>';
    }).join('');
  }
  function drawBubble(b) {
    var n = +b.dataset.n || 0;
    b.textContent = '💬 ' + n;
    b.classList.toggle('ноль', n === 0);
  }

  // Плашка с данными в разметке: перерисовать, если данные изменились
  function render(plate) {
    if (!plate.hasAttribute('data-emo')) return;
    var stack = plate.querySelector('.эм-стопка'), b = plate.querySelector('.пузырь-к[data-n]');
    var sig = plate.dataset.emo + '#' + (plate.dataset.mine || '') + '#' + (b ? b.dataset.n : '');
    if (plate.dataset.drawn === sig && stack && stack.children.length) return;
    plate.dataset.drawn = sig;
    if (stack) stack.innerHTML = squares(parse(plate.dataset.emo), plate.dataset.mine);
    if (b) drawBubble(b);
  }

  // Наезд: всё, что не стопка, остаётся как есть; стопке — оставшаяся ширина
  function fit(plate) {
    var stack = plate.querySelector('.эм-стопка');
    if (!stack) return;
    var sq = stack.querySelectorAll('.эм-кв');
    sq.forEach(function (s) { s.style.marginLeft = ''; });
    if (plate.classList.contains('переносом') || sq.length < 2 || !plate.getClientRects().length) return;
    var cs = getComputedStyle(plate), gap = parseFloat(cs.columnGap) || 0;
    var inner = plate.clientWidth - parseFloat(cs.paddingLeft) - parseFloat(cs.paddingRight);
    var kids = Array.prototype.slice.call(plate.children), others = 0;
    kids.forEach(function (k) { if (k !== stack) others += k.getBoundingClientRect().width; });
    var avail = inner - others - gap * (kids.length - 1);
    var sgap = parseFloat(getComputedStyle(stack).columnGap) || 0;
    var size = sq[0].getBoundingClientRect().width, n = sq.length;
    if (n * size + (n - 1) * sgap <= avail) return;
    var step = Math.max(MIN_STEP, (avail - size) / (n - 1));
    sq.forEach(function (s, i) { if (i) s.style.marginLeft = (step - size - sgap) + 'px'; });
  }

  function all() {
    document.querySelectorAll('.плашка-откликов').forEach(function (p) { render(p); fit(p); });
  }
  var queued = false;
  function soon() {
    if (queued) return;
    queued = true;
    requestAnimationFrame(function () { queued = false; all(); });
  }

  window.TimaPlate = { parse: parse, format: format, squares: squares, render: render, fit: fit, all: all };
  all();
  // Плашки меняются из разных скриптов («Оценка», панель «Статьи», окно комментариев) — раскладка догоняет сама.
  new MutationObserver(soon).observe(document.body, { childList: true, subtree: true });
  window.addEventListener('resize', soon);
  window.addEventListener('load', all);
})();
