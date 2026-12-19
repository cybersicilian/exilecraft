#!/usr/bin/env python3
"""Spreads the pack's sea creatures through every sea, coast and Fathom biome of ours (Ian, 2026-12-18: "I want lots
of seas creatures to be adedd plz"; docs/oceans.md, "Sea creatures").

    python3 mods/exile-wilderness/tools/gen_sea_creatures.py          # write files
    python3 mods/exile-wilderness/tools/gen_sea_creatures.py --check  # verify up to date

The pack carries well over a hundred sea creatures (Tide, Spawn, Alex's Mobs, Naturalist, Fish of Thieves, Critters
and Companions, Alex's Caves), but most of their mods pick waters by vanilla biome id, so our own seas (the Kelp
Forest, the Shoals, the reef, the Trench, the coasts, the Fathom) had only what `#minecraft:is_ocean` brings. This
table says which creature lives in which kind of water, and writes it two ways:

- TAGS: our biomes joined to the other mod's own spawn tag, where it has one. Nothing loads the tag without the mod.
- SPAWNS: a NeoForge add_spawns biome modifier per mod and biome, conditioned on the mod, where the mod lists biomes
  by id or spawns by its own config.

A creature already given to a biome elsewhere (gen_sea_biomes.py's `mods`, gen_fathom.py) is not repeated here.
Weights follow those files: schooling fish 6 to 10, single hunters 1 to 4, giants 1.
"""
import json
import pathlib
import sys

NS = "exile_wilderness"
DATA = pathlib.Path(__file__).resolve().parents[1] / "src/main/resources/data"

# The kinds of water, by biome.
COLD = ["kelp_forest", "ice_shelf"]
TEMPERATE = ["shoals", "boundary_sea"]
WARM = ["sargasso", "barrier_reef"]
DEEP = ["trench", "vent_field"]
COAST = ["salt_marsh", "tidal_flats", "black_sand_coast"]
MIDNIGHT, PLAIN, HADAL = ["fathom"], ["abyssal_plain"], ["hadal_trench"]
FATHOM = MIDNIGHT + PLAIN + HADAL

# Other mods' spawn tags: tag -> our biomes.
TAGS = {
    "spawn:mob_spawns/tuna_spawns": DEEP + TEMPERATE,
    "spawn:mob_spawns/herring_spawns": TEMPERATE + COLD,
    "spawn:mob_spawns/bluefish_spawns": COLD + TEMPERATE,
    "spawn:mob_spawns/sunfish_spawns": COLD + WARM,
    "spawn:mob_spawns/barracuda_spawns": WARM,
    "spawn:mob_spawns/seahorse_spawns": WARM,
    "spawn:mob_spawns/giant_clam_spawns": WARM,
    "spawn:mob_spawns/sea_cow_spawns": ["shoals", "sargasso"],
    "spawn:mob_spawns/coastal_crab_spawns": COAST + TEMPERATE,
    "spawn:mob_spawns/angler_fish_spawns": DEEP + FATHOM,
    "fishofthieves:spawns_ancientscales": WARM,
    "fishofthieves:spawns_plentifins": WARM,
    "naturalist:has_great_white_shark": WARM + TEMPERATE,
    # The Fathom is no `is_ocean` biome (the overworld's wrecks and monuments must not look for it), so the deep
    # creatures that go by that tag are named here.
    "naturalist:has_anglerfish": FATHOM,
    "naturalist:has_giant_isopod": PLAIN + HADAL,
    "naturalist:has_blobfish": PLAIN,
    "naturalist:has_jellyfish": MIDNIGHT,
    "hybrid_birds:puffin_spawn_biomes": ["black_sand_coast", "ice_shelf"],
    "hybrid_birds:seagull_spawn_biomes": COAST,
}

# Spawns by modifier: mod -> [(entity, weight, min, max, biomes)].
SPAWNS = {
    "alexsmobs": [
        ("orca", 2, 1, 3, COLD),
        ("cachalot_whale", 1, 1, 1, DEEP + TEMPERATE + MIDNIGHT),
        ("hammerhead_shark", 4, 1, 2, WARM),
        ("hammerhead_shark", 2, 1, 1, TEMPERATE),
        ("mantis_shrimp", 6, 1, 2, ["barrier_reef", "tidal_flats"]),
        ("comb_jelly", 6, 2, 4, COLD + DEEP),
        ("comb_jelly", 10, 2, 5, MIDNIGHT),
        ("mimic_octopus", 3, 1, 1, WARM),
        ("lobster", 5, 1, 3, COLD + ["salt_marsh", "black_sand_coast"]),
        ("giant_squid", 1, 1, 1, ["vent_field"]),
        ("flying_fish", 8, 2, 5, ["barrier_reef"] + TEMPERATE),
        ("seagull", 5, 1, 3, COAST),
    ],
    "crittersandcompanions": [
        ("sea_bunny", 5, 1, 2, ["barrier_reef", "shoals", "kelp_forest"]),
        ("dumbo_octopus", 3, 1, 1, DEEP + MIDNIGHT + PLAIN),
    ],
    "spawn": [
        ("spider_crab", 15, 1, 2, COLD + ["trench"]),
        ("spider_crab", 6, 1, 2, PLAIN),
        ("seal", 8, 1, 3, ["ice_shelf"]),
    ],
    "tide": [
        ("abyss_angler", 6, 1, 1, MIDNIGHT + HADAL),
        ("abyss_angler", 4, 1, 1, PLAIN),
        ("anglerfish", 6, 1, 1, MIDNIGHT),
        ("luminescent_jellyfish", 8, 2, 4, MIDNIGHT),
        ("glowfish", 8, 2, 5, MIDNIGHT + PLAIN),
        ("deep_grouper", 6, 1, 2, PLAIN),
        ("shadow_snapper", 4, 1, 2, HADAL),
    ],
}


def files() -> dict[pathlib.Path, dict]:
    out: dict[pathlib.Path, dict] = {}
    for tag, biomes in TAGS.items():
        ns, name = tag.split(":")
        out[DATA / f"{ns}/tags/worldgen/biome/{name}.json"] = {
            "replace": False, "values": [f"{NS}:{b}" for b in biomes]}
    for mod, rows in SPAWNS.items():
        by_biome: dict[str, list[dict]] = {}
        for entity, weight, lo, hi, biomes in rows:
            for b in biomes:
                by_biome.setdefault(b, []).append({"type": f"{mod}:{entity}", "weight": weight, "minCount": lo, "maxCount": hi})
        for b, spawners in by_biome.items():
            out[DATA / f"{NS}/neoforge/biome_modifier/{b}_sea_{mod}.json"] = {
                "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": mod}],
                "type": "neoforge:add_spawns", "biomes": f"{NS}:{b}", "spawners": spawners}
    return out


def roster() -> str:
    """The table for docs/oceans.md: each biome and what this script gives it."""
    by: dict[str, list[str]] = {}
    for tag, biomes in TAGS.items():
        name = tag.split("/")[-1].split(":")[-1]
        for k in ("_spawns", "_spawn_biomes", "spawns_", "has_"):
            name = name.replace(k, "")
        for b in biomes:
            by.setdefault(b, []).append(name.replace("_", " "))
    for rows in SPAWNS.values():
        for entity, *_rest, biomes in rows:
            for b in biomes:
                by.setdefault(b, []).append(entity.replace("_", " "))
    lines = ["| Water | Creatures added |", "|---|---|"]
    for b in COLD + TEMPERATE + WARM + DEEP + COAST + FATHOM:
        lines.append(f"| `{b}` | {', '.join(sorted(set(by.get(b, []))))} |")
    return "\n".join(lines)


def main() -> int:
    if "--roster" in sys.argv:
        print(roster())
        return 0
    texts = {p: json.dumps(v, indent=2) + "\n" for p, v in files().items()}
    if "--check" in sys.argv:
        stale = [p for p, t in sorted(texts.items()) if not p.exists() or p.read_text() != t]
        print(f"OUT OF DATE ({len(stale)}): {stale[:5]}" if stale else f"OK: {len(texts)} sea creature files up to date.")
        return 1 if stale else 0
    for p, t in sorted(texts.items()):
        if p.exists() and "tags" in p.parts and json.loads(p.read_text()) != json.loads(t):
            raise SystemExit(f"{p} exists with other values; merge by hand")
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(t)
    print(f"Wrote {len(texts)} sea creature files.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
