"""Nutrition units for whole foods. Counts are per whole item, never stack size.

The table also contains individual servings. Only reviewed whole items get a divisor.
The indexed check verifies board/grid conversions. Placed and durability uses need
their corresponding block or item implementations checked when updating those mods.
"""

# One whole -> (piece, count). An optional cut of an edible single meal (e.g. Smeak)
# never relaxes the scale of the meal eaten directly.
CUTS = {
    "brewinandchewin:pizza": ("brewinandchewin:pizza_slice", 4),
    "brewinandchewin:quiche": ("brewinandchewin:quiche_slice", 4),
    "brewinandchewin:scarlet_cheese_wheel": ("brewinandchewin:scarlet_cheese_wedge", 4),
    "culturaldelights:butterscotch_cinnamon_pie": ("culturaldelights:butterscotch_cinnamon_pie_slice", 4),
    "culturaldelights:rustic_loaf": ("culturaldelights:rustic_loaf_slice", 4),
    "expandeddelight:cheese_wheel": ("expandeddelight:cheese_slice", 4),
    "expandeddelight:cranberry_cobbler": ("expandeddelight:cranberry_cobbler_slice", 4),
    "expandeddelight:goat_cheese_wheel": ("expandeddelight:goat_cheese_slice", 4),
    "expandeddelight:honeyed_goat_cheese_tart": ("expandeddelight:honeyed_goat_cheese_tart_slice", 4),
    "farmersdelight:apple_pie": ("farmersdelight:apple_pie_slice", 4),
    "farmersdelight:chocolate_pie": ("farmersdelight:chocolate_pie_slice", 4),
    "farmersdelight:sweet_berry_cheesecake": ("farmersdelight:sweet_berry_cheesecake_slice", 4),
    "garnished:anniversary_cake": ("garnished:anniversary_cake_slice", 8),
    "garnished:brownie_walnuts": ("garnished:brownie_walnuts_piece", 4),
    "garnished:pecan_pie": ("garnished:pecan_pie_slice", 4),
    "oceansdelight:elder_guardian_slab": ("oceansdelight:elder_guardian_slice", 9),
    "rusticdelight:cherry_blossom_cheesecake": ("rusticdelight:cherry_blossom_cheesecake_slice", 4),
    "rusticdelight:cherry_blossom_pancakes": ("rusticdelight:cherry_blossom_pancake", 6),
    "rusticdelight:chocolate_pancakes": ("rusticdelight:chocolate_pancake", 6),
    "rusticdelight:honey_pancakes": ("rusticdelight:honey_pancake", 6),
    "rusticdelight:pancakes": ("rusticdelight:pancake", 6),
    "rusticdelight:pumpkin_pancakes": ("rusticdelight:pumpkin_pancake", 6),
    "rusticdelight:syrup_cheesecake": ("rusticdelight:syrup_cheesecake_slice", 4),
    "rusticdelight:vegetable_pancakes": ("rusticdelight:vegetable_pancake", 6),
    "trailandtales_delight:cherry_cake": ("trailandtales_delight:cherry_cake_slice", 4),
    "trailandtales_delight:cherry_cheese_pie": ("trailandtales_delight:cherry_cheese_pie_slice", 4),
    "trailandtales_delight:crystal_crabapple_pie": ("trailandtales_delight:crystal_crabapple_pie_slice", 4),
    "trailandtales_delight:lantern_fruit_cheesecake": ("trailandtales_delight:lantern_fruit_cheesecake_slice", 4),
    "twilightdelight:aurora_pie": ("twilightdelight:aurora_pie_slice", 4),
    "twilightdelight:cooked_naga_meat": ("twilightdelight:cooked_naga_piece", 2),
    "twilightdelight:torchberry_cake": ("twilightdelight:torchberry_cake_slice", 7),
    "twilightdelight:torchberry_pie": ("twilightdelight:torchberry_pie_slice", 4),
    "twilightdelight:twilight_cake": ("twilightdelight:twilight_cake_slice", 7),
}

# Farmer's Delight FeastBlock and its subclasses give four servings. The fondue
# cauldron counts down from three to one and then returns a cauldron and a bone.
FEASTS = {
    "brewinandchewin:fiery_fondue_pot": ("brewinandchewin:fiery_fondue", 3),
    "culturaldelights:eggplant_parmesan_block": ("culturaldelights:eggplant_parmesan", 4),
    "oceansdelight:guardian_soup": ("oceansdelight:bowl_of_guardian_soup", 4),
    **{"farmersdelight:" + dish + "_block": ("farmersdelight:" + dish, 4) for dish in (
        "gleaming_salad", "honey_glazed_ham", "roast_chicken", "shepherds_pie", "stuffed_pumpkin")},
}

# Mixed platters have different rolls in different slots. The unripe wheel ages
# before cutting. For bitten blocks use the shortest direct route through the food.
PLACED = {
    "brewinandchewin:unripe_scarlet_cheese_wheel": 4,
    "culturaldelights:exotic_roll_medley": 8,
    "farmersdelight:rice_roll_medley_block": 8,
    "rusticdelight:rice_roll_royale": 8,
    "alexscaves:cooked_dinosaur_chop": 4,
    "alexscaves:dinosaur_chop": 4,
    "createaddition:honey_cake": 7,
    "minecraft:cake": 7,
    "hybrid_birds:cooked_turducken": 10,
}
DURABILITY = {"create_confectionery:full_" + flavor + "chocolate_bar": 16
              for flavor in ("", "black_", "white_", "ruby_")}


def portions(item):
    if item in CUTS or item in FEASTS:
        return (CUTS.get(item) or FEASTS[item])[1]
    return PLACED.get(item, DURABILITY.get(item, 1))


def split_counts(world):
    """Read only one-input, guaranteed food splits. Discard containers and chance drops."""
    seen = {i: set() for i in CUTS}
    for rid, recipe in world.recipes.items():
        if rid in world.disabled or not world.possible(recipe):
            continue
        inputs = recipe.get("ingredients")
        if not isinstance(inputs, list) or len(inputs) != 1 or not isinstance(inputs[0], dict):
            continue
        whole = inputs[0].get("item")
        if not isinstance(whole, str) or whole not in CUTS or inputs != [{"item": whole}]:
            continue
        result = recipe.get("result")
        if recipe.get("type") == "farmersdelight:cutting" and isinstance(result, list):
            outputs = [r.get("item") for r in result if isinstance(r, dict) and r.get("chance", 1) == 1]
        elif recipe.get("type") == "minecraft:crafting_shapeless":
            outputs = [result]
        else:
            continue
        for output in outputs:
            if isinstance(output, dict) and output.get("id") == CUTS[whole][0]:
                seen[whole].add(output.get("count", 1))
    return seen


def check(foods, nutrients, world=None):
    errors = []
    for item in DURABILITY.keys() | PLACED.keys():
        if item not in foods:
            errors.append(f"{item}: missing portioned food")
    for item, row in foods.items():
        if row.get("durability_servings", False) is not (item in DURABILITY):
            errors.append(f"{item}: check durability_servings against actual uses")
    counts = split_counts(world) if world else None
    for item, (piece, n) in (CUTS | FEASTS).items():
        # Twilight Delight ships the data for its optional Neapolitan integration even without the mod.
        optional = item == "twilightdelight:torchberry_cake" and world and "neapolitan" not in world.mods
        if counts is not None and item in CUTS and counts[item] != {n} and not (optional and not counts[item]):
            errors.append(f"{item}: expected {n} × {piece}, got {sorted(counts[item])}")
        if item not in foods or piece not in foods:
            errors.append(f"{item}: missing whole or serving {piece}")
            continue
        for key in ("calories", *nutrients):
            a, b = foods[item].get(key), foods[piece].get(key)
            if not isinstance(a, (float, int)) or not isinstance(b, (float, int)):
                continue  # The row checker reports missing or invalid fields.
            # Older sliced foods round to the nearest ten kcal and nearest whole nutrient.
            tolerance = 0 if item in FEASTS else n * (5 if key == "calories" else 0.5)
            if abs(a - n * b) > tolerance:
                errors.append(f"{item}: {key} {a} disagrees with {n} × {piece} ({b} each)")
    return errors
