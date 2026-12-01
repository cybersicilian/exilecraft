#!/usr/bin/env python3
"""Reads where the fauna mods really spawn each species, and whether it has a loot table, into spawns.json.

Run from the repo root after a boot-test install (it reads the jars in pack-run/server/mods) and whenever a fauna mod
is updated: python3 tools/progression/generators/fauna/spawns.py [MODS_DIR]

The bestiary page's habitat and drops come from here, so the book says what the game does:
- Naturalist: its own biome tags, data/naturalist/tags/worldgen/biome/has_<mob>.json
- Hybrid Birds: its biome modifiers, data/hybrid_birds/neoforge/biome_modifier/*.json
- Critters and Companions: the pack's spawn config, pack/config/crittersandcompanions-common.json5
Only vanilla (minecraft:) and common (c:) entries are kept; optional entries for biome mods the pack doesn't run
(Biomes O' Plenty, Terralith's own ids) are left out, and a #c: tag is dropped when the #minecraft: tag of the same
name is there.
"""
# RETIRED (2026-11-30, #1293): tools/progression/generators/fauna/spawns.json is kept by hand now. A run on 30 Nov changed spawns.json (1+/3- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "tools/progression/generators/fauna/spawns.json"), "generators/fauna/spawns.py")
import glob, json, os, re, sys, zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from species import SPECIES  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "spawns.json")
JARS = {"naturalist": "naturalist-", "crittersandcompanions": "crittersandcompanions-", "hybrid_birds": "hybrid_birds-"}
# Naturalist species whose spawns sit under other tag names (the songbird is six birds; ants live in ant hills).
NAT_TAGS = {"bird": ["has_bluejay", "has_canary", "has_cardinal", "has_finch", "has_robin", "has_sparrow"],
            "snake": ["has_snake", "has_rattlesnake", "has_coral_snake"], "ant": ["has_ant_hill"]}


class Jar:
    def __init__(self, path):
        self.zip = zipfile.ZipFile(path)
        self.names = set(self.zip.namelist())

    def json(self, name):
        return json.loads(self.zip.read(name)) if name in self.names else None


def open_jars(mods):
    out = {}
    for ns, prefix in JARS.items():
        hits = sorted(glob.glob(os.path.join(mods, prefix + "*.jar")))
        if not hits:
            sys.exit(f"spawns: no {prefix}*.jar in {mods}")
        out[ns] = Jar(hits[-1])
    return out


def entries(values, jar, ns):
    """Flattened biome entries; the mod's own nested biome tags are expanded."""
    out = []
    for v in values if isinstance(values, list) else [values]:
        v = v if isinstance(v, str) else v["id"]
        if v.startswith(f"#{ns}:"):
            tag = jar.json(f"data/{ns}/tags/worldgen/biome/{v.split(':', 1)[1]}.json")
            out += entries(tag["values"], jar, ns) if tag else []
        elif v.lstrip("#").split(":")[0] in ("minecraft", "c"):
            out.append(v)
    return out


def tidy(biomes):
    have = set(biomes)
    keep = [b for b in biomes if not (b.startswith("#c:") and "#minecraft:" + b[3:] in have)]
    return sorted(set(keep), key=lambda b: (not b.startswith("#"), b))


def naturalist(jar, path):
    out = []
    for tag in NAT_TAGS.get(path, [f"has_{path}"]):
        t = jar.json(f"data/naturalist/tags/worldgen/biome/{tag}.json")
        out += entries(t["values"], jar, "naturalist") if t else []
    return out


def hybrid(jar):
    out = {}
    for name in sorted(n for n in jar.names if n.startswith("data/hybrid_birds/neoforge/biome_modifier/") and n.endswith(".json")):
        mod = jar.json(name)
        spawners = mod["spawners"] if isinstance(mod["spawners"], list) else [mod["spawners"]]
        for s in spawners:
            out.setdefault(s["type"].split(":")[1], []).extend(entries(mod["biomes"], jar, "hybrid_birds"))
    return out


def critters():
    with open(os.path.join(ROOT, "pack/config/crittersandcompanions-common.json5"), encoding="utf-8") as f:
        text = f.read()
    out, mob = {}, None
    for line in text.splitlines():
        if m := re.match(r"\s*(\w+): \[", line):
            mob = m.group(1)
            out.setdefault(mob, [])
        if (m := re.search(r'biome_spec: "([^"]+)"', line)) and mob:
            out[mob].append(m.group(1))
    return out


def main():
    jars = open_jars(sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "pack-run/server/mods"))
    hyb, crit = hybrid(jars["hybrid_birds"]), critters()
    table, missing = {}, []
    for ns, path, *_rest in SPECIES:
        jar = jars[ns]
        if f"assets/{ns}/lang/en_us.json" in jar.names and f"entity.{ns}.{path}" not in jar.json(f"assets/{ns}/lang/en_us.json"):
            missing.append(f"{ns}:{path}")
        biomes = naturalist(jar, path) if ns == "naturalist" else hyb.get(path, []) if ns == "hybrid_birds" else crit.get(path, [])
        table[f"{ns}:{path}"] = {"habitat": tidy(biomes),
                                 "loot": f"data/{ns}/loot_table/entities/{path}.json" in jar.names}
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(table, f, indent=1)
        f.write("\n")
    if missing:
        sys.exit(f"spawns: no such entity in its jar: {', '.join(missing)}")
    print(f"spawns: {len(table)} species, {sum(not v['habitat'] for v in table.values())} without a spawn, "
          f"{sum(not v['loot'] for v in table.values())} without a loot table")


if __name__ == "__main__":
    main()
