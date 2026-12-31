"""Check the .10 Forge examples against the effective offline pack (#3838).

The source check cannot prove survival gathering or actual server payment.
Use test_glyph_routes.py --log separately to validate fresh server results.
"""
import argparse
import json
from pathlib import Path

import test_glyph_routes as glyphs
import world
from repo_paths import CONTENT_INDEX, REPO

# Documented alternatives. The first item in each row has a checked recipe below.
SUPPLIES = {
    "thread": ("botania:mana_string", "irons_spellbooks:magic_cloth"),
    "amber": ("ars_nouveau:fire_essence", "complicated_bees:beeswax", "exile_frontier:amberwax"),
    "rain": ("botania:mana_pearl", "ars_nouveau:water_essence"),
    "blood": ("exile_core:congealed_blood", "botania:redstone_root"),
}
# Each line checks a recipe ID, product, input and machine cost. The altar is Act 5.
ROUTES = (
    ("botania:mana_infusion/mana_string", "thread", "minecraft:string", 1250),
    ("ars_nouveau:mana_infusion/fire_essence", "amber", "#c:gems/source", 20000),
    ("botania:mana_infusion/mana_pearl", "rain", "minecraft:ender_pearl", 6000),
    ("exile_core:roles/congealed_blood", "blood", "#c:dusts/salt", 500),
)
BENCH = {"botania:mana_pool": 3, "neovitae:ara_vitae": 5}
FIRST = {"projectile": 10, "harm": 15, "touch": 5, "light": 25}


def available(pack, item, act):
    row = pack.last.get(item, {})
    return (item in pack.items and item not in pack.cut and row.get("change") not in {"hide", "merge", "cut"}
            and row.get("act", "").isdigit() and int(row["act"]) <= act)


def check_first_recipe(pack, key, target, act):
    """A dye or clearing recipe that consumes its own output cannot supply a first one."""
    recipe = pack.recipes.get(key, {})
    outputs, inputs = world.recipe_io(recipe, pack)
    if (not recipe or key in pack.disabled or not pack.enabled(recipe) or outputs != [target]
            or not available(pack, target, act) or not inputs):
        return [f"{key}: missing initial recipe for {target} by Act {act}"]
    return [f"{key}: cannot supply {label} by Act {act}" for label, ids in inputs
            if not any(available(pack, item, act) for item in ids if item != target)]


def check_supplies(pack):
    errors = []
    for role, choices in SUPPLIES.items():
        members = pack.resolve(world.tag_key("exile_core:spellforge/" + role))
        for item in choices:
            act = 5 if item == "exile_core:congealed_blood" else 3
            if item not in members or not available(pack, item, act):
                errors.append(f"{role}: guide lists unavailable {item} for Act {act}")

    for key, role, ingredient, cost in ROUTES:
        target = SUPPLIES[role][0]
        recipe = pack.recipes.get(key, {})
        act = 5 if role == "blood" else 3
        kind = "neovitae:ara_vitae_recipe" if role == "blood" else "botania:mana_infusion"
        if (not recipe or key in pack.disabled or not pack.enabled(recipe) or recipe.get("type") != kind
                or not available(pack, target, act)):
            errors.append(f"{key}: missing or unavailable in Act {act}")
            continue
        outputs, inputs = world.recipe_io(recipe, pack)
        if (outputs != [target] or len(inputs) != 1 or inputs[0][0] != ingredient
                or not any(available(pack, i, act) for i in inputs[0][1] if i != target)):
            errors.append(f"{key}: check product and Act {act} input {ingredient}")
        if role == "blood":
            if (recipe.get("bloodNeeded"), recipe.get("minTier"), recipe.get("output", {}).get("count")) != (cost, 1, 2):
                errors.append(f"{key}: expected two from {cost} LP at tier one")
        else:
            block = recipe.get("catalyst", {}).get("block")
            expected = "minecraft:magma_block" if role == "amber" else None
            if (recipe.get("mana") != cost or recipe.get("output", {}).get("count", 1) != 1
                    or block != expected or (block and not available(pack, block, act))):
                errors.append(f"{key}: check pool cost and catalyst")
    return errors


def check_examples(pack, routes):
    errors = []
    reference = json.loads((Path(REPO) / "tools/wiki/player/glyphs.json").read_text())
    gates = glyphs.glyphs()
    for name, price in FIRST.items():
        key = "ars_nouveau:glyph_" + name
        if gates.get(key) != (3, 1) or reference.get(key, {}).get("base_cost") != price:
            errors.append(f"{key}: first spell requires Act 3, tier I and base price {price}")
    if routes.get("ars_nouveau:glyph_light") != [["minecraft:lantern"], ["exile_core:sunwort_bloom"]]:
        errors.append("Recheck the Magelight ingredients")
    bench = Path(REPO) / "mods/exile-core/src/main/resources/data/exile_core/exile/stations/arcana_bench.json"
    recipes = json.loads(bench.read_text())["recipes"]
    for key in (glyphs.BOOKS[0], *BENCH):
        if key not in recipes:
            errors.append(f"{key}: missing from the Arcana Bench")
    for key, act in BENCH.items():
        errors.extend(check_first_recipe(pack, key, key, act))
    for item in (glyphs.BOOKS[0], "ars_nouveau:scribes_table"):
        row = pack.last.get(item, {})
        gate = (row.get("act"), row.get("skill"), row.get("level"))
        if not available(pack, item, 3) or gate != ("3", "arcana", "15"):
            errors.append(f"{item}: recheck access to the first book and table")
    return errors


def check_filters(pack, routes):
    """Reject a retired input even if a different ingredient could fit its place."""
    key = "create:crafting/kinetics/filter"
    errors = check_first_recipe(pack, key, "create:filter", 3)
    recipe = pack.recipes.get(key, {})
    pattern = recipe.get("pattern", [])
    if len(pattern) != 1 or [recipe.get("key", {}).get(c, {}).get("tag") for c in pattern[0]] != [
            "c:nuggets/iron", "minecraft:wool", "c:nuggets/iron"]:
        errors.append(f"{key}: expected wool between two iron nuggets")
    filters = [k for k in routes if ":glyph_filter_" in k]
    if len(filters) != 16:
        errors.append(f"expected 16 target filters, found {len(filters)}")
    for glyph in filters:
        slots = routes[glyph]
        if (sum(slot == ["create:filter"] for slot in slots) != 1
                or any("create:attribute_filter" in slot for slot in slots)):
            errors.append(f"{glyph}: expected one Filter")
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--index", default=CONTENT_INDEX)
    parser.add_argument("--filters", action="store_true", help="print one eligible set of Filter inputs per glyph by Act")
    args = parser.parse_args()
    pack = world.load(args.index)
    errors, routes = glyphs.check(pack)
    errors.extend(check_supplies(pack))
    errors.extend(check_examples(pack, routes))
    errors.extend(check_filters(pack, routes))
    if errors:
        raise SystemExit("\n".join(errors))
    gates = glyphs.glyphs()
    filters = sorted((gates[k], k) for k in routes if ":glyph_filter_" in k)
    print(f"Offline only: {len(SUPPLIES)} supply routes, {sum(map(len, SUPPLIES.values()))} tagged options, "
          f"{len(routes)} glyphs, {sum(map(len, routes.values()))} slots, {len(filters)} filters")
    if args.filters:
        for (act, tier), key in filters:
            # A tag can expand to dozens of eggs or stone variants. Print one usable bill.
            labels = [min(slot, key=lambda item: not item.startswith("minecraft:")) for slot in routes[key]]
            print(f"Act {act} · {key} · {(3, 5, 10)[tier-1]} R · {', '.join(labels)}")


if __name__ == "__main__":
    main()
