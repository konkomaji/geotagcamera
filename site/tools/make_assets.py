"""One-off image generator for the website (needs Pillow; build.py does not).

Writes favicons from the store icon. The share images come from shots.py.
Run from anywhere:  python site/tools/make_assets.py
The outputs are committed, so this only needs re-running when the icon changes.
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SITE = ROOT / "site"
ICON_SRC = ROOT / "fastlane/metadata/android/en-US/images/icon.png"
ICONS = SITE / "assets/icons"


def favicons():
    ICONS.mkdir(parents=True, exist_ok=True)
    src = Image.open(ICON_SRC).convert("RGBA")
    for size, name in [(32, "favicon-32.png"), (180, "apple-touch-icon.png"),
                       (192, "icon-192.png"), (512, "icon-512.png")]:
        img = src.resize((size, size), Image.LANCZOS)
        if name == "apple-touch-icon.png":
            img = img.convert("RGB")  # iOS ignores alpha
        img.save(ICONS / name, optimize=True)


if __name__ == "__main__":
    favicons()
    print("icons written")
