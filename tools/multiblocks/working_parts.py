"""Build workshop parts from working_parts.json. Run with --check to compare the shipping files.

Each row is a part, not a second machine. The plan provides the act, socket and
bill of materials. A change to a plan never silently changes a registry name.
"""
import argparse
from collections import Counter, defaultdict
import json
import engineering
from pathlib import Path
import re
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
CORE = ROOT / "mods/exile-core/src/main"
ASSETS = CORE / "resources/assets/exile_core"
DATA = CORE / "resources/data/exile_core"
DEFS = DATA / "exile/multiblocks"
JAVA = CORE / "java/com/cybersicilian/exile_core/multiblock/form"
FIT = json.loads((HERE / "working_parts.json").read_text())
LEVELS = (1, 5, 10, 15, 22, 30, 38, 46, 55, 65, 75)
# The side shows what the part does. The end grain, lid and sole identify its construction.
TOPS = {
    "hearth": ("timber_frame", "plank_deck"),
    "mill": ("riveted_copper_panel", "oak_frame_with_iron_strap"),
    "foundry": ("bolted_flange", "steel_plate"),
    "star": ("gilt_corner", "dark_ceramic"),
}


def station(act):
    return "crafting_stump" if act == 0 else "workbench" if act < 5 else "engineering_bench"


def skill(act):
    return "construction" if act <= 2 else "engineering"


def era(act):
    return "hearth" if act <= 2 else "mill" if act <= 5 else "foundry" if act <= 7 else "star"


def identifier(name):
    return "exile_core:" + name


def recipe_path(act, part):
    return f"working_part/{station(act)}/{part}"


# Offer the solid block first in recipe viewers. Finished pieces remain valid.
STOCK = {items[0]: items for items in json.loads((HERE / "frame_stock_roles.json").read_text()).values()}


def part_recipe(row):
    def cell(value):
        if value in STOCK:
            return [{"item": item} for item in STOCK[value]]
        return {"tag": value[1:]} if value.startswith("#") else {"item": value}
    pattern = engineering.joinery(row["id"], row["pattern"], row["key"])
    return {
        "type": engineering.serializer(pattern),
        "category": "building",
        "pattern": pattern,
        "key": {k: cell(v) for k, v in row["key"].items()},
        "result": {"id": identifier(row["id"]), "count": 1},
    }


def banded_case():
    """A flush 14-pixel stamp between two one-pixel bands of the ingredient.

    FrameMaterials samples the first culled quad on a side for structural stock.
    Keep the base first so that a timber rail or a steel housing takes the grain,
    never a row of tiny printed dials. The face itself stays on the working panel.
    """
    def face(side, tile):
        return {"texture": "#" + tile, "cullface": side}

    def band(low, high, tile):
        faces = {s: face(s, tile) for s in ("north", "south", "east", "west")}
        if low == 0:
            faces["down"] = face("down", "bottom")
        return {"from": [0, low, 0], "to": [16, high, 16], "faces": faces}

    def lid(x, z, end_x, end_z, tile="top"):
        # Map the original 16px grid, including the stamp. Disjoint quads avoid z-fighting.
        return {"from": [x, 15, z], "to": [end_x, 16, end_z], "faces": {"up": face("up", tile)}}

    return {"parent": "minecraft:block/block", "textures": {"particle": "#casing"},
            "elements": [band(0, 1, "casing"), band(1, 15, "side"), band(15, 16, "casing"),
                         lid(0, 0, 16, 2), lid(0, 14, 16, 16), lid(0, 2, 2, 14), lid(14, 2, 16, 14),
                         lid(2, 2, 14, 14, "side")]}


def block_model(row, age):
    base = f"exile_core:formed/{age}/"
    top, bottom = TOPS[age]
    if "face" in row and row["face"] == "riddle_mesh" and row["id"] != row["face"]:
        # Metal rims and a real lattice on the lid distinguish the two grades in hand and in a plan.
        step = 3 if row["act"] == 1 else 2
        elements = banded_case()["elements"]
        for i in range(2, 15, step):
            for axis in (0, 2):
                low, high = [1, 16, 1], [15, 16.4, 15]
                low[axis], high[axis] = i, i + .65
                elements.append({"from": low, "to": high, "faces": {
                    side: {"texture": "#casing"} for side in ("up", "west", "east", "north", "south")}})
        return {"parent": "minecraft:block/block", "elements": elements,
                "textures": {"particle": "#casing", "top": base + top, "bottom": base + bottom,
                             "side": base + row["face"], "casing": row["casing"]}}
    return {"parent": identifier("block/working_part"),
            "textures": {"top": base + top, "bottom": base + bottom,
                         "side": base + row.get("face", row["id"]), "casing": row["casing"]}}


def drops(block):
    return {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": block}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}],
        "random_sequence": "exile_core:blocks/" + block.split(":")[1],
    }


def records():
    for machine, row in FIT.items():
        name = row.get("plan", machine)
        frame = json.loads((DEFS / (name + ".json")).read_text())
        if frame["form"].get("group", name) != machine:
            raise ValueError(f"{name} no longer builds {machine}")
        socket = frame["controller"]
        expected = [identifier(option["id"]) for option in [row, *row.get("variants", [])]]
        if frame["keys"][socket] != (expected if len(expected) > 1 else expected[0]):
            raise ValueError(f"{machine}: expected {row['id']} in {socket}")
        count = "".join(r for layer in frame["layers"] for r in layer).count(socket)
        if count != 1 or socket in frame["form"].get("keep", []):
            raise ValueError(f"{machine}: the working part must occupy one formed cell")
        yield machine, row, frame["act"] if "act" in frame else frame["upgrades"]["act"]
        for variant in row.get("variants", []):
            yield machine, variant, variant["act"]


def resources():
    yield ASSETS / "models/block/working_part.json", banded_case()
    names = set()
    rules, mining = defaultdict(list), defaultdict(list)
    for machine, row, act in records():
        part = row["id"]
        if part in names:
            raise ValueError(f"duplicate part {part}")
        names.add(part)
        block, model = identifier(part), identifier("block/" + part)
        rid = recipe_path(act, part)
        rules[act].append(identifier(rid))
        mining["axe" if era(act) == "hearth" else "pickaxe"].append(block)
        yield DATA / f"recipe/{rid}.json", part_recipe(row)
        yield ASSETS / f"blockstates/{part}.json", {"variants": {"": {"model": model}}}
        yield ASSETS / f"models/item/{part}.json", {"parent": model}
        yield ASSETS / f"models/block/{part}.json", block_model(row, era(act))
        yield DATA / f"loot_table/blocks/{part}.json", drops(block)
    manifest = (JAVA / "WorkingParts.java").read_text().split("NAMES = List.of(", 1)[1].split(");", 1)[0]
    variants = {v["id"] for row in FIT.values() for v in row.get("variants", [])}
    if variants:
        mesh = (JAVA.parents[1] / "dressing/SifterMesh.java").read_text()
        if not all(f'"{name}"' in mesh for name in variants):
            raise ValueError("Missing mesh registration")
    names -= variants
    if Counter(re.findall(r'"(\w+)"', manifest)) != Counter(names):
        raise ValueError("registry entries and working part ids differ")
    names.update(variants)
    yield DATA / "tags/item/frame_parts.json", {"values": sorted(map(identifier, names))}
    for tool, entries in mining.items():
        yield DATA / f"tags/block/frame_parts/{tool}.json", {"values": sorted(entries)}
    for act, recipes in sorted(rules.items()):
        yield DATA / f"exile/recipe_skills/working_parts/act_{act}.json", {
            "skill": skill(act), "level": LEVELS[act], "recipes": sorted(recipes)}


def ledger_rows():
    for machine, row, act in records():
        bench = engineering.station(row["id"], station(act))
        yield dict(mod="exile_core", item=identifier(row["id"]), name=row["name"], kind="block", act=act,
                   gate=f'{skill(act).title()} {LEVELS[act]} at the {bench.replace("_", " ")}',
                   station="exile:" + bench, skill=skill(act), level=LEVELS[act], change="recipe",
                   mechanism="datapack", notes=f'Build the {row.get("machine_name", machine.replace("_", " "))}. {row["role"]}')


def ledger_text():
    sys.path.insert(0, str(ROOT / "tools/progression"))
    from ledger_rows import render
    fields = "mod item name kind act gate station skill level change mechanism replaced_by notes"
    return render(fields.split(), ledger_rows(), eol="\n")


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--check", action="store_true")
    check = cli.parse_args().check
    outputs = dict(resources())
    outputs[ROOT / 'docs/progression/ledger/working-parts.csv'] = ledger_text()
    stale = []
    for path, value in outputs.items():
        data = value if isinstance(value, str) else json.dumps(value, ensure_ascii=False, indent=2) + "\n"
        if path.is_file() and path.read_text() == data:
            continue
        if check:
            stale.append(str(path.relative_to(ROOT)))
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(data)
    if stale:
        raise SystemExit("Stale parts:\n" + "\n".join(stale))
    print(f"{len(FIT)} fitted machines, {len(outputs)} resources")


if __name__ == "__main__":
    main()
