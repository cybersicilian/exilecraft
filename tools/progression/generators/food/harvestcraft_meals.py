"""Give servings the nutrients of their ingredients and share credit across flavour variants."""
from pathlib import Path
from dish_stats import Kitchen, NUTRIENTS, effect_for, load_rows, row
import world

# Only families that repeat one preparation with a different main flavour.
# Keep preservation, baking, mixing and assembling a sandwich separate.
FAMILIES = {
    "jellysandwich": "jelly_sandwich", "jellytoast": "jelly_toast", "jelly": "fruit_jelly",
    "juice": "juice", "smoothie": "smoothie", "yogurt": "yogurt", "popsicle": "popsicle",
    "cobbler": "cobbler", "icecream": "ice_cream", "milkshake": "milkshake",
    "cookie": "cookie", "donut": "donut", "soda": "soda", "cheesecake": "cheesecake",
}
# Prepare a filling before baking the cobbler. A pie uses the unprocessed fruit.
FILLINGS = {"blackberry": "twilightdelight:blackberry_jelly", "peach": "fruitsdelight:peach_jam"}
COOKED = {
    "boiledegg": (160, 1, 7, 5, 2), "fries": (260, 11, 2, 6, 1),
    "sunflowerseeds": (100, 2, 3, 6, 1), "raisins": (140, 8, 1, 0, 2),
    "mayonaise": (120, 1, 1, 6, 0), "ketchup": (60, 3, 0, 0, 1),
    "mustard": (50, 1, 1, 1, 1), "misopaste": (120, 4, 4, 1, 1),
    "silkentofu": (160, 2, 7, 3, 1), "edibleroot": (90, 5, 1, 0, 3),
    "vanilla": (30, 1, 0, 0, 1),
}


def family(stem):
    if stem.endswith("pie") and not stem.endswith(("meatpie", "potpie", "fishpie", "shepherdspie")):
        return "fruit_pie"
    if stem.startswith("grilled") and stem.endswith("skewer"):
        return "grilled_skewer"
    return next((group for suffix, group in FAMILIES.items() if stem.endswith(suffix)), None)


def balance(index, folder, ingredients, meals):
    """Read the effective pack recipes. Never infer a complex technique from a dish's name alone."""
    w = world.load(index)
    other = load_rows(sorted(p for p in Path(folder).glob("*.json") if not p.stem.startswith("pamhc2")))
    foods = {**other, **ingredients}
    parts = {i for i, r in foods.items() if r.get("intermediate") or r["tier"] == "complex"}
    import check_foods
    spec = check_foods.load_intermediates()
    parts.update(spec["items"])
    tags = set(spec["tags"])
    kitchen = Kitchen(w, foods)
    # A second, simpler route must not pay for a technique it skips.
    prepared = {}
    for rid, recipe in sorted(w.recipes.items()):
        if rid in w.disabled or not w.possible(recipe):
            continue
        results = {i for i, count in Kitchen._results(recipe) if i in meals}
        if results:
            _, inputs = world.recipe_io(recipe, w)
            uses_part = any((label.startswith("#") and label[1:] in tags) or ids & parts for label, ids in inputs)
            for item in results:
                prepared[item] = prepared.get(item, True) and uses_part
    for item, meal in sorted(meals.items()):
        stem = item.split(":")[1].removesuffix("item")
        if group := family(stem):
            meal["variety"] = group
        if stem in COOKED:
            meal.clear()
            meal.update(row(*COOKED[stem], "cooked", "cooked"))
            if stem in {"mayonaise", "mustard", "ketchup", "misopaste", "silkentofu", "vanilla"}:
                meal["intermediate"] = True
            continue
        if stem.startswith(("cookedground", "cookedtof")):
            meal.clear()
            plant = stem.startswith("cookedtof")
            meal.update(row(220 if plant else 300, 3 if plant else 0, 8 if plant else 12,
                            4 if plant else 6, 1, "campfire", "cooked", intermediate=True))
            meal["variety"] = "fried_tofu" if plant else "cooked_mince"
            continue
        if stem in {f + "cobbler" for f in FILLINGS}:
            meal.update(row(680, 24, 4, 5, 9, "complex", "bread", table_effect="green_thumb"))
            continue
        if meal["tier"] != "complex":
            continue
        estimate = kitchen.estimate(item, required=False)
        if estimate:
            for k in ("calories", *NUTRIENTS):
                meal[k] = estimate[k]
        if prepared.get(item) and estimate:
            meal["table_effect"] = effect_for(item)
        else:
            meal.pop("table_effect", None)
            meal["tier"] = "cooked"
            if not estimate:
                meal.update(row(300, 8, 5, 3, 3, "cooked", "cooked"))
        if stem.endswith("popsicle"):
            meal.update(row(110, 6, 0, 0, 3, "cooked", "fruit"))
            meal.pop("table_effect", None)

