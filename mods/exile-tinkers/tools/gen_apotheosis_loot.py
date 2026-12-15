#!/usr/bin/env python3
"""Writes the Apotheosis affix-loot data for Exile Tinkers.

Two outputs under src/main/resources:
  data/apotheosis/affix_loot_entries/<vanilla>.json  overrides Apotheosis' own entries for vanilla and
      Twilight Forest gear with a never-true condition (the gear rule: no vanilla gear drops as loot).
  data/exile_tinkers/affix_loot_entries/<tool>.json  adds one entry per Tinkers tool and armor
      piece, so affixed loot rolls onto Tinkers gear instead.

Run from anywhere: python3 -I tools/gen_apotheosis_loot.py. Rerun after editing the lists below.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources"

# Apotheosis 8.9.0's own entries (data/apotheosis/affix_loot_entries in the jar), vanilla and twilight.
VANILLA = """bow chainmail_boots chainmail_chestplate chainmail_helmet chainmail_leggings crossbow diamond_axe
diamond_boots diamond_chestplate diamond_helmet diamond_leggings diamond_pickaxe diamond_shovel diamond_sword
golden_axe golden_boots golden_chestplate golden_helmet golden_leggings golden_pickaxe golden_shovel golden_sword
iron_axe iron_boots iron_chestplate iron_helmet iron_leggings iron_pickaxe iron_shovel iron_sword leather_boots
leather_chestplate leather_helmet leather_leggings netherite_axe netherite_boots netherite_chestplate
netherite_helmet netherite_leggings netherite_pickaxe netherite_shovel netherite_sword shears shield stone_axe
stone_pickaxe stone_shovel stone_sword trident turtle_helmet""".split()
TWILIGHT = """arctic_boots arctic_chestplate arctic_helmet arctic_leggings ender_bow fiery_boots fiery_chestplate
fiery_helmet fiery_leggings fiery_pickaxe fiery_sword giant_pickaxe giant_sword glass_sword ice_bow ice_sword
ironwood_axe ironwood_boots ironwood_chestplate ironwood_helmet ironwood_leggings ironwood_pickaxe ironwood_shovel
ironwood_sword knightmetal_axe knightmetal_boots knightmetal_chestplate knightmetal_helmet knightmetal_leggings
knightmetal_pickaxe knightmetal_shield knightmetal_sword seeker_bow steeleaf_axe steeleaf_boots steeleaf_chestplate
steeleaf_helmet steeleaf_leggings steeleaf_pickaxe steeleaf_shovel steeleaf_sword triple_bow yeti_boots
yeti_chestplate yeti_helmet yeti_leggings""".split()

# Tinkers gear that drops with affixes: (item id, spec or weights per world tier). Weights follow Apotheosis' own
# iron/diamond rows: common early, rarer at the pinnacle. Tools arrive with random tier-1/tier-aligned materials.
COMMON = {"ascent": {"weight": 25}, "summit": {"weight": 25}, "pinnacle": {"weight": 5}}
LATE = {"ascent": {"weight": 5, "quality": 1.0}, "summit": {"weight": 7, "quality": 1.0}, "pinnacle": {"weight": 7, "quality": 1.0}}
VESSEL = {
    "weights": {"haven": {"weight": 10}, "frontier": {"weight": 15}, "ascent": {"weight": 15}, "summit": {"weight": 10}, "pinnacle": {"weight": 5}},
    "components": {"exile_tinkers:found_deck": {}},
}
TINKERS = {
    "tconstruct:sword": COMMON, "tconstruct:dagger": COMMON, "tconstruct:cleaver": LATE,
    "tconstruct:hand_axe": COMMON, "tconstruct:broad_axe": LATE,
    "tconstruct:kama": COMMON, "tconstruct:scythe": LATE, "tconstruct:swasher": LATE,
    "tconstruct:battlesign": COMMON, "tconstruct:melting_pan": COMMON, "tconstruct:war_pick": LATE,
    "tconstruct:pickaxe": COMMON, "tconstruct:sledge_hammer": LATE,
    "tconstruct:mattock": COMMON, "tconstruct:pickadze": COMMON, "tconstruct:excavator": LATE,
    "tconstruct:longbow": COMMON, "tconstruct:crossbow": COMMON, "tconstruct:javelin": LATE,
    "tconstruct:travelers_helmet": COMMON, "tconstruct:travelers_chestplate": COMMON,
    "tconstruct:travelers_leggings": COMMON, "tconstruct:travelers_boots": COMMON,
    "tconstruct:plate_helmet": LATE, "tconstruct:plate_chestplate": LATE,
    "tconstruct:plate_leggings": LATE, "tconstruct:plate_boots": LATE,
    "tconstruct:travelers_shield": COMMON, "tconstruct:plate_shield": LATE,
    "exile_tinkers:spear": COMMON, "exile_tinkers:warhammer": LATE,
    "exile_tinkers:quarterstaff": COMMON, "exile_tinkers:mace": COMMON,
    "exile_tinkers:throwing_knife": COMMON, "exile_tinkers:chakram": LATE,
    "exile_tinkers:sling": COMMON, "exile_tinkers:whip": COMMON,
    "exile_tinkers:brass_horn": COMMON, "exile_tinkers:lute": COMMON,
    "exile_tinkers:flail": LATE, "exile_tinkers:repeater": LATE,
    "exile_tinkers:wand": VESSEL, "exile_tinkers:staff": VESSEL,
}


def write(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def main() -> None:
    off = ROOT / "data/apotheosis/affix_loot_entries"
    for name in VANILLA:
        write(off / f"{name}.json", {
            "neoforge:conditions": [{"type": "neoforge:false"}],
            "type": "apotheosis:affix_loot_entry",
            "stack": {"id": f"minecraft:{name}"},
            "weights": {},
        })
    for name in TWILIGHT:
        write(off / "twilight" / f"{name}.json", {
            "neoforge:conditions": [{"type": "neoforge:false"}],
            "type": "apotheosis:affix_loot_entry",
            "stack": {"id": f"twilightforest:{name}"},
            "weights": {},
        })
    on = ROOT / "data/exile_tinkers/affix_loot_entries"
    want = set()
    for item, spec in TINKERS.items():
        path = on / f"{item.replace(':', '_')}.json"
        want.add(path)
        stack = {"id": item}
        if "components" in spec:
            stack["components"] = spec["components"]
            weights = spec["weights"]
        else:
            weights = spec
        write(path, {
            "type": "apotheosis:affix_loot_entry",
            "stack": stack,
            "weights": weights,
        })
    removed = 0
    for existing in on.glob("*.json"):
        if existing not in want:
            existing.unlink()
            removed += 1
    print(f"wrote {len(VANILLA) + len(TWILIGHT)} overrides and {len(TINKERS)} Tinkers entries (removed {removed} stale)")


if __name__ == "__main__":
    main()
