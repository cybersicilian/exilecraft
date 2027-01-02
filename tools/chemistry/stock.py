"""Compile per-piece atom bills from Atomizer anchors and exact stock conversions."""
from collections import defaultdict
from fractions import Fraction
import json
from pathlib import Path
from balance import vector
from pottery import pottery
from timber import add_timber
from parts import extend as add_parts
from mechanisms import extend as add_mechanisms
from hardware import alloys, extend as add_hardware
from storage_stock import extend as add_storage
from bases import extend as add_bases
from minerals import extend as add_minerals
from ordinary import extend as add_ordinary
from staples import extend as add_staples
from equipment import extend as add_equipment
from pigments import extend as add_pigments
from joinery import extend as add_joinery
from masonry import extend as add_masonry
from finishes import extend as add_finishes
from substances import extend_metals, substances

ASSETS = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core"


def compile_stock(assets):
    table = json.loads((assets / "makeup.json").read_text())
    symbols = set(table["elements"])
    bills = {}
    metals = defaultdict(list)
    for key, row in json.loads((assets / "atom_recipes.json").read_text()).items():
        bills[key] = vector(row["atoms"], symbols)
        name = key.split(":")[1]
        if name.endswith("_ingot"):
            metals[name[:-6]].append(bills[key])
    # Units from manufacturing/conservation.py. Unproven shapes stay unresolved.
    extend_metals(metals, table["items"])
    alloys(metals, bills)
    forms = {"plate": 90, "sheet": 90, "rod": 45, "wire": 45, "dust": 90, "ingot": 90, "nugget": 10, "block": 810, "metal_block": 810}
    for key, row in table["items"].items():
        name = key.split(":")[1]
        for metal, candidates in metals.items():
            if not name.startswith(metal + "_") or len(candidates) != 1:
                continue
            form = name[len(metal)+1:]
            if form in forms and set(candidates[0]) == set(row.split()):
                part = {s: n * Fraction(forms[form], 90) for s, n in candidates[0].items()}
                if key in bills and bills[key] != part:
                    raise ValueError(f"stock conflict {key}")
                bills[key] = part
    for key, source, count in [
        # Flint is a quarter quartz unit. Gravel also carries a guaranteed sand fraction.
        ("minecraft:flint", "quartz", Fraction(1, 4)),
        ("minecraft:cobblestone", "stone", 1), ("minecraft:stone_bricks", "stone", 1),
        ("minecraft:bucket", "iron_ingot", 3), ("minecraft:iron_bars", "iron_ingot", Fraction(1, 3)),
        ("minecraft:chain", "iron_ingot", Fraction(11, 9)), ("minecraft:minecart", "iron_ingot", 5),
        ("minecraft:clay", "clay_ball", 4), ("minecraft:glass_pane", "glass", Fraction(1, 4)),
        ("minecraft:glass_bottle", "glass", 1), ("minecraft:amethyst_block", "amethyst_shard", 4),
        ("minecraft:quartz_block", "quartz", 4)
    ]:
        part = {s: n * count for s, n in bills["minecraft:" + source].items()}
        if set(table["items"][key].split()) <= part.keys():
            bills[key] = part
    # Molten metal per millibucket. A 90 mB ingot pour is the pack convention.
    for metal, candidates in metals.items():
        if len(candidates) != 1:
            continue
        for key in table["items"]:
            if key == "tconstruct:molten_" + metal + "_bucket":
                melt = {s: n / 90 for s, n in candidates[0].items()}
                bills["fluid/" + key[:-7]] = melt
                full = bills["minecraft:bucket"].copy()
                for s, n in melt.items():
                    full[s] = full.get(s, 0) + n * 1000
                bills[key] = full
    bills.update(pottery(assets.parents[1] / "data/exile_core", bills["minecraft:clay_ball"]))
    substances(bills, table["items"], metals)
    add_timber(bills, table["items"])
    add_finishes(bills)
    add_masonry(bills)
    add_joinery(bills)
    add_pigments(bills)
    add_equipment(bills)
    add_staples(bills)
    add_minerals(bills)
    add_bases(bills)
    add_ordinary(bills)
    add_storage(bills, table["items"])
    add_hardware(bills, table["items"], metals)
    add_mechanisms(bills)
    add_parts(bills)
    # A blank shell contains four brick faces. Each vanilla sherd
    # substitutes one face. Other providers need their own stock.
    brick = bills["minecraft:brick"]
    for key in table["items"]:
        if key.startswith("minecraft:") and key.endswith("_pottery_sherd"):
            bills[key] = brick.copy()
    bills["minecraft:decorated_pot"] = {s: 4 * n for s, n in brick.items()}
    add_finishes(bills)
    return {k: {s: str(v) for s, v in row.items()} for k, row in sorted(bills.items())}


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser()
    parser.add_argument("--assets", type=Path, default=ASSETS)
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    result = compile_stock(args.assets)
    path = args.assets / "element_counts.json"
    if args.write:
        path.write_text(json.dumps(result, indent=2) + "\n")
    elif result != json.loads(path.read_text()):
        raise SystemExit("Stale element counts")
    print(len(result), "stock bills including fluids")
