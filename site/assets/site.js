/* GeoTag Camera website script.
   No cookies, no tracking, no third-party requests. The only network call is the form you send, to this site's own api/.
   Two things are stored, both on your device: your day or night choice, and, until you close the tab, that you have seen the opening.
   Pages can be read without this script. It adds the drawing (land.js) and the demonstrations (stamp.js). */

/* Store listings. Flip `live` to true once the app is published there; build.py reads this
   object too, so the static HTML and the script always agree. Keep it valid JSON. */
var STORES = {
  "github": {"live": true, "url": "https://github.com/konkomaji/geotagcamera/releases/latest", "img": "get-it-on-github.png", "alt": "Get it on GitHub", "note": "The APK file. You update it yourself"},
  "fdroid": {"live": true, "url": "https://f-droid.org/packages/com.geotagcamera.geotagginglocationonphoto/", "img": "get-it-on-fdroid.png", "alt": "Get it on F-Droid", "note": "Updates itself. Same signature as GitHub"},
  "play": {"live": false, "url": "https://play.google.com/store/apps/details?id=com.geotagcamera.geotagginglocationonphoto", "img": "get-it-on-google-play.png", "alt": "Get it on Google Play", "note": "Automatic updates through Google Play"}
};
/* END STORES */

(function () {
  var root = document.documentElement;
  root.classList.remove('no-js');
  root.classList.add('js');
  try {
    var stored = localStorage.getItem('theme');
    if (stored === 'dark' || stored === 'light') root.setAttribute('data-theme', stored);
  } catch (e) { /* storage blocked: follow the system setting */ }
  if ((root.getAttribute('data-theme') || (window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : '')) === 'dark') root.setAttribute('data-tone', 'night');
  // The loading screen: the home page only, once per visit, never for people who asked for less movement.
  try {
    if (/\/geotagcamera\/(index\.html)?$/.test(location.pathname) && !location.hash && !sessionStorage.getItem('opened') && !window.matchMedia('(prefers-reduced-motion: reduce)').matches) root.classList.add('first');
    sessionStorage.setItem('opened', '1');
  } catch (e) { /* storage blocked: no loading screen */ }
})();

document.addEventListener('DOMContentLoaded', function () {
  var root = document.documentElement;
  var $ = function (s, el) { return (el || document).querySelector(s); };
  var $$ = function (s, el) { return Array.prototype.slice.call((el || document).querySelectorAll(s)); };
  var reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  var siteRoot = document.body.getAttribute('data-root') || '';

  /* ---------- day and night: your choice first, then the phone's ---------- */
  var toggles = $$('.tone'), header = $('.top'), dark = window.matchMedia('(prefers-color-scheme: dark)');
  function tone() {
    var chosen = root.getAttribute('data-theme'), night = chosen ? chosen === 'dark' : dark.matches;
    if (night) root.setAttribute('data-tone', 'night'); else root.removeAttribute('data-tone');
    toggles.forEach(function (b) { b.setAttribute('aria-label', night ? 'Switch to day' : 'Switch to night'); });
  }
  toggles.forEach(function (b) { b.addEventListener('click', function () {
    var next = root.getAttribute('data-tone') === 'night' ? 'light' : 'dark';
    root.setAttribute('data-theme', next);
    try { localStorage.setItem('theme', next); } catch (e) {}
    tone();
  }); });
  dark.addEventListener('change', tone);
  tone();
  var onScroll = function () { header.classList.toggle('on', window.scrollY > 8); };
  window.addEventListener('scroll', onScroll, { passive: true });
  onScroll();

  /* ---------- menu ---------- */
  var menuBtn = $('#menu');
  if (menuBtn) {
    var setMenu = function (open) { header.classList.toggle('open', open); menuBtn.setAttribute('aria-expanded', String(open)); menuBtn.setAttribute('aria-label', open ? 'Close menu' : 'Open menu'); if (open) $('nav a', header).focus(); };
    header.addEventListener('focusout', function (e) { if (e.relatedTarget && !header.contains(e.relatedTarget)) setMenu(false); });
    menuBtn.addEventListener('click', function () { setMenu(!header.classList.contains('open')); });
    $$('nav a', header).forEach(function (a) { a.addEventListener('click', function () { setMenu(false); }); });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape' && header.classList.contains('open')) { setMenu(false); menuBtn.focus(); } });
  }

  /* ---------- viewfinder corners close in on a picture when it comes into view ---------- */
  var near = function (el, margin, go) {
    var io = new IntersectionObserver(function (e) { if (e.some(function (x) { return x.isIntersecting; })) { io.disconnect(); go(); } }, { rootMargin: margin });
    io.observe(el);
  };
  $$('.vf').forEach(function (v) { near(v, '-22% 0px', function () { v.classList.add('seen'); }); });

  /* ---------- the drawing ---------- */
  var mod = function (n) { return import(new URL(document.body.getAttribute('data-' + n), document.baseURI).href); };
  var hero = $('.hero');
  if (hero) opening(hero); else $$('.head .art').forEach(function (c) {
    mod('land').then(function (m) { m.land(c, { still: reduced, view: function (w) { return { S: w / 360, OX: 0, OY: 0 }; } }); });
  });
  var strip = $('.strip');
  if (strip) near(strip, '300px', function () {
    mod('land').then(function (m) { m.land(strip, { strip: true, still: reduced, view: function (w, h) { var S = Math.max(.8, h / 250); return { S: S, OX: w / S / 2 - 172, OY: h / S * .62 - 258 }; } }); });
  });

  function opening(hero) {
    var cv = $('.art', hero), shot = $('.shot', hero), print = $('.print', hero), take = $('#take'), hold = $('.hold', hero), load = $('.load'), first = root.classList.contains('first');
    var at = null, stamp = null, map = null;
    var step = function (p) { if (first) load.style.setProperty('--p', p); };
    // where the 360 x 470 drawing sits: under the header on a phone, at the right edge of the text column on a wide screen
    var view = function (w, h) {
      var S, OX, OY;
      if (window.innerWidth <= 860) { S = Math.min(w / 360, (h - 74) / 350); OX = (w / S - 360) / 2; OY = (h - 6) / S - 406; }
      else { var gut = Math.max(parseFloat(getComputedStyle($('.wrap', hero)).paddingLeft), (w - 1200) / 2); S = Math.min((h - 76 - 70) / 344, w * .43 / 312); OX = (w - gut) / S - 338; OY = (76 + h) / 2 / S - 230; }
      at = { S: S, OX: OX, OY: OY, clear: window.innerWidth > 860 }; // clear: keep the nearest pylon out of the text
      place();
      return at;
    };
    function box(el, x, y, w, h) { el.style.left = (x + at.OX) * at.S + 'px'; el.style.top = (y + at.OY) * at.S + 'px'; el.style.width = w * at.S + 'px'; if (h) el.style.height = h * at.S + 'px'; }
    function place() {
      box(shot, 32, 66, 296, 328);
      if (!stamp) return;
      stamp.print(print, line(), map, 312, Math.round(280 * at.S * Math.min(2, window.devicePixelRatio || 1)));
      box(print, 40, 386 - 280 * print.height / print.width, 280, 280 * print.height / print.width);
    }
    function line() {
      var s = stamp.STAMPS.metro;
      return { deg: 88, solid: !hero.classList.contains('taken'), lines: [['title', 'Kolkata, West Bengal'], ['body', '7MJCG9VX+GP, EM Bypass, Kolkata, 700105'], s.lines[2], ['body', stamp.now()], ['meta', '\u00b14 m  \u00b7  88\u00b0 E']] };
    }
    step(.3);
    Promise.all([mod('land'), mod('stamp')]).then(function (m) {
      stamp = m[1]; step(.65);
      return Promise.all([stamp.load(siteRoot + 'assets/photos/metro-map.webp'), stamp.fonts()]).then(function (r) {
        map = r[0];
        var art = m[0].land(cv, { still: reduced, view: view, onshot: function () { hero.classList.add('printed'); } });
        art.pause(true);
        step(1);
        var go = function () { art.pause(false); };
        if (!first || !load || getComputedStyle(load).opacity !== '1') { root.classList.remove('first'); go(); } else setTimeout(function () {
          if (getComputedStyle(load).opacity !== '1') { root.classList.remove('first'); return go(); }
          // the mark flies to where the drawing starts, and the drawing takes over
          var svg = $('svg', load), a = svg.getBoundingClientRect(), b = cv.getBoundingClientRect();
          svg.style.transform = 'translate(' + (b.left + (155 + at.OX) * at.S - a.left) + 'px,' + (b.top + (316 + at.OY) * at.S - a.top) + 'px) scale(' + 50 * at.S / a.width + ')';
          root.classList.add('ready');
          setTimeout(function () { root.classList.remove('first', 'ready'); go(); }, 330);
        }, 60);
        take.addEventListener('click', function () {
          var on = !hero.classList.contains('taken');
          art.snap();
          if (on) { hero.classList.remove('printed'); shot.querySelector('img').loading = 'eager'; }
          setTimeout(function () { hero.classList.toggle('taken', on); place(); hero.classList.add('printed'); $('span', take).textContent = on ? 'Back to the drawing' : 'Take the photo'; }, reduced ? 0 : 160);
        });
        hold.addEventListener('click', function () {
          var off = hold.classList.toggle('off');
          art.pause(off); hold.setAttribute('aria-label', off ? 'Play the drawing' : 'Pause the drawing');
        });
      });
    }).catch(function () { root.classList.remove('first'); });
  }

  /* ---------- the screens: an endless row. After each move the row is renumbered, so that the middle phone always has three on each side ---------- */
  var reel = $('.reel');
  if (reel) near(reel, '1000px', function () {
    var row = $('.row-x', reel), items = $$('li', row), n = items.length, half = n >> 1, cur = 0, off = reduced, hover = false, until = 0, seen = false, timer, byHand = false, say = $('[role=status]', reel), stop = $('.stop', reel), dots = $('.dots', reel);
    var wide = 0;
    var middle = function () { row.style.scrollBehavior = 'auto'; row.scrollLeft = half * wide; };
    items.forEach(function (li, i) {
      var b = document.createElement('button'); b.type = 'button'; b.setAttribute('aria-label', $('b', li).textContent);
      b.addEventListener('click', function () { hand(); go((i - cur + half + n) % n - half); });
      dots.appendChild(b);
    });
    function order() {
      items.forEach(function (li, i) { li.style.order = (i - cur + half + n) % n; });
      $$('button', dots).forEach(function (b, i) { if (i === cur) b.setAttribute('aria-current', 'true'); else b.removeAttribute('aria-current'); });
    }
    function go(by) { if (by) row.scrollTo({ left: Math.round(row.scrollLeft / wide + by) * wide, behavior: reduced ? 'auto' : 'smooth' }); }
    function hand() { byHand = true; until = Date.now() + 7000; }
    function settle() {
      var by = Math.round(row.scrollLeft / wide) - half;
      if (by) { cur = (cur + by + n) % n; order(); middle(); if (byHand) say.textContent = $('b', items[cur]).textContent + ', ' + (cur + 1) + ' of ' + n; }
      byHand = false; reel.classList.add('settled');
    }
    row.addEventListener('scroll', function () {
      if (Math.abs(row.scrollLeft - half * wide) > 2) reel.classList.remove('settled');
      if (!('onscrollend' in window)) { clearTimeout(timer); timer = setTimeout(settle, 140); }
    }, { passive: true });
    row.addEventListener('scrollend', settle);
    row.addEventListener('pointerdown', hand); row.addEventListener('wheel', hand, { passive: true });
    row.addEventListener('keydown', function (e) { var d = { ArrowLeft: -1, ArrowRight: 1 }[e.key]; if (d) { e.preventDefault(); hand(); go(d); } });
    reel.addEventListener('pointerenter', function (e) { hover = e.pointerType === 'mouse'; }); reel.addEventListener('pointerleave', function () { hover = false; });
    $('.prev', reel).addEventListener('click', function () { hand(); go(-1); });
    $('.next', reel).addEventListener('click', function () { hand(); go(1); });
    function label() { stop.classList.toggle('off', off); stop.setAttribute('aria-label', off ? 'Start the slides' : 'Stop the slides'); }
    stop.addEventListener('click', function () { off = !off; until = 0; label(); });
    new IntersectionObserver(function (e) { seen = e[0].isIntersecting; }, { threshold: .5 }).observe(row);
    $$('img', row).forEach(function (i) { i.loading = 'eager'; });
    new ResizeObserver(function () { wide = pitch(); middle(); }).observe(row);
    function pitch() { var g = parseFloat(getComputedStyle(row).columnGap) || 0; return items[0].offsetWidth + g; }
    setInterval(function () { if (!off && seen && !hover && !document.hidden && Date.now() > until && !row.matches(':focus-visible') && reel.classList.contains('settled')) go(1); }, 3200);
    label(); order(); wide = pitch(); middle();
  });

  /* ---------- the next page is fetched when you reach for its link ---------- */
  var fetched = {}, saver = navigator.connection && navigator.connection.saveData;
  var fetchPage = function (e) {
    var a = e.target.closest && e.target.closest('a[href]');
    if (!a || saver || a.origin !== location.origin || a.pathname === location.pathname || fetched[a.pathname] || a.pathname.slice(-1) !== '/') return;
    fetched[a.pathname] = 1;
    var l = document.createElement('link'); l.rel = 'prefetch'; l.href = a.origin + a.pathname; document.head.appendChild(l);
  };
  document.addEventListener('pointerover', fetchPage, { passive: true });
  document.addEventListener('touchstart', fetchPage, { passive: true });

  /* ---------- the demonstrations load when they are near ---------- */
  var form = $('.build form'), check = $('.proof[data-proof]');
  if (form) { form.addEventListener('submit', function (e) { e.preventDefault(); }); near(form, '600px', function () { mod('stamp').then(function (m) { return m.builder(form, $('.build canvas'), siteRoot); }); }); }
  if (check) {
    if (!window.crypto || !crypto.subtle) $$('[data-do]', check).forEach(function (b) { b.disabled = true; });
    else near(check, '600px', function () { mod('stamp').then(function (m) { return m.proof(check, siteRoot); }); });
  }

  /* ---------- store badges: STORES is the single switch ---------- */
  $$('[data-store]').forEach(function (el) {
    var cfg = STORES[el.getAttribute('data-store')];
    if (!cfg || (el.tagName === 'A') === !!cfg.live) return;
    var next = document.createElement(cfg.live ? 'a' : 'span');
    next.className = cfg.live ? 'store' : 'store is-soon';
    next.setAttribute('data-store', el.getAttribute('data-store'));
    if (cfg.live) next.href = cfg.url;
    var img = el.querySelector('img').cloneNode();
    img.alt = cfg.live ? cfg.alt : cfg.alt + ' (coming soon)';
    var note = document.createElement('span');
    note.className = 'store-note';
    note.textContent = cfg.live ? cfg.note : 'Coming soon';
    next.appendChild(img); next.appendChild(note);
    el.replaceWith(next);
  });

  /* ---------- APK picker (download) ---------- */
  var picker = $('#apkPicker');
  if (picker) {
    var base = picker.getAttribute('data-dl'), ver = picker.getAttribute('data-version');
    var out = $('#apkResult');
    var choose = function (btn) {
      $$('[data-abi]', picker).forEach(function (b) { b.setAttribute('aria-pressed', b === btn ? 'true' : 'false'); });
      var blocks = $('[data-stage="blocks"]'); if (blocks) blocks.dataset.pick = btn.getAttribute('data-abi');
      var abi = btn.getAttribute('data-abi'), file = 'geotagcamera-v' + ver + '-' + abi + '.apk';
      $('[data-apk="name"]', out).textContent = file;
      $('[data-apk="link"]', out).href = base + file;
      $('[data-apk="sum"]', out).href = base + file + '.sha256';
      $('[data-apk="why"]', out).textContent = btn.getAttribute('data-why');
      $('[data-apk="size"]', out).textContent = btn.getAttribute('data-size');
      $$('[data-apk-file]').forEach(function (c) { c.textContent = file; });
    };
    $$('[data-abi]', picker).forEach(function (b) { b.addEventListener('click', function () { choose(b); }); });
    choose($('[data-abi="arm64-v8a"]', picker));
  }

  /* ---------- tabs ---------- */
  $$('.tabs').forEach(function (t) {
    var tabs = $$('[role="tab"]', t);
    var show = function (tab) {
      tabs.forEach(function (x) {
        var on = x === tab;
        x.setAttribute('aria-selected', on ? 'true' : 'false');
        x.tabIndex = on ? 0 : -1;
        var p = document.getElementById(x.getAttribute('aria-controls'));
        if (p) p.hidden = !on;
      });
    };
    tabs.forEach(function (tab, i) {
      tab.addEventListener('click', function () { show(tab); });
      tab.addEventListener('keydown', function (e) {
        var d = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? -1 : 0;
        if (d) { var n = tabs[(i + d + tabs.length) % tabs.length]; show(n); n.focus(); }
      });
    });
    var pre = tabs.filter(function (x) { return x.getAttribute('aria-selected') === 'true'; })[0] || tabs[0];
    var ua = navigator.userAgent || '';
    var guess = /Windows/.test(ua) ? 'win' : /Mac OS X/.test(ua) && !/Mobile/.test(ua) ? 'mac' : /Linux/.test(ua) && !/Android/.test(ua) ? 'linux' : null;
    if (guess) { var g = $('[data-os="' + guess + '"]', t); if (g) pre = g; }
    show(pre);
  });

  /* ---------- copy buttons ---------- */
  $$('pre').forEach(function (pre) {
    if (!navigator.clipboard || pre.closest('.no-copy')) return;
    var wrap = document.createElement('div'); wrap.className = 'copy-wrap';
    pre.parentNode.insertBefore(wrap, pre); wrap.appendChild(pre);
    var b = document.createElement('button'); b.type = 'button'; b.className = 'copy-btn'; b.textContent = 'Copy';
    b.addEventListener('click', function () {
      navigator.clipboard.writeText(pre.innerText.trim()).then(function () { b.textContent = 'Copied'; setTimeout(function () { b.textContent = 'Copy'; }, 1600); });
    });
    wrap.appendChild(b);
  });

  /* ---------- TOC highlight (generated pages) ---------- */
  var tocLinks = $$('.toc a');
  if (tocLinks.length && 'IntersectionObserver' in window) {
    var map = {};
    tocLinks.forEach(function (a) { map[a.getAttribute('href').slice(1)] = a; });
    var tio = new IntersectionObserver(function (entries) {
      if (!entries.length) return;
      var at = tocLinks[0];
      tocLinks.forEach(function (a) { var h = document.getElementById(a.getAttribute('href').slice(1)); if (h && h.getBoundingClientRect().top < window.innerHeight * .3 + 4) at = a; });
      tocLinks.forEach(function (a) { a.classList.toggle('active', a === at); });
    }, { rootMargin: '-80px 0px -70% 0px' });
    Object.keys(map).forEach(function (id) { var h = document.getElementById(id); if (h) tio.observe(h); });
  }

  /* ---------- website forms (tester signup, contact) ---------- */
  $$('form[data-form]').forEach(function (form) {
    var t = $('[data-form-time]', form); if (t) t.value = String(Math.floor(Date.now() / 1000));
    var status = $('.form-status', form), btn = $('button[type="submit"]', form);
    form.addEventListener('submit', function (e) {
      if (!window.fetch || !window.FormData) return;
      e.preventDefault();
      if (btn.getAttribute('aria-disabled')) return;
      status.className = 'form-status'; status.textContent = 'Sending...';
      btn.setAttribute('aria-disabled', 'true');
      fetch(form.action, { method: 'POST', body: new FormData(form), headers: { 'X-GeoTag-Client': 'web' }, credentials: 'omit' })
        .then(function (r) { return r.json().catch(function () { return { ok: false, msg: 'Something went wrong. Please email hello@konkomaji.com.' }; }); })
        .then(function (d) {
          status.className = 'form-status ' + (d.ok ? 'ok' : 'err');
          status.textContent = d.msg;
          if (d.ok) { form.reset(); if (t) t.value = String(Math.floor(Date.now() / 1000)); }
        })
        .catch(function () { status.className = 'form-status err'; status.textContent = 'No connection. Please try again, or email hello@konkomaji.com.'; })
        .then(function () { btn.removeAttribute('aria-disabled'); });
    });
  });
  // Without JavaScript the server redirects back with ?sent= or ?error=; show that here too.
  (function () {
    var q = new URLSearchParams(location.search), sent = q.get('sent'), err = q.get('error');
    if (!sent && !err) return;
    var form = $(sent === 'tester' || location.hash === '#beta' ? '#beta form' : '#contact form');
    if (!form) return;
    var st = $('.form-status', form);
    st.className = 'form-status ' + (sent ? 'ok' : 'err');
    st.textContent = sent ? (sent === 'tester' ? "You're on the list. I'll send the invitation by email." : 'Thanks, your message was sent.') : 'Your message was not sent. Please try again, or email hello@konkomaji.com.';
  })();


});
