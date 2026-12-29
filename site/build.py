#!/usr/bin/env python3
"""Build the GeoTag Camera website (standard library only).

    python site/build.py            build, check, zip
    python site/build.py --no-zip   build and check only

Output:
    site/dist/geotagcamera/          the site, ready for public_html/geotagcamera/
    site/dist/geotagcamera-site.zip  the same, zipped (zip root = folder contents)
    site/dist/github-pages/          tiny redirect site for konkomaji.github.io/geotagcamera/

Privacy, terms, licences and changelog pages are generated from the repository's
markdown and licence files on every build, so they never drift from the app.
"""
import datetime
import hashlib
import html
import json
import re
import shutil
import struct
import subprocess
import sys
import zipfile
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import quote, urljoin, urlsplit

SITE = Path(__file__).resolve().parent
REPO_ROOT = SITE.parent
DIST = SITE / "dist"
OUT = DIST / "geotagcamera"
PAGES_OUT = DIST / "github-pages"
ZIP_PATH = DIST / "geotagcamera-site.zip"

BASE_URL = "https://konkomaji.com/geotagcamera/"
BASE_PATH = "/geotagcamera/"
REPO_URL = "https://github.com/konkomaji/geotagcamera"
EMAIL = "hello@konkomaji.com"
FDROID_URL = "https://f-droid.org/packages/com.geotagcamera.geotagginglocationonphoto/"
YEAR = "2026"


VERSION = "1.4.7"  # the published release; change it together with the APK sizes (README, Update)
BUILD_DATE = datetime.date.today().isoformat()
TODAY = datetime.date.today().isoformat()

# --------------------------------------------------------------------------------------
# Content that appears in more than one place
# --------------------------------------------------------------------------------------

# FAQ: rendered on the home page and as FAQPage JSON-LD from this one list.
FAQ = [
    ("Is GeoTag Camera really free, with no ads or subscriptions?",
     "Yes. It's open source under the GPL, version 3 or later, and every feature works without paying. There are no ads "
     "and nothing is locked. The GitHub and F-Droid versions contain no analytics or trackers at all; the Google Play "
     "version can send anonymous usage statistics only if you agree. Buying me a coffee is optional and unlocks nothing."),
    ("Does it work without an internet connection?",
     "Yes. Taking, stamping, signing and verifying photos need no connection. Addresses come from your phone's "
     "built-in geocoder, which usually needs the network, so I cache them on the phone: out of signal, the stamp uses "
     "an address already looked up close by, if there is one, and the Plus Code is always worked out on the device. The map works "
     "offline for places you've already shot in, and you can save an area of 2 to 300 km around a place before a trip."),
    ("What data does it collect?",
     "Nothing is sent to me unless you send a problem report yourself. Location is only used while the camera screen is "
     "visible. The stamp map downloads OpenStreetMap tiles for your area from OpenFreeMap (no account, no key) and keeps "
     "them on the phone. The weather chip is off by default; if you turn it on, your position is rounded to about 1 km "
     "before it goes to Open-Meteo. Address lookup uses your phone's own geocoder, which on phones with Google services "
     "is usually Google's. App data is kept out of cloud backups and device transfers. The Google Play version also asks "
     "once whether you want to share anonymous usage statistics; both choices start switched off."),
    ("Do I need Google Play services?",
     "Not for the GitHub and F-Droid versions. Since 1.4.0 the app gets your location from Android's own location services, so it runs on phones without "
     "Google, including de-Googled ones. Without a geocoder on the phone the stamp still shows coordinates and the Plus Code."),
    ("How does the tamper-evident photo feature work?",
     "Every photo's image data is hashed with SHA-256 and signed together with the capture latitude, longitude and time, "
     "using a private key created on your phone in the Android Keystore. The hash, signature and public key are embedded "
     "in the photo, so the app can later check that the pixels, including the burned-in stamp, and the signed location and "
     "time haven't changed. It doesn't prove who took the photo or that the GPS was right, and re-compressing the photo "
     "breaks the check. If the location comes from a mock-location app, or the phone's key store does not work, the photo is saved without a signature "
     "and the app tells you."),
    ("Can I verify a photo that someone else sent me?",
     "Yes. The proof travels inside the photo, so anyone with the app can verify it on any phone, offline. The result shows "
     "a short fingerprint of the signing key and whether it is your own phone's key, so you can compare it with the "
     "fingerprint the sender gives you. Ask for the original file: messaging apps often recompress photos."),
    ("Which APK should I download?",
     "Most phones need the arm64-v8a file (19.3 MB). Older 32-bit phones need armeabi-v7a (16.2 MB). Chromebooks and emulators need x86_64 (19.7 MB). "
     "If you're not sure, the universal file (50.5 MB) works on all of them. On F-Droid you don't choose: it picks the right one."),
    ("Why won't it install over my old version 1.3.0?",
     "Versions up to 1.3.0 were signed with a development key and 1.4.0 uses the project's permanent key, so Android "
     "treats them as different apps. Uninstall the old version first, then install the current one. Your photos stay in the gallery "
     "and still verify, and Gallery, Import photos re-adds them to the in-app list. Later updates install in place."),
    ("Is it on F-Droid or Google Play?",
     "It is on F-Droid now. F-Droid builds the app from the public source, and the APK carries the same signature as the one on GitHub, so you can switch "
     "between the two without reinstalling. The Google Play version is not public yet. The app is not published anywhere else, so an APK from any other "
     "site is not from this project."),
    ("Android says \"App not installed as package conflicts with an existing package\". What now?",
     "The GeoTag Camera already on your phone was signed with a different key, so Android won't update it with this "
     "APK. That happens when you switch between the Google Play version (signed by Google) and the GitHub or F-Droid "
     "version, or over a test build. Uninstall the installed copy, then install the new one. Photos in your gallery "
     "stay there and still verify, and Gallery, Import photos adds them back to the in-app list. Projects and settings "
     "are not carried over."),
    ("Is the APK really built from the public source code?",
     "Yes, and you can check it. From 1.4.1 the build is reproducible: building a tagged version from the GitHub source "
     "gives a byte-identical APK. A CI job rebuilds every release on Debian with OpenJDK 17 and 21 and compares it with "
     "the published APK. F-Droid also rebuilds each version itself, and publishes it only if its file matches."),
    ("How do I add GPS location and time to photos on Android?",
     "Install GeoTag Camera, allow camera and location, wait for Location locked, and take the photo. The place, address, "
     "coordinates, date and time (and a small map) are burned into the image, and the same location and time are written "
     "to the photo's EXIF data. Photos are saved to your gallery in Pictures/GeoTagCamera."),
    ("Is GeoTag Camera an alternative to GPS Map Camera or Timestamp Camera?",
     "Yes, for the same job: a camera that puts location, address, map and time on the photo. The differences are that "
     "GeoTag Camera is free and open source with no ads, subscriptions or trackers, works without Google Play services, "
     "keeps its map available offline, and signs every photo so edits can be detected later."),
    ("Can I stamp a photo I already took?",
     "Yes, if its file holds a location and a date. In the gallery, choose Import photos and pick JPEG photos from another camera app. GeoTag Camera makes "
     "a stamped copy and leaves the original as it is. The copy is marked \"Imported from\" and \"not verified\" and is not signed, because the app did not see the photo being taken."),
    ("Can I export photo locations to Excel, Google Earth or QGIS?",
     "Yes. In the gallery, choose a project or select photos, then Export locations: CSV opens in Excel and Google Sheets, "
     "KML in Google Earth, and GeoJSON in QGIS or ArcGIS. You can also build a PDF site report with an overview map."),
    ("How do I report a bug, with a screenshot?",
     "In the app, open Settings, Help and reports. Type what happened, add up to three screenshots or a screen recording, "
     "and press Send: it goes straight to the developer. Screenshots have their hidden data, including GPS, removed before "
     "sending. You can also email hello@konkomaji.com or open an issue on GitHub."),
    ("Why does my GPS camera app show the wrong address?",
     "Many apps reuse the address from wherever you last were, so the map pin is right but the text is stale. GeoTag Camera "
     "looks the address up again as soon as you move about 30 metres, and it never stamps a GPS fix older than 30 seconds. "
     "With no signal it uses an address already looked up close by, if there is one, and the Plus Code is always worked out on the phone."),
    ("Can a GPS stamp on a photo be faked?",
     "A stamp alone can be: anyone can type text onto an image or use a fake-GPS app. GeoTag Camera signs every photo on the "
     "phone, so any later edit to the image, location or time shows up when it's verified, and it never signs a location that "
     "comes from a mock-location app. It still can't prove who held the phone."),
    ("Does the app take a photo by itself, stop my music or run in the background?",
     "It only takes a photo when you press the shutter, it doesn't stop your music, and it uses location only while the camera screen is open. "
     "One thing can run in the background: after you send a problem report, the app checks for an answer about every six hours."),
    ("How can I test the Google Play version early?",
     "Leave your Google account email on the support page and I'll send you an invitation. The address is used only for that and deleted on request."),
    ("Who is it built for?",
     "College students documenting fieldwork, land and infrastructure surveyors, inspectors, NGO and government field "
     "staff, and anyone who needs to show exactly where and when a photo was taken. The Field and Professional setups "
     "cover the two ends of that range."),
    ("Can I put my college or organisation's name on the stamp?",
     "Yes, with a logo, a fixed custom line such as a contract number, and a hand-drawn signature. None of it is behind a paywall."),
    ("Which languages does the app speak?",
     "English is built in. In Settings, Appearance and language, you can download Bengali (India), Tamil, Chinese (Simplified), Japanese, "
     "Korean, Indonesian, Vietnamese, Spanish, Portuguese (Brazil), French, German, Italian, Russian or Turkish. A language is a small "
     "text file from this website. After that it works with no signal, in the app, on the stamp and in reports."),
    ("Do I need to sign up or make an account?",
     "No. There is no account, no login and no email address to give. Install the app, allow the camera and location, and take a photo. "
     "Your photos stay on your phone unless you share them."),
]

# The questions on the "free GPS map camera" page. Not repeated elsewhere, so search engines see one source.
GUIDE_FAQ = [
    ("What is the best free GPS map camera without ads?",
     "It depends on what you need. If you want the map, address and time printed on the photo with no ads, no account and no paid version, "
     "GeoTag Camera does that on Android 10 and newer. If you only need the location hidden inside the file, the free and open-source Open Camera is also ad-free."),
    ("Is there a GPS camera app that works without login?",
     "Yes. GeoTag Camera has no login. It opens on the camera after you allow the camera and location."),
    ("Can I remove the app name from the stamp for free?",
     "Yes. Turn off App mark in the stamp settings. No other part of the app is locked either."),
    ("Is GeoTag Camera on iPhone?",
     "No. It is an Android app only. Apps with a similar name on the App Store are made by other developers."),
    ("Is GeoTag Camera open source?",
     "Yes. The code is on GitHub under the GNU GPL, version 3 or later. Anyone can read it, or build the same APK from it."),
]

# The questions shown on the home page; the support page has all of them.
def pick(*starts):
    return [next(f for f in FAQ if f[0].startswith(s)) for s in starts]


HOME_FAQ = pick("Is GeoTag Camera really free", "Do I need to sign up", "Does it work without", "What data does", "Can I stamp a photo", "Is it on F-Droid", "Is GeoTag Camera an alternative")

# The guides, linked from the home page and from each other: slug, title, what the reader gets, first published.
GUIDES = [
    ("add-location-to-photo/", "Add the GPS location to a photo", "Three steps for a new photo, and what to do with an old one.", "2026-12-24"),
    ("check-geotagged-photo/", "Check if a photo was edited", "Try it on the page. Then check a photo that someone sent you.", "2026-12-24"),
    ("offline-gps-camera/", "Take GPS photos with no signal", "What to save the day before, and what the stamp shows without a connection.", "2026-12-29"),
    ("export-photo-locations/", "Open photo locations in Excel, Google Earth or QGIS", "Which file you need, and how to open it.", "2026-12-29"),
    ("free-gps-map-camera/", "Compare GeoTag Camera with GPS Map Camera", "What each one charges for, line by line.", "2026-12-24"),
    ("is-gps-map-camera-safe/", "Find out if a GPS camera is safe", "Five checks for any app, before you install it.", "2026-12-24"),
]


def guides_html(slug):
    return "<ul>" + "".join(f'<li><a href="{{{{root}}}}{g}"><b>{t}</b><span>{d}</span></a></li>' for g, t, d, _ in GUIDES if g != slug) + "</ul>"

SAFE_FAQ = [
    ("Is a GPS map camera app safe to use?",
     "It can be. The app needs your camera and your location to do its job, so what matters is what else it does with them. Check whether it shows ads, whether it shares "
     "location with other companies, whether it needs an account, and whether you can read its code."),
    ("Does a GPS camera app share my location?",
     "Many need the internet for the map and the address, and those requests show roughly where you are. An app with ads may also share data with ad companies. The Data safety section on "
     "Google Play says what the developer declares."),
    ("Is it safe to post a geotagged photo?",
     "Not if it shows where you live or where a child goes to school. The stamp prints the place on the picture, and the file can also carry the exact coordinates in its EXIF data. "
     "Crop the stamp and remove the EXIF location before you post."),
    ("Does GeoTag Camera run in the background?",
     "It uses your location only while the camera screen is open, never in the background. The one background task is a check for an answer after you send a problem report."),
]
ADD_FAQ = [
    ("Can I add a location stamp to an old photo?",
     "Yes, if the photo's file holds a location and a date. In GeoTag Camera, open the gallery, choose Import photos and pick the JPEG. The app makes a stamped copy marked \"not verified\". "
     "If the file holds no location, you can write one into it on a computer, for example with ExifTool."),
    ("Why does my photo have no location?",
     "Usually the camera app had no location permission, the phone's location was off, or the app you received it through removed the EXIF data."),
    ("What is the difference between a geotag and a stamp?",
     "A geotag is hidden in the file and needs an app to read it. A stamp is printed on the picture, so everyone sees it, but it covers part of the image. GeoTag Camera writes both."),
    ("Does it work without a signal?",
     "Yes. GPS needs no mobile data. Without a connection you get coordinates, the Plus Code, the time and a signed photo. The address appears only near places already looked up, and the map from areas you saved."),
]
CHECK_FAQ = [
    ("Can I check a photo that was not taken with GeoTag Camera?",
     "You can read its location if the file still has EXIF data, but EXIF can be edited by anyone. The signature check works only for photos that carry a GeoTag Camera proof."),
    ("Why does the check fail on a photo nobody edited?",
     "A chat app probably compressed it. Compression changes the pixels, so the signature no longer matches. Ask the sender for the original file, sent as a document or by email."),
    ("Is a passed check legal proof?",
     "It is a technical fact, not a legal decision. It shows that the picture, location and time have not changed since a phone signed them. Whether that is accepted as evidence depends on the court, office or company."),
    ("Can someone fake the GPS and then sign the photo?",
     "GeoTag Camera does not sign a location that Android marks as mock. A phone that has been modified could still hide a fake location, so treat a pass as strong support, not as certainty."),
]
OFFLINE_FAQ = [
    ("Does GPS work without internet?",
     "Yes. Your phone finds its position from satellites. The internet only makes the first fix faster and brings maps and addresses."),
    ("Which GPS camera works offline on Android?",
     "GeoTag Camera takes, stamps, signs and checks photos without a connection, on Android 10 and newer. It is free. Save the map of your area first if you want the small map on the stamp."),
    ("Why is the address missing on my photo?",
     "A new address needs a connection. Without one the app uses an address it already looked up close by, if there is one. The coordinates and the Plus Code are always there."),
    ("How much space does an offline map need?",
     "The app shows it before you save. An area of 15 km around Kolkata with every street takes about 10 MB. Large areas are much smaller with \"Every street\" switched off."),
]
EXPORT_FAQ = [
    ("How do I get the GPS coordinates of many photos into Excel?",
     "Take the photos with GeoTag Camera, open its gallery, choose Export locations and then CSV. Each photo becomes one row with its latitude, longitude, time, place and note."),
    ("Can I open my photo locations in Google Earth?",
     "Yes. Export them as KML and open the file in Google Earth on a computer. Each photo becomes a pin with its note and time."),
    ("Are the photos inside the exported file?",
     "Not in CSV, KML or GeoJSON. Those hold the locations and the file names. The PDF report holds the photos themselves, two on a page."),
    ("Can I export photos from another camera app?",
     "Yes, after you import them. If the file of a JPEG photo holds a location and a date, Import photos makes a stamped copy, and that copy is part of your exports."),
]
FAQS = {"": HOME_FAQ, "support/": FAQ, "free-gps-map-camera/": GUIDE_FAQ, "is-gps-map-camera-safe/": SAFE_FAQ,
        "add-location-to-photo/": ADD_FAQ, "check-geotagged-photo/": CHECK_FAQ,
        "offline-gps-camera/": OFFLINE_FAQ, "export-photo-locations/": EXPORT_FAQ}

NAV = [
    ("Guides", "{{home}}#guides", None),
    ("What is free", "{{root}}free-gps-map-camera/", "free-gps-map-camera/"),
    ("Check a photo", "{{root}}check-geotagged-photo/", "check-geotagged-photo/"),
    ("Changelog", "{{root}}changelog/", "changelog/"),
    ("Support", "{{root}}support/", "support/"),
    ("Source code", REPO_URL, None),
]

PAGES = [
    dict(slug="", src="home.html", name="Home",
         title="Free GPS map camera for Android, no ads | GeoTag Camera",
         desc="Free GPS map camera that prints the address, map, coordinates and time on every photo, then signs it so a later change shows. No ads, no account."),
    dict(slug="free-gps-map-camera/", src="free-gps-map-camera.html", name="Free GPS map camera",
         title="Free GPS Map Camera alternative: no ads, no sign-up",
         desc="A free GPS Map Camera alternative for Android with no ads, no login and no paid version. Compare the two, line by line, before you install either."),
    dict(slug="is-gps-map-camera-safe/", src="is-gps-map-camera-safe.html", name="Is a GPS camera safe?",
         title="Is a GPS map camera app safe? 5 checks before you install",
         desc="A GPS camera sees your camera and your location. Check five things in five minutes: ads, data safety, permissions, account and source code."),
    dict(slug="add-location-to-photo/", src="add-location-to-photo.html", name="Add location to a photo",
         title="How to add GPS location to a photo on Android (3 steps)",
         desc="How to add GPS location to a photo: three steps to print the address, map, date and time on a new one, and how to stamp a photo you already have."),
    dict(slug="check-geotagged-photo/", src="check-geotagged-photo.html", name="Check a geotagged photo",
         title="How to check if a geotagged photo was edited",
         desc="Check if a geotagged photo was edited. Change one pixel of a signed photo here and watch the check fail, then check a photo that someone sent you."),
    dict(slug="offline-gps-camera/", src="offline-gps-camera.html", name="Offline GPS camera",
         title="Offline GPS camera for Android: geotag with no signal",
         desc="A free offline GPS camera prints the coordinates, time and a map on photos with no signal. What to save the day before, and what works offline."),
    dict(slug="export-photo-locations/", src="export-photo-locations.html", name="Export photo locations",
         title="Export photo GPS locations to Excel, KML or GeoJSON",
         desc="Export photo GPS locations to Excel (CSV), Google Earth (KML), QGIS (GeoJSON) or a PDF report. Which file to choose, and how to open it."),
    dict(slug="download/", src="download.html", name="Download",
         title=f"GeoTag Camera APK download {VERSION}, free for Android",
         desc=f"Get GeoTag Camera {VERSION} from GitHub or F-Droid. Free, for Android 10 or newer. Which file fits your phone, how to install it and how to check it."),
    dict(slug="changelog/", md="CHANGELOG.md", name="Changelog",
         title="GeoTag Camera changelog: release notes by version",
         desc="Every release of GeoTag Camera and what changed in it, from 1.0.0 to the current version.",
         lead=f"What changed in each release. The current version is {VERSION}. Generated from "
              f"<a href=\"{REPO_URL}/blob/main/CHANGELOG.md\">CHANGELOG.md</a>."),
    dict(slug="support/", src="support.html", name="Support",
         title="GeoTag Camera support: fix a problem or get in touch",
         desc="Answers on installing, wrong addresses and photos that do not verify. Report a problem with GeoTag Camera from the app, by email or on GitHub."),
    dict(slug="privacy/", md="PRIVACY.md", name="Privacy",
         title="Privacy policy | GeoTag Camera",
         desc="What GeoTag Camera keeps on your phone, and what leaves it. No account, no ads. No analytics from GitHub or "
              "F-Droid; optional on Google Play.",
         lead="The same policy that ships inside the app, under About &amp; legal."),
    dict(slug="terms/", md="TERMS.md", name="Terms",
         title="Terms of use | GeoTag Camera for Android",
         desc="Terms of use for GeoTag Camera: GPL-3.0-or-later licence, no warranty, and what a verified photo does and doesn't prove.",
         lead="Short, because the app is free software with no account and no service behind it."),
    dict(slug="licenses/", md="THIRD_PARTY_NOTICES.md", name="Licences",
         title="Licences and third-party notices | GeoTag Camera",
         desc="GeoTag Camera's licence (GPL-3.0-or-later) and the fonts, map data and libraries it uses, with full licence texts.",
         lead="GeoTag Camera is licensed under the GNU GPL, version 3 or later. These are the works it builds on, "
              "followed by the full licence texts.",
         heading="Licences and third-party notices"),
]
PAGE_404 = dict(slug="404.html", src="404.html", name="Not found",
                title="Page not found | GeoTag Camera",
                desc="This page doesn't exist. Go to the GeoTag Camera home page, download page or support page.")

# --------------------------------------------------------------------------------------
# Small markdown converter (enough for the repo's own docs)
# --------------------------------------------------------------------------------------

LICENSE_ANCHORS = {"LICENSE": "gpl-3-0"}


def license_anchor(filename):
    stem = Path(filename).stem
    return "license-" + re.sub(r"[^a-z0-9]+", "-", stem.lower()).strip("-")


def map_link(url, slug):
    """Repo-relative links become GitHub URLs, except licence files, which live on our licences page."""
    if re.match(r"^(https?:|mailto:|#)", url):
        return url
    path, _, frag = url.partition("#")
    path = path.lstrip("./") if path.startswith("./") else path
    path = path.rstrip("/")
    target = None
    if path == "LICENSE":
        target = LICENSE_ANCHORS["LICENSE"]
    elif path.startswith("LICENSES/") and path.endswith(".txt"):
        target = license_anchor(path)
    elif path == "LICENSES":
        target = "full-texts"
    if target:
        return f"#{target}" if slug == "licenses/" else "{{root}}licenses/#" + target
    is_dir = (REPO_ROOT / path).is_dir()
    gh = f"{REPO_URL}/{'tree' if is_dir else 'blob'}/main/{path}"
    return gh + (f"#{frag}" if frag else "")


def slugify(text, used):
    s = re.sub(r"<[^>]+>", "", text).strip().lower()
    s = re.sub(r"[^\w\- ]", "", s).replace(" ", "-")
    s = re.sub(r"-{2,}", "-", s).strip("-") or "section"
    base, n = s, 1
    while s in used:
        s = f"{base}-{n}"
        n += 1
    used.add(s)
    return s


def inline(text, slug):
    tokens = []

    def stash(value):
        tokens.append(value)
        return f"\x00{len(tokens) - 1}\x00"

    text = re.sub(r"`([^`]+)`", lambda m: stash(f"<code>{html.escape(m.group(1), quote=False)}</code>"), text)

    def link(m):
        label, url = m.group(1), m.group(2)
        href = map_link(url, slug)
        return stash(f'<a href="{html.escape(href)}">{emphasis(html.escape(label, quote=False))}</a>')

    text = re.sub(r"!?\[([^\]]+)\]\(([^)\s]+)\)", link, text)
    text = html.escape(text, quote=False)

    def autolink(m):
        url = m.group(0)
        trail = ""
        while url and url[-1] in ".,;:":
            trail = url[-1] + trail
            url = url[:-1]
        return stash(f'<a href="{url}">{url}</a>') + trail

    text = re.sub(r"https?://[^\s<>\x00]+", autolink, text)
    text = emphasis(text)
    while "\x00" in text:
        text = re.sub(r"\x00(\d+)\x00", lambda m: tokens[int(m.group(1))], text)
    return text


def emphasis(text):
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    text = re.sub(r"(?<![\*\w])\*(?!\s)(.+?)(?<!\s)\*(?!\*)", r"<em>\1</em>", text)
    return text


LIST_RE = re.compile(r"^(\s*)([-*+]|\d+\.)\s+(.*)$")
TABLE_SEP_RE = re.compile(r"^\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)*\|?\s*$")


def split_row(line):
    line = line.strip()
    if line.startswith("|"):
        line = line[1:]
    if line.endswith("|"):
        line = line[:-1]
    return [c.strip() for c in re.split(r"(?<!\\)\|", line)]


def md_to_html(text, slug, changelog=False):
    """Returns (title, body_html, [(level, id, text)])."""
    lines = text.replace("\r\n", "\n").split("\n")
    out, heads, used = [], [], set()
    title = None
    i, n = 0, len(lines)

    def is_block_start(line):
        return (line.startswith("#") or line.startswith("```") or LIST_RE.match(line)
                or line.startswith(">") or re.match(r"^(-{3,}|\*{3,})\s*$", line) or line.startswith("|"))

    while i < n:
        line = lines[i]
        if not line.strip():
            i += 1
            continue
        if line.startswith("```"):
            buf = []
            i += 1
            while i < n and not lines[i].startswith("```"):
                buf.append(lines[i])
                i += 1
            i += 1
            out.append("<pre><code>" + html.escape("\n".join(buf), quote=False) + "</code></pre>")
            continue
        m = re.match(r"^(#{1,6})\s+(.*?)\s*#*$", line)
        if m:
            level, raw = len(m.group(1)), m.group(2)
            i += 1
            if level == 1 and title is None:
                title = re.sub(r"[*`]", "", raw)
                continue
            level = max(2, level)
            cm = re.match(r"^\[?(\d+\.\d+\.\d+)\]?\s*-\s*(\d{4}-\d{2}-\d{2})$", raw) if changelog else None
            if cm:
                hid = "v" + cm.group(1).replace(".", "-")
                used.add(hid)
                label = f'{cm.group(1)} <span class="date">{cm.group(2)}</span>'
                plain = cm.group(1)
            else:
                label = inline(raw, slug)
                hid = slugify(label, used)
                plain = re.sub(r"<[^>]+>", "", label)
            heads.append((level, hid, plain))
            out.append(f'<h{level} id="{hid}">{label}<a class="anchor" href="#{hid}" '
                       f'aria-label="Link to this section">#</a></h{level}>')
            continue
        if re.match(r"^(-{3,}|\*{3,})\s*$", line):
            out.append("<hr>")
            i += 1
            continue
        if line.startswith("|") and i + 1 < n and TABLE_SEP_RE.match(lines[i + 1]):
            header = split_row(line)
            i += 2
            rows = []
            while i < n and lines[i].strip().startswith("|"):
                rows.append(split_row(lines[i]))
                i += 1
            th = "".join(f'<th scope="col">{inline(c, slug)}</th>' for c in header)
            body = "".join("<tr>" + "".join(f"<td>{inline(c, slug)}</td>" for c in r) + "</tr>" for r in rows)
            out.append(f'<div class="table-wrap"><table><thead><tr>{th}</tr></thead><tbody>{body}</tbody></table></div>')
            continue
        if line.startswith(">"):
            buf = []
            while i < n and lines[i].startswith(">"):
                buf.append(lines[i][1:].strip())
                i += 1
            out.append(f"<blockquote><p>{inline(' '.join(buf), slug)}</p></blockquote>")
            continue
        lm = LIST_RE.match(line)
        if lm:
            ordered = lm.group(2)[-1] == "."
            items = []
            while i < n:
                cur = lines[i]
                lm = LIST_RE.match(cur)
                if lm and (lm.group(2)[-1] == ".") == ordered:
                    items.append(lm.group(3))
                    i += 1
                elif cur.strip() and items and not is_block_start(cur):
                    items[-1] += " " + cur.strip()  # continuation line
                    i += 1
                elif not cur.strip() and i + 1 < n and LIST_RE.match(lines[i + 1]):
                    i += 1  # loose list
                else:
                    break
            tag = "ol" if ordered else "ul"
            out.append(f"<{tag}>" + "".join(f"<li>{inline(it, slug)}</li>" for it in items) + f"</{tag}>")
            continue
        buf = []
        while i < n and lines[i].strip() and not is_block_start(lines[i]):
            buf.append(lines[i].strip())
            i += 1
        if not buf:  # a line that looked like a block start but wasn't one (e.g. a lone '|')
            buf.append(lines[i].strip())
            i += 1
        if len(buf) > 1 and all(b.startswith("**") for b in buf):
            out.append("<p>" + "<br>".join(inline(b, slug) for b in buf) + "</p>")
        else:
            out.append(f"<p>{inline(' '.join(buf), slug)}</p>")
    return title, "\n".join(out), heads


# --------------------------------------------------------------------------------------
# Page shell
# --------------------------------------------------------------------------------------

MARK_SVG = ('<svg viewBox="0 0 200 200" aria-hidden="true" focusable="false">'
            '<path class="mark-frame" fill-rule="evenodd" d="M75,25 L125,25 A50,50 0 0 1 175,75 L175,125 A50,50 0 0 1 125,175 '
            'L75,175 A50,50 0 0 1 25,125 L25,75 A50,50 0 0 1 75,25 Z M75,39 L125,39 A36,36 0 0 1 161,75 L161,125 '
            'A36,36 0 0 1 125,161 L75,161 A36,36 0 0 1 39,125 L39,75 A36,36 0 0 1 75,39 Z"/>'
            '<circle class="mark-dot" cx="100" cy="100" r="18.75"/></svg>')

SUN = ('<svg class="sun" viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="4.5"/>'
       '<path d="M12 2v2.5M12 19.5V22M4.2 4.2l1.8 1.8M18 18l1.8 1.8M2 12h2.5M19.5 12H22M4.2 19.8l1.8-1.8M18 6l1.8-1.8"/></svg>')
MOON = ('<svg class="moon" viewBox="0 0 24 24" aria-hidden="true">'
        '<path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z"/></svg>')


def file_hash(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()[:10]


def png_size(path):
    with open(path, "rb") as f:
        head = f.read(24)
    if head[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return struct.unpack(">II", head[16:24])


def page_url(slug):
    return BASE_URL + ("" if slug == "" else slug)


def header_html(page):
    nav = "\n      ".join(
        f'<a href="{href}"{" aria-current=page" if slug is not None and slug == page["slug"] else ""}>{label}</a>' for label, href, slug in NAV)
    return f"""<a class="skip-link" href="#main">Skip to content</a>
<header class="top">
  <div class="wrap">
    <a class="brand" href="{{{{home}}}}">{MARK_SVG}<span>GeoTag Camera</span></a>
    <nav id="nav" aria-label="Main">
      {nav}
    </nav>
    <button class="ico tone js-only" type="button" aria-label="Switch to night">{SUN}{MOON}</button>
    <a class="btn" href="{{{{root}}}}download/">Download</a>
    <button class="ico" id="menu" type="button" aria-label="Open menu" aria-expanded="false" aria-controls="nav"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 7.5h18M3 16.5h18"/></svg></button>
  </div>
</header>"""


FOOT = [
    ("App", [("Download", "{{root}}download/"), ("What is free", "{{root}}free-gps-map-camera/"), ("Changelog", "{{root}}changelog/"), ("Get it on F-Droid", FDROID_URL)]),
    ("Guides", [("Add location to a photo", "{{root}}add-location-to-photo/"), ("Check a geotagged photo", "{{root}}check-geotagged-photo/"), ("Take photos with no signal", "{{root}}offline-gps-camera/"), ("Export photo locations", "{{root}}export-photo-locations/"), ("Is a GPS camera safe?", "{{root}}is-gps-map-camera-safe/")]),
    ("Help", [("Answers", "{{root}}support/#answers"), ("Report a problem", "{{root}}support/#report"), ("Send a message", "{{root}}support/#contact"), ("Report a security issue", "{{root}}support/#security"), (EMAIL, "mailto:" + EMAIL)]),
    ("Project", [("Source code on GitHub", REPO_URL), ("Privacy policy", "{{root}}privacy/"), ("Terms of use", "{{root}}terms/"), ("Licences and photo credits", "{{root}}licenses/"), ("Buy me a coffee", "https://www.buymeacoffee.com/konko")]),
]


def footer_html():
    cols = "\n".join(
        f'<nav aria-labelledby="foot-{i}"><h2 id="foot-{i}">{head}</h2><ul>' + "".join(f'<li><a href="{u}">{t}</a></li>' for t, u in items) + "</ul></nav>"
        for i, (head, items) in enumerate(FOOT))
    return f"""<footer class="foot cam">
  <div class="wrap">
    <div class="say"><h2>Take one photo. Read what it tells you.</h2>
        <div class="btns"><a class="btn" href="{{{{root}}}}download/">Download for Android</a><a class="btn alt" href="{{{{root}}}}support/">Get help</a></div></div>
  </div>
  <canvas class="strip" aria-hidden="true"></canvas>
  <div class="wrap">
    <div class="links">
{cols}
    </div>
    <div class="base">
      <a class="brand" href="{{{{home}}}}">{MARK_SVG}<span>GeoTag Camera</span></a>
      <p>Version {VERSION}, for Android 10 or newer. Free software under the GPL, version 3 or later. &copy; {YEAR} <a href="https://konkomaji.com/">Konko Maji</a>.</p>
      <p>This website sets no cookies and loads nothing from other servers. <a href="{{{{root}}}}licenses/#photo-credits">Photos by Biswarup Ganguly, CC BY 3.0</a>. Maps &copy; OpenStreetMap contributors.</p>
      <button class="ico tone" type="button" aria-label="Switch to night">{SUN}{MOON}</button>
    </div>
  </div>
</footer>"""


SCREENS = {
    "camera": "GPS map camera app on Android: the live stamp shows a map, address, latitude, longitude and time over a metro building site in Kolkata",
    "photo": "Geotagged photo check in GeoTag Camera: the result Not changed below a stamped photo, with the date it was signed and the key code",
    "gallery": "Geotagged photo gallery sorted into the projects Heritage survey and Metro line 6, with a green check mark on each photo",
    "map": "Photo map of Kolkata with red points at the GPS location of each geotagged photo",
    "pro": "Pro mode of the GPS camera: a ruler for ISO, shutter, exposure, focus and white balance, and an exposure graph",
    "stamp": "GPS stamp settings: a preview, and switches for place name, country flag, address, coordinates and map",
    "language": "Language list of the GPS camera app: English is built in; Bengali, Chinese, French, German and others can be downloaded",
    "offline": "Saving an offline map for the GPS camera: a frame around Kolkata, 15 km in every direction, about 10 MB",
}


def phone(name, cls="", eager=False):
    """A screen of the app, from assets/readme (the same pictures as in the README)."""
    w, h = png_or_webp_size(REPO_ROOT / "assets" / "readme" / f"{name}.webp")
    load = ' fetchpriority="high"' if eager else ' loading="lazy"'
    return (f'<div class="phone {cls}"><img src="{{{{root}}}}assets/screens/{name}.webp" width="{w}" height="{h}" '
            f'alt="{html.escape(SCREENS[name])}"{load}></div>')


ART = ('<canvas class="art" role="img" aria-label="A line drawing of a high-rise under construction and a survey crew on the land around it. '
       'One worker takes a photo."></canvas>')


def crumbs_html(page):
    return ('<nav class="crumbs" aria-label="Breadcrumb"><ol><li><a href="{{home}}">GeoTag Camera</a></li>'
            f'<li aria-current="page">{page["name"]}</li></ol></nav>')


def png_or_webp_size(path):
    """(width, height) of a WebP written by tools/shots.py; a stand-in size before the first run."""
    if not path.exists():
        return 400, 500
    b = path.read_bytes()[:30]
    if b[12:16] == b"VP8X":
        return int.from_bytes(b[24:27], "little") + 1, int.from_bytes(b[27:30], "little") + 1
    if b[12:16] == b"VP8 ":
        return int.from_bytes(b[26:28], "little") & 0x3FFF, int.from_bytes(b[28:30], "little") & 0x3FFF
    v = int.from_bytes(b[21:25], "little")
    return (v & 0x3FFF) + 1, (v >> 14 & 0x3FFF) + 1


def json_ld(obj):
    text = json.dumps(obj, ensure_ascii=False, indent=2).replace("</", "<\\/")
    return f'<script type="application/ld+json">\n{text}\n</script>'


PERSON = {
    "@type": "Person",
    "@id": "https://konkomaji.com/#person",
    "name": "Konko Maji",
    "url": "https://konkomaji.com/",
    "email": "mailto:hello@konkomaji.com",
    "sameAs": ["https://github.com/konkomaji"],
}
APP_ID = BASE_URL + "#app"

FEATURES = [
    "GPS location, address, map, date and time stamped on photos",
    "Live stamp preview in the viewfinder",
    "Each photo signed on the device (SHA-256, Android Keystore) so edits are detectable",
    "Verify any GeoTag Camera photo offline",
    "OpenStreetMap map on the stamp, with offline areas from 2 to 300 km",
    "Projects, notes, logo and signature on the stamp",
    "Stamped copies of photos from other camera apps",
    "Export locations as CSV, KML or GeoJSON",
    "PDF site report with overview map",
    "Location and time written to EXIF",
    "No ads and no account; no analytics and no Google Play services in the GitHub and F-Droid versions",
]


def faq_ld(slug):
    return {"@context": "https://schema.org", "@type": "FAQPage", "about": {"@id": APP_ID},
            "mainEntity": [{"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": a}} for q, a in FAQS[slug]]}


def structured_data(page):
    if page["slug"] == "download/":
        howto = {
            "@context": "https://schema.org",
            "@type": "HowTo",
            "name": "How to install GeoTag Camera on Android",
            "description": "Install the signed GeoTag Camera APK from GitHub on an Android 10 or newer phone, or get it from F-Droid.",
            "totalTime": "PT3M",
            "tool": [{"@type": "HowToTool", "name": "Android phone with Android 10 or newer"}],
            "step": [
                {"@type": "HowToStep", "position": 1, "name": "Pick the APK",
                 "text": "Open the latest release on GitHub and download geotagcamera-v" + VERSION +
                         "-arm64-v8a.apk (most phones), armeabi-v7a (older 32-bit phones) or universal (any phone).",
                 "url": f"{REPO_URL}/releases/latest"},
                {"@type": "HowToStep", "position": 2, "name": "Check the download (optional)",
                 "text": "Compare the file's SHA-256 with the matching .sha256 file on the release page."},
                {"@type": "HowToStep", "position": 3, "name": "Install",
                 "text": "Open the APK on your phone and allow installs from your browser or file manager when Android asks."},
                {"@type": "HowToStep", "position": 4, "name": "Start",
                 "text": "Open GeoTag Camera, choose Field or Professional, and allow camera and location."},
            ],
        }
        crumbs = {
            "@context": "https://schema.org",
            "@type": "BreadcrumbList",
            "itemListElement": [
                {"@type": "ListItem", "position": 1, "name": "GeoTag Camera", "item": BASE_URL},
                {"@type": "ListItem", "position": 2, "name": page["name"], "item": page_url(page["slug"])},
            ],
        }
        return "\n".join(json_ld(x) for x in (howto, crumbs, web_page(page)))
    if page["slug"] == "":
        app = {
            "@context": "https://schema.org",
            "@type": ["SoftwareApplication", "MobileApplication"],
            "@id": APP_ID,
            "alternateName": ["GeoTag Camera for Android", "GPS map stamp camera"],
            "keywords": "free GPS map camera, GPS camera without ads, GPS camera no sign-up, geotag camera, geotag photos, timestamp camera, "
                        "location stamp on photo, offline GPS camera, field survey photos, tamper-evident photos, open source, Android",
            "featureList": FEATURES,
            "fileSize": "19.3MB",
            "inLanguage": "en",
            "datePublished": "2026-07-30",
            "dateModified": BUILD_DATE,
            "publisher": {"@id": PERSON["@id"]},
            "codeRepository": REPO_URL,
            "name": "GeoTag Camera",
            "operatingSystem": "Android 10 or later",
            "applicationCategory": "MultimediaApplication",
            "applicationSubCategory": "Camera",
            "description": PAGES[0]["desc"],
            "softwareVersion": VERSION,
            "url": BASE_URL,
            "downloadUrl": f"{REPO_URL}/releases/latest",
            "installUrl": BASE_URL + "download/",
            "releaseNotes": BASE_URL + "changelog/",
            "image": og("")[0],
            "screenshot": [{"@type": "ImageObject", "url": f"{BASE_URL}assets/screens/{n}.webp", "caption": c} for n, c in SCREENS.items()],
            "availableLanguage": ["en", "bn", "ta", "zh-Hans", "ja", "ko", "id", "vi", "es", "pt-BR", "fr", "de", "it", "ru", "tr"],
            "license": "https://spdx.org/licenses/GPL-3.0-or-later.html",
            "isAccessibleForFree": True,
            "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"},
            "author": PERSON,
            "sameAs": [REPO_URL, FDROID_URL],
        }
        site = {"@context": "https://schema.org", "@type": "WebSite", "@id": BASE_URL + "#website",
                "name": "GeoTag Camera", "url": BASE_URL, "inLanguage": "en",
                "description": PAGES[0]["desc"], "publisher": {"@id": PERSON["@id"]},
                "about": {"@id": APP_ID}}
        return "\n".join(json_ld(x) for x in (app, faq_ld(page["slug"]), site, web_page(page), *photos_ld()))
    if page["slug"] == "404.html":
        return ""
    guide = ""
    if page["slug"] in FAQS:
        guide = json_ld(faq_ld(page["slug"])) + "\n"
    first = next((d for g, _, _, d in GUIDES if g == page["slug"]), None)
    if first:
        guide += json_ld({"@context": "https://schema.org", "@type": "TechArticle", "headline": page["title"], "description": page["desc"], "image": og(page["slug"])[0],
                          "datePublished": first, "dateModified": changed(page), "author": PERSON, "publisher": {"@id": PERSON["@id"]}, "about": {"@id": APP_ID},
                          "mainEntityOfPage": {"@id": page_url(page["slug"]) + "#page"}, "inLanguage": "en"}) + "\n"
    if page["slug"] == "add-location-to-photo/":
        guide += json_ld({"@context": "https://schema.org", "@type": "HowTo", "name": "How to put the GPS location on a photo",
                          "tool": [{"@type": "HowToTool", "name": "GeoTag Camera on Android 10 or newer"}],
                          "step": [{"@type": "HowToStep", "position": i, "text": s} for i, s in enumerate((
                              "Install GeoTag Camera from the download page.",
                              "Allow the camera and location, then choose Field or Professional.",
                              "Wait for \"Location locked\" on the viewfinder.",
                              "Take the photo. The stamp is printed on it, and the location is also saved in the file's EXIF data."), 1)]}) + "\n"
    crumbs = {
        "@context": "https://schema.org",
        "@type": "BreadcrumbList",
        "itemListElement": [
            {"@type": "ListItem", "position": 1, "name": "GeoTag Camera", "item": BASE_URL},
            {"@type": "ListItem", "position": 2, "name": page["name"], "item": page_url(page["slug"])},
        ],
    }
    return guide + json_ld(crumbs) + "\n" + json_ld(web_page(page))


# Share image per page: (file in assets/og, alt text). Taken from the pages by tools/shots.py.
# Share images: headline, the line under it, the picture (a photo in assets/photos or a screen). tools/shots.py og draws them.
OG_CARDS = {
    "": ("The free GPS map camera that shows if a photo was changed", "No ads. No account. No signal needed.", "photos/metro"),
    "free-gps-map-camera/": ("Free GPS Map Camera alternative", "No ads. No sign-up. Nothing to unlock.", "screens/stamp"),
    "is-gps-map-camera-safe/": ("Is a GPS map camera app safe?", "Five checks before you install one.", "photos/campus"),
    "add-location-to-photo/": ("How to add GPS location to a photo", "Three steps on Android. Free.", "screens/camera"),
    "check-geotagged-photo/": ("Was this geotagged photo edited?", "Change one pixel and see the check fail.", "photos/repair"),
    "offline-gps-camera/": ("Offline GPS camera for Android", "Place and time on every photo, with no signal.", "screens/offline"),
    "export-photo-locations/": ("Export photo GPS locations", "To Excel, Google Earth, QGIS or a PDF report.", "screens/map"),
    "download/": ("Download GeoTag Camera for Android", "Free APK, from GitHub or F-Droid.", "screens/camera"),
    "support/": ("GeoTag Camera help and answers", "Most problems have a short answer.", "screens/photo"),
}
_SHOWS = {"photos/metro": "a stamped photo of a metro building site in Kolkata, with map, address, coordinates and time",
          "photos/campus": "a stamped photo of College Street, Kolkata, with map, address, coordinates and time",
          "photos/repair": "a stamped photo of a road repair in Kolkata, with map, address, coordinates and time"}


def og(slug):
    """The page's share image and its alt text. Pages without a card of their own share the home page's."""
    slug = slug if slug in OG_CARDS else ""
    head, line, pic = OG_CARDS[slug]
    shows = _SHOWS.get(pic) or SCREENS[pic.split("/")[1]]
    return f"{BASE_URL}assets/og/{slug.strip('/') or 'home'}.jpg", f"{head}. {line} Picture: {shows}"


def photos_ld():
    """The example photos, with their licence, as Google Images asks for it."""
    commons = "https://commons.wikimedia.org/wiki/File:"
    for name, file, text in (
            ("repair", "Road_Repairing_-_Kolkata_2011-02-12_1212.JPG", "Road repair in Sector V, Kolkata"),
            ("metro", "Barun_Sengupta_Metro_Rail_Station_Under_Construction_-_EM_Byepass_-_Kolkata_2017-07-15_1511.JPG", "Barun Sengupta metro station under construction, Kolkata"),
            ("campus", "University_of_Calcutta_7388.JPG", "University of Calcutta, College Street, Kolkata"),
            ("pier", "Proposed_Satyajit_Ray_Metro_Station_Under_Construction_-_Eastern_Metropolitan_Bypass_-_Kolkata_2016-06-23_5107.JPG", "Satyajit Ray metro station under construction, Kolkata")):
        yield {"@context": "https://schema.org", "@type": "ImageObject", "contentUrl": f"{BASE_URL}assets/photos/{name}.webp", "caption": text + ", with an example stamp",
               "creator": {"@type": "Person", "name": "Biswarup Ganguly"}, "creditText": "Biswarup Ganguly, Wikimedia Commons", "copyrightNotice": "Biswarup Ganguly",
               "license": "https://creativecommons.org/licenses/by/3.0/", "acquireLicensePage": commons + file}


def changed(page):
    """The day the page's own text last changed: its last commit, or today when it has uncommitted changes."""
    src = str(REPO_ROOT / page["md"] if "md" in page else SITE / "pages" / page["src"])
    git = lambda *a: subprocess.run(["git", *a, "--", src], cwd=REPO_ROOT, capture_output=True, text=True).stdout.strip()
    return TODAY if git("status", "--porcelain") else git("log", "-1", "--format=%cs") or TODAY


def web_page(page):
    url, alt = og(page["slug"])
    return {"@context": "https://schema.org", "@type": "WebPage", "@id": page_url(page["slug"]) + "#page",
            "url": page_url(page["slug"]), "name": page["title"], "description": page["desc"], "inLanguage": "en",
            "dateModified": changed(page), "isPartOf": {"@id": BASE_URL + "#website"}, "about": {"@id": APP_ID},
            "author": {"@id": PERSON["@id"]},
            "primaryImageOfPage": {"@type": "ImageObject", "url": url, "width": 1200, "height": 630, "caption": alt}}


def shell(page, body, asset_v):
    is404 = page["slug"] == "404.html"
    canonical = page_url(page["slug"])
    base = f'<base href="{BASE_PATH}">\n' if is404 else ""
    robots = "noindex, follow" if is404 else "index, follow, max-image-preview:large, max-snippet:-1"
    share, share_alt = og(page["slug"])
    share_alt = html.escape(share_alt)
    t = html.escape(page["title"])
    d = html.escape(page["desc"])
    home = page["slug"] == ""
    return f"""<!doctype html>
<html lang="en" class="no-js">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
{base}<title>{t}</title>
<meta name="description" content="{d}">
<meta name="author" content="Konko Maji">
<meta name="robots" content="{robots}">
{"" if is404 else f'<link rel="canonical" href="{canonical}">'}
<meta property="og:type" content="website">
<meta property="og:site_name" content="GeoTag Camera">
<meta property="og:url" content="{canonical}">
<meta property="og:title" content="{t}">
<meta property="og:description" content="{d}">
<meta property="og:image" content="{share}">
<meta property="og:image:type" content="image/jpeg">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="{share_alt}">
<meta property="og:locale" content="en_IN">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="{t}">
<meta name="twitter:description" content="{d}">
<meta name="twitter:image" content="{share}">
<meta name="twitter:image:alt" content="{share_alt}">
<meta name="theme-color" content="#F7F6F4" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#121417" media="(prefers-color-scheme: dark)">
<meta name="color-scheme" content="light dark">
<link rel="icon" type="image/png" sizes="32x32" href="{{{{root}}}}assets/icons/favicon-32.png">
<link rel="icon" type="image/png" sizes="192x192" href="{{{{root}}}}assets/icons/icon-192.png">
<link rel="apple-touch-icon" href="{{{{root}}}}assets/icons/apple-touch-icon.png">
<link rel="manifest" href="{{{{root}}}}site.webmanifest">
<link rel="preload" href="{{{{root}}}}assets/fonts/poppins_semibold.woff2" as="font" type="font/woff2" crossorigin>{"".join(f'<link rel="modulepreload" href="{{{{root}}}}assets/{n}.js?v={asset_v[n]}">' for n in ("land", "stamp")) if page["slug"] == "" else ""}
<link rel="preload" href="{{{{root}}}}assets/fonts/poppins_regular.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="{{{{root}}}}assets/site.css?v={asset_v['css']}">
<script src="{{{{root}}}}assets/site.js?v={asset_v['js']}"></script>
{structured_data(page)}
</head>
<body data-root="{{{{root}}}}" data-land="{{{{root}}}}assets/land.js?v={asset_v['land']}" data-stamp="{{{{root}}}}assets/stamp.js?v={asset_v['stamp']}">
{header_html(page)}
<main id="main" tabindex="-1">
{body}
</main>
{footer_html()}
</body>
</html>
"""


# --------------------------------------------------------------------------------------
# Page bodies
# --------------------------------------------------------------------------------------

def read_stores():
    js = (SITE / "assets" / "site.js").read_text(encoding="utf-8")
    m = re.search(r"var STORES = (\{.*?\});\s*/\* END STORES \*/", js, re.S)
    if not m:
        sys.exit("build.py: STORES object not found in assets/site.js")
    return json.loads(m.group(1))


def stores_html(stores):
    order = ["github", "fdroid", "play"]
    parts = []
    for key in order:
        c = stores[key]
        img_path = SITE / "assets" / "badges" / c["img"]
        w, h = png_size(img_path) or (646, 250)
        if c["live"]:
            parts.append(
                f'<a class="store" data-store="{key}" data-badge-base="{{{{root}}}}assets/badges/" href="{html.escape(c["url"])}">'
                f'<img src="{{{{root}}}}assets/badges/{c["img"]}" alt="{html.escape(c["alt"])}" width="{w}" height="{h}" loading="lazy">'
                f'<span class="store-note">{html.escape(c["note"])}</span></a>')
        else:
            parts.append(
                f'<span class="store is-soon" data-store="{key}" data-badge-base="{{{{root}}}}assets/badges/">'
                f'<img src="{{{{root}}}}assets/badges/{c["img"]}" alt="{html.escape(c["alt"])} (coming soon)" width="{w}" height="{h}" loading="lazy">'
                f'<span class="store-note">Coming soon</span></span>')
    return '<div class="stores">\n  ' + "\n  ".join(parts) + "\n</div>"


def partials():
    """Pieces that pages place with {{name}}."""
    out = {p.stem[1:]: p.read_text(encoding="utf-8").strip() for p in (SITE / "pages").glob("_*.html")}
    out.update({f"p_{n}": phone(n) for n in SCREENS}, **{f"c_{n}": phone(n, "cut", eager=True) for n in SCREENS}, art=ART)
    return out


def faq_html(items):
    out = []
    for q, a in items:
        out.append(f"      <details>\n        <summary>{html.escape(q)}</summary>\n"
                   f"        <p>{html.escape(a)}</p>\n      </details>")
    return "\n".join(out)


def mailto():
    subject = "[GeoTag Camera] Problem: "
    body = (f"What happened:\n\n\nWhat I expected:\n\n\nSteps to make it happen:\n1. \n2. \n\n"
            f"App version: {VERSION}\nPhone model and Android version: \n")
    return f"mailto:{EMAIL}?subject={quote(subject)}&body={quote(body)}"


def toc_html(heads):
    h2 = [(hid, text) for level, hid, text in heads if level == 2]
    if len(h2) < 4:
        return ""
    items = "".join(f'<li><a href="#{hid}">{html.escape(text)}</a></li>' for hid, text in h2)
    return f'<nav class="toc" aria-labelledby="toc-title"><p id="toc-title">On this page</p><ol>{items}</ol></nav>'


def license_texts_html():
    blocks = [("gpl-3-0", "GNU General Public License v3.0 (GeoTag Camera)", REPO_ROOT / "LICENSE", "LICENSE")]
    for p in sorted((REPO_ROOT / "LICENSES").glob("*.txt")):
        names = {"Apache-2.0": "Apache License 2.0", "OFL-1.1": "SIL Open Font License 1.1",
                 "MapLibre-BSD-2-Clause": "BSD 2-Clause License (MapLibre Native)"}
        blocks.append((license_anchor(p.name), names.get(p.stem, p.stem), p, f"LICENSES/{p.name}"))
    out = ['<h2 id="full-texts">Full licence texts<a class="anchor" href="#full-texts" aria-label="Link to this section">#</a></h2>',
           "<p>Each text below is copied unchanged from the repository at build time.</p>"]
    for anchor, name, path, rel in blocks:
        text = path.read_text(encoding="utf-8").strip("\n")
        out.append(f'<details class="license-block" id="{anchor}"><summary>{html.escape(name)}</summary>'
                   f'<p><a href="{REPO_URL}/blob/main/{rel}">{rel} on GitHub</a></p>'
                   f'<pre class="license-text"><code>{html.escape(text, quote=False)}</code></pre></details>')
    return "\n".join(out)


WEBSITE_NOTICES = """<h2 id="this-website">This website<a class="anchor" href="#this-website" aria-label="Link to this section">#</a></h2>
<p>The website uses Poppins and Roboto Mono, the same faces as the app, both served from this site under the
<a href="#license-ofl-1-1">SIL Open Font License 1.1</a>.</p>
<h3 id="photo-credits">Photo credits</h3>
<p>The example photos show places in Kolkata. They are by Biswarup Ganguly, from Wikimedia Commons, under the
<a href="https://creativecommons.org/licenses/by/3.0/">Creative Commons Attribution 3.0 licence</a> (CC BY 3.0). Changes for this website: the photos were cropped and made smaller, and a stamp was
added. The dates and times are the ones in each photo's public record. The cameras saved no position, so the coordinates are those of the place, looked up on OpenStreetMap.
The notes are examples. The screens of the app show the same photos, with test locations. These photos were not taken with GeoTag Camera, and the photographer does not endorse the app.</p>
<ul><li><a href="https://commons.wikimedia.org/wiki/File:Road_Repairing_-_Kolkata_2011-02-12_1212.JPG">Road repair in Sector V, Kolkata</a>, by Biswarup Ganguly, CC BY 3.0</li>
<li><a href="https://commons.wikimedia.org/wiki/File:Barun_Sengupta_Metro_Rail_Station_Under_Construction_-_EM_Byepass_-_Kolkata_2017-07-15_1511.JPG">Barun Sengupta metro station under construction, EM Bypass, Kolkata</a>, by Biswarup Ganguly, CC BY 3.0</li>
<li><a href="https://commons.wikimedia.org/wiki/File:University_of_Calcutta_7388.JPG">University of Calcutta, College Street, Kolkata</a>, by Biswarup Ganguly, CC BY 3.0</li>
<li><a href="https://commons.wikimedia.org/wiki/File:Proposed_Satyajit_Ray_Metro_Station_Under_Construction_-_Eastern_Metropolitan_Bypass_-_Kolkata_2016-06-23_5107.JPG">Satyajit Ray metro station under construction, EM Bypass, Kolkata</a>, by Biswarup Ganguly, CC BY 3.0</li></ul>
<p>The small maps on the stamps are made from <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> data, copyright OpenStreetMap contributors, under the ODbL.</p>
<p>The store badges belong to their owners and are used only to link to those listings: the F-Droid badge is
F-Droid artwork, the "Get it on GitHub" badge comes from Kunzisoft's Github-badge project, and the Google Play badge is
Google's. GitHub is a trademark of GitHub, Inc. Google Play and the Google Play logo are trademarks of Google LLC.</p>
"""


def generated_body(page):
    src = REPO_ROOT / page["md"]
    # The site describes the published version only.
    text = re.sub(r"(?ms)^## \[Unreleased\].*?(?=^## \[)", "", src.read_text(encoding="utf-8"))
    if "[Unreleased]" in text:
        sys.exit(f"build.py: {page['md']} still has an Unreleased section")
    title, body, heads = md_to_html(text, page["slug"],
                                    changelog=page["md"] == "CHANGELOG.md")
    if page["slug"] == "licenses/":
        body += "\n" + WEBSITE_NOTICES + "\n" + license_texts_html()
        heads += [(2, "this-website", "This website"), (2, "full-texts", "Full licence texts")]
    heading = page.get("heading") or title or page["name"]
    lead = page.get("lead", "")
    lead_html = f'<p class="lead">{lead}</p>' if lead else ""
    log = page["md"] == "CHANGELOG.md"
    return f"""<section class="head"><div class="wrap grid"><div class="{'a7 mid' if log else 'a8'}">
  {crumbs_html(page)}
  <h1>{html.escape(heading)}</h1>
  {lead_html}
</div>{f'<figure class="s8">{ART}</figure>' if log else ""}</div></section>
<div class="wrap"><div class="sheet"><div class="doc">
  {toc_html(heads)}
  <div class="prose{' log' if log else ''}">
{body}
  </div>
  <p class="source-note">Made from <a href="{REPO_URL}/blob/main/{page['md']}">{page['md']}</a> in the source code. Built {TODAY}.</p>
</div></div></div>"""


def render(template, root, extra):
    values = {"root": root, "home": root or "./", "version": VERSION,
              "dl": f"{REPO_URL}/releases/download/v{VERSION}/", **extra}
    for _ in range(3):  # values may themselves contain {{root}}
        for k, v in values.items():
            template = template.replace("{{" + k + "}}", v)
    left = re.findall(r"\{\{\w+\}\}", template)
    if left:
        sys.exit(f"build.py: unreplaced placeholders {sorted(set(left))}")
    return template


# --------------------------------------------------------------------------------------
# GitHub Pages redirect site
# --------------------------------------------------------------------------------------

REDIRECT = """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>GeoTag Camera has moved to konkomaji.com/geotagcamera</title>
<script>
(function () {
  var p = location.pathname.replace(/^\\/geotagcamera(\\/|$)/, '').replace(/(^|\\/)index\\.html$/, '$1');
  location.replace('https://konkomaji.com/geotagcamera/' + p + location.search + location.hash);
})();
</script>
<meta http-equiv="refresh" content="0; url=https://konkomaji.com/geotagcamera/">
<link rel="canonical" href="https://konkomaji.com/geotagcamera/">
<meta name="viewport" content="width=device-width, initial-scale=1">
</head>
<body>
<p>The GeoTag Camera website has moved to <a href="https://konkomaji.com/geotagcamera/">konkomaji.com/geotagcamera</a>.</p>
</body>
</html>
"""


def build_pages_redirect():
    if PAGES_OUT.exists():
        shutil.rmtree(PAGES_OUT)
    PAGES_OUT.mkdir(parents=True)
    for name in ("index.html", "404.html"):
        (PAGES_OUT / name).write_text(REDIRECT, encoding="utf-8")
    (PAGES_OUT / ".nojekyll").write_text("", encoding="utf-8")


# --------------------------------------------------------------------------------------
# Checks
# --------------------------------------------------------------------------------------

class Scan(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.ids, self.refs, self.ld, self.errors = set(), [], [], []
        self.title = self.desc = self.canonical = self.base = None
        self._in_title = self._in_ld = self._in_script = False
        self._buf = []

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if "id" in a:
            if a["id"] in self.ids:
                self.errors.append(f"duplicate id '{a['id']}'")
            self.ids.add(a["id"])
        if "style" in a:
            self.errors.append(f"inline style attribute on <{tag}> (blocked by CSP)")
        for ev in a:
            if ev.startswith("on"):
                self.errors.append(f"inline event handler {ev} on <{tag}> (blocked by CSP)")
        if tag == "base":
            self.base = a.get("href")
        if tag == "title":
            self._in_title = True
        if tag == "meta" and a.get("name") == "description":
            self.desc = a.get("content")
        if tag == "link" and a.get("rel") == "canonical":
            self.canonical = a.get("href")
        if tag == "img" and not a.get("alt") and a.get("alt") != "":
            self.errors.append(f"<img src={a.get('src')}> without alt")
        if tag == "img" and not (a.get("width") and a.get("height")):
            self.errors.append(f"<img src={a.get('src')}> without width/height")
        if tag == "script":
            if a.get("type") == "application/ld+json":
                self._in_ld, self._buf = True, []
            elif "src" not in a:
                self._in_script = True
        for attr in ("href", "src"):
            if attr in a and tag in ("a", "link", "script", "img", "source"):
                self.refs.append((tag, attr, a[attr], a.get("rel")))

    def handle_endtag(self, tag):
        if tag == "title":
            self._in_title = False
        if tag == "script" and self._in_ld:
            self.ld.append("".join(self._buf))
            self._in_ld = False
        if tag == "script" and self._in_script:
            self.errors.append("inline <script> (blocked by CSP)")
            self._in_script = False

    def handle_data(self, data):
        if self._in_title:
            self.title = (self.title or "") + data
        if self._in_ld:
            self._buf.append(data)


EMOJI_RE = re.compile("[\U0001F000-\U0001FAFF☀-➿⬀-⯿️‍]")


def target_file(path):
    """Map a URL path under /geotagcamera/ to a file in OUT."""
    rel = path[len(BASE_PATH):]
    f = OUT / rel
    if rel == "" or rel.endswith("/"):
        f = f / "index.html"
    return f


def check_site():
    errors, warnings = [], []
    scans = {}
    for f in sorted(OUT.rglob("*.html")):
        rel = f.relative_to(OUT).as_posix()
        s = Scan()
        s.feed(f.read_text(encoding="utf-8"))
        scans[rel] = s
        for e in s.errors:
            errors.append(f"{rel}: {e}")
        for what, val in (("title", s.title), ("meta description", s.desc), ("canonical", s.canonical)):
            if what == "canonical" and rel == "404.html":
                continue  # noindex page: deliberately no canonical
            if not val or not val.strip():
                errors.append(f"{rel}: missing {what}")
        if s.canonical and not s.canonical.startswith(BASE_URL):
            errors.append(f"{rel}: canonical {s.canonical} is not under {BASE_URL}")
        for block in s.ld:
            try:
                json.loads(block)
            except ValueError as e:
                errors.append(f"{rel}: invalid JSON-LD: {e}")
    for rel, s in scans.items():
        page_path = BASE_PATH + rel.replace("index.html", "")
        base = "https://check.invalid" + (s.base or page_path)
        for tag, attr, val, relattr in s.refs:
            if re.match(r"^(mailto:|obtainium:|data:)", val):
                continue
            if val.startswith("https://konkomaji.com/") and not val.startswith("https://konkomaji.com" + BASE_PATH):
                continue  # the author's own site, outside this one
            if val.startswith("http://"):
                errors.append(f"{rel}: insecure URL {val}")
            if tag in ("img", "script", "source") or (tag == "link" and relattr != "canonical"):
                if re.match(r"^https?://", val):
                    errors.append(f"{rel}: external resource {val} (the site must not load anything from other servers)")
                    continue
            url = urljoin(base, val)
            parts = urlsplit(url)
            if parts.netloc == "konkomaji.com" and parts.scheme == "https":
                parts = urlsplit("https://check.invalid" + parts.path + ("#" + parts.fragment if parts.fragment else ""))
            if parts.netloc != "check.invalid":
                continue
            if not parts.path.startswith(BASE_PATH):
                errors.append(f"{rel}: link {val} leaves {BASE_PATH}")
                continue
            tf = target_file(parts.path)
            if not tf.exists():
                errors.append(f"{rel}: broken link {val} -> {tf.relative_to(OUT) if tf.is_relative_to(OUT) else tf}")
                continue
            if parts.fragment and tf.suffix == ".html":
                trel = tf.relative_to(OUT).as_posix()
                if parts.fragment not in scans[trel].ids:
                    errors.append(f"{rel}: missing anchor #{parts.fragment} in {trel}")
    css = (OUT / "assets" / "site.css").read_text(encoding="utf-8")
    for u in re.findall(r"url\(\"?([^\")]+)\"?\)", css):
        if not u.startswith("data:") and not (OUT / "assets" / u).exists():
            errors.append(f"site.css: missing {u}")
    for f in OUT.rglob("*"):
        if f.suffix in (".html", ".css", ".js", ".txt", ".xml", ".webmanifest") or f.name == ".htaccess":
            text = f.read_text(encoding="utf-8")
            if EMOJI_RE.search(text):
                errors.append(f"{f.relative_to(OUT)}: contains emoji or symbol characters")
            if re.search(r"https?://(fonts\.googleapis|fonts\.gstatic|cdn\.|www\.googletagmanager)", text):
                errors.append(f"{f.relative_to(OUT)}: references a third-party CDN or tracker")
    # sitemap and robots point at real pages
    sm = (OUT / "sitemap.xml").read_text(encoding="utf-8")
    for loc in re.findall(r"<loc>(.*?)</loc>", sm):
        if not target_file(urlsplit(loc).path).exists():
            errors.append(f"sitemap.xml: {loc} has no page")
    return errors, warnings


# --------------------------------------------------------------------------------------
# Build
# --------------------------------------------------------------------------------------

def copy_assets():
    dst = OUT / "assets"
    shutil.copytree(REPO_ROOT / "assets" / "readme", OUT / "assets" / "screens", ignore=shutil.ignore_patterns("*.gif", "night.webp"))
    shutil.copytree(SITE / "assets", dst, dirs_exist_ok=True, ignore=shutil.ignore_patterns("README.md", "*.psd", "Thumbs.db", ".DS_Store"))
    for f in (SITE / "static").iterdir():
        if f.suffix == ".txt":
            (OUT / f.name).write_text(render(f.read_text(encoding="utf-8"), "", {}), encoding="utf-8")
        elif f.is_dir():
            shutil.copytree(f, OUT / f.name)  # lang/: language files for the app, see tools/lang.py
        else:
            shutil.copy2(f, OUT / f.name)
    # In-app report endpoint (PHP on the Hostinger site, see site/api/report.php).
    shutil.copytree(SITE / "api", OUT / "api", ignore=shutil.ignore_patterns("README.md"))


def write(rel, text):
    path = OUT / rel
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def images(slug):
    """Photos of a page for image search; the share image stands in for pages without their own."""
    urls = [og(slug)[0]] if slug in OG_CARDS else []
    if slug == "":
        urls += [BASE_URL + "assets/photos/" + n for n in ("repair.webp", "metro.webp", "campus.webp", "pier.webp")] + [f"{BASE_URL}assets/screens/{n}.webp" for n in SCREENS]
    return "".join(f"    <image:image><image:loc>{u}</image:loc></image:image>\n" for u in urls)


def sitemap():
    urls = []
    for p in PAGES:
        prio = "1.0" if p["slug"] == "" else ("0.8" if p["slug"] in ("download/", "free-gps-map-camera/", "is-gps-map-camera-safe/", "add-location-to-photo/", "check-geotagged-photo/", "offline-gps-camera/", "export-photo-locations/") else "0.5")
        urls.append(f"  <url>\n    <loc>{page_url(p['slug'])}</loc>\n"
                    f"{images(p['slug'])}"
                    f"    <lastmod>{changed(p)}</lastmod>\n"
                    f"    <priority>{prio}</priority>\n  </url>")
    return ('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" '
            'xmlns:image="http://www.google.com/schemas/sitemap-image/1.1">\n'
            + "\n".join(urls) + "\n</urlset>\n")


def make_zip():
    if ZIP_PATH.exists():
        ZIP_PATH.unlink()
    with zipfile.ZipFile(ZIP_PATH, "w", zipfile.ZIP_DEFLATED) as z:
        for f in sorted(OUT.rglob("*")):
            if f.is_file():
                z.write(f, f.relative_to(OUT).as_posix())


def build(do_zip=True):
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    copy_assets()
    asset_v = {"css": file_hash(OUT / "assets/site.css"), "js": file_hash(OUT / "assets/site.js"),
               "land": file_hash(OUT / "assets/land.js"), "stamp": file_hash(OUT / "assets/stamp.js")}
    stores = stores_html(read_stores())
    extra = {"stores": stores, "faq": faq_html(HOME_FAQ), "faq_all": faq_html(FAQ), "faq_guide": faq_html(GUIDE_FAQ),
             "faq_safe": faq_html(SAFE_FAQ), "faq_add": faq_html(ADD_FAQ), "faq_check": faq_html(CHECK_FAQ), "faq_offline": faq_html(OFFLINE_FAQ), "faq_export": faq_html(EXPORT_FAQ), "fdroid": FDROID_URL, "mailto": html.escape(mailto()), **partials()}

    for page in PAGES + [PAGE_404]:
        if "md" in page:
            body = generated_body(page)
        else:
            body = (SITE / "pages" / page["src"]).read_text(encoding="utf-8")
        depth = page["slug"].count("/")
        root = "../" * depth
        full = render(shell(page, body, asset_v), root, {**extra, "crumbs": crumbs_html(page), "guides": guides_html(page["slug"])})
        out_rel = page["slug"] + "index.html" if page["slug"].endswith("/") or page["slug"] == "" else page["slug"]
        write(out_rel, full)

    write("sitemap.xml", sitemap())
    build_pages_redirect()

    errors, warnings = check_site()
    for w in warnings:
        print("warning:", w)
    if errors:
        for e in errors:
            print("error:", e)
        sys.exit(f"build.py: {len(errors)} problem(s), no zip written")
    if do_zip:
        make_zip()
    files = sum(1 for f in OUT.rglob("*") if f.is_file())
    print(f"Built GeoTag Camera site {VERSION}: {files} files in {OUT.relative_to(REPO_ROOT)}")
    if do_zip:
        print(f"Zip: {ZIP_PATH.relative_to(REPO_ROOT)} ({ZIP_PATH.stat().st_size // 1024} KB)")
    print(f"GitHub Pages redirect: {PAGES_OUT.relative_to(REPO_ROOT)}")


if __name__ == "__main__":
    build(do_zip="--no-zip" not in sys.argv)
