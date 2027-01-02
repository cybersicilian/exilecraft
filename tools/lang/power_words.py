#!/usr/bin/env python3
"""Player terminology for Cinnabar, signals and energy (#1352, #2498, #3427).
Signal Wire carries levels from 0 to 15. Energy Wire carries FE. Extract reads a public dial.

    python3 tools/lang/power_words.py [--check] [JAR_OR_DIR ...]
    python3 tools/lang/power_words.py --check-owned   # check Exile text directly, no installed jars needed
    python3 tools/lang/power_words.py --check-pack [--mods DIR]   # verify both overlays against packwiz pins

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
from pathlib import Path

import power_audit
import power_terms

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
from repo_paths import PACK_RUN, our_resources  # noqa: E402

PACK = os.path.join(ROOT, "mods/exile-core/src/main/resources/resourcepacks/power_words")
MCMETA = {"pack": {"description": "Exile: Signals and Power", "pack_format": 34}}
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "power_words_hand.json"), encoding="utf-8") as _f:
    HAND = json.load(_f)  # Explicit translations take priority over rules.
FOREIGN = re.compile(r"/_?(?!en_us/)[a-z]{2}_[a-z]{2}/", re.I)
FALLBACK = re.compile(r"redstone (signal|pulse|control|power)|signal strength", re.I)
BOOK_DIR = re.compile(r"manual|ae2guide|patchouli_books|book|books|wiki|guide|[a-z_]+_guide")
BOOKS = re.compile(rf"assets/[^/]+/(?:{BOOK_DIR.pattern})/.*\.(?:json|mdx?|txt)$")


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
    if path == "assets/oracle_index/books/oritech/docs/getting_started/lasers.mdx":
        return """---
title: Laser Power
icon: oritech:item/laser_arm_block
---

Use a [Target Designator](@oritech:target_designator) to aim the [Enderic Laser](@oritech:laser_arm_block).
A stock laser draws 320 kW from a wire and sends 256 kW along the beam. Keep clear of the beam. It burns living things and cuts ordinary glass. Sapphire Glass lets it through.

A [Laser Mirror](@oritech:laser_mirror) turns the beam. A [Laser Receiver](@oritech:laser_receiver) gives 192 kW to wires. Aim straight at an [Atomic Forge](@oritech:atomic_forge_block) to run it on light.

At Act 9, build a Quantum Illuminator at each end of a long link. Use the same named paper on both prisms. Sneak-use one empty-handed to make it an output. All loaded outputs at that address share the incoming light across any distance or dimension.
"""

    import power_books
    import unit_books
    page = power_terms.book(path, unit_books.adapt(path, power_books.adapt(path, text)), rewrite)
    if path.endswith(("/utility/laser_arm_block.mdx", "/utility/shrinker_block.mdx")) and path.startswith("assets/oracle_index/books/oritech/"):
        return re.sub(r"(?m) $", "", page)
    return page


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


def source_assets(root):
    """Include new source files and built-in packs even before they reach Git."""
    for folder in map(Path, our_resources(root)):
        yield folder / "assets"
        yield from sorted(folder.glob("resourcepacks/*/assets"))
    for pattern in ("datapacks/*/assets", "resourcepacks/*/assets", "pack/resourcepacks/*/assets"):
        yield from sorted(root.glob(pattern))


def owned_langs():
    """Local overrides for generation. Never use a generated overlay as its own input."""
    out = {}
    for folder in map(Path, our_resources(ROOT)):
        for path in sorted(folder.glob("assets/*/lang/en_us.json")):
            out.setdefault(path.parent.parent.name, {}).update(json.loads(path.read_bytes()))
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


def book_labels(text):
    """Decode JSON escapes before matching, including newlines before a stale word."""
    for match in power_terms.FIELD.finditer(text):
        try:
            yield json.loads('"' + match[2] + '"')
        except json.JSONDecodeError:  # Some imported books use lenient JSON.
            yield match[2]
    # Keep catching English instructions in mod-specific fields outside the rewrite rules.
    if FALLBACK.search(text):
        for line in power_terms.FIELD.sub("", text).splitlines():
            if FALLBACK.search(line):
                yield line


def book_issues(path, text):
    """Check English text and the English fallback paragraphs bundled with translations."""
    if FOREIGN.search(path):
        lines = (line for line in text.splitlines() if FALLBACK.search(line))
    elif path.endswith(".json"):
        lines = book_labels(text)
    else:
        lines = text.splitlines()
    for line in lines:
        if power_audit.stale(line):
            yield f"{path}: {line.strip()[:180]}"


def owned_issues(root):
    """Check each file before namespace merging can hide an old or new label."""
    for assets in source_assets(root):
        for path in sorted(assets.glob("*/lang/en_us.json")):
            for key, text in json.loads(path.read_bytes()).items():
                if isinstance(text, str) and stale_label(text, key):
                    yield f"{path.relative_to(root)}: {key}: {text}"
        for folder in sorted(assets.glob("*/*")):
            if not BOOK_DIR.fullmatch(folder.name):
                continue
            for path in sorted(folder.rglob("*")):
                if BOOKS.fullmatch(path.relative_to(assets.parent).as_posix()) and path.is_file():
                    yield from book_issues(path.relative_to(root).as_posix(), path.read_text(encoding="utf-8-sig"))
    for ns, entries in HAND.items():
        for key, text in entries.items():
            if stale_label(text, key):
                yield f"tools/lang/power_words_hand.json: {ns} {key}: {text}"
    yield from power_audit.issues(root)


def check_owned():
    bad = list(owned_issues(Path(ROOT)))
    for line in bad:
        print("Use pack terminology:", line)
    print(f"{len(bad)} player terminology issues.")
    return int(bool(bad))


def main(argv):
    if argv == ["--check-owned"]:
        sys.exit(check_owned())
    if argv[:1] == ["--check-pack"]:
        import argparse
        from manufacturing.providers import pinned
        import one_resonance
        # Old jars left in pack-run must not reintroduce removed mods.
        parser = argparse.ArgumentParser(description="Verify both translation packs against packwiz pins.")
        parser.add_argument("--mods", action="append", default=[], help="additional directory of pinned jars")
        args = parser.parse_args(argv[1:])
        argv = ["--check", *sorted(str(jar) for jar in pinned(args.mods))]
        one_resonance.main(argv)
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
        left.extend(book_issues(path, new))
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
    if check:
        for path in stale:
            print("stale:", path)
    for line in left:
        print("left:", line)
    print(f"{total} strings and {books_out} book files reworded; "
          f"{len(left)} left; {len(stale)} file(s) {'stale' if check else 'written'}")
    if check and (stale or left):
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
