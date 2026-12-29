"""Make every picture that comes from the site's own code: stamped photos, the drawing for browsers without scripts, share images.

    python site/tools/shots.py photos      stamped example photos            -> assets/photos/
    python site/build.py --no-zip
    python site/tools/shots.py og          share images, 1200x630            -> assets/og/
    python site/build.py

Needs Playwright, Pillow and Edge. Run again when a photo, the stamp, the drawing or OG_CARDS in build.py changes.
"""
import base64
import functools
import io
import sys
import threading
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

from PIL import Image
from playwright.sync_api import sync_playwright

SITE = Path(__file__).resolve().parent.parent
A = SITE / "assets"
SIZES = {"repair": (1.5, 1200, 720), "metro": (4 / 3, 1200, 720), "campus": (4 / 3, 1200, 720), "pier": (3 / 4, 960, 540)}  # ratio, width, small width


class Quiet(SimpleHTTPRequestHandler):
    def log_message(self, *a):
        pass


def serve(root):
    s = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(Quiet, directory=str(root)))
    threading.Thread(target=s.serve_forever, daemon=True).start()
    return f"http://127.0.0.1:{s.server_port}/"


def data_image(url):
    return Image.open(io.BytesIO(base64.b64decode(url.split(",", 1)[1])))


BAKE = """async sizes => {
  const {photo, load, fonts, STAMPS} = await import('/assets/stamp.js');
  await fonts();
  const c = () => document.createElement('canvas'), out = {}, src = n => load('/src/photos/' + n + '.webp');
  for (const [n, [ratio, px]] of Object.entries(sizes)) out[n] = photo(c(), await src(n), await src(n + '-map'), STAMPS[n], ratio, px).toDataURL('image/png');
  out['metro-plain'] = photo(c(), await src('metro'), null, null, 4 / 3, 1200).toDataURL('image/png');
  const d = document.createElement('canvas'); d.style.cssText = 'width:360px;height:470px;--fg:#16181a;--bg:#f7f6f4;--dot:#2fa878'; document.body.append(d);
  await new Promise(async done => (await import('/assets/land.js')).land(d, {still: true, view: () => ({S: 1, OX: 0, OY: 0}), onshot: done}));
  out.drawing = d.toDataURL('image/png');
  return out }"""


def photos(b):
    g = b.new_page(device_scale_factor=2)
    base = serve(SITE)
    g.route("**/bake", lambda r: r.fulfill(body='<!doctype html><link rel="stylesheet" href="/assets/site.css">', content_type="text/html"))
    g.goto(base + "bake")
    for name, url in g.evaluate(BAKE, SIZES).items():
        im = data_image(url)
        if name != "drawing":
            im = im.convert("RGB")
        im.save(A / "photos" / f"{name}.webp", quality=76, method=6)
        if name in SIZES:
            w = SIZES[name][2]
            im.resize((w, round(w * im.height / im.width)), Image.LANCZOS).save(A / "photos" / f"{name}-m.webp", quality=72, method=6)
    Image.open(SITE / "src/photos/metro-map.webp").save(A / "photos/metro-map.webp", quality=80)


CARD = """<!doctype html><link rel="stylesheet" href="/assets/site.css"><style>
body{{width:1200px;height:630px;overflow:hidden;display:grid;grid-template-columns:1fr {col}px;gap:56px;align-items:center;padding:0 72px}}
h1{{font-size:{size}px;line-height:1.08}}p{{font-size:30px;line-height:1.35;color:var(--mut);margin-top:22px}}
.b{{display:flex;align-items:center;gap:14px;font-weight:600;font-size:27px;margin-bottom:34px}}.b svg{{width:42px}}
.u{{font-size:23px;margin-top:34px;color:var(--ok);font-weight:500}}.phone{{align-self:end;height:570px;border-radius:34px 34px 0 0}}.vf{{margin:16px}}</style>
<div><div class="b"><svg viewBox="-3 -3 56 56"><rect width="50" height="50" rx="16" fill="none" stroke="currentColor" stroke-width="4.5"/><circle cx="25" cy="25" r="7.5" class="mark-dot"/></svg>GeoTag Camera</div>
<h1>{head}</h1><p>{line}</p><p class="u">konkomaji.com/geotagcamera</p></div><div class="{cls}"><img src="/{src}.webp"></div>"""


def og(b):
    sys.path.insert(0, str(SITE))
    from build import OG_CARDS
    base = serve(SITE / "dist" / "geotagcamera")
    g = b.new_page(viewport={"width": 1200, "height": 630}, reduced_motion="reduce")
    for slug, (head, line, pic) in OG_CARDS.items():
        shot = pic.startswith("screens")
        page = CARD.format(col=330 if shot else 540, size=64 if len(head) < 45 and shot else 54 if len(head) < 45 else 47, head=head, line=line, cls="phone" if shot else "vf", src="assets/" + pic)
        g.route("**/card", lambda r: r.fulfill(body=page, content_type="text/html"))
        g.goto(base + "card")
        g.evaluate("document.fonts.ready")
        Image.open(io.BytesIO(g.screenshot())).convert("RGB").save(A / "og" / f"{slug.strip('/') or 'home'}.jpg", quality=88, optimize=True, progressive=True)
        g.unroute("**/card")


if __name__ == "__main__":
    with sync_playwright() as p:
        browser = p.chromium.launch(channel="msedge")
        for job in sys.argv[1:] or ["photos"]:
            {"photos": photos, "og": og}[job](browser)
        browser.close()
