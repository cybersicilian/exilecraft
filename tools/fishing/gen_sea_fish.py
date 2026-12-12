#!/usr/bin/env python3
"""The sea and coast biomes' own catch and habitat lines (#3347, #1667; docs/biome-expansion.md § 3c).

Tide's saltwater fish bite in every ocean and beach by temperature. Here each of the nine sea biomes gets fish that
bite mostly there: a copy of Tide's fish file with a `tide:conditional` modifier that multiplies its weight inside the
biome. Nothing is taken from the vanilla seas. Writes, under mods/exile-wilderness/src/main/resources/data/:
  tide/fishing/fish/saltwater/<fish>.json   Tide's file plus one conditional modifier per biome in CATCH
Tide ranks its own files below any other mod's at the same id (mods/tide/FORK.md, change 3), so these copies win.

It also adds each sea biome to the Systema habitat of the creatures mods/exile-wilderness/tools/gen_sea_biomes.py
sets there (exile-core data/<ns>/exile/bestiary/<mob>.json), unless a tag already in that habitat holds the biome.

    python3 tools/fishing/gen_sea_fish.py [--check]

--check writes nothing and exits 1 when a file would change. Run again after a new Tide release or a change to
gen_sea_biomes.py's spawns.
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
TIDE_FISH = ROOT / "mods/tide/src/generated-1.21.1/resources/data/tide/fishing/fish/saltwater"
WILD = ROOT / "mods/exile-wilderness/src/main/resources/data"
SEA = ROOT / "mods/exile-wilderness/tools/gen_sea_biomes.py"
BESTIARY = ROOT / "mods/exile-core/src/main/resources/data"
NS = "exile_wilderness"

# Each biome's own catch: (Tide fish, weight multiplier inside the biome). The first is the biome's signature.
CATCH = {
    "kelp_forest": [("great_white_shark", 6), ("ocean_perch", 2)],       # sharks hunt the seals in the kelp
    "shoals": [("anchovy", 6), ("mackerel", 3), ("tuna", 3), ("red_snapper", 3), ("ocean_perch", 2)],  # the richest
    "ice_shelf": [("flounder", 4)],                                       # with Tide's frozen fish through the holes
    "trench": [("coelacanth", 10), ("shooting_starfish", 4)],            # abyssal
    "vent_field": [("sun_emblem", 6)],                                    # the vents' heat
    "sargasso": [("mahi_mahi", 8), ("sailfish", 3)],                     # mahi-mahi shelter under the weed mats
    "salt_marsh": [("snook", 6)],                                         # the estuary fish
    "tidal_flats": [("flounder", 6)],                                     # flatfish on the mud
    "black_sand_coast": [("ocean_perch", 6)],                             # the cold coast's redfish
}


def tide_fish():
    out = {}
    for biome, fish in CATCH.items():
        for name, mult in fish:
            out.setdefault(name, []).append((biome, mult))
    files = {}
    for name, places in sorted(out.items()):
        src = TIDE_FISH / f"{name}.json"
        if not src.exists():
            sys.exit(f"{name}: no Tide saltwater fish file at {src}")
        data = json.loads(src.read_text())
        mods = [m for m in data.get("modifiers", []) if not _ours(m)]
        for biome, mult in places:
            mods.append({"type": "tide:conditional", "multiplier": float(mult),
                         "if": {"type": "tide:found_in", "biomes": [f"{NS}:{biome}"]}})
        data["modifiers"] = mods
        files[WILD / f"tide/fishing/fish/saltwater/{name}.json"] = data
    return files


def _ours(m):
    return m.get("type") == "tide:conditional" and any(
        b.startswith(f"{NS}:") for b in m.get("if", {}).get("biomes", []))


def sea_spawns():
    """{biome: [mob id]} from gen_sea_biomes.py's sea(...) calls, in order."""
    text = SEA.read_text()
    out = {}
    for m in re.finditer(r'^sea\("([a-z_]+)"(.*?)(?=^sea\(|^# ----|\Z)', text, re.S | re.M):
        out[m.group(1)] = list(dict.fromkeys(re.findall(r'mob\("([a-z0-9_]+:[a-z0-9_]+)"', m.group(2))))
    if set(out) != set(CATCH):
        sys.exit(f"gen_sea_biomes.py's biomes {sorted(out)} differ from CATCH's {sorted(CATCH)}")
    return out


def biome_tags():
    """{biome id: set of '#ns:path' tags} from Exile Wilderness's own biome tag files."""
    tags = {}
    for f in WILD.glob("*/tags/worldgen/biome/**/*.json"):
        ns = f.relative_to(WILD).parts[0]
        path = "/".join(f.relative_to(WILD / ns / "tags/worldgen/biome").with_suffix("").parts)
        for v in json.loads(f.read_text()).get("values", []):
            v = v["id"] if isinstance(v, dict) else v
            tags.setdefault(v, set()).add(f"#{ns}:{path}")
    return tags


def habitats():
    tags = biome_tags()
    files = {}
    for biome, mobs in sea_spawns().items():
        bid = f"{NS}:{biome}"
        for mob in mobs:
            ns, path = mob.split(":")
            f = BESTIARY / ns / "exile/bestiary" / f"{path}.json"
            if not f.exists():
                print(f"  no bestiary entry for {mob} (set in {biome}); left for the creatures lane")
                continue
            data = files.get(f) or json.loads(f.read_text())
            hab = data.setdefault("habitat", [])
            if bid in hab or any(h in tags.get(bid, ()) for h in hab):
                continue
            hab.append(bid)
            files[f] = data
    return files


def main():
    check = "--check" in sys.argv[1:]
    stale = []
    for path, data in {**tide_fish(), **habitats()}.items():
        text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
        if path.exists() and path.read_text() == text:
            continue
        stale.append(path.relative_to(ROOT))
        if not check:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
    for p in stale:
        print(("stale: " if check else "wrote ") + str(p))
    if check and stale:
        sys.exit(1)


if __name__ == "__main__":
    main()
