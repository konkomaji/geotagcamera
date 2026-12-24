/* GeoTag Camera website script.
   No cookies, no tracking, no third-party requests. The only network call is
   the form you send, to this site's own api/. The only thing stored is your day/night choice, in
   localStorage, on your device. Pages can be read without this script; it
   adds the 3D scene (assets/scene.js), and the demonstrations. */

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
})();

document.addEventListener('DOMContentLoaded', function () {
  var root = document.documentElement;
  var $ = function (s, el) { return (el || document).querySelector(s); };
  var $$ = function (s, el) { return Array.prototype.slice.call((el || document).querySelectorAll(s)); };
  var reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  var siteRoot = document.body.getAttribute('data-root') || '';

  /* ---------- day and night: your choice first, then the section on screen ---------- */
  var toggles = $$('.tone'), nights = $$('[data-night]'), header = $('.top'), hero = $('.hero');
  function tone() {
    var chosen = root.getAttribute('data-theme'), h = window.innerHeight, end = window.scrollY + h > document.documentElement.scrollHeight - 4;
    var night = chosen ? chosen === 'dark' : window.matchMedia('(prefers-color-scheme: dark)').matches || nights.some(function (s) { var r = s.getBoundingClientRect(); return r.top <= h * .3 && r.bottom > h * .4 || end && s.tagName === 'FOOTER'; });
    var next = night ? 'night' : 'day';
    if (root.getAttribute('data-tone') !== next) root.setAttribute('data-tone', next);
    toggles.forEach(function (b) { b.setAttribute('aria-label', night ? 'Switch to day' : 'Switch to night'); });
  }
  toggles.forEach(function (b) { b.addEventListener('click', function () {
    var next = root.getAttribute('data-tone') === 'night' ? 'light' : 'dark';
    root.setAttribute('data-theme', next);
    try { localStorage.setItem('theme', next); } catch (e) {}
    tone();
  }); });

  /* ---------- scroll: header, tone, and the hero photo coming apart ---------- */
  var parts = $$('.parts li'), stage = hero && $('.stage', hero);
  function onScroll() {
    if (header) header.classList.toggle('on', window.scrollY > (hero ? Math.max(8, hero.offsetHeight - window.innerHeight) : 8));
    tone();
    if (!hero) return;
    var room = hero.offsetHeight - window.innerHeight, v = room > 80 ? Math.max(0, Math.min(1, window.scrollY / room * 1.3)) : 0;
    stage.dataset.open = v.toFixed(3);
    hero.classList.toggle('apart', v > .3);
    parts.forEach(function (l, i) { l.classList.toggle('on', v > [.3, .5, .72][i]); });
  }
  window.addEventListener('scroll', onScroll, { passive: true });
  window.addEventListener('resize', onScroll);
  onScroll();
  var apart = $('#apart');
  if (apart) apart.addEventListener('click', function () { window.scrollTo({ top: (hero.offsetHeight - window.innerHeight) * .85, behavior: reduced ? 'auto' : 'smooth' }); });

  /* ---------- menu ---------- */
  var menuBtn = $('#menu');
  if (menuBtn) {
    var setMenu = function (open) { header.classList.toggle('open', open); menuBtn.setAttribute('aria-expanded', String(open)); menuBtn.setAttribute('aria-label', open ? 'Close menu' : 'Open menu'); if (open) $('nav a', header).focus(); };
    header.addEventListener('focusout', function (e) { if (e.relatedTarget && !header.contains(e.relatedTarget)) setMenu(false); });
    menuBtn.addEventListener('click', function () { setMenu(!header.classList.contains('open')); });
    $$('nav a', header).forEach(function (a) { a.addEventListener('click', function () { setMenu(false); }); });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape' && header.classList.contains('open')) { setMenu(false); menuBtn.focus(); } });
  }

  /* ---------- controls that move an object in the scene ---------- */
  var press = function (group, b) { $$('button', group).forEach(function (x) { x.setAttribute('aria-pressed', String(x === b)); }); };
  $$('[data-edit-for]').forEach(function (g) {
    var st = document.getElementById(g.getAttribute('data-edit-for')), box = $('.verdict', g.parentNode);
    $$('[data-set]', g).forEach(function (b) {
      b.addEventListener('click', function () {
        var k = b.getAttribute('data-set'); st.dataset.edit = k; press(g, b);
        box.classList.toggle('bad', !!k);
        $('strong', box).textContent = k ? 'Edited after signing' : 'Unaltered since signing';
        $('p', box).textContent = k ? 'This photo carries a GeoTag proof, but its pixels or its GPS location and time no longer match it.' : 'The image, including its stamp, and its GPS location and time match the signature exactly.';
      });
    });
  });
  $$('[data-format-for]').forEach(function (g) {
    var st = document.getElementById(g.getAttribute('data-format-for')), out = $('.format', g.parentNode), rows = $('.rows', g.parentNode);
    rows.hidden = true;
    $$('button', g).forEach(function (b) { b.addEventListener('click', function () { st.dataset.format = b.getAttribute('data-set'); rows.hidden = b.getAttribute('data-set') !== 'csv'; press(g, b); out.textContent = b.getAttribute('data-say'); }); });
  });
  $$('[data-steps-for]').forEach(function (g) {
    var st = document.getElementById(g.getAttribute('data-steps-for'));
    $$('button', g).forEach(function (b) { b.addEventListener('click', function () { st.dataset.open = b.getAttribute('data-set'); press(g, b); }); });
  });
  var fix = $('#fix');
  if (fix) $$('.head .btn').forEach(function (b) { b.addEventListener('click', function () { fix.dataset.lost = ''; }); });
  $$('[data-stage="zero"]').forEach(function (s) {
    var x; s.addEventListener('pointerdown', function (e) { x = e.clientX; });
    s.addEventListener('click', function (e) { if (Math.abs(e.clientX - x) < 6) { if (s.dataset.lost) s.dataset.lost = ''; else s.dataset.hit = '1'; } });
  });

  /* ---------- the 3D scene: after the page has loaded, and only where the phone can draw it ---------- */
  var land = $('.land'), form = $('.build form');
  var nav = navigator.connection || {}, weak = nav.saveData || (navigator.deviceMemory && navigator.deviceMemory <= 2);
  if (form) form.addEventListener('submit', function (e) { e.preventDefault(); });
  var wake = function () {
    import(new URL(document.body.getAttribute('data-scene'), document.baseURI).href).then(function (m) {
      if (form) { // the stamp demonstration loads its own photo, so wait until it is near
        var go = function () { m.builder(form, $('.build canvas'), siteRoot); };
        if (weak || !window.IntersectionObserver) go();
        else { var io = new IntersectionObserver(function (e) { if (e[0].isIntersecting) { io.disconnect(); go(); } }, { rootMargin: '600px' }); io.observe(form); }
      }
      if (weak) return;
      var c = document.createElement('canvas'); c.setAttribute('aria-hidden', 'true'); land.appendChild(c);
      return m.start(c, siteRoot).catch(function () { root.classList.remove('gl'); c.remove(); });
    }).catch(function () { /* the still pictures stay */ });
  };
  if (weak) { if (form) form.addEventListener('input', wake, { once: true }); }
  else if (document.readyState === 'complete') wake(); else window.addEventListener('load', function () { (window.requestIdleCallback || setTimeout)(wake); });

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
      entries.forEach(function (e) {
        if (e.isIntersecting) { tocLinks.forEach(function (a) { a.classList.remove('active'); }); var a = map[e.target.id]; if (a) a.classList.add('active'); }
      });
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
