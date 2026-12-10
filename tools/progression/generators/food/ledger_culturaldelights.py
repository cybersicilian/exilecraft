"""Append Cultural Delights rows to docs/progression/ledger/food.csv (idempotent: drops old culturaldelights rows).
Usage: python3 -I ledger_culturaldelights.py WORKTREE CD_JAR_DIR   (the unzipped culturaldelights jar, as for
gen_culturaldelights.py; run that first). Names come from the jar's lang file; the stations that make each dish from
the jar's recipes laid over by the data pack's, less what the recipe rules remove (#969)."""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/food.csv is kept by hand now. A run on 30 Nov changed food.csv (4+/4- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/food.csv"), "generators/food/ledger_culturaldelights.py")
import csv, glob, io, json, os, re, sys

WT, JAR = sys.argv[1], sys.argv[2]
sys.path.insert(0, os.path.join(WT, "tools/progression"))
import recipe_rules  # noqa: E402
CSV = os.path.join(WT, "docs/progression/ledger/food.csv")
EX = os.path.join(WT, "mods/exile-core/src/main/resources/data/exile_core/exile")
CD = "culturaldelights:"
DRINKS = {"cola", "ginger_beer", "lemonade", "tequila", "gin", "brandy", "whiskey", "lemon_liqueur", "butterbeer",
          "mojito", "margarita"}   # Exile Core drink fluids (#659; gen_culturaldelights.py)
lang = json.load(open(os.path.join(JAR, "assets/culturaldelights/lang/en_us.json"), encoding="utf-8-sig"))
foods = json.load(open(os.path.join(EX, "foods/culturaldelights.json")))
RULES = recipe_rules.load([os.path.join(WT, "datapacks/exile-progression/data")])


def name(i):
    p = i.split(":")[1]
    return lang.get("item.culturaldelights." + p) or lang.get("block.culturaldelights." + p) or ""


# which kept recipes need eggplant or avocado (Frontier jungles, Act 3)
act3 = set()
files = {}
for base in (os.path.join(JAR, "data/culturaldelights/recipe"),
             os.path.join(WT, "datapacks/exile-progression/data/culturaldelights/recipe")):
    for f in glob.glob(base + "/**/*.json", recursive=True):
        files[os.path.relpath(f, base)] = f
bodies = []
stations = {}  # dish path -> the recipe types (short) that make it
for rel, f in sorted(files.items()):
    s = open(f, encoding="utf-8-sig").read()
    if '"neoforge:false"' in s or RULES.removes_by_id(CD + rel[:-5]):
        continue
    r = json.loads(s)
    res = json.dumps(r.get("result") or r.get("results"))
    ins = s.replace(res, "")
    # a keg drink comes out as the Exile Core fluid of the same name (#659)
    outs = re.findall(r"culturaldelights:([a-z_]+)", res) + [d for d in re.findall(r"exile_core:([a-z_]+)", res) if d in DRINKS]
    bodies.append((outs, ins))
    for o in outs:
        stations.setdefault(o, set()).add(r.get("type", "").split(":")[-1])
stations = {k: sorted(v) for k, v in stations.items()}
changed = True
while changed:
    changed = False
    for outs, ins in bodies:
        if re.search(r"eggplant|avocado", ins) or any(("culturaldelights:" + a) in ins for a in act3):
            for o in outs:
                if o not in act3 and not o.startswith(("eggplant_crate", "avocado_crate", "white_eggplant_crate")):
                    act3.add(o); changed = True

rows = []


def add(item, kind, act, gate, station="", skill="", level="", change="keep", mech="none", rep="", notes="", label=None):
    label = label if label is not None else name(item) if ":" in item and "*" not in item else ""
    rows.append(["culturaldelights", item, label, kind, act, gate, station, skill, level, change, mech, rep, notes])


add(CD + "*", "block", 1, "Fallback: Act 1 kitchen, Cooking 5", "exile:kitchen", "cooking", 5, notes=
    "Fallback for every Cultural Delights id; specific rows below. Its job: world cuisines from five new crops "
    "(cucumber, eggplant, beans, avocado, lemon) plus agave and mint")

# ---- merges (rule 1: one item per job; recipes on the kept item's #c: tag)
M = [
    ("corn_cob", "farm_and_charm:corn", "Farm & Charm owns corn (Let's Do family, 30+ recipes); CD recipes take #c:crops/corn"),
    ("corn_kernels", "farm_and_charm:kernels", "CD recipes take #culturaldelights:corn_kernels (= F&C kernels); kernel recipes removed"),
    ("corn_cob_crate", "farm_and_charm:corn_bag", "Recipes removed"),
    ("wild_corn", "farm_and_charm:wild_corn", "CD wild corn biome modifier off (neoforge:none); F&C's wild corn grows in plains"),
    ("corn", "farm_and_charm:corn_crop", "Crop block; no seed reaches it once the cob is merged"),
    ("butter", "farm_and_charm:butter", "Butter is #c:butter (F&C, 19 uses); CD butter recipe removed, its recipes take #c:butter"),
    ("cheese_wheel", "brewinandchewin:flaxen_cheese_wheel", "B&C flaxen cheese is the pack's cheese; CD keg/vat cheese removed"),
    ("cheese_block", "brewinandchewin:flaxen_cheese_wheel", "Recipes removed"),
    ("cheese_wedge", "brewinandchewin:flaxen_cheese_wedge", "Cutting recipes removed"),
    ("beer", "brewinandchewin:beer", "Vat recipe removed"),
    ("vodka", "brewinandchewin:vodka", "Vat recipe removed"),
    ("mead", "brewinandchewin:mead", "Vat recipe removed"),
    ("rum", "brewinandchewin:saccharine_rum", "Vat recipe removed"),
    ("bloody_mary", "brewinandchewin:bloody_mary", "Vat recipe removed"),
    ("apple_cider", "farmersdelight:apple_cider", "Vat recipe removed (FD cider precedent)"),
    ("wine", "vinery:red_wine", "Vinery owns wine (aged bottles); vat recipe removed"),
    ("glow_wine", "vinery:glowing_wine", "Vat recipe removed"),
    ("marshmallow", "create_confectionery:marshmallow", "Recipes removed"),
    ("marshmallow_on_a_stick", "create_confectionery:marshmallow_on_a_stick", "Recipe removed"),
    ("caramelized_marshmallow_on_a_stick", "create_confectionery:caramelized_marshmellow_on_a_stick", "Made in code from the stick by a campfire; no stick reaches it"),
    ("squid", "oceansdelight:tentacles", "CD replaces vanilla squid loot; vanilla loot (ink) is restored; Ocean's Delight owns squid (Miner's squid is cut)"),
    ("glow_squid", "oceansdelight:tentacles", "As squid"),
    ("cooked_squid", "minersdelight:baked_tentacles", "Smelting recipes removed"),
    ("raw_calamari", "oceansdelight:tentacles", "Cutting recipes removed; calamari roll takes #c:foods/tentacles"),
    ("cooked_calamari", "minersdelight:baked_tentacles", "Smelting recipes removed"),
    ("cinnamon", "expandeddelight:cinnamon", "Expanded Delight's cinnamon tree is the source; jungle-log cuttings removed; recipes take #c:dusts/cinnamon"),
    ("ginger", "ubesdelight:ginger", "CD has no ginger source; ginger beer takes #c:crops/ginger"),
    ("sunflower_seeds", "spawn:sunflower_seeds", "CD has no source for its seeds"),
]
for p, rep, n in M:
    add(CD + p, "block" if p in ("corn", "wild_corn", "cheese_block", "corn_cob_crate") else "item", 0 if "corn" in p else 1,
        "Merged", change="merge", mech="datapack", rep=rep, notes=n)
add(CD + "salt", "item", 0, "Merged into ChemLib salt", change="merge", mech="config", rep="chemlib:sodium_chloride_dust",
    notes="Almost Unified's salt group already covers #c:dusts/salt (loot and worldgen unification on): every CD salt output becomes ChemLib salt")
add(CD + "cooking_oil", "item", 1, "Four sunflowers in a bottle; a bottle of Diesel plant oil",
    "exile:kitchen", "cooking", 5, change="retag", mech="datapack", notes=
    "Kept as the kitchen bottle of the one plant oil: beverages/culturaldelights.json maps it to 250 mB of "
    "createdieselgenerators:plant_oil (spout fills, drain empties). #c:cooking_oil is the recipe tag")

# ---- hidden / cut
for p, n in [("acid", "Vat-only, no job"), ("charred_marshmallow_on_a_stick", "Made in code from a merged item"),
             ("bamboo_mat", "No recipe or loot in the jar"), ("smoked_corn", "No recipe or loot in the jar"),
             ("fried_eggplant_pasta", "No recipe or loot in the jar"), ("avocado_bundle", "No recipe or loot in the jar"),
             ("avocado_leaf_carpet", "No recipe or loot in the jar")]:
    add(CD + p, "item", 1, "No source", change="hide", mech="none", notes=n + "; hidden from EMI")
add(CD + "vat", "block", "-", "Cut: the keg is the one fermenter", change="cut", mech="datapack", rep="brewinandchewin:keg",
    notes="Vat recipe and every aging/* vat recipe removed; CD's unique drinks are keg recipes (cold keg for chilling, warm for distilling)")
add("recipe:culturaldelights:tofu/*", "recipe", "-", "Tofu stand-ins for meat", change="cut", mech="datapack",
    rep="the meat recipe of each dish", notes="Nine second routes to dishes that already have one (rule 1)")
add("recipe:culturaldelights:{cooking/milk_from_beans,cooking/raw_pasta,baking/eggplant_parmesan}", "recipe", "-",
    "Second routes", change="cut", mech="datapack", rep="the first route (milk bucket, FD raw pasta, the parmesan feast)",
    notes="Removed by same-path files")
add("recipe:culturaldelights:aging/fermenting/{poisonous_potato,rotten_tomato}", "recipe", "-", "Vat spoilage routes",
    change="cut", mech="datapack", rep="Exile Core spoilage", notes="Second source of spoiled food")

add("recipe:culturaldelights:pie_crust_alt", "recipe", 1, "Wheat around a milk (FD's own pie crust)", "exile:kitchen", "cooking", 5,
    change="recipe", mech="datapack", notes="CD's override of farmersdelight:pie_crust needs CD butter (merged); this path carries FD's recipe until that override is lifted")

# ---- crops and wild plants
CROPS = [
    # (ids, act, gate, notes)
    (["cucumber", "cucumber_seeds", "cut_cucumber"], 1, "Wild cucumbers in swamps (Settling); summer crop", "Cucumbers extend CropBlock: Right Click Harvest picks them"),
    (["eggplant", "white_eggplant", "eggplant_seeds", "cut_eggplant"], 3, "Wild eggplants in jungles (Frontier), or a sniffer digs the seed up there; summer and autumn crop", "Eggplants extend CropBlock: Right Click Harvest picks them"),
    (["beans", "bean_pod"], 1, "Wild beans in dark forests and swamps (Settling); spring and summer crop", "Bean vines climb a rope or stick; picked by right-click like FD tomatoes (RCH blacklisted for them)"),
    (["avocado", "avocado_pit", "avocado_sapling", "cut_avocado"], 3, "Avocado trees in jungles (Frontier); fruit on fruiting leaves", "Request: nature family adds a Dynamic Trees species (Garnished nut tree precedent)"),
    (["lemon", "lemon_sapling"], 1, "Lemon trees in every savanna (#c:is_savanna; #661); fruit on fruiting leaves", "Request: nature family adds a Dynamic Trees species"),
    (["agave"], 1, "Wild agave in savannas (Settling)", "Tequila's base; alchemy ingredient"),
    (["mint"], 1, "Wild mint on mountains (Settling highlands)", "Mojito and curry herb; alchemy ingredient"),
]
for ids, act, gate, n in CROPS:
    for p in ids:
        add(CD + p, "item", act, gate, "", "farming", 5 if act == 1 else 15, notes=n)
for p, act in [("cucumbers", 1), ("wild_cucumbers", 1), ("eggplants", 3), ("white_eggplants", 3), ("wild_eggplants", 3),
               ("budding_beans", 1), ("rope_beans", 1), ("stick_beans", 1), ("wild_beans", 1),
               ("potted_agave", 1), ("potted_mint", 1), ("potted_avocado_sapling", 3)]:
    add(CD + p, "block", act, "Crop, wild plant or pot", "", "farming", 5 if act == 1 else 15,
        notes="Seasons: culturaldelights:seasons/* tags; skill_xp/culturaldelights.json pays farming XP" if "potted" not in p else "")
add(CD + "*avocado_l*", "block", 3, "Avocado tree wood and leaves (jungles)", "", "logging", 15,
    notes="Wood set; request: Every Compat completes it (#88)")
add(CD + "*avocado_wood", "block", 3, "Avocado tree wood", "", "logging", 15)
add(CD + "*lemon_l*", "block", 1, "Lemon tree wood and leaves (every #c:is_savanna biome; #661)", "", "logging", 5,
    notes="Wood set; request: Every Compat completes it (#88)")
add(CD + "*lemon_wood", "block", 1, "Lemon tree wood", "", "logging", 5)
add(CD + "fruiting_*_leaves", "block", 1, "Fruiting leaves: right-click to pick the fruit", "", "farming", 5)
add(CD + "fruiting_avocado_leaves", "block", 3, "Fruiting leaves (jungles): right-click to pick the fruit", "", "farming", 15)
add(CD + "*_crate", "block", 1, "Nine of a crop in a crate (storage block)", "exile:workbench", notes="Corn crate merged (row above)")
add(CD + "bean_bag", "block", 1, "Nine beans in a bag (storage block)", "exile:workbench")
add(CD + "magic_beans", "item", 1, "Beans, a fermented spider eye, an amethyst shard and glow berries",
    "exile:workbench", "farming", 5, change="recipe", mech="datapack",
    notes="Rule 8: the emerald became glow berries. Grows a beanstalk (a climbable wood source). Twilight Forest's magic beans do a different job; both kept")
add(CD + "*beanstalk*", "block", 1, "Beanstalk wood: grown from magic beans", "", "logging", 5,
    notes="Full wood set with raft; request: Every Compat completes it (#88)")
add(CD + "beanstalk_cabinet", "block", 1, "Beanstalk planks", "exile:carpentry_bench", "construction", 5,
    notes="Furniture: kitchen storage, value 4 (furniture/culturaldelights.json); request: exile_core:kitchen/storage tag")
add(CD + "*brick_counter", "block", 1, "Bricks, ash or silt bricks", "exile:masonry_table", "construction", 5,
    notes="Furniture: kitchen counter, value 4; request: exile_core:kitchen/appliances tag")
add(CD + "oven", "block", 1, "Bricks, stone bricks and iron", "exile:masonry_table", "construction", 5, notes=
    "A kitchen oven (culturaldelights:baking). Furniture: stove, value 7. Kept for its unique bakes; its duplicate "
    "oven routes to FD, B&C and Create dishes are removed (request). Design call: one oven")
add(CD + "salt_block", "block", 0, "Salt deposits in dripstone caves", "", "mining", 1,
    notes="Salt spikes grow on salt blocks under dripstone over water: a slow renewable salt")
add(CD + "salt_spike", "block", 0, "Grows on salt blocks", "", "mining", 1, notes="Create crushing and milling give salt (AU makes it ChemLib)")

# ---- dishes and drinks (from the food table)
ST = {"cooking": "farmersdelight:cooking_pot", "baking": "culturaldelights:oven", "fermenting": "brewinandchewin:keg",
      "cutting": "farmersdelight:cutting_board", "smoking": "smoker:smoking_station", "campfire_cooking": "minecraft:campfire"}
GATE = {"cooking": "Cooking pot", "baking": "The oven", "fermenting": "Keg", "cutting": "Cutting board",
        "smoking": "Smoking station", "campfire_cooking": "Campfire", "smelting": "Furnace",
        "crafting_shapeless": "Assembled from parts", "crafting_shaped": "Assembled from parts"}
done = {r[1] for r in rows}
for i, f in foods.items():
    if i in done:
        continue
    p = i.split(":")[1]
    tier = f["tier"]
    st = stations.get(p, [])
    if not st and p.endswith("_block"):
        st = ["crafting_shapeless"]
    if not st and p == "eggplant_parmesan":
        st = ["feast"]
    a = {"raw": 1, "campfire": 0, "cooked": 1, "complex": 2}[tier]
    if p in act3 or "eggplant" in p or "avocado" in p:
        a = 3
    lvl = {0: 1, 1: 5, 2: 15, 3: 15}[a] if tier != "campfire" else 1
    if tier == "complex":
        lvl = 15
    station = "exile:kitchen"
    for k in ("fermenting", "campfire_cooking", "smoking"):
        if k in st:
            station = ST[k] if k != "smoking" else ("minecraft:campfire" if "campfire_cooking" in st else ST[k])
            break
    gate = " or ".join(dict.fromkeys(GATE.get(s, "Served from the feast block" if s == "feast" else s) for s in st)) or "Served"
    n = f"Food row: {f['calories']} kcal, tier {tier}"
    if f.get("table_effect"):
        n += f", table effect {f['table_effect']}"
    ch, mech = "keep", "none"
    if "fermenting" in st:
        ch, mech = "recipe", "datapack"
        n += ". Vat recipe rewritten for the keg"
    if i.split(":")[1] in DRINKS and "fermenting" not in st:   # lemonade: the pot's bottle is also the fluid
        n += f"; also the fluid exile_core:{i.split(':')[1]}, which a keg, spout or drain bottles and empties (#659)"
    elif i.split(":")[1] in DRINKS:   # #659: the drink is an Exile Core fluid first, a bottle when served
        n += f"; makes the fluid exile_core:{i.split(':')[1]}, which a keg, spout or drain bottles and empties (#659)"
    add(i, "item", a, gate, station, "cooking", lvl, ch, mech, notes=n)

# ---- mechanics
add("mechanic:culturaldelights:food_effects", "mechanic", "-",
    "Cheesy, intoxication, speed, FD comfort and nourishment from eating", label="Eat effects of its dishes", change="cut", mech="core-hook", rep="Exile Core table effects and calories (#660)",
    notes="exile/food_effect_strip/culturaldelights.json: EatEffectMixin skips the eat effects of every CD food (none kept)")
add("mechanic:culturaldelights:farmer_trades", "mechanic", 1, "An emerald for its crops (code)", label="Farmer villager trades",
    change="keep", mech="core-hook",
    notes="Exile Core shop/MerchantCoins (#640) turns the emerald into coins when a player opens the trade; offers of cut items are dropped (#660)")
add("mechanic:culturaldelights:drinks", "mechanic", 1, "Drinks as fluids", change="keep", mech="core-hook",
    notes="Exile Core registers a fluid for each of CD's own drinks (food/Beverages FLUIDS); the beverage table gives "
          "each a keg pouring, spout filling and drain emptying recipe at 250 mB a bottle (#659)")
add("mechanic:culturaldelights:worldgen", "mechanic", 0, "Wild crops, trees, salt by biome tag", change="worldgen", mech="datapack",
    notes="Kept: they attach by biome tags, so they follow the ring plan. Wild corn off (F&C's). Lemon trees on #c:is_savanna "
          "(data pack biome modifier, #661), so custom savannas have them too")
add("mechanic:culturaldelights:harvest", "mechanic", 1, "Right Click Harvest", change="retag", mech="datapack",
    notes="Cucumbers and eggplants by RCH; bean vines picked by their own right-click (request: rightclickharvest:blacklist); fruiting leaves by their own right-click")
add("loot:minecraft:entities/{squid,glow_squid}", "loot", 0, "CD replaces vanilla squid loot (no ink)", change="loot",
    mech="datapack", notes="Request: restore vanilla tables so squid drop ink; Miner's Delight cuts squid for food")

# ---- order: the fallback, then globs, then specific rows (later rows win in build.py)
def rank(r):
    i = r[1]
    return 0 if i == CD + "*" else 1 if ("*" in i and not i.startswith("recipe:")) else 2
rows.sort(key=rank)

# ---- write: in place of the old rows (at the end when there were none), keeping the file's line ending
with open(CSV, encoding="utf-8", newline="") as fh:
    text = fh.read()
eol = "\r\n" if "\r\n" in text else "\n"
lines = text.splitlines()
at = next((n for n, l in enumerate(lines) if l.startswith("culturaldelights,")), len(lines))
keep = [l for l in lines if not l.startswith("culturaldelights,")]
buf = io.StringIO()
csv.writer(buf, lineterminator=eol).writerows(rows)
new = buf.getvalue().splitlines()
with open(CSV, "w", encoding="utf-8", newline="") as fh:
    fh.write(eol.join(keep[:at] + new + keep[at:]) + eol)
print(len(rows), "rows; act3:", sorted(act3))
