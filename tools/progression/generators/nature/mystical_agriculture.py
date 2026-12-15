#!/usr/bin/env python3
"""Mystical Agriculture (#332): its ledger rows, data pack, Farming XP and pack names, generated from its jar.

    python3 tools/progression/generators/nature/mystical_agriculture.py [PATH/TO/MysticalAgriculture-1.21.1-*.jar]

Rewrites only its own output (run tools/progression/build.py --write afterwards):
  - docs/progression/ledger/nature.csv: the mysticalagriculture and cucumber rows (other rows untouched)
  - datapacks/exile-progression/data/mysticalagriculture/recipe/: cut recipes and the Act 7/8 rewrites
  - mods/exile-core/.../data/exile_core/exile/skill_xp/mysticalagriculture.json: Farming XP per crop tier
  - mods/exile-core/.../assets/mysticalagriculture/lang/en_us.json: pack names and item text (ItemTextClient)

Design (docs/progression/families/nature.md, "Mystical Agriculture"): resource crops are the top tier of farming and the
first infinite sources (Act 7). The way in is star grit, crushed from a Nether Star. Each grade of grist (MA's essence
tiers) is upgraded with one of its act's materials and brings a verb. Gear, souls, mob crops, ores, machines that only
add numbers, and everything that only feeds them are cut.
"""
from __future__ import annotations
# RETIRED (2026-11-30, #1293): docs/progression/ledger/nature.csv is kept by hand now. A run on 30 Nov changed 783 files (nature.csv 14+/14-).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/nature.csv"), "generators/nature/mystical_agriculture.py")

import csv
import glob
import json
import os
import re
import shutil
import sys
import zipfile
from dataclasses import dataclass

import mystical_crops

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
NS = "mysticalagriculture"
LEDGER = os.path.join(ROOT, "docs/progression/ledger/nature.csv")
DATA = os.path.join(ROOT, "datapacks/exile-progression/data")
DP = os.path.join(DATA, NS, "recipe")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources")
XP = os.path.join(CORE, "data/exile_core/exile/skill_xp", NS + ".json")
LANG = os.path.join(CORE, "assets", NS, "lang/en_us.json")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}


@dataclass(frozen=True)
class Tier:
    key: str        # MA's name: inferium .. supremium
    name: str       # pack name
    act: int
    level: int      # Farming level
    catalyst: dict | None  # ingredient that upgrades the grade below into this one
    verb: str
    xp: int         # Farming XP for harvesting a ripe crop of this tier


TIERS = [
    Tier("inferium", "Coarse Grist", 7, 46, None, "infuse: the Infusion Altar presses resource seeds", 3),
    Tier("prudentium", "Sifted Grist", 7, 50, {"tag": "c:gems/certus_quartz"}, "fertilise: star fertilizer ripens a crop at once", 4),
    Tier("tertium", "Fine Grist", 7, 54, {"tag": "c:gems/fluix"}, "quicken: the growth accelerator under the soil", 5),
    Tier("imperium", "Bolted Grist", 8, 55, {"tag": "c:ingots/platinum"}, "harvest: the harvester reaps and replants a field", 7),
    Tier("supremium", "Pure Grist", 8, 60, {"item": "minecraft:dragon_breath"}, "the rarest seeds: diamond, emerald, netherite, platinum", 9),
]
# Bolted and pure grist stay Act 8: Agradditions' insanium (Prometheum) is the Act 9 grade, and no grade is Act 10 (#360).
CATALYST_NAMES = ["", "a certus quartz (Act 7)", "a fluix crystal (Act 7)", "a platinum ingot (Act 8)", "dragon's breath (Act 8)"]
# Crops are registered tier by tier; #mysticalagriculture:crops lists them in that order. First crop of tiers 2..5:
TIER_STARTS = ["nature", "iron", "gold", "diamond"]
MOB_CROPS = {"armadillo", "basalz", "blaze", "blitz", "blizz", "breeze", "chicken", "cow", "creeper", "enderman", "fish",
             "ghast", "phantom", "pig", "rabbit", "sheep", "skeleton", "slime", "spider", "squid", "turtle",
             "wither_skeleton", "zombie"}
CUT_CROPS = MOB_CROPS | {"experience", "soulium"}
# Crops whose material the pack lacks (its mod is not installed, or its c: tag is empty) or has cut, merged or hidden.
# MA disables an infusion whose material tag is empty, but a cut material's item still exists, so the data pack turns
# off each of these crops' infusion and grist recipes and the ledger hides them (weave pass, 2026-11-29).
_ABSENT = ("apatite aquamarine blazing_crystal compressed_iron cyanite draconium energized_steel enderium "
           "flux_infused_gem flux_infused_ingot fluorite hop_graphite lumium marble menril niotic_crystal osmium "
           "peridot quartz_enriched_iron refined_glowstone refined_obsidian rock_crystal ruby sapphire signalum "
           "spirited_crystal starmetal uraninite yellorium copper_alloy").split()
_CUT_MATERIAL = {  # crop -> the pack's ruling on its material
    **{c: "Ender IO keeps only its conduits; its alloys are cut (wiring)" for c in (
        "conductive_alloy", "dark_steel", "end_steel", "energetic_alloy", "grains_of_infinity", "pulsating_alloy",
        "redstone_alloy", "soularium", "vibrant_alloy")},
    "constantan": "TFMG's constantan is cut (materials)", "iridium": "Iridium has no source in the pack (hidden, Act 9)",
    "emerald": "No emeralds (rule 8): money is the four coins", "pig_iron": "Pig iron is merged into cast iron; the iron crop covers it",
}
HIDDEN_CROPS = {**{c: "No such material in the pack (its mod is absent or its tag is empty)" for c in _ABSENT}, **_CUT_MATERIAL}
# A crop is never reachable before its material (rule 3): crop -> (act, Farming level) where the material is later
# than the crop's grade.
ACT_OVERRIDE = {"aluminum": (9, 65)}

CUT_ID = re.compile(
    r"_(axe|pickaxe|shovel|hoe|sword|helmet|chestplate|leggings|boots|bow|crossbow|fishing_rod|staff|scythe|sickle|shears)$"
    r"|_(ingot|nugget|gemstone|ingot_block|gemstone_block|upgrade|ore)$|.+_watering_can$|soul|witherproof|^awaken"
    r"|^(augment|unattuned_augment|upgrade_base|tinkering_table|essence_vessel|cognizant_dust|enchanter|furnace"
    r"|seed_reprocessor|infusion_crystal|master_infusion_crystal|experience_capsule|experience_droplet|blank_skull"
    r"|blank_record|guide_book)$|^(prudentium|tertium|imperium|supremium)_growth_accelerator$|_augment$")
# soul sand and soul soil are Nether blocks, not MA souls: the nether compound takes soul sand (#1134)
CUT_PATH = re.compile(r"^(augment|gear|enchanter|soulium_spawner|souls)/|soul(?!_s(and|oil))|guide_book|c:ores/(inferium|prosperity|soulium)")
CUT_TYPES = {f"{NS}:{t}" for t in ("soul_extraction", "reprocessor", "enchanter", "soulium_spawner", "awakening")}
CUT_GROUPS = [  # ledger rows for the cut ids, by glob
    ("*_sword", "Essence and soulium gear (tools, weapons, armor, bows, rods, staffs, sickles, scythes, shears)",
     "Tinkers tools (rule 6)", ["_axe", "_pickaxe", "_shovel", "_hoe", "_sword", "_helmet", "_chestplate", "_leggings",
                                "_boots", "_bow", "_crossbow", "_fishing_rod", "_staff", "_scythe", "_sickle", "_shears",
                                "_pulling_*", "_cast", "_arrow", "_firework"]),
    ("*_augment", "Augments for essence gear", "Tinkers modifiers (rule 6)", ["_augment"]),
    ("*_ingot", "Essence ingots, nuggets, gemstones and their blocks", "Tinkers materials (rule 6); grist blocks",
     ["_ingot", "_nugget", "_gemstone", "_ingot_block", "_gemstone_block"]),
    ("*_upgrade", "Machine and farmland upgrades", "Grades of grist each bring a verb (rule 2)", ["_upgrade", "upgrade_base"]),
    ("*_ore", "Inferium, prosperity and soulium ores", "Star grit from a Nether Star; no ore before Act 7 (rule 5)", ["_ore"]),
    ("soul*", "Souls: soulium, soulstone, soul glass, soul jars, soul daggers, extractor, spawner",
     "Mob drops from hunting; no mob farms in a box", ["soul"]),
]
# Ids the jar names only as models or name templates (no lang key of their own), each with its row after the groups.
EXTRA_ROWS = [  # (id or glob, name, act, change, replaced_by, notes)
    ("awakened_supremium_*", "Awakened supremium line", "-", "cut", "Tinkers tools (rule 6)", "It only fed gear"),
    ("experience_capsule*", "Experience capsules", "-", "cut", "Resonance (no vanilla XP)", "Fill levels are model ids"),
    ("*_growth_accelerator_static", "Growth accelerator (static model)", "-", "cut", f"{NS}:inferium_growth_accelerator", ""),
    ("inferium_growth_accelerator_static", "Growth accelerator (static model)", 7, "keep", "", "Model of the kept accelerator"),
    ("essence_*", "Grist model templates (diamond, dust, flame, gem...)", 7, "hide", "", "Item models MA tints per crop; not items"),
    ("mystical_essence", "Grist name template", 7, "keep", "", "'%s grist': names every crop's grist"),
    ("mystical_seeds", "Seed name template", 7, "keep", "", "'%s seeds': names every crop's seeds"),
    ("guide_book", "Mystical Agriculture guide", "-", "cut", "The Ledger (rule 4)", "Guide books are hidden"),
    ("upgrade_base", "Upgrade base", "-", "cut", "Grades of grist each bring a verb (rule 2)", ""),
    ("inferium_crop", "Coarse grist crop", 7, "keep", "", "Grows coarse grist"),
    ("mystical_crop", "Crop name template", 7, "keep", "", "'%s crop': names every resource crop"),
    ("mystical_resource_crop", "Resource crop name template", 7, "keep", "", ""),
    ("mystical_mob_crop", "Mob crop name template", "-", "cut", "Mob drops from hunting", "Mob crops are cut"),
]

REWRITES: dict[str, dict] = {
    "infusion_altar": {"type": "minecraft:crafting_shaped", "pattern": ["SNS", " O ", "OOO"],
                       "key": {"S": {"tag": "c:ingots/steel"}, "N": {"tag": "c:nether_stars"}, "O": {"item": "minecraft:obsidian"}},
                       "result": {"id": f"{NS}:infusion_altar"}},
    "infusion_pedestal": {"type": "minecraft:crafting_shaped", "pattern": ["SGS", " O ", " O "],
                          "key": {"S": {"tag": "c:ingots/steel"}, "G": {"item": f"{NS}:prosperity_shard"}, "O": {"item": "minecraft:obsidian"}},
                          "result": {"id": f"{NS}:infusion_pedestal"}},
    "prosperity_shard": {"type": "minecraft:crafting_shaped", "pattern": ["CCC", "CNC", "CCC"],
                         "key": {"C": {"tag": "c:gems/certus_quartz"}, "N": {"tag": "c:nether_stars"}},
                         "result": {"id": f"{NS}:prosperity_shard", "count": 16}},
    "inferium_seeds": {"type": "minecraft:crafting_shaped", "pattern": ["BGB", "GWG", "BGB"],
                       "key": {"B": {"item": "minecraft:bone_meal"}, "G": {"item": f"{NS}:prosperity_shard"}, "W": {"item": "minecraft:wheat_seeds"}},
                       "result": {"id": f"{NS}:inferium_seeds"}},
    "mystical_fertilizer": {"type": "minecraft:crafting_shaped", "pattern": ["%#%", "#X#", "%#%"],
                            "key": {"%": {"item": f"{NS}:prudentium_essence"}, "#": {"item": "minecraft:bone_meal"}, "X": {"tag": "c:gems/diamond"}},
                            "result": {"id": f"{NS}:mystical_fertilizer", "count": 4}},
    "inferium_growth_accelerator": {"type": "minecraft:crafting_shaped", "pattern": ["ESE", "SDS", "ESE"],
                                    "key": {"E": {"item": f"{NS}:tertium_essence"}, "S": {"tag": "c:ingots/steel"}, "D": {"tag": "c:gems/fluix"}},
                                    "result": {"id": f"{NS}:inferium_growth_accelerator", "count": 3}},
    "machine_frame": {"type": "minecraft:crafting_shaped", "pattern": ["SGS", "GOG", "SGS"],
                      "key": {"S": {"tag": "c:ingots/steel"}, "G": {"item": f"{NS}:prosperity_shard"}, "O": {"item": "minecraft:obsidian"}},
                      "result": {"id": f"{NS}:machine_frame"}},
    "harvester": {"type": "minecraft:crafting_shaped", "pattern": ["SES", "PFP", "SES"],
                  "key": {"S": {"tag": "c:ingots/steel"}, "E": {"item": f"{NS}:imperium_essence"}, "P": {"tag": "c:ingots/platinum"},
                          "F": {"item": f"{NS}:machine_frame"}},
                  "result": {"id": f"{NS}:harvester"}},
    "watering_can": {"type": "minecraft:crafting_shaped", "pattern": [" GS", "SWS", " S "],
                     "key": {"S": {"tag": "c:ingots/steel"}, "W": {"item": "minecraft:bowl"}, "G": {"item": f"{NS}:prosperity_shard"}},
                     "result": {"id": f"{NS}:watering_can"}},
}
for _lo, _hi in zip(TIERS, TIERS[1:]):
    REWRITES[f"{_hi.key}_essence"] = {"type": "minecraft:crafting_shaped", "pattern": [" # ", "#X#", " # "],
                                      "key": {"#": {"item": f"{NS}:{_lo.key}_essence"}, "X": _hi.catalyst},
                                      "result": {"id": f"{NS}:{_hi.key}_essence"}}

NAMES = {  # lang key ({ns} = mysticalagriculture) -> pack name (Title Case, plain words; Rule 6)
    "item.{ns}.prosperity_shard": "Star Grit", "block.{ns}.prosperity_block": "Block of Star Grit",
    "item.{ns}.prosperity_seed_base": "Seed Blank", "block.{ns}.infusion_altar": "Infusion Altar",
    "block.{ns}.infusion_pedestal": "Infusion Pedestal", "item.{ns}.wand": "Altar Striker",
    "block.{ns}.machine_frame": "Machine Frame", "block.{ns}.harvester": "Harvester",
    "block.{ns}.inferium_growth_accelerator": "Crop Growth Accelerator", "item.{ns}.mystical_fertilizer": "Star Fertilizer",
    "item.{ns}.fertilized_essence": "Fertile Grist", "item.{ns}.watering_can": "Watering Can",
    "item.{ns}.mystical_essence": "%s Grist", "item.{ns}.mystical_seeds": "%s Seeds", "block.{ns}.mystical_crop": "%s Crop",
    "crop.{ns}.mystical_flower": "Flower", "itemGroup.{ns}": "Resource Crops", "jei.category.{ns}.infusion": "Infusion",
    "tooltip.{ns}.inferium_output": "Coarse Grist: %s",
}
DOES = {
    "prosperity_shard": "Crushed from a Nether Star with certus quartz. Makes seed blanks and pedestals.",
    "prosperity_seed_base": "The husk a resource seed is pressed into at the Infusion Altar.",
    "infusion_altar": "Ring it with eight pedestals, lay the recipe out, then strike it.",
    "infusion_pedestal": "Holds one ingredient around the Infusion Altar.",
    "wand": "Strikes the Infusion Altar to press a seed. A redstone pulse also works.",
    "inferium_growth_accelerator": "Under the farmland, speeds the crop above it.",
    "mystical_fertilizer": "Ripens a resource crop at once.",
    "fertilized_essence": "Dropped now and then by a ripe resource crop. Makes star fertilizer.",
    "harvester": "Reaps ripe crops in front of it and replants them.",
    "watering_can": "Waters the crops in front of you so they grow faster.",
}
LORE = {"prosperity_shard": "Ground from a fallen star. The soil remembers what it was."}


def crop_tiers(z: zipfile.ZipFile) -> dict[str, int]:
    names = [v.split(":")[1][:-5] for v in json.loads(z.read(f"data/{NS}/tags/block/crops.json"))["values"]]
    tiers, t = {}, 0
    for n in names:
        if t < len(TIER_STARTS) and n == TIER_STARTS[t]:
            t += 1
        tiers[n] = t
    return tiers


def lang_ids(lang: dict) -> set[str]:
    return {k.split(".")[2] for k in lang if re.fullmatch(rf"(item|block)\.{NS}\.[a-z0-9_]+", k)}


def write_json(path: str, obj) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(obj, indent=2) + "\n")


def datapack(z: zipfile.ZipFile, cut: set[str], hidden: set[str]) -> tuple[int, list[str]]:
    """Cut every recipe that makes, uses or runs on something cut; write the rewrites. Returns (cut count, warnings)."""
    shutil.rmtree(DP, ignore_errors=True)
    n, warn = 0, []
    prefix = f"data/{NS}/recipe/"
    for name in sorted(z.namelist()):
        if not (name.startswith(prefix) and name.endswith(".json")):
            continue
        rel = name[len(prefix):-5]
        text = z.read(name).decode()
        if rel in REWRITES:
            continue
        refs = set(re.findall(rf'"{NS}:([a-z0-9_]+)"', text))
        crops = set(re.findall(rf'"crop":\s*"{NS}:([a-z0-9_]+)"', text))
        rtype = json.loads(text).get("type", "")
        if refs & (cut | hidden) or crops & (CUT_CROPS | set(HIDDEN_CROPS)) or rtype in CUT_TYPES or CUT_PATH.search(rel) or CUT_PATH.search(text):
            write_json(os.path.join(DP, rel + ".json"), OFF)
            n += 1
        elif not refs and rtype.startswith("minecraft:crafting") and NS in json.dumps(json.loads(text).get("result", {})):
            warn.append(f"{rel}: makes a {NS} item from no {NS} ingredient (reachable before Act 7?)")
    for rel, recipe in REWRITES.items():
        write_json(os.path.join(DP, rel + ".json"), recipe)
    return n, warn


def row(item: str, name: str, kind: str, act, gate: str, change: str, mech: str = "none", skill: str = "",
        level="", rb: str = "", notes: str = "", mod: str = NS) -> dict:
    return dict(mod=mod, item=item if ":" in item.lstrip("#") else f"{NS}:{item}", name=name, kind=kind, act=str(act),
                gate=gate, station="", skill=skill, level=str(level), change=change, mechanism=mech, replaced_by=rb, notes=notes)


def ledger_rows(tiers: dict[str, int], crop_names: dict[str, str], cut: set[str]) -> list[dict]:
    t0 = TIERS[0]
    star = "Star grit (a Nether Star from the Wither, Act 7, crushed with certus quartz)"
    rows = [
        row("cucumber:*", "Cucumber library", "mechanic", 7, "Library for Mystical Agriculture", "keep", mod="cucumber"),
        row("mechanic:mysticalagriculture:resource_crops", "Resource crops", "mechanic", 7, f"{star}; Farming {t0.level}",
            "gate", "datapack", "farming", t0.level, notes="Rule 5: the first infinite sources. A seed's infusion consumes four of "
            "its own material, so no crop yields a material before that material's act. Grades of grist map onto Acts 7-8 (#332)."),
        row("mechanic:mysticalagriculture:ore_generation", "Inferium and prosperity ores, soulstone", "mechanic", "-",
            "Never generate", "cut", "config", rb=f"{NS}:prosperity_shard", notes="mysticalagriculture-common.toml [World]"),
        row("mechanic:mysticalagriculture:mob_essence", "Coarse grist from killed mobs", "mechanic", "-", "inferiumDropChance 0",
            "cut", "config", rb=f"{NS}:inferium_seeds", notes="Grist only grows; nothing of MA before Act 7"),
        row("mechanic:mysticalagriculture:seed_crafting", "Seeds in a crafting grid", "mechanic", "-", "seedCraftingRecipes false",
            "cut", "config", rb=f"{NS}:infusion_altar", notes="One way to make a seed (rule 1)"),
        row("mechanic:mysticalagriculture:essence_farmland", "Grist farmland", "mechanic", 7,
            "Use grist on farmland; a crop on its own grade's farmland drops a second seed more often", "keep", skill="farming",
            level=t0.level),
        row("mechanic:mysticalagriculture:harvest_xp", "Farming XP for ripe resource crops", "mechanic", 7,
            "Exile Core skill_xp/mysticalagriculture.json: " + ", ".join(f"{t.name.lower()} {t.xp}" for t in TIERS), "hook",
            "core-hook", "farming", t0.level, rb="Exile Core SkillXpTable", notes="Ripe crops only (age 7); RightClickHarvest works (CropBlock)"),
    ]
    for i, t in enumerate(TIERS):
        up = f"Four {TIERS[i - 1].name.lower()} and {CATALYST_NAMES[i]}" if t.catalyst else "Grows from coarse grist seeds"
        rows.append(row(f"{t.key}_essence", t.name, "item", t.act, f"{up}; Farming {t.level}", "recipe" if t.catalyst else "keep",
                        "datapack" if t.catalyst else "none", "farming", t.level, notes=f"Verb (rule 2): {t.verb}. Seeds of tier {i + 1} take it"))
        rows.append(row(f"{t.key}_block", f"Block of {t.name.lower()}", "block", t.act, "Nine grist", "keep", skill="farming", level=t.level))
        rows.append(row(f"{t.key}_farmland", f"{t.name} farmland", "block", t.act, "Grist on farmland", "keep", skill="farming", level=t.level))
    keep = [("prosperity_shard", "Star grit", "item", star, "recipe"), ("prosperity_block", "Block of star grit", "block", "Nine star grit", "keep"),
            ("prosperity_seed_base", "Seed blank", "item", "Star grit around wheat seeds", "keep"),
            ("inferium_seeds", "Coarse grist seeds", "item", "Star grit and bone meal around wheat seeds", "recipe"),
            ("infusion_altar", "Infusion altar", "block", "A Nether Star, steel and obsidian", "recipe"),
            ("infusion_pedestal", "Infusion pedestal", "block", "Star grit, steel and obsidian", "recipe"),
            ("wand", "Altar striker", "item", "Coarse grist, a stick and stone", "keep"),
            ("*_agglomeratio", "Compounds (nature, dye, coral, honey...)", "item", "Grist of the crops they name", "keep"),
            ("watering_can", "Watering can", "item", "Steel, a bowl and star grit", "recipe"),
            ("fertilized_essence", "Fertile grist", "item", "Dropped by ripe resource crops", "keep")]
    rows += [row(i, n, k, 7, g, c, "datapack" if c == "recipe" else "none", "farming", t0.level) for i, n, k, g, c in keep]
    later = [("mystical_fertilizer", "Star fertilizer", 1), ("inferium_growth_accelerator", "Growth accelerator", 2),
             ("machine_frame", "Machine frame", 3), ("harvester", "Harvester", 3)]
    for i, n, ti in later:
        t = TIERS[ti]
        rows.append(row(i, n, "block" if "accelerator" in i or i in ("machine_frame", "harvester") else "item", t.act,
                        f"{t.name}; Farming {t.level}", "recipe", "datapack", "farming", t.level, notes=f"The {t.name.lower()} verb"))
    for _, name, rb, suffixes in CUT_GROUPS:
        for s in suffixes:
            glob_id = f"*{s}" if s.startswith("_") else "*soul*" if s == "soul" else s
            rows.append(row(glob_id, name, "item", "-", "Cut", "cut", "datapack", rb=rb))
    grouped = {i for i in cut if any(i.endswith(s) or (s == "soul" and "soul" in i) or i == s for *_, ss in CUT_GROUPS for s in ss)}
    for i in sorted(cut - grouped):
        rows.append(row(i, i.replace("_", " ").capitalize(), "item", "-", "Cut", "cut", "datapack",
                        rb="Infusion altar seeds" if "accelerator" not in i else f"{NS}:inferium_growth_accelerator"))
    for i, name, act, change, rb, notes in EXTRA_ROWS:
        rows.append(row(i, name, "item", act, "Cut" if act == "-" else "Model or name of a kept item", change,
                        "datapack" if change != "keep" else "none", "farming" if act != "-" else "",
                        TIERS[0].level if act != "-" else "", rb=rb, notes=notes))
    for crop, ti in tiers.items():
        if crop == "inferium":
            continue
        disp = crop_names.get(crop, crop.replace("_", " ").capitalize())
        if crop in CUT_CROPS:
            rb = "Resonance (no vanilla XP)" if crop == "experience" else "Mob drops from hunting"
            for part in ("seeds", "essence", "crop"):
                rows.append(row(f"{crop}_{part}", f"{disp} {part}", "block" if part == "crop" else "item", "-", "Cut",
                                "cut", "datapack", rb=rb))
            continue
        t = TIERS[ti]
        act, level = ACT_OVERRIDE.get(crop, (t.act, t.level))
        if crop in HIDDEN_CROPS:
            for part, kind in (("seeds", "item"), ("essence", "item"), ("crop", "block")):
                rows.append(row(f"{crop}_{part}", f"{disp} {'grist' if part == 'essence' else part}", kind, act,
                                "Not offered", "hide", "datapack", notes=HIDDEN_CROPS[crop] + "; infusion and grist recipes off"))
            continue
        note = f"Never before its material (Act {act})" if crop in ACT_OVERRIDE else ""
        rows.append(row(f"{crop}_seeds", f"{disp} seeds", "item", act, f"Infusion: four {crop.replace('_', ' ')} and four "
                        f"{t.name.lower()} around a seed blank", "keep", skill="farming", level=level, notes=note))
        rows.append(row(f"{crop}_essence", f"{disp} grist", "item", act, f"Grows from {disp.lower()} seeds", "keep",
                        skill="farming", level=level, notes=note))
        rows.append(row(f"{crop}_crop", f"{disp} crop", "block", act, f"Plant {disp.lower()} seeds on farmland", "keep",
                        skill="farming", level=level, notes=note))
    return rows


def write_ledger(rows: list[dict]) -> None:
    with open(LEDGER, newline="", encoding="utf-8") as f:
        old = [r for r in csv.DictReader(f) if r["mod"] not in (NS, "cucumber")]
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=COLS, lineterminator="\n")
        w.writeheader()
        w.writerows(old + rows)


def _title(s: str) -> str:
    minor = {"of", "the", "and", "in", "on", "to", "for", "a", "an"}
    words = s.split()
    out = []
    for i, w in enumerate(words):
        if i > 0 and w.lower() in minor:
            out.append(w.lower())
        elif "-" in w:
            p0, *rest = w.split("-")
            out.append("-".join([p0[:1].upper() + p0[1:].lower()] + [r.lower() for r in rest]))
        else:
            out.append(w[:1].upper() + w[1:].lower() if w.lower() != "xp" else "XP")
    return " ".join(out)


def lang(src: dict, tiers: dict[str, int]) -> tuple[dict, dict[str, str]]:
    out, crops = {}, {}
    for k, v in src.items():  # every crop name, in Title Case (Rule 6)
        if k.startswith(f"crop.{NS}."):
            crops[k.split(".")[2]] = out[k] = _title(v)
        elif k.endswith("_agglomeratio"):  # "Nature Agglomeratio" -> "Nature Compound"
            name = v.replace("Mystical ", "").replace(" Agglomeratio", " Compound")
            out[k], out[f"item_text.{NS}.{k.split('.')[2]}.formerly"] = _title(name), v
    for t in TIERS:
        out[f"item.{NS}.{t.key}_essence"] = t.name
        out[f"block.{NS}.{t.key}_block"] = f"Block of {t.name}"
        out[f"block.{NS}.{t.key}_farmland"] = f"{t.name} Farmland"
        out[f"crop.{NS}.{t.key}"] = t.name
        out[f"item_text.{NS}.{t.key}_essence.formerly"] = src[f"item.{NS}.{t.key}_essence"]
        out[f"item_text.{NS}.{t.key}_essence.does"] = t.verb[0].upper() + t.verb[1:] + "."
    crops["inferium"] = TIERS[0].name
    for key, name in NAMES.items():
        key = key.format(ns=NS)
        kind, _, path = key.partition(f".{NS}.")
        old = src.get(key)
        out[key] = name
        if old and kind in ("item", "block") and "%s" not in old and old.lower() != name.lower():
            out[f"item_text.{NS}.{path}.formerly"] = old
    for i, text in DOES.items():
        out[f"item_text.{NS}.{i}.does"] = text
    for i, text in LORE.items():
        out[f"item_text.{NS}.{i}.lore"] = text
    for crop in tiers:
        if crop not in CUT_CROPS and crop != "inferium":
            old = src.get(f"crop.{NS}.{crop}", crop.replace("_", " ").title())
            out[f"item_text.{NS}.{crop}_essence.formerly"] = f"{old} Essence"
    return dict(sorted(out.items())), crops


def farming_xp(tiers: dict[str, int]) -> dict:
    entries = {f"{NS}:{c}_crop": {"xp": TIERS[t].xp, "calories": 1 + t // 2}
               for c, t in tiers.items() if c not in CUT_CROPS and c not in HIDDEN_CROPS}
    entries.update(mystical_crops.farming_xp())
    return {"_note": "Generated by tools/progression/generators/nature/mystical_agriculture.py (#332). Ripe crops only.",
            "skill": "farming", "entries": entries}


def find_jar() -> str:
    jars = glob.glob(os.path.join(ROOT, "pack-run/*/mods*/MysticalAgriculture-*.jar"))
    if not jars:
        sys.exit("Pass the Mystical Agriculture jar (or run pack/tools/boot-test.sh first)")
    return jars[0]


def main() -> None:
    z = zipfile.ZipFile(sys.argv[1] if len(sys.argv) > 1 else find_jar())
    src = json.loads(z.read(f"assets/{NS}/lang/en_us.json"))
    tiers = crop_tiers(z)
    cut = {i for i in lang_ids(src) if CUT_ID.search(i)}
    cut |= {f"{c}_{p}" for c in CUT_CROPS for p in ("seeds", "essence")}
    hidden = {f"{c}_{p}" for c in HIDDEN_CROPS for p in ("seeds", "essence")}
    n, warn = datapack(z, cut, hidden)
    n_pack = mystical_crops.write_data(DATA)
    mystical_crops.write_core_table(CORE)
    mystical_crops.season_tags(DATA)
    names, crops = lang(src, tiers)
    names = dict(sorted({**names, **mystical_crops.lang()}.items()))
    write_json(LANG, names)
    write_json(XP, farming_xp(tiers))
    rows = ledger_rows(tiers, crops, cut) + mystical_crops.ledger_rows(row)
    write_ledger(rows)
    print(f"{n} recipes cut, {len(REWRITES)} rewritten; {len(rows)} ledger rows; {len(names)} lang keys; "
          f"{len(tiers) - len(CUT_CROPS & set(tiers))} resource crops; {len(mystical_crops.CROPS)} pack crops ({n_pack} files)")
    for w in warn:
        print("WARN", w)


if __name__ == "__main__":
    main()
