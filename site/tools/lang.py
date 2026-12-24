"""Language files for the app (app/.../i18n/LangStore.kt downloads them).

  python site/tools/lang.py extract            write site/lang-src/_template.json from the app's code
  python site/tools/lang.py check [code ...]   compare the translations with the template
  python site/tools/lang.py build              check, then write and sign site/static/lang/

Sources: site/lang-src/<code>.json  {"code","name","english","strings":{},"plurals":{}}
The English text is the key. Plural keys are the English "other" form.
A file's version goes up by itself when its content changes.
Signing key: %USERPROFILE%/geotagcam-keys/language-signing.pem (never in the repo).
"""
import hashlib, json, re, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CODE = ROOT / "app/src"
SRC = ROOT / "site/lang-src"
OUT = ROOT / "site/static/lang"
KEY = Path.home() / "geotagcam-keys/language-signing.pem"
LIT = r'"((?:[^"\\]|\\.)*)"'
# CLDR integer plural categories, as android.icu selects them.
PLURALS = {
    "bn": {"one", "other"}, "de": {"one", "other"}, "es": {"one", "many", "other"}, "fr": {"one", "many", "other"},
    "gu": {"one", "other"}, "hi": {"one", "other"}, "id": {"other"}, "it": {"one", "many", "other"}, "ja": {"other"},
    "ko": {"other"}, "mr": {"one", "other"}, "pt-BR": {"one", "many", "other"}, "ru": {"one", "few", "many", "other"},
    "ta": {"one", "other"}, "te": {"one", "other"}, "tr": {"one", "other"}, "vi": {"other"}, "zh-CN": {"other"},
}


def unescape(s):
    s = re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m[1], 16)), s)
    return s.replace("\\n", "\n").replace('\\"', '"').replace("\\$", "$").replace("\\\\", "\\")


def extract():
    strings, plurals = {}, {}
    for f in sorted(CODE.glob("*/java/**/*.kt")):
        parts = f.relative_to(CODE).parts
        if "est" in parts[0] or f.name == "Tr.kt":
            continue
        text = f.read_text(encoding="utf-8")
        where = f.stem
        for m in re.finditer(r"\btr(?:Key)?\(\s*" + LIT, text):
            strings.setdefault(unescape(m[1]), where)
        for m in re.finditer(r"\btrn\(\s*[^\"]+?,\s*" + LIT + r"\s*,\s*" + LIT, text):
            plurals.setdefault(unescape(m[2]), {"one": unescape(m[1]), "where": where})
        # A tr()/trn() this script can't read would silently stay English in every language.
        for m in re.finditer(r"\btrn\(", text):
            if not re.match(r"trn\(\s*[^\"]+?,\s*" + LIT + r"\s*,\s*" + LIT, text[m.start():]):
                sys.exit(f"{f}: trn() without plain literals: {text[m.start():m.start() + 80]!r}")
    return strings, plurals


def holes(s):
    return sorted(set(re.findall(r"\{\d\}", s)))


def check(code, strings, plurals):
    data = json.loads((SRC / f"{code}.json").read_text(encoding="utf-8"))
    bad = []
    if data.get("code") != code or not data.get("name") or not data.get("english"):
        bad.append("code, name or english missing")
    got, forms = data["strings"], data["plurals"]
    for k in strings.keys() - got.keys():
        bad.append(f"missing: {k[:90]!r}")
    for k in plurals.keys() - forms.keys():
        bad.append(f"missing plural: {k!r}")
    for k, v in got.items():
        if k not in strings:
            continue  # kept for app versions that still use it
        if not isinstance(v, str) or not v.strip():
            bad.append(f"empty: {k[:90]!r}")
        elif holes(k) != holes(v):
            bad.append(f"values differ {holes(k)} / {holes(v)}: {k[:80]!r}")
        elif "—" in v and "—" not in k:
            bad.append(f"dash added: {k[:80]!r}")
        for word in ("DELETE", "GeoTag Camera", "SHA-256", "GitHub", "F-Droid", "OpenStreetMap", "OpenFreeMap", "Open-Meteo"):
            if word in k and word not in str(v):
                bad.append(f"must keep {word!r}: {k[:80]!r}")
    need = PLURALS[code]
    for k, v in forms.items():
        if k in plurals and set(v) != need:
            bad.append(f"plural forms {sorted(v)} should be {sorted(need)}: {k!r}")
        for form, t in v.items():
            # "one" may spell the number out only where it means exactly 1.
            if k in plurals and holes(t) != holes(k) and not (form == "one" and code not in ("ru", "fr", "pt-BR", "hi", "bn", "gu")):
                bad.append(f"values differ in {form}: {k!r}")
    return data, bad


def codes(args):
    return args or sorted(p.stem for p in SRC.glob("*.json") if not p.stem.startswith("_"))


def main():
    cmd, args = (sys.argv[1:2] or ["check"])[0], sys.argv[2:]
    strings, plurals = extract()
    if cmd == "extract":
        SRC.mkdir(exist_ok=True)
        (SRC / "_template.json").write_text(json.dumps({"strings": strings, "plurals": plurals}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")
        print(len(strings), "texts,", len(plurals), "plurals,", sum(map(len, strings)), "characters")
        return
    failed, packs = False, []
    for code in codes(args):
        data, bad = check(code, strings, plurals)
        print(code, "ok" if not bad else f"{len(bad)} problems")
        for b in bad:
            print("   ", b)
        failed |= bool(bad)
        packs.append(data)
    if failed:
        sys.exit(1)
    if cmd != "build":
        return
    OUT.mkdir(exist_ok=True)
    index = OUT / "index.json"
    old = {x["code"]: x for x in json.loads(index.read_text(encoding="utf-8"))["languages"]} if index.exists() else {}
    listed = []
    for d in packs:
        body = json.dumps({"code": d["code"], "strings": d["strings"], "plurals": d["plurals"]}, ensure_ascii=False, separators=(",", ":")).encode()
        sha = hashlib.sha256(body).hexdigest()
        before = old.get(d["code"])
        version = before["version"] + (before["sha256"] != sha) if before else 1
        (OUT / f"{d['code']}.json").write_bytes(body)
        listed.append({"code": d["code"], "name": d["name"], "english": d["english"], "version": version, "bytes": len(body), "sha256": sha})
    listed.sort(key=lambda x: x["english"])
    index.write_bytes(json.dumps({"languages": listed}, ensure_ascii=False, indent=1).encode())
    sig = subprocess.run(["openssl", "dgst", "-sha256", "-sign", str(KEY), str(index)], check=True, capture_output=True).stdout
    import base64
    (OUT / "index.json.sig").write_bytes(base64.b64encode(sig))
    print("built", len(listed), "languages")


if __name__ == "__main__":
    main()
