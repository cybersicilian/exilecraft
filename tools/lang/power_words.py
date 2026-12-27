#!/usr/bin/env python3
"""Power, not redstone signals (#1352): switches run on power since #405 (a charged cell or an FE block touching them,
carried by Exile Core's wires), so the pack's text stops saying "redstone signal", "redstone pulse", "redstone control"
or "signal strength". Comparators stay (they carry power); their signal strength reads as a power level.

    python3 tools/lang/power_words.py [--check] [JAR_OR_DIR ...]
    python3 tools/lang/power_words.py --check-owned   # check Exile text directly, no installed jars needed

Reads every mod's en_us.json (and nested jar-in-jar ones) from the installed pack's jars (default: $PACK_RUN/client/mods,
the folder pack/tools/boot-test.sh installs; or the jars or mods folders given), lays this repository's own lang files
for that namespace over them, rewrites with RULES and writes only the strings that change into Exile Core's built-in
resource pack, which loads above every mod (ExileCore registers it, always on):
    mods/exile-core/src/main/resources/resourcepacks/power_words/assets/<mod>/lang/en_us.json
Guide books kept as asset files (Immersive Engineering's manual, AE2's guide, Patchouli books) get a whole-file copy
at the same path when a rule changes them. Lang namespaces in the one_resonance pack are left to tools/lang/one_resonance.py,
which applies the same rules (and HAND, the strings written by hand in 67b3a001), so the two packs never fight over a key.
Item names and visible book prose follow the mineral cabinet and wiring terminology. Minecraft and NeoForge labels
are pinned in HAND so generation also works with just the mods directory. --check reports stale output.
"""
import glob, io, json, os, re, sys, zipfile

import power_terms

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
from repo_paths import PACK_RUN  # noqa: E402

PACK = os.path.join(ROOT, "mods/exile-core/src/main/resources/resourcepacks/power_words")
MCMETA = {"pack": {"description": "Exile: Signals and Power", "pack_format": 34}}
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "power_words_hand.json"), encoding="utf-8") as _f:
    HAND = json.load(_f)  # {namespace: {key: text}}: Ian-reviewed prose that beats the rules
NOT_SWITCH = r"(?!\s+(?:dust|ores?|torch|blocks?|lamp|comparator|repeater|links?|wires?|ingots?|alloy|crystals?)\b)"
MARK = r"((?:_|\$\(\w+\))?)"  # Create's _underline_ or a Patchouli $(thing) between the article and the phrase
# (pattern, replacement), in order; replacements are lower case and take the case of what they replace.
RULES = [
    (r"<power of (?:the |an? )?redstone signal>", "strength of the power"),
    (r"<(powered) (?:with|by) (?:an? )?redstone (?:signals?|power)>", r"\1"),
    (r"<(an?|any) " + MARK + r"redstone signals?>", lambda m: ("any " if m.group(1).lower() == "any" else "") + m.group(2) + "power"),
    (r"<the " + MARK + r"redstone signals?>", r"the \1power"),
    (r"<an? " + MARK + r"redstone pulse>", r"a \1pulse of power"),
    (r"<redstone pulses>", "pulses of power"),
    (r"<redstone signals?>", "power"),
    (r"<redstone pulse>", "power pulse"),
    (r"<redstone[- ](power|current)>", "power"),
    (r"<redstone[- ]powered>", "powered"),
    (r"<redstone[- ]control(led|lable)>", r"power-control\1"),
    (r"<redstone[- ](control|input|output|i/o|io|mode|level|strength|state)>", r"power \1"),
    (r"<(powered) (?:by|with|via) redstone>" + NOT_SWITCH, r"\1"),
    (r"<(triggered|disabled|enabled|activated|controlled|controllable|toggled|held|locked|stopped|paused|out) "
     r"(?:by|with|via) redstone>" + NOT_SWITCH, r"\1 by power"),
    (r"<(emits?|emitting|outputs?|outputting|receives?|receiving|provides?|providing|produces?) redstone>"
     + NOT_SWITCH, r"\1 power"),
    (r"<redstone (is ignored|to activate)>", r"power \1"),
    (r"<signal strengths>", "power levels"),
    (r"<signal strength>", "power level"),
]
# `<` and `>` mark where a word starts and ends: at any non-letter, so Create's _underlined phrases_ match too.
RULES = [(re.compile(p.replace("<", r"(?<![A-Za-z])").replace(">", r"(?![A-Za-z])"), re.I), r) for p, r in RULES]
BANNED = re.compile(r"(?i)redstone (signal|pulse|control|power)|signal strength")
SMALL = {"a", "an", "of", "by", "the", "to"}
BOOKS = re.compile(r"assets/[^/]+/(?:manual|ae2guide|patchouli_books|book|books|wiki|guide|[a-z_]+_guide)/.*\.(?:json|mdx?|txt)$")


def _cased(src, new):
    """`new` in the case of `src`: UPPER, Title Case, Capitalised or as written."""
    if src.isupper() and len(src) > 1:
        return new.upper()
    words = re.findall(r"[A-Za-z]+", src)
    if len(words) > 1 and all(w[0].isupper() for w in words if w.lower() not in SMALL):
        return " ".join(w if w in SMALL else w[:1].upper() + w[1:] for w in new.split(" "))
    return new[:1].upper() + new[1:] if src[:1].isupper() else new


def rewrite(text):
    if not power_terms.TERM.search(text) and "signal strength" not in text.lower():
        return text
    for pat, rep in RULES:
        text = pat.sub(lambda m: _cased(m.group(0), rep(m) if callable(rep) else m.expand(rep)), text)
    return power_terms.prose(text)


def _jars(paths):
    for p in paths:
        yield from ([p] if p.endswith(".jar") else sorted(glob.glob(os.path.join(p, "**", "*.jar"), recursive=True)))


def _entries(z):
    """(path, bytes) of every en_us lang file and guide-book file, jar-in-jar included."""
    for e in z.namelist():
        if re.fullmatch(r"assets/[^/]+/lang/en_us\.json", e) or BOOKS.fullmatch(e):
            yield e, z.read(e)
        elif e.startswith("META-INF/jarjar/") and e.endswith(".jar"):
            yield from _entries(zipfile.ZipFile(io.BytesIO(z.read(e))))


def owned_langs():
    """{namespace: lang} of this repository's own lang files outside the built-in packs (an Oritech port, a Core
    override); git knows them without walking build folders."""
    import subprocess
    out = {}
    paths = subprocess.run(["git", "-C", ROOT, "ls-files", "mods/**/src/main/resources/assets/*/lang/en_us.json"],
                           capture_output=True, text=True, check=True).stdout.split()
    for p in sorted(paths):
        with open(os.path.join(ROOT, p), encoding="utf-8") as fh:
            out.setdefault(p.split("/")[-3], {}).update(json.load(fh))
    return out


def resonance_namespaces():
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import one_resonance
    return set(one_resonance.RULES)


def collect(paths):
    """{namespace: lang}, {asset path: text} across the jars."""
    langs, books = {}, {}
    for jar in _jars(paths):
        with zipfile.ZipFile(jar) as z:
            for e, raw in _entries(z):
                try:
                    text = raw.decode("utf-8-sig")
                except UnicodeDecodeError:
                    continue
                if e.endswith("/lang/en_us.json"):
                    try:
                        data = json.loads(text)
                    except ValueError:
                        continue  # a few jars ship an empty or broken en_us.json
                    langs.setdefault(e.split("/")[1], {}).update(data)
                else:
                    books[e] = text
    return langs, books


# Check the actual player text, including materials and named parts.
def check_owned():
    bad = []
    for ns, lang in owned_langs().items():
        for key, text in lang.items():
            if isinstance(text, str) and (BANNED.search(text) or power_terms.prose(text) != text):
                bad.append(f"{key}: {text}")
    for file in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/resourcepacks/*/assets/*/lang/en_us.json")):
        with open(file, encoding="utf-8") as handle:
            for key, text in json.load(handle).items():
                if isinstance(text, str) and power_terms.prose(text) != text:
                    bad.append(f"{key}: {text}")
    for line in bad:
        print("Use pack terminology:", line)
    return int(bool(bad))


def main(argv):
    if argv == ["--check-owned"]:
        sys.exit(check_owned())
    check = "--check" in argv
    paths = [a for a in argv if a != "--check"] or [os.path.join(PACK_RUN, "client", "mods")]
    if not any(True for _ in _jars(paths)):
        sys.exit("power_words: no jars in " + ", ".join(paths))
    skip = resonance_namespaces()
    langs, books = collect(paths)
    owned = owned_langs()
    files, left, total, books_out = {os.path.join(PACK, "pack.mcmeta"): json.dumps(MCMETA, indent=2) + "\n"}, [], 0, 0
    for ns in sorted((set(langs) | set(HAND)) - skip):
        # An installed Exile jar can lag behind the source checkout.
        lang = {} if ns.startswith("exile_") else langs.get(ns, {})
        lang = {**lang, **owned.get(ns, {})}
        out = dict(HAND.get(ns, {}))
        for key, text in sorted(lang.items()):
            if isinstance(text, str):
                new = HAND.get(ns, {}).get(key) or rewrite(text)
                if new != text:
                    out[key] = new
                if BANNED.search(new) or power_terms.prose(new) != new:
                    left.append(f"{ns} {key}: {new[:120]}")
        if out:
            total += len(out)
            files[os.path.join(PACK, f"assets/{ns}/lang/en_us.json")] = json.dumps(dict(sorted(out.items())), indent=2, ensure_ascii=False) + "\n"
    # The hand-written Portable Stellar Cannon guide (#1576) replaces the
    # upstream page outright. Never regenerate or prune that authored asset.
    manual = "assets/celestech/wiki/en_us/canon.json"
    books.pop(manual, None)
    for path, text in sorted(books.items()):  # the one_resonance pack holds no books, so none is skipped
        new = power_terms.book(path, text, rewrite)
        if new != text:
            files[os.path.join(PACK, path)] = new
            books_out += 1
        for line in new.splitlines():
            if BANNED.search(line):
                left.append(f"{path}: {line.strip()[:120]}")
    stale = []
    known = set(files) | {os.path.join(PACK, manual)}
    for old in glob.glob(os.path.join(PACK, "**", "*"), recursive=True):
        if os.path.isfile(old) and old not in known:
            stale.append(os.path.relpath(old, ROOT))
            if not check:
                os.remove(old)
    for path, text in files.items():
        if os.path.exists(path) and open(path, encoding="utf-8", newline="").read() == text:  # CRLF books stay CRLF
            continue
        stale.append(os.path.relpath(path, ROOT))
        if not check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w", encoding="utf-8", newline="") as fh:
                fh.write(text)
    for line in left:
        print("left:", line)
    print(f"{total} strings and {books_out} book files reworded; "
          f"{len(left)} left; {len(stale)} file(s) {'stale' if check else 'written'}")
    if check and (stale or left):
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
