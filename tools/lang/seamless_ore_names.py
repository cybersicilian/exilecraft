#!/usr/bin/env python3
"""Seamless Ores' variants read as their base ore (#3066): "Tuff Diamond Ore" is "Diamond Ore".

    python3 tools/lang/seamless_ore_names.py [JAR] [--check]

Seamless Ores is look only (#2878): a variant is our own ore restyled to the stone around it, so its name drops the
host stone. Reads the jar's own names (default pack-run/client/mods/seamlessores-neoforge-*.jar, the 1.21.1 build
nested inside it) and writes every block.seamlessores.* name without its host into Exile Core's always-on one_name
pack (assets/seamlessores/lang/en_us.json), which sits above the mods. A host's display words are the prefix most of
its variants share; a host with a single variant is matched on its id's words. --check writes nothing and exits 1 when
the file would change. Silk touch giving the base block, and mining XP as the base, are Exile Core's
compat/SeamlessOres.
"""
import power_terms

import glob
import io
import json
import pathlib
import sys
import zipfile
from collections import Counter, defaultdict

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-core/src/main/resources/resourcepacks/one_name/assets/seamlessores/lang/en_us.json"
INNER = "META-INF/monolith/jars/seamlessores-neoforge-1.21.1-"


def read_jar(path):
    with zipfile.ZipFile(path) as outer:
        name = next(n for n in outer.namelist() if n.startswith(INNER) and n.endswith(".jar"))
        with zipfile.ZipFile(io.BytesIO(outer.read(name))) as inner:
            lang = json.loads(inner.read("assets/seamlessores/lang/en_us.json"))
            ids = json.loads(inner.read("seamlessores/ids.json"))["ids"]
    return lang, ids


def split_code(text):
    """A leading formatting code (a section sign and its letter) and the rest."""
    return (text[:2], text[2:]) if text.startswith("§") else ("", text)


def host_words(host, names):
    """The words a host's variants open with: the prefix most of them share, else the host id's own words."""
    if len(names) >= 3:
        counts = Counter()
        for n in names:
            words = split_code(n)[1].split()
            for i in range(1, len(words)):
                counts[" ".join(words[:i])] += 1
        best = [p for p, c in counts.items() if c * 2 > len(names)]
        if best:
            return max(best, key=len)
    tokens = host.split("_")
    for i in range(len(tokens)):
        guess = " ".join(t.capitalize() for t in tokens[i:])
        if all(split_code(n)[1].startswith(guess + " ") for n in names):
            return guess
    return ""


def names(lang, ids):
    by_host = defaultdict(list)
    for key, block in ids.items():
        host = key.split("|", 1)[0]
        name = lang.get("block.seamlessores." + block)
        if name:
            by_host[host].append((block, name))
    out = {}
    for host, rows in by_host.items():
        words = host_words(host, [n for _, n in rows])
        for block, name in rows:
            code, rest = split_code(name)
            if words and rest.startswith(words + " "):
                out["block.seamlessores." + block] = code + power_terms.display(rest[len(words) + 1:])
    return dict(sorted(out.items()))


def main(argv):
    check = "--check" in argv
    args = [a for a in argv if not a.startswith("--")]
    jar = args[0] if args else (sorted(glob.glob(str(ROOT / "pack-run/client/mods/seamlessores-neoforge-*.jar"))) or [None])[-1]
    if not jar:
        sys.exit("no Seamless Ores jar: pass its path")
    text = json.dumps(names(*read_jar(jar)), indent=2, ensure_ascii=False) + "\n"
    old = OUT.read_text() if OUT.exists() else ""
    if text == old:
        return 0
    if check:
        print(f"{OUT.relative_to(ROOT)} is stale: run tools/lang/seamless_ore_names.py")
        return 1
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(text)
    print("wrote", OUT.relative_to(ROOT), len(json.loads(text)), "names")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
