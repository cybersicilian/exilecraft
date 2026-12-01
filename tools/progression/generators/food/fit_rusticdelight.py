#!/usr/bin/env python3
"""Food family: Rustic Delight's ledger and food rows (#605).

    python3 tools/progression/generators/food/fit_rusticdelight.py --index DIR

The config (pack/config/rusticdelight-common.toml, DESIGN-CALLS "food and camp") already turns off coffee, cotton,
calamari, trades and potions. This writes what is left: rusticdelight's rows in docs/progression/ledger/food.csv
(other mods' rows are kept), its food table (exile_core/exile/foods/rusticdelight.json), and removals for the
crafting-grid copies of dishes the cooking pot also makes (rule 1). Reuses delights_data's row and food helpers.
Safe to re-run.

Climate band (#21, until the rainfall bands land): bell peppers grow wild only in jungles, so all three pepper
crops are hot and wet. Each crop row says so; the band moves into data when #21 gives crops one.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/food.csv is kept by hand now. A run on 30 Nov changed 8 files (107+/107- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/food.csv"), "generators/food/fit_rusticdelight.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, io, json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
import delights_data as D
from delights_data import L, dish, food

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
IDX = sys.argv[sys.argv.index("--index") + 1] if "--index" in sys.argv else _IDX
CORE = ROOT + "/mods/exile-core/src/main/resources/data/exile_core/exile/"
DP = ROOT + "/datapacks/exile-progression/data/"
LEDGER = ROOT + "/docs/progression/ledger/food.csv"
M = "rusticdelight"
IX = json.load(open(os.path.join(IDX, "rusticdelight-neoforge-1.21-1.7.1.json")))
COLOURS = ["black", "blue", "green", "orange", "pink", "purple", "red", "white", "yellow"]
# the three crops, each with its three colours (the mod's medley recipes group them the same way)
CROPS = {"bell": ("red", "yellow", "green"), "dark_bell": ("black", "blue", "purple"), "pale_bell": ("orange", "pink", "white")}
BAND = "Climate band (#21): hot and wet, wild only in jungles (Settling and Frontier rings)"
# the pot is the one way: the crafting grid's copy of the same dish is removed (rule 1)
POT_DUPLICATES = ["pancakes", "cherry_blossom_pancakes", "chocolate_pancakes", "honey_pancakes", "pumpkin_pancakes",
                  "bell_pepper_soup", "cooking/fried_egg_from_cooking_oil"]

L(M, f"{M}:*", 1, "Fallback: Act 1 kitchen, Cooking 5", station="exile:kitchen", skill="cooking", level=5, kind="block",
  notes="Fallback for every Rustic Delight id; specific rows below. Keeps its own verb: bell peppers, pancakes, cheesecakes")
for word, repl, why in (
        ("coffee", "createcafe:coffee_crop (Create Cafe owns coffee)", "enable_coffee=false: Create Cafe owns the coffee crop and drinks"),
        ("cotton", "string, paper and canvas from their own sources", "enable_cotton=false: cotton had no verb of its own"),
        ("calamari", "amcdelight:calamari", "squids_drop_calamari=false: Alex's Mobs Continued Delight owns calamari")):
    L(M, f"{M}:*{word}*", "-", "Off by config", "cut", mech="config", repl=repl, notes=why)

# ------------------------------------------------------------------ crops and peppers
for crop, cols in CROPS.items():
    pre = "" if crop == "bell" else crop.split("_")[0] + "_"
    L(M, f"{M}:wild_{pre}bell_peppers", 1, "Wild: jungles", skill="farming", level=5, kind="block",
      notes=f"Forage; cut with a dagger for peppers and seeds. {BAND}")
    L(M, f"{M}:{pre}bell_peppers", 1, "Crop: plant seeds; Farming 5", skill="farming", level=5, kind="block",
      notes=f"Grows {', '.join(cols)}. {BAND}")
    L(M, f"{M}:{pre}bell_pepper_seeds", 1, "From wild peppers on the cutting board", skill="farming", level=5)
for c in COLOURS:
    dish(f"{M}:bell_pepper_{c}", 1, "forage", "the pepper crop (or a wild patch)",
         food(40, 2, 0, 0, 6, "raw", "fruit", variety="bell_pepper"), notes=BAND)
    dish(f"{M}:bell_pepper_slice_{c}", 1, "cut", "a bell pepper", food(15, 1, 0, 0, 2, "raw", "fruit", variety="bell_pepper"))
    dish(f"{M}:roasted_bell_pepper_{c}", 1, "campfire", "a bell pepper", food(70, 3, 0, 1, 5, "campfire", "cooked", variety="bell_pepper"))
    dish(f"{M}:roasted_bell_pepper_slice_{c}", 1, "cut", "a roasted pepper", food(25, 1, 0, 0, 2, "campfire", "cooked", variety="bell_pepper"))
    dish(f"{M}:stuffed_bell_pepper_{c}", 1, "pot", "a pepper, rice and a filling (meat, fish, egg or vegetable)",
         food(350, 8, 6, 3, 6, "cooked", "cooked", variety="bell_pepper"))
    dish(f"{M}:bell_pepper_roll_{c}", 1, "craft", "cooked rice and a pepper slice", food(200, 8, 1, 0, 3, "cooked", "cooked"))
for medley, cols in (("bell_pepper_medley", "red, yellow, green"), ("dark_bell_pepper_medley", "black, blue, purple"),
                     ("pale_bell_pepper_medley", "orange, pink, white")):
    dish(f"{M}:{medley}", 1, "craft", f"three stuffed peppers ({cols}) in a bowl",
         food(1100, 24, 18, 9, 18, "complex", "cooked", table_effect="warm_belly"), notes="Placed feast")
dish(f"{M}:bell_pepper_soup", 1, "pot", "bell peppers", food(300, 8, 1, 1, 10, "cooked", "cooked"),
     change="recipe", mech="datapack", notes="Pot only: the crafting-grid copy is removed (rule 1)")
dish(f"{M}:bell_pepper_pasta", 1, "pot", "bell pepper and pasta", food(550, 22, 6, 4, 8, "cooked", "cooked"))
dish(f"{M}:rice_roll_royale", 1, "craft", "three kelp roll slices and three pepper rolls",
     food(1400, 40, 10, 4, 18, "complex", "cooked", table_effect="taut_line"), notes="Placed feast")

# ------------------------------------------------------------------ pancakes, cheesecakes, sweets
dish(f"{M}:batter", 1, "pot", "milk, egg and wheat", food(150, 8, 3, 2, 0, "raw", "bread"), notes="Intermediate for every pancake and fried dish")
dish(f"{M}:syrup", 1, "pot", "sugar and apple or beetroot", food(200, 14, 0, 0, 1, "cooked", "preserved"))
L(M, f"{M}:cooking_oil", 1, "Cooking pot: pumpkin, canola or sunflower seeds", station="exile:kitchen", skill="cooking",
  level=5, notes="Intermediate for the fried dishes; not a food")
CAKES = {  # stack: (single serving, effect, source, single food)
    "pancakes": ("syrup", "steady_hands", food(280, 14, 3, 4, 1, "complex", "bread", table_effect="steady_hands")),
    "honey_pancakes": ("honey, sugar and sweet berries", "sure_foot", food(300, 16, 3, 4, 2, "complex", "bread", table_effect="sure_foot")),
    "chocolate_pancakes": ("milk and cocoa", "keen_nose", food(320, 15, 4, 6, 1, "complex", "bread", table_effect="keen_nose")),
    "cherry_blossom_pancakes": ("milk and cherry blossom", "green_thumb", food(270, 14, 3, 4, 3, "complex", "bread", table_effect="green_thumb")),
    "pumpkin_pancakes": ("pumpkin and syrup", "warm_belly", food(290, 14, 3, 4, 5, "complex", "bread", table_effect="warm_belly")),
    "vegetable_pancakes": ("milk, greens, a vegetable and melon", "green_thumb", food(250, 10, 3, 3, 8, "complex", "bread", table_effect="green_thumb")),
}
for stack, (src, eff, one) in CAKES.items():
    whole = dict(one, calories=one["calories"] * 4, **{k: one[k] * 4 for k in ("carbs", "protein", "fat", "vitamins")})
    dup = stack in POT_DUPLICATES
    dish(f"{M}:{stack}", 1, "pot", f"batter and {src}", whole, change="recipe" if dup else "keep",
         mech="datapack" if dup else "none", notes="Placed stack of four" + ("; pot only, the crafting-grid copy is removed (rule 1)" if dup else ""))
    dish(f"{M}:{stack[:-1]}", 1, "cut", f"a stack of {stack.replace('_', ' ')}", one)
for cake, src, slice_ in (("cherry_blossom_cheesecake", "milk, pie crust, sugar and cherry blossom", food(400, 10, 4, 10, 2, "complex", "cooked", table_effect="steady_hands")),
                          ("syrup_cheesecake", "milk, pie crust, sugar and syrup", food(420, 12, 4, 10, 1, "complex", "cooked", table_effect="sure_foot"))):
    whole = dict(slice_, **{k: slice_[k] * 4 for k in ("calories", "carbs", "protein", "fat", "vitamins")})
    dish(f"{M}:{cake}", 1, "craft", src, whole, notes="Placed cake; four slices")
    dish(f"{M}:{cake}_slice", 1, "cut", f"a {cake.replace('_', ' ')}", slice_)
dish(f"{M}:cherry_blossom_cookie", 1, "craft", "wheat and cherry blossom", food(60, 4, 0, 1, 0, "cooked", "bread"))
dish(f"{M}:syrup_cookie", 1, "craft", "syrup and wheat", food(70, 5, 0, 1, 0, "cooked", "bread"))
dish(f"{M}:cherry_blossom_roll", 1, "craft", "cooked rice and cherry blossom", food(180, 9, 1, 0, 3, "cooked", "cooked"))
dish(f"{M}:syrup_sandwich", 1, "craft", "bread, syrup and sugar", food(380, 20, 3, 2, 1, "cooked", "bread"))
dish(f"{M}:sweet_salad", 1, "craft", "greens, a vegetable, two fruits and a sweet liquid", food(240, 10, 1, 0, 12, "raw", "fruit"))

# ------------------------------------------------------------------ fried dishes and potatoes
for item, src, f in (
        ("fried_chicken", "raw chicken, onion, batter and oil", food(600, 8, 18, 12, 1, "cooked", "cooked")),
        ("fried_fish", "raw fish, batter and oil", food(450, 8, 14, 9, 1, "cooked", "cooked")),
        ("fried_dough", "dough and oil", food(300, 16, 2, 8, 0, "cooked", "bread")),
        ("fried_dumplings", "dumplings and oil", food(480, 12, 8, 9, 3, "cooked", "cooked")),
        ("fried_mushrooms", "both mushrooms, onion and oil", food(250, 4, 3, 6, 6, "cooked", "cooked")),
        ("fruit_beignet", "dough, fruit, sugar and oil", food(330, 18, 2, 8, 4, "cooked", "bread")),
        ("spring_rolls", "dough, greens, a filling and oil (two)", food(220, 8, 4, 4, 6, "cooked", "cooked"))):
    dish(f"{M}:{item}", 1, "pot", src, f)
dish(f"{M}:potato_slices", 1, "cut", "a potato", food(40, 3, 0, 0, 1, "raw", "root"))
dish(f"{M}:baked_potato_slices", 1, "campfire", "potato slices (or a baked potato on the board)", food(70, 4, 1, 0, 1, "campfire", "cooked"))
dish(f"{M}:potato_salad", 1, "craft", "potato, onion, milk and an egg in a bowl", food(350, 12, 5, 5, 6, "cooked", "cooked"))

# ------------------------------------------------------------------ write
foods = {k: v for k, v in D.FOODS.items() if k.startswith(M + ":")}
for k in foods:  # every food row names an item the mod ships
    if k not in IX["items"]:
        sys.exit(f"not a Rustic Delight item: {k}")
with open(CORE + f"foods/{M}.json", "w") as f:
    json.dump(foods, f, indent=2)
    f.write("\n")
for rid in POT_DUPLICATES:
    if f"{M}:{rid}" not in IX["recipes"]:
        sys.exit(f"no such recipe: {M}:{rid}")
    path = DP + f"{M}/recipe/{rid}.json"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump({"neoforge:conditions": [{"type": "neoforge:false"}]}, f, indent=2)
        f.write("\n")
lang = IX.get("lang", {})
raw = open(LEDGER, newline="", encoding="utf-8").read()
EOL = "\r\n" if "\r\n" in raw else "\n"  # keep the file's own line endings and the other mods' lines as they are
lines = raw.split(EOL)
cols = next(csv.reader([lines[0]]))
keep = [ln for ln in lines[1:] if ln and not ln.startswith(M + ",")]
buf = io.StringIO()
w = csv.DictWriter(buf, fieldnames=cols, lineterminator=EOL)
new = []
for row in D.rows():
    if not row.get("name") and "*" not in row["item"]:
        p = row["item"].split(":", 1)[1]
        row["name"] = lang.get(f"item.{M}.{p}") or lang.get(f"block.{M}.{p}") or ""
    new.append({c: str(row.get(c, "")) for c in cols})
w.writerows(new)
with open(LEDGER, "w", newline="", encoding="utf-8") as f:
    f.write(EOL.join([lines[0]] + keep) + EOL + buf.getvalue())
print(f"{len(new)} ledger rows, {len(foods)} food rows, {len(POT_DUPLICATES)} recipes off for {M}")
