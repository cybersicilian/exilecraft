#!/usr/bin/env python3
"""The air of each Exile Wilderness biome: what drifts in it (the biome's ambient particle) and, where the land itself
makes a sound, its ambient loop, additions and mood. The biome audit (docs/biome-audit.md, 2026-12-11; Ian: "audit
all of our other biomes for content" after "the dissonance is terribly bland") found every Wilderness biome but the
Foxfire Hollows with nothing in its air.

Birdsong, wind and water by biome kind belong to AmbientSounds (the pack's one ambient engine, docs/systems/music.md),
which reads the biome's `c:`/`minecraft:` tags; this table only adds what a biome's own ground gives off: chaff over
the meads, salt off the flats, sand off the erg, ash over the flows, snow on the high ground, motes in a redwood's
light. Kept subtle: vanilla's soul sand valley sets 0.00625, its crimson forest 0.025; most rows here are 0.001-0.006.

    python3 atmosphere.py --patch    # writes the table into the biome files that exist now

`biomegen.write_biome` applies it too, so a regenerated biome keeps its air. A biome not in the table keeps none.
"""
from __future__ import annotations

import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data/exile_wilderness/worldgen/biome"


def dust(rgb: int, scale: float, probability: float) -> dict:
    """A drifting mote of one colour (vanilla's dust particle)."""
    return {"particle": {"options": {"type": "minecraft:dust",
                                     "color": [round(((rgb >> s) & 0xFF) / 255, 3) for s in (16, 8, 0)],
                                     "scale": scale},
                         "probability": probability}}


def plain(kind: str, probability: float) -> dict:
    """A vanilla particle with no options (white_ash, snowflake, cherry_leaves, spore_blossom_air, ash...)."""
    return {"particle": {"options": {"type": f"minecraft:{kind}"}, "probability": probability}}


def sound(loop: str | None = None, additions: str | None = None, chance: float = 0.0111) -> dict:
    out: dict = {}
    if loop:
        out["ambient_sound"] = loop
    if additions:
        out["additions_sound"] = {"sound": additions, "tick_chance": chance}
    return out


AIR: dict[str, dict] = {
    # The Wake: soft, sunlit, close to home.
    "sedgemere": dust(0xF4F1E6, 0.5, 0.0015),           # sedge seed-fluff
    "chalk_downs": plain("white_ash", 0.002),           # chalk dust off the scars
    "hazel_coppice": dust(0xE8E0A0, 0.4, 0.0012),       # motes in the light between the stools
    "orchard_vale": plain("cherry_leaves", 0.0015),     # blossom off the fruit trees
    "hedgerow_country": dust(0xFFF6F0, 0.5, 0.0015),    # hawthorn petals
    "hay_meads": dust(0xE9D58A, 0.5, 0.004),            # chaff and pollen over the tall grass
    "gall_oak_pasture": dust(0xE8E0A0, 0.4, 0.001),
    "grove_of_einhar": dust(0xF0E6B0, 0.4, 0.0015),     # motes under the oak standards
    # Sub-biomes laid inside their parents (ring_sub.py, #1670).
    "bluebell_wood": dust(0x7F8FE0, 0.4, 0.0015),       # bluebell pollen in the shade
    "wildflower_sward": dust(0xF2E6A0, 0.4, 0.002),
    "berry_heath": dust(0xB48CC8, 0.4, 0.0015),
    "burnt_wood": plain("white_ash", 0.006),            # ash still lifting off the burn
    "windthrow": dust(0xC8B48C, 0.5, 0.0015),           # sawdust-dry splinters on the wind
    "sphagnum_hollow": plain("spore_blossom_air", 0.0015),
    # The Settling.
    "blackmoss_fen": dust(0xFAFAF2, 0.6, 0.002),        # bog cotton
    "heathmoor": dust(0xB48CC8, 0.4, 0.002),            # heather pollen on the wind
    "fogwood": dust(0xC8D2D6, 1.2, 0.004),              # the fog's own drift
    "pinewood_barrens": dust(0xE6CF5A, 0.4, 0.002),     # pine pollen
    "wild_rice_mere": dust(0xF4F1E6, 0.5, 0.0015),
    "loess_bluffs": dust(0xCDB585, 0.6, 0.004),         # the loess blowing off the bluffs
    "gorse_common": dust(0xF2D23C, 0.4, 0.0025),        # gorse pollen
    "redwood_grove": dust(0xF0D890, 0.5, 0.003),        # motes in the shafts of light
    # The Frontier.
    "banded_scarps": dust(0xC89A50, 0.5, 0.002),        # ochre dust off the bands
    "saltcrust_flats": plain("white_ash", 0.004),       # salt lifted off the crust
    "sinkwater_karst": plain("spore_blossom_air", 0.002),
    "stormglass_erg": dust(0xD8C9A0, 0.7, 0.012),       # sand on the storm wind
    "tepui": plain("spore_blossom_air", 0.002),
    "termite_savanna": dust(0xB0704A, 0.5, 0.003),      # red earth
    "cactus_forest": dust(0xD8C9A0, 0.5, 0.002),
    "cork_dehesa": dust(0xE6D08A, 0.4, 0.0015),
    # The Hardlands: snow on the high and cold ground.
    "smokewater_hollows": plain("snowflake", 0.003),
    "tusk_steppe": dust(0xE8E0B8, 0.5, 0.003),          # dry grass seed
    "polygon_tundra": plain("snowflake", 0.004),
    "lichen_woodland": plain("snowflake", 0.003),
    "outwash_plain": plain("snowflake", 0.002),
    "krummholz": plain("snowflake", 0.005),
    "alpine_tundra": plain("snowflake", 0.005),
    "summit_scree": plain("snowflake", 0.008),
    # The Outlands.
    "obsidian_flows": {**plain("ash", 0.02),
                       **sound("minecraft:ambient.basalt_deltas.loop", "minecraft:ambient.basalt_deltas.additions")},
    "titans_rest": plain("white_ash", 0.003),           # bone dust
    "stonewood_barrens": dust(0xB0785A, 0.5, 0.003),    # rust grit
    # Coasts and seas.
    "black_sand_coast": plain("snowflake", 0.002),
    "ice_shelf": plain("snowflake", 0.008),
    "salt_marsh": dust(0xF4F1E6, 0.5, 0.001),
    # Below.
    "brine_caves": plain("white_ash", 0.003),           # salt in the damp
    "rime_caves": plain("snowflake", 0.004),
    "selenite_caves": plain("end_rod", 0.0008),         # light caught in the crystal
    "guano_caves": plain("mycelium", 0.01),             # dust in the roost's air
    "larvikite_caves": plain("end_rod", 0.0006),        # the feldspar's blue flash, caught now and then
    "marble_caves": plain("white_ash", 0.002),          # marble dust
    # A low rumble and, now and then, lava turning over somewhere: quiet enough that the Core still reads as buried.
    "core": {**plain("ash", 0.02),
             **sound("minecraft:ambient.basalt_deltas.loop", "minecraft:block.lava.ambient", 0.002)},
    # The Welkin's islands, above the clouds.
    "sky_isle": dust(0xFFFFFF, 1.4, 0.002),             # cloud wisps
    "gale_isle": dust(0xFFFFFF, 1.4, 0.004),
    "sky_fen": dust(0xE0E6E0, 1.2, 0.003),
    "bloom_isle": plain("cherry_leaves", 0.003),
    "welkin": dust(0xFFFFFF, 1.6, 0.003),
    # An island a malignance rules (docs/places/fortress-of-solitude.md): ash on the air, and the soul valley's moan.
    "malign_isle": {**plain("ash", 0.012),
                    **sound("minecraft:ambient.soul_sand_valley.loop", "minecraft:ambient.soul_sand_valley.additions")},
}


def apply(name: str, effects: dict) -> dict:
    """The biome's effects with its air added, keys in the order vanilla writes them (mood last)."""
    air = AIR.get(name)
    if not air:
        return effects
    mood = effects.pop("mood_sound", None)
    for key in ("particle", "ambient_sound", "additions_sound"):
        effects.pop(key, None)
    effects.update(json.loads(json.dumps(air)))
    if mood is not None:
        effects["mood_sound"] = mood
    return effects


def patch() -> None:
    for name in AIR:
        path = ROOT / f"{name}.json"
        if not path.exists():
            print("no biome", name)
            continue
        text = path.read_text()
        data = json.loads(text)
        data["effects"] = apply(name, data["effects"])
        indent = 2 if "\n  " in text else None
        path.write_text(json.dumps(data, indent=indent) + ("\n" if text.endswith("\n") else ""))
    print(len(AIR), "biomes given their air")


if __name__ == "__main__":
    if "--patch" in sys.argv:
        patch()
    else:
        print(__doc__)
