"""Food rows from recipes: a dish's calories, nutrients, tier, group and table effect from what goes into it.

    from dish_stats import Kitchen
    k = Kitchen(world.load(index), rows)   # rows: the food table so far (id -> row), plus any overrides
    row = k.estimate("kaleidoscope_cookery:borscht")

The food table (exile_core/exile/foods/*.json, read by Core's FoodTable) wants each dish to differ the way its
ingredients do (#747): a curry and a banana bread are not one food to the body. A dish's row is the sum of its
ingredients' rows (the food table's own, or STAPLES for things that are not foods on their own: sugar, flour, oil,
egg, milk), divided by the servings the recipe makes, then changed by its technique:

    simmer (cooking pot, stockpot)  broth adds a little; a soup is warm_belly
    fry (wok)                       oil adds fat
    roast (fire, oven, smoker)      a third more of everything, as the pack's cooked meats (beef 300, cooked 400)
    steam, bake                     the heat costs some water, nothing else
    split (cutting board)           the input over the pieces
    assemble (crafting grid)        the parts as they are
    press (juicer), brew (teapot)   most of the fruit's calories, more of its vitamins

A dish a station or oven made is at least a snack (SNACK calories; BAKED for a baked thing, vanilla's cookie): eight
cookies from two wheat is the grid's economy, not the body's. The floor lifts the whole serving, so a lifted dish keeps
the make-up of its parts. Tier: raw parts split or assembled stay raw (and spoil as their quickest part does); one part over a fire is campfire; a station's work is cooked; complex
is a station dish of three or more foods, or one built on an intermediate (dough, pasta, noodles, cooked rice, a
stuffing, or any complex dish). A grid recipe for a baked thing (cookie, roll, pie, cake) is baking. Complex dishes always carry a table effect (the six in Core's TableEffects), chosen from what the dish is.
Nothing here is mod-specific: a generator passes its own STAPLES or per-id overrides where a recipe can't be read.
"""
from __future__ import annotations

import json
import re

NUTRIENTS = ("carbs", "protein", "fat", "vitamins")


def row(c, cb, p, f, v, tier="raw", group="fruit", **extra):
    return dict(calories=c, carbs=cb, protein=p, fat=f, vitamins=v, tier=tier, group=group, **extra)


# Ingredients that are not foods on their own (no food-table row), per item or #tag. Plain numbers, as the table's.
STAPLES = {
    "minecraft:egg": row(150, 0, 6, 5, 1, group="raw_meat"), "#c:eggs": row(150, 0, 6, 5, 1, group="raw_meat"),
    "minecraft:sugar": row(100, 6, 0, 0, 0, group="never"), "#c:sugars": row(100, 6, 0, 0, 0, group="never"),
    "minecraft:wheat": row(100, 5, 1, 0, 0, group="bread"), "#c:crops/wheat": row(100, 5, 1, 0, 0, group="bread"),
    "#c:flours": row(100, 5, 1, 0, 0, group="bread"), "#c:flours/wheat": row(100, 5, 1, 0, 0, group="bread"),
    "create:wheat_flour": row(100, 5, 1, 0, 0, group="bread"), "farm_and_charm:flour": row(100, 5, 1, 0, 0, group="bread"),
    "farm_and_charm:oat": row(110, 6, 2, 1, 0, group="bread"), "#c:grains/oats": row(110, 6, 2, 1, 0, group="bread"),
    "farm_and_charm:barley": row(100, 6, 1, 0, 0, group="bread"), "#c:grains/barley": row(100, 6, 1, 0, 0, group="bread"),
    "#c:dough": row(150, 6, 1, 0, 0, group="bread"), "#c:foods/dough": row(150, 6, 1, 0, 0, group="bread"),
    "farm_and_charm:dough": row(150, 6, 1, 0, 0, group="bread"), "farm_and_charm:raw_pasta": row(150, 6, 2, 0, 0, group="bread"),
    "#c:pasta": row(150, 6, 2, 0, 0, group="bread"), "farm_and_charm:yeast": row(10, 0, 1, 0, 0, group="never"),
    "minecraft:milk_bucket": row(480, 12, 12, 12, 8, group="raw_meat"), "#c:buckets/milk": row(480, 12, 12, 12, 8, group="raw_meat"),
    "#c:foods/milk": row(120, 3, 3, 3, 2, group="raw_meat"), "#c:drinks/milk": row(120, 3, 3, 3, 2, group="raw_meat"),
    "farmersdelight:rice": row(150, 8, 1, 0, 0, group="root"), "#c:crops/rice": row(150, 8, 1, 0, 0, group="root"), "#c:grain/rice": row(150, 8, 1, 0, 0, group="root"),
    "minecraft:cocoa_beans": row(60, 2, 1, 3, 0, group="preserved"), "#c:crops/cocoa": row(60, 2, 1, 3, 0, group="preserved"),
    "minecraft:brown_mushroom": row(40, 1, 2, 0, 3, group="root"), "minecraft:red_mushroom": row(40, 1, 2, 0, 3, group="root"),
    "#c:mushrooms": row(40, 1, 2, 0, 3, group="root"), "minecraft:pumpkin": row(200, 10, 1, 0, 10, group="root"),
    "minecraft:honey_bottle": row(250, 15, 0, 0, 1, group="never"), "#c:foods/honey": row(250, 15, 0, 0, 1, group="never"),
    "minecraft:bamboo": row(30, 1, 1, 0, 3, group="root"), "minecraft:kelp": row(20, 1, 0, 0, 3, group="fruit"),
    "minecraft:slime_ball": row(30, 2, 0, 0, 0, group="never"), "minecraft:ender_pearl": row(10, 0, 0, 0, 0, group="never"),
    "minecraft:crimson_fungus": row(40, 1, 2, 0, 2, group="root"), "minecraft:warped_fungus": row(40, 1, 2, 0, 2, group="root"),
    "minecraft:blaze_powder": row(0, 0, 0, 0, 0, group="never"), "minecraft:prismarine_crystals": row(0, 0, 0, 0, 0, group="never"),
    "minecraft:nether_wart": row(20, 1, 0, 0, 1, group="root"), "minecraft:cactus": row(30, 2, 0, 0, 3, group="fruit"),
    "minecraft:dandelion": row(5, 0, 0, 0, 1), "minecraft:torchflower": row(5, 0, 0, 0, 1),
    "minecraft:bone": row(100, 0, 5, 5, 0, group="never"),  # what a bone gives a broth: marrow and gelatin
}
# Ingredients that make a dish complex: it is built on something a kitchen made first.
INTERMEDIATE = re.compile(r"dough|pasta|noodle|cooked_rice|crust|stuff|batter|wrapper|bun\b|tortilla")

# Recipe type (the part after the colon) -> technique.
TECHNIQUE = {
    "cooking": "simmer", "stockpot": "simmer", "flex_stockpot": "simmer", "pot": "fry", "flex_pot": "fry",
    "steamer": "steam", "baking": "bake", "smelting": "roast", "smoking": "roast", "campfire_cooking": "roast",
    "cutting": "split", "crafting_shaped": "assemble", "crafting_shapeless": "assemble", "juicing": "press",
    "teapot": "brew", "stove": "bake", "baking_mat": "assemble", "crafting_bowl": "assemble", "mincer": "split",
    "drying": "roast", "ritual": "assemble", "mixing": "assemble", "compacting": "assemble", "filling": "assemble", "deploying": "assemble",
    "kettle_brewing": "brew", "alchemist_cooking": "simmer",
}
SNACK, BAKED = 100, 200
NOT_EATEN = re.compile(r"^minecraft:(?:stick|bowl)$|^#c:rods|_seeds?$")  # carriers and reagents a recipe holds
SPOILS_FIRST = ["raw_fish", "raw_meat", "fruit", "cooked", "bread", "root", "preserved", "never"]  # Spoilage.FoodGroup
PREFER = ["simmer", "fry", "steam", "bake", "roast", "press", "brew", "assemble", "split"]

EFFECT_WORDS = [  # first match wins: what the dish is says what it does for the diner
    ("taut_line", r"fish|salmon|cod|sashimi|seafood|squid|shrimp|crab|eel|prawn|clam|sushi|stargazy|tuna"),
    ("warm_belly", r"soup|stew|congee|broth|chowder|hot_?pot|curry|porridge|bisque|casserole|chili"),
    ("keen_nose", r"mushroom|fungus|truffle|cheese|cheesy|offal|blood"),
    ("steady_hands", r"dough|dumpling|noodle|pasta|bun|baozi|mantou|zongzi|rice|pie|tart|roll|cake|samsa|bread"),
    ("sure_foot", r"beef|pork|lamb|mutton|chicken|rabbit|steak|chop|rib|meat|roast|burger|ham"),
    ("green_thumb", r""),
]
# A dish's verb by its cuisine (#2191): every complex dish of these kitchens does its kitchen's one thing for the diner,
# whatever it is called (a cave miner's meal shrugs off a cave-in, a sailor's stew keeps you on your feet in the surf).
# Kitchens not named here keep the dish words above. TableEffects.java holds what each verb does.
CUISINE_EFFECTS = {
    "minersdelight": "stone_brow", "alexscaves": "stone_brow", "accdelight": "stone_brow",
    "goetydelight": "grave_blood",
    "oceansdelight": "sea_legs", "aquamirae": "sea_legs", "crabbersdelight": "sea_legs",
    "bakery": "bee_friend", "create_confectionery": "bee_friend", "createaddition": "bee_friend",
    "twilightdelight": "thorn_walk", "twilightforest": "thorn_walk", "fruitsdelight": "thorn_walk",
    "brewinandchewin": "strong_gut", "wok_and_bowl": "strong_gut", "ubesdelight": "strong_gut",
}
GROUP_WORDS = [("fruit", r"salad"), ("preserved", r"jam|jelly|pickle|preserve|candied|candy|jerky|dried|cured|ham_slices|ristra|strung"),
               ("bread", r"cookie|bread|bun|roll|mantou|toast|sandwich|cake|pie|tart(?!are)|cobbler|samsa|snickerdoodle|baozi|baguette|"
                          r"croissant|waffle|bagel|brioche|loaf|pretzel|muffin|scone|donut|doughnut|crepe|pancake|biscuit|"
                          r"baklava|strudel|cupcake|brownie|focaccia|ciabatta")]
RAW_MIX = re.compile(r"^raw_|dough|batter")  # mixed, not cooked: a dough or a raw stuffed dish stays raw


SCALE = 30  # the dish scale of one serving; a whole wheel or pie (something a cutting board divides) may go above


def _round(r, whole=False):
    out = dict(r)
    out["calories"] = int(round(r["calories"] / 10.0) * 10)
    for n in NUTRIENTS:
        out[n] = max(0, int(round(r[n]))) if whole else max(0, min(SCALE, int(round(r[n]))))
    return out


class Kitchen:
    """Estimates food rows from the effective recipes of a world (tools/progression/world.py)."""

    def __init__(self, world, rows, staples=None):
        self.world, self.rows = world, dict(rows)
        self.staples = {**STAPLES, **(staples or {})}
        self._by_result = {}
        for rid, r in world.recipes.items():
            if isinstance(r, dict):
                for out, count in self._results(r):
                    self._by_result.setdefault(out, []).append((rid, r, count))
        self._busy = set()
        self.whole = {ref for _, r in world.recipes.items() if isinstance(r, dict)
                      and TECHNIQUE.get(r.get("type", "").split(":")[-1]) == "split"
                      and any(n > 1 and not NOT_EATEN.search(item) for item, n in self._results(r))
                      for ref, _ in self._inputs(r)}

    @staticmethod
    def _results(r):
        for k in ("result", "results", "output", "outputs"):
            v = r.get(k)
            for e in (v if isinstance(v, list) else [v]):
                if isinstance(e, str):
                    yield e, 1
                elif isinstance(e, dict):
                    e = e.get("item") if isinstance(e.get("item"), dict) else e
                    i = e.get("id") or e.get("item")
                    if isinstance(i, str):
                        yield i, int(e.get("count", 1) or 1)

    @staticmethod
    def _inputs(r):
        """Ingredient refs (item id or #tag) with counts. Containers and tools are not eaten; a carrier is when it is
        food (Kaleidoscope's skewer dipped in syrup) and adds nothing when it is a bowl."""
        skip = {"result", "results", "output", "outputs", "container", "tool", "type", "neoforge:conditions"}
        found = []

        def walk(v, n=1):
            if isinstance(v, list):
                for x in v:
                    walk(x, n)
            elif isinstance(v, dict):
                c = int(v.get("count", n) or n) if isinstance(v.get("count"), (int, float)) else n
                if isinstance(v.get("item"), str):
                    found.append((v["item"], c))
                elif isinstance(v.get("tag"), str):
                    found.append(("#" + v["tag"].lstrip("#"), c))
                else:
                    for k, x in v.items():
                        if k not in skip:
                            walk(x, n)
        for k, v in r.items():
            if k == "key" and isinstance(v, dict):  # shaped: count each key by its uses in the pattern
                uses = "".join(r.get("pattern", []))
                for sym, ing in v.items():
                    walk(ing, max(1, uses.count(sym)))
            elif k not in skip and k != "pattern":
                walk(v)
        return found

    def _tag_members(self, tag):
        ns, _, path = tag[1:].partition(":")
        return sorted(self.world.tags.get(f"{ns}:item/{path}", ()))

    def ingredient(self, ref):
        """The row an ingredient adds, or None when it adds nothing (salt, a bowl's water, an unknown)."""
        if ref in self.staples:
            return self.staples[ref]
        if ref.startswith("#"):
            if ref in self._busy:
                return None
            self._busy.add(ref)
            try:
                rows = [x for x in (self.ingredient(m) for m in self._tag_members(ref)) if x]
            finally:
                self._busy.discard(ref)
            if not rows:
                return None
            return {**{k: sum(r[k] for r in rows) / len(rows) for k in ("calories",) + NUTRIENTS},
                    "tier": rows[0]["tier"], "group": rows[0]["group"]}
        if ref in self.rows:
            return self.rows[ref]
        return None if NOT_EATEN.search(ref) else self.estimate(ref, required=False)

    def recipe(self, item):
        """(technique, recipe id, recipe, servings) of the recipe a dish is best read from, or None."""
        best = None
        for rid, r, count in self._by_result.get(item, []):
            t = TECHNIQUE.get(r.get("type", "").split(":")[-1])
            if t and (best is None or PREFER.index(t) < PREFER.index(best[0])):
                best = (t, rid, r, count)
        return best

    def estimate(self, item, required=True):
        if item in self.rows:
            return self.rows[item]
        rec = self.recipe(item)
        if rec is None or item in self._busy:
            if required:
                raise KeyError(f"{item}: no recipe to read it from; give it an override row")
            return None
        self._busy.add(item)
        try:
            out = self._from_recipe(item, *rec)
        finally:
            self._busy.discard(item)
        if out is None:
            if required:
                raise KeyError(f"{item}: its recipe has no food in it; give it an override row")
            return None
        self.rows[item] = out
        return out

    def compose(self, item, parts):
        """A dish served on another (a rice bowl: the stir-fry over cooked rice): the parts' sum, the richest tier,
        the first part's table effect. For dishes their mod assembles in the world rather than by a recipe."""
        rows = [self.estimate(p) for p in parts]
        order = ["raw", "campfire", "cooked", "complex"]
        tier = max((r["tier"] for r in rows), key=order.index)
        out = {**{k: sum(r[k] for r in rows) for k in ("calories",) + NUTRIENTS}, "tier": tier, "group": "cooked"}
        if tier == "complex":
            out["table_effect"] = next(r["table_effect"] for r in rows if "table_effect" in r)
        self.rows[item] = _round(out, item in self.whole)
        return self.rows[item]

    def _from_recipe(self, item, tech, rid, r, servings):
        parts = [(ref, n, self.ingredient(ref)) for ref, n in self._inputs(r)]
        foods = [(ref, n, x) for ref, n, x in parts if x and x["calories"] > 0]
        total = {k: sum(x[k] * n for _, n, x in foods) for k in ("calories",) + NUTRIENTS}
        if tech == "simmer":
            total["calories"] += 40
            total["vitamins"] += 1
        elif tech == "fry":
            total["calories"] += 90
            total["fat"] += 3
        elif tech == "roast":
            total = {k: v * 4 / 3 for k, v in total.items()}
        elif tech in ("press", "brew"):
            total = {"calories": total["calories"] * 0.7, "carbs": total["carbs"] * 0.7, "protein": 0,
                     "fat": 0, "vitamins": total["vitamins"] * 1.2 + (2 if tech == "brew" else 0)}
        per = {k: v / max(1, servings) for k, v in total.items()}
        name = item.split(":", 1)[1]
        if not foods:
            return None  # nothing eaten goes in (a crate unpacked, a ritual of reagents): the recipe can't say
        if tech == "assemble" and re.search(GROUP_WORDS[2][1], name) and not re.search("sandwich|toast", name):
            tech = "bake"
        tiers = [x["tier"] for _, _, x in foods]
        intermediate = any(INTERMEDIATE.search(ref) or x["tier"] == "complex" for ref, _, x in foods)
        if tech == "assemble" and RAW_MIX.search(name):
            tier = "raw"
        elif all(t == "raw" for t in tiers) and (tech == "split" or (tech == "assemble" and len(foods) < 2)):
            tier = "raw"
        elif tech == "roast" and len(foods) <= 1:
            tier = "campfire"
        elif tech in ("simmer", "fry", "steam", "bake") and (len(foods) >= 3 or intermediate):
            tier = "complex"
        else:
            tier = "cooked"
        if tier in ("cooked", "complex") and tech not in ("press", "brew"):
            floor = BAKED if tech == "bake" else SNACK
            if 0 < per["calories"] < floor:
                per = {k: v * floor / per["calories"] for k, v in per.items()}
        main = max(foods, key=lambda f: f[2]["calories"] * f[1], default=(None, 0, row(0, 0, 0, 0, 0)))[2]
        quickest = min((x["group"] for _, _, x in foods), key=SPOILS_FIRST.index, default="fruit")
        group = "bread" if tier == "raw" and re.search("dough|batter", name) else quickest if tier == "raw" else next(
            (g for g, w in GROUP_WORDS if re.search(w, name)), "fruit" if tech in ("press", "brew") else "cooked")
        out = {**{k: per[k] for k in ("calories",) + NUTRIENTS}, "tier": tier, "group": group}
        if tier == "raw" and main.get("poison"):
            out["poison"] = main["poison"]
        if tier == "complex":
            out["table_effect"] = effect_for(item, " ".join(ref for ref, _, _ in foods))
        return _round(out, item in self.whole)


def effect_for(name, refs=""):
    """A complex dish's table effect: its kitchen's verb when the id names a kitchen in CUISINE_EFFECTS, else what it is
    called says first, then what is in it; green_thumb otherwise."""
    mod, _, name = name.rpartition(":")
    if mod in CUISINE_EFFECTS:
        return CUISINE_EFFECTS[mod]
    return next((e for e, w in EFFECT_WORDS[:-1] if re.search(w, name)), None) or next(
        e for e, w in EFFECT_WORDS if re.search(w, refs))


def load_rows(paths):
    rows = {}
    for p in paths:
        rows.update(json.load(open(p, encoding="utf-8")))
    return rows
