"""Read the installation catalogue at the same point as the server's recipe reload.

Installation.fit controls the game. This check requires the shipped recipes to match its
preconditions. Changing an ingredient, count or output requires reviewing the field directions.
No replacement changes the recipe id, station, output count, original footprint or power cost.
"""
from collections import Counter
from copy import deepcopy

import installations

FABRICATOR = "celestech:stellar_fabricator"
LOADER = "celestech:structure_loader"
ASSEMBLER = "celestech:structure_assembler"
STATIONS = {"stump": "a crafting stump", "workbench": "the Workbench",
            "engineering_bench": "the Engineering Bench"}


def item(spec):
    return "exile_core:installation_" + spec["part"]


def fittings():
    return (spec for spec in installations.SPECS if "part" in spec)


def part_rows():
    for spec in fittings():
        path, piece = installations.recipe(spec)
        station = STATIONS[path.split("/")[1]]
        name = spec["name"]
        skill = installations.title(spec["skill"])
        level = installations.LEVEL[spec["act"]]
        unit = "first build" if spec.get("host") else "batch"
        hint = f"Make one at {station} with {skill} {level}. Allow {spec['count']} per {unit} for the {name}."
        row = {"recipe": "exile_core:" + path, "hint": hint}
        example = {"grinding_hub": "minecraft:stone", "coke_flue": "minecraft:sandstone",
                   "vault_runner": "exile_core:oak_barrel", "tank_hoop": "exile_core:oak_barrel"}.get(spec["part"])
        if example:
            row["choose"] = [example]
        yield item(spec), row


def loader_bill():
    """Tier 1. CosteBase + installation stock + the loader's wall rounding. No upgrade materials.

    CelestechStructureGameTest compares the effective quote and actual payment with this first run.
    The Fabricator uses 8 walls around its controller and 5 on the second course. The top of the
    3x3x3 clearance belongs to the model and contributes no wall cost.
    """
    plan = next(row for row in installations.SPECS if row.get("host") == FABRICATOR)
    return {"minecraft:copper_ingot": 16, "celestech:containment_crystal": 6, "minecraft:redstone": 16,
            "minecraft:fire_charge": 4, "alloyed:steel_ingot": 24, "create:mechanical_piston": 8,
            "alloyed:steel_sheet": 5, item(plan): plan["count"]}


def adjusted(recipe, spec, target):
    """Require exact catalogue matches. A discarded or foreign recipe must never earn credit."""
    output = recipe.get("result")
    if (output.get("id") if isinstance(output, dict) else output) != target:
        raise ValueError(f"{target} has a different recipe output")
    row = deepcopy(recipe)
    key, kind = spec["key"], row["type"]
    if key == "fluid":
        fluid = row["fluid"]
        if (kind != "tconstruct:retextured_casting_basin" or fluid["tag"] != spec["fluid"]
                or fluid["amount"] >= spec["amount"]):
            raise ValueError(f"review casting cost for {target}")
        fluid["amount"] = spec["amount"]
    elif key == "+":
        if kind != "minecraft:crafting_shapeless" or not len(row["ingredients"]) == spec["slots"] < 9:
            raise ValueError(f"review additional ingredient for {target}")
        row["ingredients"].append({"item": spec["extra"]})
    else:
        if key == "catalyst":
            if kind != "draconicevolution:fusion_crafting":
                raise ValueError(f"review fusion ingredients for {target}")
            grid = row
        else:
            if kind not in {"minecraft:crafting_shaped", "exile_core:shaped", "create:mechanical_crafting"}:
                raise ValueError(f"unexpected grid for {target}")
            if "".join(row["pattern"]).count(key) != spec["count"]:
                raise ValueError(f"review number of fittings for {target}")
            grid = row["key"]
        if grid[key] != installations.ingredient(spec["stock"][0]):
            raise ValueError(f"review fitted ingredient for {target}")
        grid[key] = {"item": item(spec)}
    return row


def apply_recipes(recipes):
    """Single application to the pack's effective index, after removals and conditions."""
    changes = {}
    for spec in installations.SPECS:
        for rid, target in spec.get("recipes", {}).items():
            if rid not in recipes or rid in changes:
                raise ValueError(f"missing or repeated installation recipe {rid}")
            changes[rid] = adjusted(recipes[rid], spec, target)
    recipes.update(changes)


def first_batch(kit):
    """Placing the controller with setblock omits the loader's other three blocks."""
    supplied = Counter()
    for stack in kit["items"]:
        name, _, number = stack.partition(" ")
        supplied[name] += int(number or "1")
    expected = Counter({ASSEMBLER: 1, LOADER: 1, **loader_bill()})
    if supplied != expected:
        raise ValueError(f"first Stellar Fabricator needs {expected - supplied}, extra {supplied - expected}")
    if kit["blocks"] != [{"at": [0, 0, 0], "block": "createaddition:creative_energy"}]:
        raise ValueError("place a power source and give the player a whole loader")
