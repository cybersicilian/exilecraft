#!/usr/bin/env python3
"""Player terminology for Cinnabar, signals and energy (#1352, #2498, #3427).
Signal Wire carries on/off commands. Energy Wire carries FE. Local dials can give graded readings.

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

import power_audit
import power_terms

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
from repo_paths import PACK_RUN  # noqa: E402

PACK = os.path.join(ROOT, "mods/exile-core/src/main/resources/resourcepacks/power_words")
MCMETA = {"pack": {"description": "Exile: Signals and Power", "pack_format": 34}}
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "power_words_hand.json"), encoding="utf-8") as _f:
    HAND = json.load(_f)  # Explicit translations take priority over rules.
BANNED = re.compile(r"(?i)redstone (signal|pulse|control|power)|signal strength")
BOOKS = re.compile(r"assets/[^/]+/(?:manual|ae2guide|patchouli_books|book|books|wiki|guide|[a-z_]+_guide)/.*\.(?:json|mdx?|txt)$")


def measured_key(key):
    # Technical configs and commands edit native values. Their labels must match those inputs.
    return not any(word in key.lower() for word in ("config", "setting", "command.", "debug."))


def rewrite(text, key=""):
    # Apply even the multi-word rules only to display spans. A path such
    # as mod:redstone_control must survive in a book link unchanged.
    return power_terms.prose(text, units=measured_key(key))


def stale_label(text, key=""):
    """A mod can name a retired part even when no automatic rewrite applies."""
    return bool(power_audit.stale(text)) or rewrite(text, key) != text


def language_overlay(ns, shipped, local):
    """Keep local wording when the pack ships an upstream jar instead of the fork."""
    out = dict(HAND.get(ns, {}))
    left = []
    for key, text in sorted({**shipped, **local}.items()):
        if not isinstance(text, str):
            continue
        new = out.get(key) or rewrite(text, key)
        original = shipped.get(key)
        if new != text or (isinstance(original, str) and original != text and stale_label(original, key)):
            out[key] = new
        if stale_label(new, key):
            left.append(f"{ns} {key}: {new[:120]}")
    return out, left


def book_text(path, text):
    import power_books
    import unit_books
    return power_terms.book(path, unit_books.adapt(path, power_books.adapt(path, text)), rewrite)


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
            if isinstance(text, str) and stale_label(text, key):
                bad.append(f"{key}: {text}")
    for file in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/resourcepacks/*/assets/*/lang/en_us.json")):
        with open(file, encoding="utf-8") as handle:
            for key, text in json.load(handle).items():
                if isinstance(text, str) and stale_label(text, key):
                    bad.append(f"{key}: {text}")
    bad.extend(power_audit.issues(ROOT))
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
        shipped = {} if ns.startswith("exile_") else langs.get(ns, {})
        out, unresolved = language_overlay(ns, shipped, owned.get(ns, {}))
        left.extend(unresolved)
        if out:
            total += len(out)
            files[os.path.join(PACK, f"assets/{ns}/lang/en_us.json")] = json.dumps(dict(sorted(out.items())), indent=2, ensure_ascii=False) + "\n"
    # The hand-written Portable Stellar Cannon guide (#1576) replaces the
    # upstream page outright. Never regenerate or prune that authored asset.
    manual = "assets/celestech/wiki/en_us/canon.json"
    books.pop(manual, None)
    for path, text in sorted(books.items()):  # the one_resonance pack holds no books, so none is skipped
        new = book_text(path, text)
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
