"""Exile Core tables for the Let's Do family: foods, furniture and farming XP (called by gen_letsdo.py).

Sensible defaults by kind (rule 10, don't block on balance); a family audit may tune any row by hand afterwards.
Rows are written only for ids no other table file already lists, so the looks pass and hand-tuned rows stay.
Food rows by kind are only a seed: gen_letsdo.py then reads each dish from its recipe (food/refine_foods.py, #747).
"""
import glob, json, os

SKIP_FOOD_NS = {"vinery", "kaleidoscope_cookery", "crabbersdelight"}  # owned elsewhere
DRINK = ("beer", "whiskey", "brew", "tea", "coffee", "cocktail", "juice", "milk", "wine", "infusion")
MEAT = ("beef", "pork", "chicken", "lamb", "mutton", "bacon", "ham", "sausage", "venison", "bison", "turkey",
        "cassowary", "meat", "rabbit")
FISH = ("cod", "salmon", "fish", "mussel", "puffer", "tropical")
BREAD = ("bread", "bun", "baguette", "dough", "cake", "cupcake", "pie", "pancake", "pretzel", "gingerbread", "tart",
         "cookie", "croissant", "waffle", "toast", "pasta", "noodle")
FRUIT = ("strawberry", "apple", "berry", "lettuce", "salad", "coconut", "melon", "jam", "hazelnut", "truffle", "corn",
         "tomato", "onion", "carrot", "potato", "beetroot", "rice", "oat", "barley")


def known(core, sub):
    ids = set()
    for f in glob.glob(os.path.join(core, sub, "*.json")):
        try:
            ids.update(k for k in json.load(open(f, encoding="utf-8")) if ":" in k)
        except Exception:
            pass
    return ids


def food_row(iid, name, cooked, raw):
    n = (iid + " " + name).lower()
    if iid.startswith("beachparty:") and iid.endswith("_cocktail"):
        return dict(calories=150, carbs=6, protein=0, fat=0, vitamins=3, tier="cooked", group="preserved",
                    variety="palm_cocktail")
    if any(w in n for w in DRINK):
        return dict(calories=150, carbs=6, protein=0, fat=0, vitamins=3, tier="cooked", group="preserved")
    if raw:
        if any(w in n for w in MEAT):
            return dict(calories=150, carbs=0, protein=5, fat=3, vitamins=0, tier="raw", group="raw_meat", poison=0.15)
        if any(w in n for w in FISH):
            return dict(calories=100, carbs=0, protein=4, fat=1, vitamins=1, tier="raw", group="raw_fish", poison=0.1)
        return dict(calories=60, carbs=3, protein=0, fat=0, vitamins=6, tier="raw", group="fruit")
    tier = "complex" if cooked == "complex" else "cooked"
    if any(w in n for w in BREAD):
        return dict(calories=300, carbs=10, protein=2, fat=2, vitamins=1, tier=tier, group="bread")
    if any(w in n for w in MEAT + FISH):
        return dict(calories=450, carbs=3, protein=10, fat=5, vitamins=3, tier=tier, group="cooked")
    return dict(calories=350, carbs=8, protein=3, fat=2, vitamins=8, tier=tier, group="cooked")


def write(jars, calls, hidden, makers, recipes, written, core, furn, furniture_ns, cook_types, jdump, ids_of):
    have_food, have_furn = known(core, "foods"), known(core, "furniture")
    for ns, d in sorted(jars.items()):
        if ns in SKIP_FOOD_NS:
            continue
        names = ids_of(ns, d)
        edible = set()
        for t, vals in d.get("tags", {}).items():
            if t.startswith("c:item/foods") or t == "c:item/vegetables":
                edible.update(v for v in vals if isinstance(v, str) and v.startswith(ns + ":"))
        foods, furniture, xp = {}, {}, {}
        for iid, name in sorted(names.items()):
            if iid in hidden:
                continue
            ms = [recipes[m][1].get("type", "") for m in makers.get(iid, [])]
            cooked = "complex" if any("assembly" in t or "wok" in t for t in ms) else (
                "cooked" if any(any(c in t for c in cook_types) for t in ms) else "")
            p = iid.split(":")[1]
            if iid not in have_food and (iid in edible or (cooked and calls.get(iid, {}).get("skill") == "cooking"
                                                           and iid not in d.get("blocks", []))):
                foods[iid] = food_row(iid, name, cooked, raw=not cooked)
            if ns in furniture_ns and iid in d.get("blocks", []) and iid not in have_furn:
                for key, cat, val, room in furn:
                    if key in p:
                        act = calls.get(iid, {}).get("act_final", calls.get(iid, {}).get("act", 0))
                        furniture[iid] = {"category": cat, "value": val, "room": room,
                                          "act": act if isinstance(act, int) else 0}
                        break
            if iid in d.get("blocks", []) and (p.endswith("_crop") or p.startswith("wild_") or p.endswith("_bush")):
                xp[iid] = {"xp": 2 if p.startswith("wild_") else 3, "calories": 1 if p.startswith("wild_") else 2}
        if foods:
            jdump(os.path.join(core, "foods", ns + ".json"), foods, written)
        if furniture:
            jdump(os.path.join(core, "furniture", ns + ".json"), furniture, written)
        if xp:
            jdump(os.path.join(core, "skill_xp", ns + ".json"), {"skill": "farming", "entries": xp}, written)
