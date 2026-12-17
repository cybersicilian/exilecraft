#!/usr/bin/env python3
"""List the plants and ores in the pack that no Herbarium or Lapidary page names, so picking one up teaches nothing.

Reads every jar of an instance for its plant and ore tags and its names, and leaves out what the pack cuts, hides,
merges or unloads. What is left is for a person to read: a crop's bare block and a cooked or cut piece need no page.

  python3 tools/bestiary/cabinet_gaps.py path/to/instance/mods [more dirs]
"""
import collections
import io
import json
import re
import sys
import zipfile
from pathlib import Path

import gen_cabinet as cabinet

TAG = re.compile(r"data/([^/]+)/tags/(?:item|block)s?/(.*)\.json$")
LANG = re.compile(r"assets/[^/]+/lang/en_us\.json$")
NAME = re.compile(r"(?:item|block)\.([a-z0-9_-]+)\.([a-z0-9_/]+)$")
PLANT = re.compile(r"(c|forge):(crops|seeds|mushrooms|flowers|saplings|fruits|vegetables|berries|foods/(fruit|vegetable|berry))(/|$)|"
                   r"minecraft:(flowers|small_flowers|tall_flowers|saplings|villager_plantable_seeds|crops|corals|coral_plants)$")
ROCK = re.compile(r"(c|forge):(ores|raw_materials|gems|raw_ores)(/|$)")
OURS = {"plants": re.compile(r"exile_\w+:.*(_crop|_seeds?|_sapling|_bush)$"), "ores": re.compile(r"exile_\w+:(loose_.*|.*_ore)$")}


def read(jar, tags, names, depth=0):
    for n in jar.namelist():
        try:
            if n.endswith(".jar") and depth < 2:
                read(zipfile.ZipFile(io.BytesIO(jar.read(n))), tags, names, depth + 1)
            elif m := TAG.match(n):
                tags[f"{m[1]}:{m[2]}"] |= {v if isinstance(v, str) else v["id"] for v in json.loads(jar.read(n)).get("values", [])}
            elif LANG.match(n):
                names.update({f"{m[1]}:{m[2]}": v for k, v in json.loads(jar.read(n)).items() if (m := NAME.match(k))})
        except (ValueError, zipfile.BadZipFile):
            continue    # a file that is not plain JSON names nothing we need


def members(tags, tag, seen=()):
    out = set()
    for v in tags.get(tag, ()):
        out |= {v} if not v.startswith("#") else members(tags, v[1:], (*seen, tag)) if v[1:] not in seen else set()
    return out


def main(dirs):
    tags, names = collections.defaultdict(set), {}
    for d in dirs:
        for path in sorted(Path(d).glob("*.jar")):
            read(zipfile.ZipFile(path), tags, names)
    kept = cabinet.verdicts()
    listed = {i for p in cabinet.plants(kept) + cabinet.minerals(kept) for i in p["items"]}
    unloaded = json.loads((cabinet.ROOT / "pack/config/exile_compat/unload.json").read_text())
    gone = {f"{ns}:{i}" for part in unloaded.values() if isinstance(part, dict) for ns, ids in part.items() if isinstance(ids, list) for i in ids}
    for kind, want in (("plants", PLANT), ("ores", ROCK)):
        found = {i for t in tags if want.match(t) for i in members(tags, t)} | {i for i in names if OURS[kind].match(i)}
        missing = collections.defaultdict(list)
        for i in sorted(found):
            if i in names and i not in listed and i not in gone and kept(i):
                missing[i.split(":")[0]].append(i.split(":")[1])
        print(f"{kind}: {sum(map(len, missing.values()))} with no page")
        for ns, ids in sorted(missing.items()):
            print(f"  {ns}: {' '.join(ids)}")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    main(sys.argv[1:])
