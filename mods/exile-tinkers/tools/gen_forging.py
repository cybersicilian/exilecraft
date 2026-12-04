#!/usr/bin/env python3
"""Generates the forging step's data (#141): metals, the part wheel, heat sources, anvils, quench baths, the hammer
and stone-anvil tags, the quality and temper modifiers, and the steel anvil's block assets with placeholder textures.

Run from anywhere: python3 mods/exile-tinkers/tools/gen_forging.py. Edit the tables below, rerun, commit the output.
"""
import json
import zipfile
from pathlib import Path

from tinkers_sprites import jar, rows

ROOT = Path(__file__).resolve().parents[1] / "src" / "main" / "resources"
DATA = ROOT / "data" / "exile_tinkers"
ASSETS = ROOT / "assets" / "exile_tinkers"
FORGING = DATA / "exile" / "forging"

# Metals: Materials tab "On the anvil" column. work_temp in °C; anvil tier 0 stone, 1 iron (vanilla), 2 steel.
METALS = {
    "copper": dict(tag="c:ingots/copper", material="tconstruct:copper", work_temp=300, cold_work=True, anvil=0,
                   treatment="work_harden"),
    "bronze": dict(tag="c:ingots/bronze", material="tconstruct:bronze", work_temp=600, cold_work=True, anvil=1,
                   treatment="work_harden"),
    "iron": dict(tag="c:ingots/iron", material="tconstruct:iron", work_temp=900, anvil=1, treatment="hot_work"),
    "steel": dict(tag="c:ingots/steel", material="tconstruct:steel", work_temp=950, anvil=2, treatment="quench",
                  quench_in=["exile_tinkers:water", "exile_tinkers:brine", "exile_tinkers:oil"]),
}

# The part wheel: result, ingots in, the root (sprite pixel [x, y] where the lump is laid and drawn out from: a
# head's eye, a blade's tang), wheel order. The pattern is the part's own sprite, read from Tinkers' jar (#409).
PARTS = [
    ("pick_head", 2, [9, 3], 10),
    ("small_axe_head", 2, [7, 5], 20),
    ("adze_head", 2, [12, 6], 30),
    ("small_blade", 2, [4, 11], 40),
    ("tool_binding", 1, [7, 7], 50),
    ("hammer_head", 4, [11, 5], 60),
    ("broad_axe_head", 4, [5, 5], 70),
    ("broad_blade", 4, [4, 12], 80),
    ("large_plate", 4, [8, 8], 90),
]
# Keys of the work bar this replaced, dropped from the lang file.
DROPPED = ["exile_tinkers.forging.too_cold"] + [f"exile_tinkers.forging.move.{m}"
                                                 for m in ("draw", "hit", "punch", "bend", "upset")]

HEAT_SOURCES = [
    {"block": "minecraft:campfire", "state": {"lit": "true"}, "heat": "fire"},
    {"block": "minecraft:soul_campfire", "state": {"lit": "true"}, "heat": "fire"},
    {"block": "minecraft:furnace", "state": {"lit": "true"}, "heat": "fire"},
    {"block": "minecraft:smoker", "state": {"lit": "true"}, "heat": "fire"},
    {"block": "minecraft:blast_furnace", "state": {"lit": "true"}, "heat": "hot"},
    {"block": "minecraft:lava", "heat": "hot"},
    {"block": "minecraft:lava_cauldron", "heat": "hot"},
    {"block": "create:blaze_burner", "state": {"blaze": "smouldering"}, "heat": "fire"},
    {"block": "create:blaze_burner", "state": {"blaze": "fading"}, "heat": "hot"},
    {"block": "create:blaze_burner", "state": {"blaze": "kindled"}, "heat": "hot"},
    {"block": "create:blaze_burner", "state": {"blaze": "seething"}, "heat": "blazing"},
]

ANVILS = [
    {"blocks": "#exile_tinkers:forging/stone_anvils", "tier": 0, "cap": "plain"},
    {"blocks": "#minecraft:anvil", "tier": 1},
    {"blocks": "exile_tinkers:steel_anvil", "tier": 2},
]

QUENCH = {
    "water": dict(fluid_tag="minecraft:water", blocks=["minecraft:water_cauldron"], crack_chance=0.15),
    "brine": dict(fluid_tag="c:brine", crack_chance=0.05),
    "oil": dict(fluid_tag="c:plant_oil", crack_chance=0.0),
    "forge_oil": dict(fluid_tag="c:forge_oil", crack_chance=0.0, quality_bonus=1),
    "lava": dict(fluid_tag="minecraft:lava", blocks=["minecraft:lava_cauldron"], crack_chance=0.0),
}

STONE_ANVILS = ["minecraft:stone", "minecraft:smooth_stone", "minecraft:andesite", "minecraft:polished_andesite",
                "minecraft:granite", "minecraft:polished_granite", "minecraft:diorite", "minecraft:polished_diorite",
                "minecraft:deepslate", "minecraft:polished_deepslate", "minecraft:tuff", "minecraft:polished_tuff",
                "minecraft:basalt", "minecraft:polished_basalt", "minecraft:smooth_basalt"]
HAMMERS = ["#exile_tinkers:hammerstones", "tconstruct:sledge_hammer", "tconstruct:vein_hammer",
           "exile_tinkers:warhammer"]

STATS = ["tconstruct:durability", "tconstruct:attack_damage", "tconstruct:mining_speed"]
# Grade: (stat multiplier, extra upgrade slots, extra ability slots, name, flavour, description)
QUALITY = {
    "rough": (-0.10, 0, 0, "Rough", "Hammered, not forged", "A clumsy forging: 10% less durability, damage and mining speed."),
    "fine": (0.05, 1, 0, "Fine", "A clean forging", "A clean forging: 5% more durability, damage and mining speed, and one more upgrade slot."),
    "superior": (0.10, 1, 0, "Superior", "Every blow told", "An efficient forging: 10% more durability, damage and mining speed, and one more upgrade slot."),
    "masterwork": (0.15, 2, 1, "Masterwork", "Struck without a wasted blow", "A perfect forging: 15% more durability, damage and mining speed, two more upgrade slots and one more ability slot."),
}
# Temper: {stat: multiplier}, name, flavour, description
TEMPER = {
    "soft": ({"tconstruct:durability": -0.10, "tconstruct:mining_speed": -0.10}, "Soft", "Never hardened",
             "Steel left soft (never quenched, or quenched too cold): 10% less durability and mining speed."),
    "straw": ({"tconstruct:attack_damage": 0.10, "tconstruct:mining_speed": 0.10, "tconstruct:durability": -0.15},
              "Straw temper", "Holds an edge", "Quenched hot: 10% more damage and mining speed, 15% less durability."),
    "bronze": ({"tconstruct:attack_damage": 0.03, "tconstruct:durability": 0.05}, "Bronze temper", "Hard and tough",
               "Quenched after a short wait: 3% more damage and 5% more durability."),
    "blue": ({"tconstruct:durability": 0.25, "tconstruct:attack_damage": -0.05}, "Blue temper", "Springs back",
             "Quenched after a long wait: 25% more durability, 5% less damage."),
}

LANG = {
    "block.exile_tinkers.workpiece": "Workpiece",
    "block.exile_tinkers.steel_anvil": "Steel Anvil",
    "exile_tinkers.forging.status": "%1$s: %2$s of %3$s drawn out · %4$s °C",
    "exile_tinkers.forging.status_idle": "%1$s × %2$s at %3$s °C · sneak-use to pick a part, or strike to begin",
    "exile_tinkers.forging.heating": "%1$s: %2$s °C (works from %3$s °C)",
    "exile_tinkers.forging.heat_ready": "%1$s: %2$s °C, hot enough to work",
    "exile_tinkers.forging.anvil_too_soft": "This anvil is too soft to work %1$s",
    "exile_tinkers.forging.needs_ingots": "Needs %1$s ingots for a %2$s: add more of the same metal",
    "exile_tinkers.forging.no_parts": "Nothing can be forged from this metal yet",
    "exile_tinkers.forging.already_worked": "The work has begun: finish it, or lift the piece",
    "exile_tinkers.forging.done": "Forged a %1$s %2$s",
    "exile_tinkers.forging.cooled": "%1$s cools with a hiss",
    "exile_tinkers.forging.wrong_bath": "%1$s doesn't harden in this bath and stays soft",
    "exile_tinkers.forging.quenched": "%1$s quenched: %2$s",
    "exile_tinkers.forging.quenched_unread": "%1$s quenched: %2$s (you can't read the colours yet; Smithing 45)",
    "exile_tinkers.forging.cracked": "%1$s cracked in the quench: %2$s, a grade down",
    "exile_tinkers.forging.tooltip.heat": "%1$s °C",
    "exile_tinkers.forging.tooltip.work": "%1$s of %2$s drawn out",
    "exile_tinkers.forging.tooltip.forged": "%1$s, forged by %2$s",
    "exile_tinkers.forging.tooltip.temper": "Temper: %1$s",
    "exile_tinkers.forging.temper.soft": "soft",
    "exile_tinkers.forging.temper.straw": "straw",
    "exile_tinkers.forging.temper.bronze": "bronze",
    "exile_tinkers.forging.temper.blue": "blue",
    "exile_tinkers.forging.quality.rough": "Rough",
    "exile_tinkers.forging.quality.plain": "Plain",
    "exile_tinkers.forging.quality.fine": "Fine",
    "exile_tinkers.forging.quality.superior": "Superior",
    "exile_tinkers.forging.quality.masterwork": "Masterwork",
}


def write(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def modifier(boosts: dict, upgrades: int = 0, abilities: int = 0) -> dict:
    modules = [{"type": "tconstruct:stat_boost", "each_level": v, "operation": "multiply_base", "stat": k}
               for k, v in boosts.items()]
    if upgrades:
        modules.append({"type": "tconstruct:modifier_slot", "name": "upgrades", "flat": upgrades})
    if abilities:
        modules.append({"type": "tconstruct:modifier_slot", "name": "abilities", "flat": abilities})
    return {"level_display": "tconstruct:no_levels", "modules": modules}


def textures() -> None:
    from PIL import Image  # placeholder art until #144's own textures

    def make(name: str, base: tuple, edge: tuple) -> None:
        img = Image.new("RGBA", (16, 16), base)
        for i in range(16):
            for j in (0, 15):
                img.putpixel((i, j), edge)
                img.putpixel((j, i), edge)
        for i in range(2, 14, 3):
            img.putpixel((i, 7), edge)
        out = ASSETS / "textures" / "block" / f"{name}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        img.save(out)

    make("steel_anvil", (92, 98, 108, 255), (58, 62, 70, 255))
    make("steel_anvil_top", (128, 134, 146, 255), (74, 78, 88, 255))


def main() -> None:
    for name, row in METALS.items():
        write(FORGING / "metals" / f"{name}.json", row)
    with zipfile.ZipFile(jar()) as z:
        for name, ingots, root, order in PARTS:
            pattern = rows(z, name)
            if pattern[root[1]][root[0]] != "#":
                raise SystemExit(f"{name}: root {root} is not on the sprite")
            write(FORGING / "parts" / f"{name}.json", {"result": f"tconstruct:{name}", "ingots": ingots,
                                                       "root": root, "order": order, "pattern": pattern})
    write(FORGING / "heat_sources.json", {"sources": HEAT_SOURCES})
    write(FORGING / "anvils.json", {"anvils": ANVILS})
    for name, row in QUENCH.items():
        write(FORGING / "quench" / f"{name}.json", row)
    write(DATA / "tags" / "block" / "forging" / "stone_anvils.json", {"values": STONE_ANVILS})
    write(DATA / "tags" / "item" / "forging" / "hammers.json",
          {"values": [v if v.startswith("#") or v.startswith("exile_tinkers") else {"id": v, "required": False}
                      for v in HAMMERS]})
    lang = dict(LANG)
    for grade, (mult, up, ab, name, flavor, desc) in QUALITY.items():
        write(DATA / "tinkering" / "modifiers" / f"quality_{grade}.json", modifier({s: mult for s in STATS}, up, ab))
        lang[f"modifier.exile_tinkers.quality_{grade}"] = name
        lang[f"modifier.exile_tinkers.quality_{grade}.flavor"] = flavor
        lang[f"modifier.exile_tinkers.quality_{grade}.description"] = desc
    for temper, (boosts, name, flavor, desc) in TEMPER.items():
        write(DATA / "tinkering" / "modifiers" / f"temper_{temper}.json", modifier(boosts))
        lang[f"modifier.exile_tinkers.temper_{temper}"] = name
        lang[f"modifier.exile_tinkers.temper_{temper}.flavor"] = flavor
        lang[f"modifier.exile_tinkers.temper_{temper}.description"] = desc

    # The steel anvil: vanilla's template_anvil model with our textures, its blockstate rotations, drop and recipe.
    write(ASSETS / "models" / "block" / "steel_anvil.json",
          {"parent": "minecraft:block/template_anvil",
           "textures": {"particle": "exile_tinkers:block/steel_anvil", "body": "exile_tinkers:block/steel_anvil",
                        "top": "exile_tinkers:block/steel_anvil_top"}})
    write(ASSETS / "models" / "item" / "steel_anvil.json", {"parent": "exile_tinkers:block/steel_anvil"})
    write(ASSETS / "blockstates" / "steel_anvil.json", {"variants": {
        "facing=north": {"model": "exile_tinkers:block/steel_anvil", "y": 180},
        "facing=east": {"model": "exile_tinkers:block/steel_anvil", "y": 270},
        "facing=south": {"model": "exile_tinkers:block/steel_anvil"},
        "facing=west": {"model": "exile_tinkers:block/steel_anvil", "y": 90}}})
    # The workpiece is drawn by its renderer; the model only gives breaking particles.
    write(ASSETS / "models" / "block" / "workpiece.json", {"textures": {"particle": "minecraft:block/iron_block"}})
    write(ASSETS / "blockstates" / "workpiece.json", {"variants": {"": {"model": "exile_tinkers:block/workpiece"}}})
    write(DATA / "loot_table" / "blocks" / "steel_anvil.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "exile_tinkers:steel_anvil"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write(DATA / "recipe" / "forging" / "steel_anvil.json", {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "pattern": ["BBB", " I ", "III"],
        "key": {"B": {"tag": "c:storage_blocks/steel"}, "I": {"tag": "c:ingots/steel"}},
        "result": {"id": "exile_tinkers:steel_anvil", "count": 1}})
    write(DATA.parent / "minecraft" / "tags" / "block" / "mineable" / "pickaxe.json",
          merge_tag(DATA.parent / "minecraft" / "tags" / "block" / "mineable" / "pickaxe.json",
                    "exile_tinkers:steel_anvil"))
    textures()

    lang_path = ASSETS / "lang" / "en_us.json"
    existing = json.loads(lang_path.read_text(encoding="utf-8"))
    existing.update(lang)
    for key in DROPPED:
        existing.pop(key, None)
    lang_path.write_text(json.dumps(existing, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"forging: {len(METALS)} metals, {len(PARTS)} parts, {len(QUENCH)} baths, {len(lang)} lang keys")


def merge_tag(path: Path, value: str) -> dict:
    tag = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"values": []}
    if value not in tag["values"]:
        tag["values"].append(value)
    return tag


if __name__ == "__main__":
    main()
