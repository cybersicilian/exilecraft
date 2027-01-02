"""Resolve fixed assemblies only when every input and alternative is priced."""
from collections import defaultdict
import motor
from functools import reduce
import json
from operator import and_
from pathlib import Path

from balance import fields, Unsupported
from mechanisms import TAGS as CREATE
from ordinary import retained
from storage_stock import TAGS as STORAGE
from timber import fibre

ROOT = Path(__file__).resolve().parents[2]
RECIPES = ROOT / "mods/exile-core/src/main/resources/data/exile_core/recipe"
ADDITION = ROOT / "datapacks/exile-progression/data/createaddition/recipe/crafting"
SPOOLS = Path(__file__).with_name("spools.json")
TAGS = {
    **CREATE, **STORAGE, **motor.TAGS,
    "c:gravels": ["minecraft:gravel"], "c:sands": ["minecraft:sand", "minecraft:red_sand"],
    "c:plates/lead": ["chemlib:lead_plate"], "c:plates/silver": ["chemlib:silver_plate"],
    "c:glass_blocks/colorless": ["minecraft:glass"], "c:gunpowders": ["minecraft:gunpowder"],
    **{"c:dyes/" + k: ["minecraft:" + k + "_dye"] for k in ("red", "blue", "green", "yellow")},
    "minecraft:stone_crafting_materials": ["minecraft:cobblestone", "minecraft:blackstone",
                                           "minecraft:cobbled_deepslate"],
    "minecraft:logs": ["minecraft:oak_log", "minecraft:stripped_oak_log"],
    "c:leathers": ["minecraft:leather"], "c:rods/wooden": ["minecraft:stick"],
    "c:rods/iron": ["createaddition:iron_rod"], "c:rods/brass": ["createaddition:brass_rod"],
    "c:wires/gold": ["createaddition:gold_wire"], "c:wires/electrum": ["createaddition:electrum_wire"],
    "c:plates/electrum": ["createaddition:electrum_sheet"], "c:plates/zinc": ["createaddition:zinc_sheet"],
    "c:plates/bronze": ["alloyed:bronze_sheet"], "c:plates/steel": ["alloyed:steel_sheet"],
    "c:plates/cobalt": ["chemlib:cobalt_plate"], "c:plates/duratium": ["exile_core:duratium_plate"],
    "c:ingots/cobalt": ["tconstruct:cobalt_ingot"], "c:ingots/steel": ["alloyed:steel_ingot"],
    "c:ingots/adamant": ["oritech:adamant_ingot"], "c:ingots/platinum": ["oritech:platinum_ingot"],
    "c:nether_stars": ["minecraft:nether_star"], "c:sandstone/blocks": ["minecraft:sandstone"],
    **{"c:screws/" + k: ["exile_core:" + k + "_screw"]
       for k in ("brass", "bronze", "steel", "cobalt", "duratium")},
    **{"c:rods/" + k: ["exile_core:" + k + "_rod"] for k in ("bronze", "steel", "cobalt", "duratium")},
}


def sources():
    rows = json.loads(SPOOLS.read_text())
    rows.update(motor.sources(ADDITION.parents[2]))
    for path in ADDITION.glob("capacitor_*.json"):
        rows[path.stem] = json.loads(path.read_text())
    shop = ADDITION.parents[2] / "exile_core/recipe/workshops/red_signal_wire.json"
    rows["workshops/red_signal_wire"] = json.loads(shop.read_text())
    for path in RECIPES.rglob("*.json"):
        name = path.relative_to(RECIPES).with_suffix("").as_posix()
        if name == "wiring/paint_facade":  # runtime component copy
            continue
        if not (name.startswith(("working_part/", "shelter/", "wiring/")) or "_mounted_" in name
                or name.endswith(("_power_receiver", "_machine_core", "_machine_frame"))
                or name in {"joinery/frames", "manufacturing/rope_hinge", "laser/lead_glass",
                            "resonance_coil", "laser/ruby_rod", "laser/sapphire_glass", "laser/sapphire_glass_pane"}):
            continue
        row = json.loads(path.read_text())
        rows[name] = row
    for name, row in rows.items():
        row.pop("_comment", None)
        for condition in row.pop("neoforge:conditions", []):
            if condition.get("type") != "neoforge:mod_loaded":
                raise ValueError("unexpected part condition " + name)
    return rows


def grid(row):
    row = row.copy()
    if row["type"] in ("exile_core:shaped", "create:mechanical_crafting"):
        row.pop("accept_mirrored", None)
        row["type"] = "minecraft:crafting_shaped"
    if row["type"] == "minecraft:blasting":
        row["type"] = "minecraft:smelting"
    if row["type"] in ("oritech:assembler", "create:deploying", "create:mixing", "create:compacting", "create:cutting"):
        fields(row, "type ingredients results processing_time heat_requirement" + (" time" if row["type"] == "oritech:assembler" else ""))
        result, = row["results"]
        row = {"type": "minecraft:crafting_shapeless", "ingredients": row["ingredients"], "result": result}
    return row


def resolve(rows, bills, tags):
    pending = defaultdict(list)
    returns = {}
    for name, recipe in rows.items():
        row = grid(recipe)
        # These two one-for-one conversions close the gate and timer
        # cycles. Seed each cycle from its paid route, then check closure.
        if name in ("wiring/and_gate_from_xnor", "wiring/timer_1s_from_5s"):
            returns[name] = row
        else:
            pending[row["result"]["id"]].append((name, row))
    resolved = {}
    while pending:
        before = len(pending)
        for key, group in list(pending.items()):
            try:
                choices = [retained(row, tags, bills) for _, row in group]
            except Unsupported as error:
                if str(error).startswith("unresolved tag "):
                    continue
                raise
            if None in choices:
                continue
            value = reduce(and_, choices)
            if not value or key in bills:
                raise ValueError("conflicting part " + key)
            bills[key] = dict(value)
            for name, _ in group:
                resolved[name] = rows[name]
            del pending[key]
        if len(pending) == before:
            break
    for name, row in returns.items():
        key = row["result"]["id"]
        if key in bills:
            if retained(row, tags, bills) != bills[key]:
                raise ValueError("inconsistent conversion " + name)
            resolved[name] = row
    return resolved, pending


def extend(bills):
    # Coppice stools grow new withies. One young shoot carries a stick's
    # cellulose and one unit of nitrogen from growth.
    bills["exile_wilderness:withy"] = dict(fibre(32), N=1)
    # Natural corundum, modeled as 512 oxide units with two substituted
    # cations. The paired iron and titanium replace two aluminum atoms.
    bills["quark:red_corundum_cluster"] = {"Al": 1022, "Cr": 2, "O": 1536}
    bills["quark:blue_corundum_cluster"] = {"Al": 1022, "Fe": 1, "Ti": 1, "O": 1536}
    # Resin is modeled as one abietic acid unit. A red petal contains
    # the red pigment stock and one unit of plant nitrogen.
    bills["hexalia:tree_resin"] = {"C": 20, "H": 30, "O": 2}
    petal = dict(bills["minecraft:red_dye"], N=1)
    for key, count in (("red_mystical_petal", 1), ("red_mystical_flower", 2),
                       ("red_tall_mystical_flower", 4), ("red_petal_block", 9)):
        bills["botania:" + key] = {s: n * count for s, n in petal.items()}
    motor.extend(bills)
    return resolve(sources(), bills, TAGS)
