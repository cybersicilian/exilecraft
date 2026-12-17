#!/usr/bin/env python3
"""List the plants and ores in the pack that no Herbarium or Lapidary page names, so picking one up teaches nothing.

Reads every jar of an instance for its plant and ore tags, its names and the blocks drawn as plants are (crossed planes),
and the blocks its worldgen files place by name, and leaves out what the pack cuts, hides, merges or unloads. What is
left is for a person to read: a crop's bare block, a cooked or cut piece, soil and masonry need no page, and neither does
a look of a listed block (exile-rules' bestiary/Kinship: the game finds those itself).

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
CROSSED = re.compile(r"(^|[/:])(tinted_)?(cross|crop|flowerbed\w*)$")
MODEL, STATE = re.compile(r"assets/([^/]+)/models/(block/.+)\.json$"), re.compile(r"assets/([^/]+)/blockstates/([^/]+)\.json$")
NOT_WILD = re.compile(r"potted|_plant$|_crop$|^chipped:|^burnt:|^railways:|^interiors:|:track_|planter|cobweb")
ROCK = re.compile(r"(c|forge):(ores|raw_materials|gems|raw_ores)(/|$)")
PLACED = re.compile(r'"Name"\s*:\s*"([a-z0-9_.-]+:[a-z0-9_/]+)"')
BUILT = re.compile(r"^minecraft:|_(leaves|log|wood|hyphae|stem|slab|stairs|wall|button|fence|planks|bricks?|carpet|fan|cap|horizontal)$|:(stripped|polished|chiseled|cracked|cobbled|potted)_")
OURS = {"plants": re.compile(r"exile_\w+:.*(_crop|_seeds?|_sapling|_bush)$"), "ores": re.compile(r"exile_\w+:(loose_.*|.*_ore)$")}


def read(jar, tags, names, crossed, states, placed, depth=0):
    for n in jar.namelist():
        try:
            if n.endswith(".jar") and depth < 2:
                read(zipfile.ZipFile(io.BytesIO(jar.read(n))), tags, names, crossed, states, placed, depth + 1)
            elif m := TAG.match(n):
                tags[f"{m[1]}:{m[2]}"] |= {v if isinstance(v, str) else v["id"] for v in json.loads(jar.read(n)).get("values", [])}
            elif m := MODEL.match(n):
                if CROSSED.search(json.loads(jar.read(n)).get("parent", "")):
                    crossed.add(f"{m[1]}:{m[2]}")
            elif m := STATE.match(n):
                states[f"{m[1]}:{m[2]}"] = set(re.findall(r'"model"\s*:\s*"([^"]+)"', jar.read(n).decode()))
            elif "/worldgen/" in n and n.endswith(".json"):
                placed |= set(PLACED.findall(jar.read(n).decode()))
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
    tags, names, crossed, states, placed = collections.defaultdict(set), {}, set(), {}, set()
    for d in dirs:
        for path in sorted(Path(d).glob("*.jar")):
            read(zipfile.ZipFile(path), tags, names, crossed, states, placed)
    kept = cabinet.verdicts()
    listed = {i for p in cabinet.plants(kept) + cabinet.minerals(kept) for i in p["items"]}
    unloaded = json.loads((cabinet.ROOT / "pack/config/exile_compat/unload.json").read_text())
    gone = {f"{ns}:{i}" for part in unloaded.values() if isinstance(part, dict) for ns, ids in part.items() if isinstance(ids, list) for i in ids}
    for kind, want in (("plants", PLANT), ("ores", ROCK), ("placed by the world", None)):
        found = ({i for t in tags if want.match(t) for i in members(tags, t)} | {i for i in names if OURS[kind].match(i)} if want
                 else {i for i in placed if not BUILT.search(i)})
        if kind == "plants":
            found |= {b for b, models in states.items() if models & crossed and not NOT_WILD.search(b)}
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
