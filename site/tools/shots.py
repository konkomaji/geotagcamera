"""Make every picture that comes from the site's own code: stamped photos, stills of the 3D scene, share images.

    python site/tools/shots.py photos      stamped example photos            -> assets/photos/
    python site/build.py --no-zip
    python site/tools/shots.py stills      the scene, for phones that can't draw it -> assets/scene/
    python site/tools/shots.py og          share images, 1200x630            -> assets/og/
    python site/build.py

Needs Playwright, Pillow and Edge. Run again when a photo, the stamp, the scene or a page's first screen changes.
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
STILLS = {"photo": ("index.html", 0), "zero": ("index.html", 1), "files": ("index.html", 3), "mark": ("support/index.html", 1),
          "blocks": ("download/index.html", 0), "open": ("add-location-to-photo/index.html", 0), "lost": ("404.html", 0)}
PAGES = {"home": "index.html", **{n: n + "/index.html" for n in (
    "free-gps-map-camera", "is-gps-map-camera-safe", "add-location-to-photo", "check-geotagged-photo", "download", "support")}}


class Quiet(SimpleHTTPRequestHandler):
    def log_message(self, *a):
        pass


def serve(root):
    s = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(Quiet, directory=str(root)))
    threading.Thread(target=s.serve_forever, daemon=True).start()
    return f"http://127.0.0.1:{s.server_port}/"


def data_image(url):
    return Image.open(io.BytesIO(base64.b64decode(url.split(",", 1)[1])))


BAKE = """async () => {
  const {photo, load, STAMPS} = await import('/assets/scene.js');
  await Promise.all(['600 11px Poppins','500 11px Poppins','400 11px Poppins','500 11px StampMono','700 11px StampMono'].map(f => document.fonts.load(f)));
  const c = () => document.createElement('canvas'), out = {}, src = n => load('/src/photos/' + n + '.webp');
  for (const [n, r] of [['repair', 1.5], ['metro', 4/3], ['campus', 4/3]]) out[n] = photo(c(), await src(n), await src(n + '-map'), STAMPS[n], r, {px: 1200}).toDataURL('image/png');
  for (const n of ['repair', 'metro', 'campus', 'pier']) out[n + '-s'] = photo(c(), await src(n), await src(n + '-map'), STAMPS[n], 4/3, {px: 480, stamp: false}).toDataURL('image/png');
  // the app's own camera screen, with the example photo in its viewfinder
  const k = c(); k.width = 1080; k.height = 2400; const x = k.getContext('2d'), s = STAMPS.pier;
  x.drawImage(await src('screen'), 0, 0); x.save(); x.beginPath(); x.roundRect(0, 295, 1080, 1440, 16); x.clip();
  x.drawImage(photo(c(), await src('pier'), await src('pier-map'), {...s, lines: s.lines.slice(0, 4)}, .75, {px: 1080}), 0, 295); x.restore();
  x.fillStyle = 'rgba(20,22,25,.72)'; x.beginPath(); x.roundRect(32, 326, 402, 84, 42); x.fill(); x.fillStyle = x.strokeStyle = '#56CB98';
  x.beginPath(); x.arc(80, 368, 9, 0, 7); x.fill(); x.lineWidth = 4; x.beginPath(); x.arc(80, 368, 17, 0, 7); x.stroke();
  x.font = '500 34px Poppins'; x.fillStyle = '#F5F7F8'; x.fillText('Location locked', 114, 380); out.viewfinder = k.toDataURL('image/png');
  return out }"""


def photos(b):
    g = b.new_page()
    base = serve(SITE)
    g.route("**/bake", lambda r: r.fulfill(body='<!doctype html><link rel="stylesheet" href="/assets/site.css">', content_type="text/html"))
    g.goto(base + "bake")
    for name, url in g.evaluate(BAKE).items():
        im = data_image(url).convert("RGB")
        if name == "viewfinder":
            im = im.resize((720, 1600), Image.LANCZOS)
        im.save(A / "photos" / f"{name}.webp", quality=62 if name.endswith("-s") else 74, method=6)
        if name in ("repair", "metro", "campus"):
            im.resize((720, round(720 * im.height / im.width)), Image.LANCZOS).save(A / "photos" / f"{name}-m.webp", quality=66, method=6)
    for n in [*STILLS, "land-day", "land-night"]:  # the first build needs a file to point at
        if not (A / "scene" / f"{n}.webp").exists():
            Image.new("RGBA", (8, 10)).save(A / "scene" / f"{n}.webp")
    for n in PAGES:
        if not (A / "og" / f"{n}.jpg").exists():
            Image.new("RGB", (1200, 630)).save(A / "og" / f"{n}.jpg")


def ready(g, base, path):
    g.goto(base + path + "#soft")
    g.wait_for_function("document.documentElement.classList.contains('gl')", timeout=60000)


def stills(b):
    base = serve(SITE / "dist") + "geotagcamera/"
    g = b.new_page(viewport={"width": 1600, "height": 1000}, reduced_motion="reduce")
    for name, (path, i) in STILLS.items():
        ready(g, base, path)
        data_image(g.evaluate(f"document.querySelector('.land canvas').snap({i}, 760)")).save(A / "scene" / f"{name}.webp", quality=80, method=6)
    ready(g, base, "404.html")
    g.add_style_tag(content="body>*:not(.land){visibility:hidden}.stage{display:none}")
    for tone in ("day", "night"):
        g.evaluate(f"document.documentElement.dataset.tone='{tone}'")
        g.wait_for_timeout(900)
        Image.open(io.BytesIO(g.screenshot())).convert("RGB").save(A / "scene" / f"land-{tone}.webp", quality=66, method=6)


def og(b):
    base = serve(SITE / "dist") + "geotagcamera/"
    g = b.new_page(viewport={"width": 1200, "height": 630}, reduced_motion="reduce")
    for name, path in PAGES.items():
        ready(g, base, path)
        g.add_style_tag(content=".top nav,.top .btn,.top .ico{display:none!important}.head{padding:10px 0 60px!important}.head .stage{height:480px!important}")
        g.wait_for_timeout(900)
        Image.open(io.BytesIO(g.screenshot())).convert("RGB").save(A / "og" / f"{name}.jpg", quality=86, optimize=True, progressive=True)


if __name__ == "__main__":
    with sync_playwright() as p:
        browser = p.chromium.launch(channel="msedge", args=["--enable-unsafe-swiftshader"])
        for job in sys.argv[1:] or ["photos"]:
            {"photos": photos, "stills": stills, "og": og}[job](browser)
        browser.close()
