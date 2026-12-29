#!/usr/bin/env python3
"""Generate tool and mill recipes for interchangeable workshop stock.

One item per material and form. Ordinary recipes can accept tagged stock from
old saves. Producers name one concrete item so stacks stay interchangeable
even for serializers that don't use Almost Unified's output selection.
"""
import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = Path("datapacks/exile-progression/data")
STOCK = DATA / "exile_core/recipe/stock"
TOOLS = "exile_core:tools/"
METAL_RODS = "exile_core:metal_stock/rods"
SCREWS = "satiscraftory:screws"
PEG = "exile_core:wooden_peg"

# Keep identities shared with the pack's existing rolling and casting recipes.
CORE = ("bronze", "cast_iron", "lead", "silver", "steel", "tin", "zinc")
ADDITIONS = ("brass", "copper", "electrum", "gold", "iron")
RODS = {
    **{m: f"createaddition:{m}_rod" for m in ADDITIONS},
    **{m: f"exile_core:{m}_rod" for m in CORE},
    "aluminum": "immersiveengineering:stick_aluminum",
    "netherite": "immersiveengineering:stick_netherite",
}
WIRES = {
    **{m: f"createaddition:{m}_wire" for m in ("copper", "electrum", "gold", "iron")},
    **{m: f"exile_core:{m}_wire" for m in ("brass", *CORE) if m != "steel"},
    "steel": "immersiveengineering:wire_steel",
    "aluminum": "tfmg:aluminum_wire",
}


# Resolve multi-provider casting results explicitly. A tag result lets the
# casting table pick a different stack from the one produced by the mill.
# Cooling ticks are the provider's 1.21.1 values, unchanged for both moulds.
PLATES = {
    **{m: f"chemlib:{m}_plate" for m in ("aluminum", "lead", "nickel", "platinum", "silver",
                                                        "titanium", "uranium", "zinc")},
    "bronze": "alloyed:bronze_sheet", "steel": "alloyed:steel_sheet",
    "copper": "create:copper_sheet", "iron": "create:iron_sheet", "gold": "create:golden_sheet",
    "electrum": "createaddition:electrum_sheet",
}
# These machine recipes are the remaining single provider for each input.
# Rewrite their outputs in place so the stock lookup and the mill always agree.
PRESSES = {
    "aluminum": "tfmg:pressing/aluminum_ingot",
    "lead": "tfmg:pressing/lead_ingot",
    "nickel": "tfmg:pressing/nickel_ingot",
    "platinum": "createpropulsion:pressing/platinum_sheet",
    "silver": "create:pressing/compat/immersiveengineering/plate_silver",
    "titanium": "rocketnautics:pressing/titanium_ingot",
    "uranium": "create:pressing/compat/immersiveengineering/plate_uranium",
    "zinc": "createcasing:pressing/zinc",
}
SAWN_WIRE = ("aluminum", "copper", "electrum", "lead")
CASTS = {
    "rod": (RODS, 45, {"iron": 43}),
    "wire": (WIRES, 45, {"aluminum": 33, "copper": 35, "electrum": 42}),
    "plate": (PLATES, 90, {"aluminum": 47, "bronze": 57, "copper": 50, "electrum": 59,
                           "gold": 57, "iron": 60, "lead": 43, "nickel": 65, "silver": 60,
                           "steel": 65, "uranium": 61, "zinc": 47}),
}


def loaded(*providers):
    return [{"type": "neoforge:mod_loaded", "modid": mod}
            for mod in sorted({p.split(":")[0] for p in providers})]


def worked(tool, stock, result, count):
    return {
        "neoforge:conditions": loaded("exile_tinkers", result),
        "type": "exile_core:tool_shapeless", "category": "misc",
        "ingredients": [stock, {"tag": TOOLS + tool}],
        "result": {"id": result, "count": count},
    }


def rolled(stock, result):
    return {
        "neoforge:conditions": loaded("createaddition", result),
        "type": "createaddition:rolling",
        "ingredients": [{"tag": stock}],
        "results": [{"id": result, "count": 2}],
    }


def recipes():
    yield "hand/pegs", worked("saws", {"item": "minecraft:stick"}, PEG, 2)
    for metal, rod in RODS.items():
        stock = f"c:ingots/{metal}"
        yield f"hand/rod/{metal}", worked("files", {"tag": stock}, rod, 1)
        if metal == "netherite":
            yield f"rolling/{metal}_rod", rolled(stock, rod)
        if metal == "aluminum":
            # The mill already rolls this ingot into Act 9 airframe sheet.
            yield "cutting/aluminum_rod", {
                "neoforge:conditions": loaded("create", rod),
                "type": "create:cutting", "processing_time": 50,
                "ingredients": [{"tag": stock}], "results": [{"id": rod, "count": 2}],
            }
    for metal, wire in WIRES.items():
        stock = f"c:plates/{metal}"
        yield f"hand/wire/{metal}", worked("wire_cutters", {"tag": stock}, wire, 1)
        if metal == "aluminum":
            yield "rolling/aluminum_wire", rolled(stock, wire)


def outputs():
    for path, recipe in recipes():
        yield STOCK / (path + ".json"), recipe
    # Replace the generated one-rod grid recipe at its own ID. Existing
    # advancements, the recipe book and the Ledger can still link to it.
    yield DATA / "satiscraftory/recipe/screws.json", worked("files", {"tag": METAL_RODS}, SCREWS, 2)
    for form, (items, amount, times) in CASTS.items():
        for metal, ticks in times.items():
            for mould, use in (("gold", "multi_use"), ("sand", "single_use")):
                path = DATA / f"tconstruct/recipe/smeltery/casting/metal/{metal}/{form}_{mould}_cast.json"
                yield path, {
                    "type": "tconstruct:casting_table",
                    "neoforge:conditions": [{"type": "mantle:tag_filled", "tag": f"c:{form}s/{metal}"},
                                            *loaded(items[metal])],
                    "cast": {"tag": f"tconstruct:casts/{use}/{form}"},
                    **({"cast_consumed": True} if mould == "sand" else {}),
                    "cooling_time": ticks,
                    "fluid": {"tag": f"c:molten_{metal}", "amount": amount},
                    "result": items[metal],
                }
    for metal, rid in PRESSES.items():
        mod, name = rid.split(":")
        provider = "immersiveengineering" if mod == "create" else mod
        yield DATA / mod / "recipe" / (name + ".json"), {
            "neoforge:conditions": loaded("create", provider, PLATES[metal]),
            "type": "create:pressing", "ingredients": [{"tag": f"c:ingots/{metal}"}],
            "results": [{"id": PLATES[metal]}],
        }
    for metal in SAWN_WIRE:
        yield DATA / f"create/recipe/cutting/compat/immersiveengineering/wire_{metal}.json", {
            "neoforge:conditions": loaded("create", "immersiveengineering", WIRES[metal]),
            "type": "create:cutting", "processing_time": 50,
            "ingredients": [{"tag": f"c:plates/{metal}"}],
            "results": [{"id": WIRES[metal], "count": 2}],
        }
    # This late-game blend has a gated recipe. Keep that process and use
    # the same sheet that comes out of a plastic storage block.
    yield DATA / "cyberspace/recipe/polymer_recipe.json", {
        "neoforge:conditions": loaded("cyberspace", "oritech"),
        "type": "minecraft:smelting", "category": "misc", "experience": 1, "cookingtime": 200,
        "ingredient": {"item": "cyberspace:polymer_blend"}, "result": {"id": "oritech:plastic_sheet"},
    }
    # The vise, the file and the saw share precisely the same feedstock. Leave
    # TFMG rebar out of the steel rod tag. A decorative bar isn't a thread blank.
    yield Path("mods/exile-core/src/main/resources/data/exile_core/tags/item/metal_stock/rods.json"), {
        "replace": False,
        "values": [{"id": f"#c:rods/{metal}", "required": False} for metal in sorted(RODS)],
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    files = {ROOT / p: json.dumps(data, indent=2) + "\n" for p, data in outputs()}
    changed = [p for p, body in files.items() if not p.exists() or p.read_text() != body]
    extra = set((ROOT / STOCK).rglob("*.json")) - files.keys()
    for p in sorted(extra):
        print("Unmanaged recipe in stock directory", p.relative_to(ROOT))
    for p in changed:
        if args.check:
            print("Stale", p.relative_to(ROOT))
        else:
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(files[p])
    print(f"{len(files) - 1} stock and casting recipes and one rod tag, {len(changed)} changes")
    return int(bool(extra or (args.check and changed)))


if __name__ == "__main__":
    raise SystemExit(main())
