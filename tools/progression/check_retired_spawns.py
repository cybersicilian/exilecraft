#!/usr/bin/env python3
"""No mob spawns only by a retired biome (#2184).

    python3 tools/progression/check_retired_spawns.py

The overworld's retired biomes (Exile Wilderness's rings/overworld.json, "retired": mushroom fields) never generate, so
a mob whose every home is one has nowhere to spawn. This reads every bestiary page's habitat
(mods/exile-core/.../data/<ns>/exile/bestiary/*.json) and every biome modifier that adds spawns (data/<ns>/neoforge/
biome_modifier/**.json in the mods and datapacks) and fails when a mob's homes are all retired. A #tag counts as alive
when the repository's own tag files for it (any module) name a living biome or tag, or when the repository has no file
for it (another mod's tag we can't read is not guessed dead). Exits 1 with the list; 0 when every mob has a living home.
"""
import glob, json, os, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
RINGS = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json")
DATA_ROOTS = sorted(glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data"))
                    + glob.glob(os.path.join(ROOT, "datapacks/*/data")))


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def tag_values(tag):
    """Every value the repository's tag files give #ns:path, or None when the repository has no file for it."""
    ns, path = tag.split(":", 1)
    found = None
    for root in DATA_ROOTS:
        p = os.path.join(root, ns, "tags/worldgen/biome", path + ".json")
        if os.path.exists(p):
            found = (found or []) + [v["id"] if isinstance(v, dict) else v for v in load(p).get("values", [])]
    return found


def alive(entry, retired, seen=()):
    """Does this habitat entry (a biome id or #tag) hold a biome that still generates?"""
    if not entry.startswith("#"):
        return entry not in retired
    tag = entry[1:]
    if tag in seen:
        return False
    values = tag_values(tag)
    if values is None:
        return True
    return any(alive(v, retired, seen + (tag,)) for v in values)


def homes():
    """mob -> {where its homes are named: [habitat entries]}."""
    out = {}
    for page in glob.glob(os.path.join(ROOT, "mods/exile-core/src/main/resources/data/*/exile/bestiary/*.json")):
        p = load(page)
        if p.get("habitat"):
            out.setdefault(p["entity"], {})[os.path.relpath(page, ROOT)] = list(p["habitat"])
    for root in DATA_ROOTS:
        for f in glob.glob(os.path.join(root, "*/neoforge/biome_modifier/**/*.json"), recursive=True):
            m = load(f)
            if m.get("type") != "neoforge:add_spawns" or not isinstance(m.get("biomes"), str):
                continue
            spawners = m["spawners"] if isinstance(m["spawners"], list) else [m["spawners"]]
            for s in spawners:
                out.setdefault(s["type"], {})[os.path.relpath(f, ROOT)] = [m["biomes"]]
    return out


def main():
    retired = set(load(RINGS).get("retired", []))
    bad = []
    for mob, where in sorted(homes().items()):
        entries = [e for es in where.values() for e in es]
        if entries and not any(alive(e, retired) for e in entries):
            bad.append(f"{mob}: every home is retired ({', '.join(sorted(where))})")
    for b in bad:
        print("  " + b)
    print(f"retired biomes {sorted(retired)}: {len(bad)} mob(s) with no living home")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
