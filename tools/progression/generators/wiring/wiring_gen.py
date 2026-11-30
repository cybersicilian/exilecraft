#!/usr/bin/env python3
"""Ender IO in the pack: only its energy conduits stay, as Exile Core's four wire colours (#22).

    python3 tools/progression/generators/wiring/wiring_gen.py INDEX_DIR

INDEX_DIR is a content index (tools/progression/index_jars.py) holding Ender IO's jar. Writes:
  - docs/progression/ledger/wiring.csv (the family's rows; then run tools/progression/build.py --write)
  - datapacks/exile-progression/data/enderio/: every Ender IO recipe removed except the binder and facades; its three
    global loot modifiers switched off; its Curios charm slots not given to players; Create's wrench added to
    #enderio:enderio/hide_facades (holding it shows the wires behind facades).
The wires themselves (four conduit types, their data, recipes, textures, the facade painting recipe) are Exile Core's:
mods/exile-core/.../compat/enderio and data/exile_core/{enderio/conduit,recipe/wiring}. Idempotent.
"""
import csv
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
DP = os.path.join(ROOT, "datapacks/exile-progression/data/enderio")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/wiring.csv")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}

# Ender IO recipes that stay: the binder the wires are made of, and the facades that hide them.
KEEP_RECIPES = {
    "enderio:conduit_binder_composite", "enderio:conduit_binder_from_smelting", "enderio:conduit_binder_from_blasting",
    "enderio:conduit_facade", "enderio:transparent_conduit_facade", "enderio:transparent_conduit_facade_from_conduit_facade",
    "enderio:hardened_conduit_facade", "enderio:transparent_hardened_conduit_facade",
    "enderio:transparent_hardened_conduit_facade_from_hardened_conduit_facade",
}

ONE_MOD = "Create, Crafts & Additions and the Oritech fork (one-mod rule: Ender IO keeps only its energy conduits)"
GATE_WIRE = "Engineering 15; copper wire, a dye and a bronze plate (Act 3); 8 per craft"

COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
# Earlier rows are globs, later rows win (build.py): the catch-all cut first, then what stays or has its own reason.
ROWS = [
    ("enderio", "enderio:*", "Everything else in Ender IO", "item", "-", "none", "", "", "", "cut", "datapack", ONE_MOD,
     "Machines, alloys, capacitors, glass, gear, souls, obelisks, travel and fluids; recipes removed by wiring_gen.py"),
    ("enderio", "enderio:conduit", "Energy wire (red, blue, green, yellow)", "block", "3", GATE_WIRE,
     "exile:engineering_bench", "engineering", "15", "recipe", "core-hook", "",
     "Exile Core compat/enderio: four conduit types share a tile and never join; 10,000 FE/t (20 MW) each. "
     "Ender IO's own conduit types (energy tiers, item, fluid, redstone, ME) have no recipe"),
    ("enderio", "enderio:conduit_binder_composite", "Conduit Binder Composite", "item", "3",
     "gravel, sand and clay; only wires and facades use it", "exile:workbench", "", "", "keep", "none", "", ""),
    ("enderio", "enderio:conduit_binder", "Conduit Binder", "item", "3", "Fired from the composite", "minecraft:furnace",
     "", "", "keep", "none", "", ""),
    ("enderio", "enderio:conduit_facade", "Conduit Facade", "item", "3",
     "8 binder; takes any block's look at the bench (exile_core:paint_facade)", "exile:engineering_bench", "engineering",
     "15", "recipe", "core-hook", "", "Hides wires inside a wall; holding Create's wrench shows them"),
    ("enderio", "enderio:transparent_conduit_facade", "Transparent Conduit Facade", "item", "3",
     "binder and clear glass", "exile:engineering_bench", "engineering", "15", "keep", "none", "", ""),
    ("enderio", "enderio:hardened_conduit_facade", "Hardened Conduit Facade", "item", "4",
     "obsidian dust (Act 4): blast-proof", "exile:engineering_bench", "engineering", "22", "keep", "none", "", ""),
    ("enderio", "enderio:transparent_hardened_conduit_facade", "Transparent Hardened Conduit Facade", "item", "4",
     "obsidian dust (Act 4) and clear glass", "exile:engineering_bench", "engineering", "22", "keep", "none", "", ""),
    ("enderio", "enderio:yeta_wrench", "Yeta Wrench", "item", "-", "none", "", "", "", "cut", "datapack", "create:wrench",
     "Ender IO wrenches with any #c:tools/wrench; Create's wrench also reveals facades"),
    ("enderio", "enderio:conduit_probe", "Conduit Probe", "item", "-", "none", "", "", "", "cut", "datapack",
     "create:goggles", "Needs the redstone and item conduits, both cut"),
    ("enderio", "enderio:redstone_*", "Redstone alloy, redstone filters", "item", "-", "none", "", "", "", "cut",
     "datapack", "Exile Core signal wiring (#22); vanilla redstone until then",
     "Ender IO is for energy only (Ian, 2026-11-29); the signal wires are Exile Core's"),
    ("enderio", "enderio:*_item_filter", "Item filters", "item", "-", "none", "", "", "", "cut", "datapack",
     "create:filter", "Items move on Create"),
    ("enderio", "enderio:basic_fluid_filter", "Fluid filter", "item", "-", "none", "", "", "", "cut", "datapack",
     "create:filter", "Fluids and gases move in Create's pipes"),
    ("enderio", "enderio:resetting_lever_*", "Resetting levers", "block", "-", "none", "", "", "", "cut", "datapack",
     "minecraft:lever", "Timed triggers come with the signal wiring (#22)"),
    ("enderio", "enderio:silent_*", "Silent pressure plates", "block", "-", "none", "", "", "", "cut", "datapack",
     "#minecraft:pressure_plates", ""),
    ("enderio", "enderio:painted_*", "Painted blocks", "block", "-", "none", "", "", "", "cut", "datapack",
     "copycats and framedblocks", "Made only by the Painting Machine (cut)"),
    ("enderio", "mechanic:energy_conduit_tiers", "Ender IO energy conduits (three tiers)", "mechanic", "-", "none", "",
     "", "", "cut", "datapack", "enderio:conduit (Exile Core energy wires)",
     "Tiers differ only in numbers (rule 2); one wire, four colours instead"),
    ("enderio", "mechanic:item_fluid_conduits", "Item, fluid and pressurized fluid conduits", "mechanic", "-", "none",
     "", "", "", "cut", "datapack", "create:belt, create:fluid_pipe",
     "Items, fluids and gases move on Create (Ian, 2026-11-29)"),
    ("enderio", "mechanic:redstone_conduit", "Redstone conduit", "mechanic", "-", "none", "", "", "", "cut", "datapack",
     "Exile Core signal wiring (#22)", ""),
    ("enderio", "mechanic:me_conduit", "ME and dense ME conduits", "mechanic", "-", "none", "", "", "", "cut",
     "datapack", "ae2:fluix_covered_cable", "AE2 keeps its own cables"),
    ("enderio", "mechanic:painting", "Facade painting", "mechanic", "3", "a facade and any block at the bench",
     "exile:engineering_bench", "engineering", "15", "recipe", "core-hook", "",
     "exile_core:paint_facade replaces the Painting Machine; the block comes back"),
    ("enderio", "loot:enderio:global_loot_modifiers", "Ender IO chest loot and broken spawners", "loot", "-", "none",
     "", "", "", "cut", "datapack", "the pack's loot tables", "Its three loot modifiers never fire"),
    ("enderio", "mechanic:curios_charm_slots", "Ender IO's two charm slots", "mechanic", "-", "none", "", "", "", "cut",
     "datapack", "the pack's Curios slots (3 to 6 by act)", "Ender IO's curios entity file is overridden"),
]


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def recipes(index_dir):
    """Every recipe id in Ender IO's jar and its nested modded-conduits jar."""
    ids = set()
    for f in glob.glob(os.path.join(index_dir, "enderio*.json")):
        d = json.load(open(f, encoding="utf-8"))
        ids |= {k for k in d.get("recipes", {}) if k.startswith("enderio:")}
        for nested in (d.get("jarjar") or {}).values():
            if isinstance(nested, dict):
                ids |= {k for k in nested.get("recipes", {}) if k.startswith("enderio:")}
    return ids


KEEP_ITEMS = {"enderio:conduit", "enderio:conduit_binder", "enderio:conduit_binder_composite", "enderio:conduit_facade",
              "enderio:transparent_conduit_facade", "enderio:hardened_conduit_facade",
              "enderio:transparent_hardened_conduit_facade"}


def compat_leaks(index_dir):
    """Other mods' Ender IO compat recipes (Oritech's foundry alloys, grinder dusts...) that make or need a cut item."""
    leaks = set()
    for f in glob.glob(os.path.join(index_dir, "*.json")):
        if os.path.basename(f).startswith("enderio"):
            continue
        d = json.load(open(f, encoding="utf-8"))
        for rid, body in (d.get("recipes") or {}).items():
            if rid.startswith("enderio:") or not isinstance(body, dict):
                continue
            text = json.dumps(body)
            named = {t.strip('"') for t in text.split() if t.strip('",{}[]').startswith("enderio:")}
            named = {n.strip('",{}[]') for n in named}
            if named - KEEP_ITEMS or "compat/enderio/" in rid:
                leaks.add(rid)
    return leaks


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    index_dir = argv[0]
    ids = recipes(index_dir)
    if not ids:
        print("no Ender IO recipes in", index_dir)
        return 1
    removed = 0
    for rid in sorted(ids - KEEP_RECIPES):
        write_json(os.path.join(DP, "recipe", rid.split(":", 1)[1] + ".json"), OFF)
        removed += 1
    others = []
    for rid in sorted(compat_leaks(index_dir)):
        ns, path = rid.split(":", 1)
        target = os.path.join(ROOT, "datapacks/exile-progression/data", ns, "recipe", path + ".json")
        if os.path.exists(target) and json.load(open(target, encoding="utf-8")) != OFF:
            print("left alone (another family rewrote it):", rid)
            continue
        write_json(target, OFF)
        others.append(rid)
    if others:
        print(f"{len(others)} other mods' Ender IO compat recipes removed, e.g. {others[0]}")
    # loot modifiers: the same modifier with a condition that never passes
    never = [{"condition": "minecraft:random_chance", "chance": 0.0}]
    for name, body in (("alloy_loot", {"type": "neoforge:add_table", "table": "enderio:chests/alloy_loot"}),
                       ("common_loot", {"type": "neoforge:add_table", "table": "enderio:chests/common_loot"}),
                       ("broken_spawner", {"type": "enderio:broken_spawner"})):
        write_json(os.path.join(DP, "loot_modifiers", name + ".json"), {**body, "conditions": never})
    write_json(os.path.join(DP, "curios/entities/entities.json"), {"entities": [], "slots": []})
    write_json(os.path.join(DP, "tags/item/enderio/hide_facades.json"),
               {"replace": False, "values": [{"id": "create:wrench", "required": False}]})
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(COLS)
        w.writerows(ROWS)
    print(f"{removed} Ender IO recipes removed, {len(ids & KEEP_RECIPES)} kept; {len(ROWS)} ledger rows")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
