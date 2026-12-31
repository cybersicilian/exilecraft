"""Read the installation catalogue at the same point as the server's recipe reload.

Installation.fit controls the game. This check requires the shipped recipes to match its
preconditions. Changing an ingredient, count or output requires reviewing the field directions.
No replacement changes the recipe id, station, output count, original footprint or power cost.
"""
from collections import Counter
from copy import deepcopy
import json
import engineering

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
        if engineering.station(spec["part"], "") == "grand_assembly_table":
            station = "the Grand Assembly Table"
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


# A reference for the field directions and the optional full-pack GameTest. The game
# charges CelesTech's real quotes. Direct builds pay for the selected tier only.
LOADERS = json.loads((installations.ART / "loader_stock.json").read_text())


def loader_bill(host=FABRICATOR, tier=None):
    plan = LOADERS[host]
    extras = plan["tiers"][str(tier if tier is not None else plan["tier"])]
    return dict(Counter(plan["base"]) + Counter(extras))


def machine(host, tier):
    return host if LOADERS[host]["tier"] == tier else "job:" + host.split(":")[1] + "_t" + str(tier)


def targets():
    for spec in installations.SPECS:
        yield from spec.get("recipes", {}).items()


def check_site(host, plan):
    """Geometry comes from the assembler, independently of the price. Check the shared tooltip and test data."""
    site = plan["site"]
    if set(site) != {"west", "east", "north", "south", "height", "positions"}:
        raise ValueError(f"missing placement offsets for {host}")
    if any(type(value) is not int or value < 0 for value in site.values()):
        raise ValueError(f"invalid site for {host}")
    width = 1 + site["west"] + site["east"]
    depth = 1 + site["north"] + site["south"]
    if not plan["walls"] < site["positions"] <= width * depth * site["height"]:
        raise ValueError(f"impossible clearance for {host}")


def loader_jobs(sources):
    """Require every accessible build to have a usable material path at the selected tier."""
    fittings_by_host = {s["host"]: s for s in fittings() if "host" in s}
    if not fittings_by_host.keys() <= LOADERS.keys():
        raise ValueError("missing a fitted structure")
    for host, plan in LOADERS.items():
        check_site(host, plan)
        if set(plan["tiers"]) != {str(t) for t in range(plan["tier"], 6)}:
            raise ValueError(f"check selectable tiers for {host}")
        for key in plan["tiers"]:
            bill = loader_bill(host, key)
            spec = fittings_by_host.get(host)
            if spec and bill.get(item(spec)) != spec["count"]:
                raise ValueError(f"missing fitting in {host} tier {key}")
            if host == "celestech:launch_platform" and "create:fluid_pipe" in bill:
                raise ValueError("towers already include every pipe")
            if not all(n > 0 for n in bill.values()) or set(bill) - sources.keys():
                raise ValueError(f"untraced material for {host} tier {key}")
            slots = sum(n if k == "minecraft:spyglass" else (n + 63) // 64 for k, n in bill.items())
            if slots > 12:
                raise ValueError(f"{host} tier {key} needs {slots} slots")
            deps = {LOADER, ASSEMBLER, "job:electricity", *bill}
            name = machine(host, int(key))
            if name == host:
                if set(sources[host]["requires"]) != deps:
                    raise ValueError(f"check first-load list for {host}")
            else:
                yield name, deps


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
