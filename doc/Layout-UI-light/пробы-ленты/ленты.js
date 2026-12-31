// Пробы лент (ПЛАН-(ОЛ)-ЛЕНТ): то, чего нет в ../пробы-канал/канал.js. Лента, меню записи, «Настройки»
// и выключатели работают оттуда; здесь — выбор круга одним из трёх, «Попроситься», «Подписаться» и
// переход из меню записи в лист «Кому видно».
(function () {
  // Страница человека, прокрученная к разделу «Стена»
  function toWall() {
    document.querySelectorAll('.страница-человека[data-scroll-wall]').forEach(function (p) {
      var w = p.querySelector('.раздел-стены');
      if (w) p.scrollTop = w.offsetTop - p.offsetTop - 8;
    });
  }
  toWall();
  window.addEventListener('load', toWall);
  // Список «Подписок», прокрученный к концу (сообщества и группы)
  function toEnd() {
    document.querySelectorAll('.зона-2[data-scroll-end]').forEach(function (z) { z.scrollTop = z.scrollHeight; });
  }
  toEnd();
  window.addEventListener('load', toEnd);
  // Подразделы «Подписок»: нажатие — к разделу списка; при прокрутке выделен раздел, что на экране
  function markSection(list) {
    var win = list.closest('.окно'), row = win && win.querySelector('.подразделы');
    if (!row) return;
    var top = list.getBoundingClientRect().top, cur = null;
    list.querySelectorAll('.раздел[data-sec]').forEach(function (h) {
      if (h.getBoundingClientRect().top - top <= 8) cur = h.dataset.sec;
    });
    if (!cur) { var first = list.querySelector('.раздел[data-sec]'); cur = first && first.dataset.sec; }
    // В самом конце — последний раздел, даже если его заголовок не дошёл до верха
    if (list.scrollTop + list.clientHeight >= list.scrollHeight - 2) {
      var all = list.querySelectorAll('.раздел[data-sec]');
      if (all.length) cur = all[all.length - 1].dataset.sec;
    }
    row.querySelectorAll('.таб[data-sec]').forEach(function (t) { t.classList.toggle('тек', t.dataset.sec === cur); });
  }
  document.querySelectorAll('.список-подписок').forEach(function (list) {
    list.addEventListener('scroll', function () { markSection(list); }, { passive: true });
    window.addEventListener('load', function () { markSection(list); });
    markSection(list);
  });
  document.addEventListener('click', function (e) {
    var t = e.target.closest('.подразделы .таб[data-sec]');
    if (!t) return;
    e.preventDefault();
    var list = t.closest('.окно').querySelector('.список-подписок');
    var h = list && list.querySelector('.раздел[data-sec="' + t.dataset.sec + '"]');
    if (h) list.scrollTo({ top: list.scrollTop + h.getBoundingClientRect().top - list.getBoundingClientRect().top, behavior: 'smooth' });
  });

  document.addEventListener('click', function (e) {
    var a = e.target.closest('a');
    if (!a) return;
    var win = a.closest('.окно');
    if (a.classList.contains('радио')) {
      e.preventDefault();
      a.parentNode.querySelectorAll('.радио').forEach(function (x) { x.classList.toggle('вкл', x === a); });
    }
    if (a.hasAttribute('data-open-sheet') && win) {
      e.preventDefault();
      var s = win.querySelector('.лист-поверх.' + a.dataset.openSheet);
      if (s) setTimeout(function () { s.classList.add('открыт'); }, 0);
    }
    if (a.classList.contains('кн-убрать')) {
      // «Убрать со Стены»: запись и её черта со временем уходят из ленты
      e.preventDefault();
      var rec = a.closest('.запись');
      if (rec) {
        var prev = rec.previousElementSibling;
        if (prev && prev.classList.contains('черта-время')) prev.remove();
        rec.remove();
      }
    }
    if (a.hasAttribute('data-ask')) {
      e.preventDefault();
      a.textContent = 'просьба ушла';
      a.classList.add('ушла');
      a.removeAttribute('data-ask');
    }
    if (a.hasAttribute('data-sub') && win) {
      e.preventDefault();
      var line = win.querySelector('[data-sub-state]');
      var on = a.textContent.trim() === 'Подписаться';
      a.textContent = on ? 'Отписаться' : 'Подписаться';
      a.classList.toggle('тихая', on);
      if (line) {
        line.classList.toggle('подписан', on);
        line.querySelector('.знак-состояния').textContent = on ? '✓' : '–';
        line.querySelector('.заг').textContent = on ? 'Вы подписаны' : 'Не подписаны';
        line.querySelector('.трет').textContent = on ? 'её Стена — в ваших «Друзьях»' : 'подписка положит её Стену в ваши «Друзья»';
      }
    }
  });
})();
