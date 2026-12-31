"""Check current wiring, controls, progression and stock against the effective pack.

python3 -B tools/progression/test_wiring_routes.py [--index DIR] [--wiki-jars DIR]

Use the same index as check_holes.py. Supplying a wiki input directory also
replays the fitted grids. A mixed tag can still provide a live alternative.
Original block IDs in world conversion rules are intentional.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import sys

import world
from repo_paths import CONTENT_INDEX

ROOT = Path(world.ROOT)
RESOURCES = ROOT / "mods/exile-core/src/main/resources"
DATA = RESOURCES / "data/exile_core"
LOOK_AT = RESOURCES / "assets/exile_core/look_at.json"
RULES = ROOT / "datapacks/exile-progression/data/exile_core/exile/recipe_rules"
SHOP = ROOT / "mods/exile-legends/src/main/resources/data/exile_legends/exile/emporium/pool.json"
TRAPS = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness/exile/structure_rewrites/traps.json"
COLOURS = ("red", "blue", "green", "yellow")
TIMERS = {f"exile_core:timer_{s}s" for s in (1, 3, 5)}
GATES = {f"exile_core:{g}_gate" for g in ("and", "or", "xor", "nand", "nor", "xnor")}
BLOCKS = {"exile_core:wire_bundle", "exile_core:signal_bundle", "exile_core:actuated_block"}
CONTROL = {
    "minecraft:redstone_wire": "exile_core:red_signal_wire",
    "minecraft:repeater": "exile_core:timer_1s",
    "minecraft:comparator": "create:stockpile_switch",
    "minecraft:observer": "create:content_observer",
    "minecraft:dispenser": "create:deployer",
    "minecraft:dropper": "create:andesite_funnel",
    "minecraft:crafter": "create:mechanical_crafter",
    "minecraft:piston": "create:mechanical_piston",
    "minecraft:sticky_piston": "create:sticky_mechanical_piston",
    "minecraft:redstone_lamp": "light_bulb_addon_create_crafts_and__addions:industrial_lamp",
}
WORKSHOP = {
    **{f"exile_core:{c}_signal_wire": (1 if c == "red" else 3) for c in COLOURS},
    **{f"exile_core:{c}_wire": 3 for c in COLOURS},
    **dict.fromkeys(TIMERS, 3), **dict.fromkeys(GATES, 4),
    "exile_core:actuator": 3, "exile_core:logic_gate_lamp": 4, "exile_core:faulty_logic_gate_lamp": 4,
    "create:content_observer": 2, "create:stockpile_switch": 4, "create:powered_latch": 1,
    "create:redstone_link": 4, "light_bulb_addon_create_crafts_and__addions:light_bulb": 3,
}


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def wireless(pack):
    tag = "exile_core:signal_wires"
    if pack.resolve(world.tag_key(tag)) != {f"exile_core:{c}_signal_wire" for c in COLOURS}:
        yield "Controls and relays must accept all four Signal Wires and no power wires"
    for colour in COLOURS:
        rid = f"exile_core:wiring/{colour}_signal_wire"
        recipe = pack.recipes.get(rid, {})
        if recipe.get("ingredients", []).count({"tag": "c:dusts/redstone"}) != 2:
            yield f"{rid} should retain two Cinnabar Dust as a material"
    for rid, item, count, wires in (
        ("create:crafting/logistics/redstone_link", "create:redstone_link", 2, 2),
        ("exile_core:workshops/redstone_link", "create:redstone_link", 2, 2),
        ("create:crafting/appliances/linked_controller", "create:linked_controller", 1, 2),
        ("exile_core:mechanical/create/crafting/appliances/linked_controller", "create:linked_controller", 1, 2),
        ("computercraft:redstone_relay", "computercraft:redstone_relay", 1, 4),
        ("ars_nouveau:redstone_relay", "ars_nouveau:redstone_relay", 1, 2),
    ):
        recipe = pack.recipes.get(rid, {})
        if not pack.possible(recipe) or recipe.get("result") != {"id": item, "count": count}:
            yield f"Expected {rid} to make {count} {item}"
            continue
        slots = recipe.get("pedestalItems", []) + [
            recipe["key"][key] for row in recipe.get("pattern", []) for key in row if key != " "
        ]
        if slots.count({"tag": tag}) != wires:
            yield f"{rid} must take {wires} Signal Wires"
        if item.endswith(":redstone_relay") and any("minecraft:redstone" in options
                                                     for _, options in world.recipe_io(recipe, pack)[1]):
            yield f"{rid} still accepts loose dust as wiring"


def routes(pack, retired, required):
    seen, checked = set(), 0
    for rid, recipe in pack.recipes.items():
        if not pack.possible(recipe):
            continue
        checked += 1
        outputs, inputs = world.recipe_io(recipe, pack)
        seen.update(outputs)
        for item in retired.intersection(outputs):
            yield f"{rid} supplies retired {item}"
        for key, choices in inputs:
            if key in retired or (retired.intersection(choices) and not set(choices).difference(pack.cut, retired)):
                yield f"{rid} still requires {key}"
    print(f"{checked} possible recipes, {len(pack.rewrites)} ingredient rewrites.")
    for key in sorted(required - seen):
        yield f"No recipe for {key}"


def decorations(pack):
    # A Chipped workbench can return *any* entry of its matching ingredient,
    # even though the recipe has no ordinary result field. Never return a new
    # fully charged cell or allow a retired lamp back out of that menu.
    for group, starter, excluded in (
        ("redstone_block", "chipped:redstone_block_bricks", "minecraft:redstone_block"),
        ("redstone_lamp", "minecraft:glowstone", "minecraft:redstone_lamp"),
    ):
        choices = pack.resolve("chipped:item/" + group)
        if starter not in choices or excluded in choices or not any(i.startswith("chipped:") for i in choices):
            yield f"Check the {group} Tinkering Table choices"
    cut = pack.recipes.get("exile_core:stonecutting/cinnabar_bricks", {})
    if (cut.get("type") != "minecraft:stonecutting" or cut.get("ingredient") != {"item": "minecraft:redstone_block"}
            or cut.get("result") != {"id": "chipped:redstone_block_bricks", "count": 1}):
        yield "A cell should cut into one decorative brick block"
    for group in ("gravel", "redstone_dust"):
        choices = pack.resolve("oritech:item/recyclable/" + group)
        if not choices or choices.intersection(CONTROL):
            yield f"Check the {group} recycling choices"
    supply = {world._entry(v) for v in read(DATA / "tags/block/needs_power.json")["values"]}
    if "minecraft:observer" in supply:
        yield "A vanilla Observer must not be a powerable switch"
    if not {"create:content_observer", "create:track_observer"}.issubset(supply):
        yield "Smart and Train Observers should require a supply"
    for control in ("dndecor:stepped_lever", "burnt:smoke_detector", "weather2:tornado_sensor"):
        if control not in supply:
            yield f"{control} should require a supply"
    dials = {world._entry(v) for v in read(DATA / "tags/block/signal_dials.json")["values"]}
    for gauge in ("oritech:machine_redstone_addon", "oritech:reactor_redstone_port", "oritech:accelerator_sensor",
                  "create:speedometer", "create:stressometer", "minecraft:composter"):
        if gauge not in dials:
            yield f"{gauge} needs a readable dial on Extract"
    if "#chipped:redstone_torch" not in supply:
        yield "Chipped torches should require a supply"
    for torch in pack.resolve("chipped:item/redstone_torch"):
        wall = torch.replace("redstone_torch", "redstone_wall_torch")
        if wall not in supply:
            yield f"{wall} should require a supply"
    for suffix in ("lever", "target", "lightning_rod", "redstone_torch", "redstone_wall_torch", "redstone_block"):
        if "framedblocks:framed_" + suffix not in supply:
            yield f"Framed {suffix} should require a supply"


def issues(pack):
    yield from wireless(pack)
    yield from decorations(pack)
    observer = "minecraft:observer"
    if observer not in pack.resolve(world.tag_key("c:hidden_from_recipe_viewers")):
        yield "Vanilla Observer is visible in the recipe viewer"
    if read(DATA / "exile/ingredient_swaps/vanilla.json")["swaps"].get(observer) != CONTROL[observer]:
        yield "Vanilla Observer ingredients must use the Smart Observer"
    if read(Path(world.DP) / "minecraft/loot_table/blocks/observer.json").get("pools") != []:
        yield "A legacy vanilla Observer must drop nothing"
    retired = set(read(RULES / "wiring_s4.json")["remove_outputs"]) | CONTROL.keys()
    retired.update(k for k in pack.cut if "redstone" in k or "comparator" in k or "pulse_" in k)
    for line in read(LOOK_AT)["lines"]:
        icon = line.get("icon") or ""
        if icon.startswith("item:") and icon.removeprefix("item:") in retired:
            yield f"{line['line']} displays retired {icon}"
    stock = read(SHOP)
    for item in sorted(retired - pack.cut.keys()):
        yield f"Missing cut for {item}"
    for item in sorted((retired | BLOCKS) & stock.keys()):
        yield f"Shop offers {item}"
    for item, replacement in CONTROL.items():
        if pack.last.get(item, {}).get("replaced_by") != replacement or replacement in pack.cut:
            yield f"Review {item} replacement {replacement}"
    for item, act in WORKSHOP.items():
        if pack.last.get(item, {}).get("act") != str(act) or stock.get(item) != act:
            yield f"Expected {item} progression and shop at Act {act}"
    for source, target in read(DATA / "exile/ingredient_swaps/wiring.json")["swaps"].items():
        if target != pack.last.get(source, {}).get("replaced_by"):
            yield f"{source} recipe swap disagrees with the ledger"
    swaps = read(TRAPS)["swaps"]
    for block in ("observer", "dispenser", "dropper", "piston", "sticky_piston", "crafter"):
        if not swaps.get("minecraft:" + block, "").startswith("exile_wilderness:"):
            yield f"Missing structure trap for {block}"
    hidden = {world._entry(entry) for entry in read(DATA / "tags/item/hidden_from_ponder.json")["values"]}
    for item in hidden - pack.cut.keys():
        yield f"Ponder exclusion hides an active part {item}"
    for item in retired - hidden:
        if item.startswith(("create:pulse_", "create_connected:sequenced_pulse", "simulated:redstone_",
                            "petrolpark:shared/redstone_programmer", "createpropulsion:redstone_transmission")):
            yield f"Ponder still lists {item}"
    carriers = {world._entry(entry) for entry in read(DATA / "tags/block/carries_power.json")["values"]}
    for block in (TIMERS | GATES | {"exile_core:signal_bundle"}) - carriers:
        yield f"{block} missing from signal carriers"
    yield from routes(pack, retired, set(WORKSHOP) | set(CONTROL.values()))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--index", default=CONTENT_INDEX)
    parser.add_argument("--wiki-jars", type=Path, help="wiki inputs with verified Gson and NeoForge")
    args = parser.parse_args()
    if not (Path(args.index) / "index.tsv").exists():
        parser.error("Supply a populated progression index")
    fit = None
    if args.wiki_jars:
        sys.path.insert(0, str(ROOT / "tools/wiki"))
        import recipe_inputs
        jars = recipe_inputs.inputs(args.wiki_jars)
        if not jars:
            parser.error("Supply a wiki input directory with wiki/gson.jar and wiki/neoforge.jar")

        def fit(recipes, items):
            fitted = recipe_inputs.replay(recipes, items, jars[0])
            recipes.clear()
            recipes.update(fitted)

    errors = list(issues(world.load(args.index, fit_recipes=fit)))
    for error in errors:
        print(error)
    print(f"{len(errors)} wiring issues.")
    return int(bool(errors))


if __name__ == "__main__":
    raise SystemExit(main())
