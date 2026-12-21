#!/usr/bin/env python3
"""Can each of the Frontier's wild mobs spawn somewhere the pack really makes (#3574)?

Their habitat tags once named vanilla biomes and few others, so on Terralith's ground and in its caves (biomes of their
own, under whatever ground) most had nowhere to go. For every mob a biome modifier adds, this fails when

- its biomes name nothing the pack registers;
- its placement rule keeps it underground (``UNDER``) and none of its biomes is a cave; or
- its rule wants open sky (``OPEN``) and all of them are caves.

It also prints the rings' land that no mob of ours lives on, which is a report and not a fault.

    python3 tools/progression/check_mob_habitats.py [--index DIR]

Needs the content index for the pack's biomes (rings.load_index_biomes). This checks registered biomes and
named placement rules, not actual biome occurrence at a given Y or natural spawn success. Exits 1 on a fault.
"""
import argparse, glob, json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from repo_paths import CONTENT_INDEX, REPO  # noqa: E402
from rings import RINGS, UNDERGROUND, Rings, load_index_biomes  # noqa: E402

FRONTIER = os.path.join(REPO, "mods/exile-frontier/src/main")
CAVE = UNDERGROUND + ("dripstone", "lush_caves", "glimmering_weald")
UNDER, OPEN = {"underStone", "deep"}, {"openNight", "byDay", "underSky"}  # placement rules in the *Fauna classes
PLACE = re.compile(r"place\(event, ([A-Z_]+)\.get\(\),(?: SpawnPlacementTypes\.\w+,)? \w+::(\w+)\)")


def rules():
    """mob path -> the name of its placement rule."""
    out = {}
    for path in glob.glob(os.path.join(FRONTIER, "java/**/*Fauna.java"), recursive=True):
        with open(path, encoding="utf-8") as f:
            out.update((m.lower(), rule) for m, rule in PLACE.findall(f.read()))
    return out


def spawns():
    """mob id -> the biomes its modifiers name."""
    out = {}
    for path in glob.glob(os.path.join(FRONTIER, "resources/data/*/neoforge/biome_modifier/*.json")):
        with open(path, encoding="utf-8") as f:
            d = json.load(f)
        if d.get("type") != "neoforge:add_spawns":
            continue
        rows = d["spawners"] if isinstance(d["spawners"], list) else [d["spawners"]]
        where = d["biomes"] if isinstance(d["biomes"], list) else [d["biomes"]]
        for row in rows:
            out.setdefault(row["type"], []).extend(where)
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--index", default=CONTENT_INDEX)
    rings, rule_of, faults, lived = Rings(*load_index_biomes(ap.parse_args().index)), rules(), [], set()
    mobs = spawns()
    for mob, where in sorted(mobs.items()):
        here = rings.biomes(where)
        caves = {b for b in here if any(w in b for w in CAVE)}
        rule = rule_of.get(mob.split(":")[1], "")
        lived |= here
        if not here:
            faults.append(f"{mob}: {', '.join(where)} holds no biome the pack registers")
        elif rule in UNDER and not caves:
            faults.append(f"{mob}: keeps underground ({rule}), but none of its {len(here)} biomes is a cave")
        elif rule in OPEN and caves == here:
            faults.append(f"{mob}: wants open sky ({rule}), but all its biomes are caves")
    for f in faults:
        print("FAULT", f)
    for ring in RINGS["rings"]:
        bare = sorted(rings.biomes(ring["land"] + ring["mountain"]) - lived)
        print(f"{ring['name']}: {len(bare)} land biomes without a mob of ours" + (": " + ", ".join(bare) if bare else ""))
    print(f"{len(mobs)} mobs, {len(faults)} faults")
    return 1 if faults else 0


if __name__ == "__main__":
    sys.exit(main())
