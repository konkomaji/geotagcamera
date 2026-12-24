#!/usr/bin/env python3
"""Counts F-Droid downloads of the app from F-Droid's public weekly metrics.

Usage: fdroid_downloads.py DIR

Merges the newest weeks into DIR/fdroid-downloads.json (kept because F-Droid
only lists about a year) and writes DIR/fdroid-badge.json for shields.io.
Any failed request stops the run before it writes, so a bad day never lowers
the count.

The number is a minimum: F-Droid leaves out files with fewer than 100 requests
per server and week, and third-party mirrors are not in the metrics.
originserver.f-droid.org is skipped because it feeds these servers, so its
requests could be counted twice.
"""
import json
import re
import sys
import urllib.request
from pathlib import Path

PACKAGE = "com.geotagcamera.geotagginglocationonphoto"
FIRST_WEEK = "2026-12-21"  # 1.4.5 went live on F-Droid in this week
METRICS = "https://fdroid.gitlab.io/metrics"
SERVERS = ("http02.fdroid.net", "http03.fdroid.net", "http04.fdroid.net")
RECENT_WEEKS = 6  # recounted on every run, because F-Droid publishes late


def fetch(path):
    with urllib.request.urlopen(f"{METRICS}/{path}", timeout=60) as response:
        return json.load(response)


def count(week, package):
    """APK requests for the package in one server's week, all versions and ABIs."""
    apk = re.compile(rf"/repo/{re.escape(package)}_\d+\.apk")
    return sum(v["hits"] for path, v in week["paths"].items() if apk.fullmatch(path))


def main(out):
    store = out / "fdroid-downloads.json"
    weeks = json.loads(store.read_text())["weeks"] if store.exists() else {}
    for server in SERVERS:
        names = sorted(n for n in fetch(f"{server}/index.json") if n >= FIRST_WEEK)
        for name in names[-RECENT_WEEKS:]:
            hits = count(fetch(f"{server}/{name}"), PACKAGE)
            weeks.setdefault(name.removesuffix(".json"), {})[server] = hits
    total = sum(sum(servers.values()) for servers in weeks.values())
    badge = {
        "schemaVersion": 1,
        "label": "F-Droid downloads",
        "message": f"{total:,}+" if total else "no data yet",
        "color": "1976D2" if total else "lightgrey",
    }
    store.write_text(json.dumps({"total": total, "weeks": weeks}, indent=2, sort_keys=True) + "\n")
    (out / "fdroid-badge.json").write_text(json.dumps(badge, indent=2) + "\n")
    print(badge["message"])


def self_test():
    paths = {
        "/repo/a.b_111.apk": 100,
        "/repo/a.b_112.apk": 250,
        "/repo/a.b_112.apk.asc": 900,  # signature file
        "/repo/a.b.c_112.apk": 900,  # another app
        "/repo/aXb_112.apk": 900,
    }
    assert count({"paths": {p: {"hits": h} for p, h in paths.items()}}, "a.b") == 350


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    self_test()
    main(Path(sys.argv[1]))
