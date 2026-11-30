#!/usr/bin/env python3
"""Vinery's lean fit into brewing (#572): ledger rows, data pack files, food rows, seasons, furniture, Commons.

    python3 -I tools/progression/generators/brewing/gen_vinery.py VINERY_JAR_DIR

VINERY_JAR_DIR is the unzipped letsdo-vinery-neoforge-1.5.6.jar (its recipes are copied when a re-cut only swaps an
ingredient for a #c: tag). Writes:
  docs/progression/ledger/brewing.csv            vinery rows (replaced in place on a rerun)
  datapacks/exile-progression/data/vinery/...     recipe cuts and re-cuts, tree biome modifiers off
  datapacks/exile-progression/data/sereneseasons/tags/{block,item}/{summer,autumn}_crops.json  grape entries
  mods/exile-core/.../exile/foods/vinery.json     grapes, juices and wines in the food table
  mods/exile-core/.../exile/furniture/vinery.json racks, wine box, pots and baskets
  mods/exile-core/.../tags/block/kitchen/vessels.json  the fermentation barrel credits its brewer
Design (docs/progression/DESIGN-CALLS.md, Vinery): Brewin' and Chewin's keg is the one fermenter; Vinery's barrel only
makes wine, whose own verb is aging (in racks, faster in a cellar). Cider is Garnished's, mead is the keg's, trees are
Dynamic Trees', gear is Tinkers'.
"""
import csv, io, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/brewing.csv")
V = "vinery"
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo"]
GRAPES = ["red_grape", "white_grape", "jungle_grapes_red", "jungle_grapes_white", "savanna_grapes_red",
          "savanna_grapes_white", "taiga_grapes_red", "taiga_grapes_white"]
SEEDS = ["red_grape_seeds", "white_grape_seeds"] + [f"{b}_grape_seeds_{c}" for b in ("jungle", "savanna", "taiga")
                                                   for c in ("red", "white")]
JUICES = ["red_grapejuice", "white_grapejuice"] + [f"{c}_{b}_grapejuice" for b in ("jungle", "savanna", "taiga")
                                                  for c in ("red", "white")]
BUSHES = ["red_grape_bush", "white_grape_bush"] + [f"{b}_grape_bush_{c}" for b in ("jungle", "savanna", "taiga")
                                                  for c in ("red", "white")]
# wines kept: grape juice plus pack items; Act 4 when an input is Nether or End
WINES = {"red_wine": 1, "noir_wine": 1, "strad_wine": 1, "solaris_wine": 1, "mellohi_wine": 1, "clark_wine": 1,
         "glowing_wine": 1, "eiswein": 1, "kelp_cider": 1, "stal_wine": 1, "chenet_wine": 1, "jo_special_mixture": 1,
         "creepers_crush": 1, "villagers_fright": 1, "magnetic_wine": 1, "aegis_wine": 1, "cristel_wine": 4,
         "chorus_wine": 7}
# wines whose fruit is gone with Vinery's trees or whose job another mod has
WINES_CUT = {"apple_wine": "garnished:apple_cider", "cherry_wine": "", "bolvar_wine": "", "lilitu_wine": "",
             "bottle_mojang_noir": "", "jellie_wine": ""}
TAG_SWAPS = {"minecraft:iron_ingot": "c:ingots/iron"}  # rule 7: pack materials
FALSE = {"neoforge:conditions": [{"type": "neoforge:false"}]}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def recipe(name, obj):
    write(os.path.join(DP, V, "recipe", name + ".json"), obj)


def swap(o):
    if isinstance(o, dict):
        if o.get("item") in TAG_SWAPS:
            return {"tag": TAG_SWAPS[o["item"]]}
        return {k: swap(v) for k, v in o.items()}
    if isinstance(o, list):
        return [swap(v) for v in o]
    return o


def datapack(jar):
    src = os.path.join(jar, "data", V, "recipe")
    cut = ["wine_press", "apple_wood", "apple_bag", "apples", "cherry_bag", "cherries", "straw_hat",
           "winemaker_apron", "winemaker_leggings", "winemaker_boots", "banner_from_smithing_table"]
    cut += [f[:-5] for f in os.listdir(src) if f.startswith("dark_cherry") or f.startswith("stripped_dark_cherry")]
    cut += ["apple_fermenting/" + f[:-5] for f in os.listdir(os.path.join(src, "apple_fermenting"))]
    cut += ["apple_mashing/" + f[:-5] for f in os.listdir(os.path.join(src, "apple_mashing"))]
    cut += ["wine_fermentation/" + w for w in list(WINES_CUT) + ["apple_cider", "mead"]]
    cut += [w + "_wine_rack_" + s for w in ("dark_cherry",) for s in ("big", "mid", "small")]
    for name in sorted(set(cut)):
        if os.path.exists(os.path.join(src, name + ".json")):
            recipe(name, FALSE)
    for name in ("wine_fermentation/magnetic_wine", "wine_fermentation/aegis_wine"):
        recipe(name, swap(json.load(open(os.path.join(src, name + ".json")))))
    # the barrel takes iron hoops like the keg (iron is the infrastructure metal)
    recipe("fermentation_barrel", {"type": "minecraft:crafting_shaped", "category": "misc",
                                   "pattern": ["iBi", "S S"],
                                   "key": {"i": {"tag": "c:ingots/iron"}, "B": {"item": "minecraft:barrel"},
                                           "S": {"tag": "c:rods/wooden"}},
                                   "result": {"count": 1, "id": "vinery:fermentation_barrel"}})
    for tree in ("add_apple_tree", "add_cherry_tree"):
        write(os.path.join(DP, V, "neoforge/biome_modifier", tree + ".json"), {"type": "neoforge:none"})


def merge_tag(path, ids):
    tag = json.load(open(path)) if os.path.exists(path) else {"replace": False, "values": []}
    have = {v["id"] if isinstance(v, dict) else v for v in tag["values"]}
    tag["values"] += [{"id": i, "required": False} for i in ids if i not in have]
    write(path, tag)


def seasons():
    blocks = [f"{V}:{b}" for b in BUSHES] + [f"{V}:grapevine_stem"] + [f"{V}:{w}_lattice" for w in WOODS]
    items = [f"{V}:{s}" for s in SEEDS]
    for season in ("summer", "autumn"):
        merge_tag(os.path.join(DP, "sereneseasons/tags/block", season + "_crops.json"), blocks)
        merge_tag(os.path.join(DP, "sereneseasons/tags/item", season + "_crops.json"), items)


def food():
    rows = {}
    for g in GRAPES:
        rows[f"{V}:{g}"] = {"calories": 70, "carbs": 4, "protein": 0, "fat": 0, "vitamins": 5, "tier": "raw",
                            "group": "fruit"}
    for j in JUICES:
        rows[f"{V}:{j}"] = {"calories": 120, "carbs": 7, "protein": 0, "fat": 0, "vitamins": 6, "tier": "raw",
                            "group": "fruit"}
    for w in WINES:
        rows[f"{V}:{w}"] = {"calories": 200, "carbs": 5, "protein": 0, "fat": 0, "vitamins": 2, "tier": "cooked",
                            "group": "never"}
    write(os.path.join(CORE, "exile/foods/vinery.json"), rows)


def furniture():
    rows = {}
    for w in [w for w in WOODS]:
        for s in ("big", "mid", "small"):
            rows[f"{V}:{w}_wine_rack_{s}"] = {"category": "storage", "value": 1, "room": "kitchen", "act": 1}
    rows[f"{V}:wine_box"] = {"category": "storage", "value": 1, "room": "kitchen", "act": 1}
    for d in ("storage_pot", "basket"):
        rows[f"{V}:{d}"] = {"category": "storage", "value": 1, "room": "any", "act": 0}
    for d in ("flower_box", "flower_pot_big", "stackable_log", "window", "window_block"):
        rows[f"{V}:{d}"] = {"category": "decor", "value": 1, "room": "any", "act": 0}
    write(os.path.join(CORE, "exile/furniture/vinery.json"), rows)
    merge_tag(os.path.join(CORE, "tags/block/kitchen/vessels.json"), [f"{V}:fermentation_barrel"])


def ledger_rows():
    K = "brewinandchewin:keg"
    r = []
    add = lambda item, name, kind, act, gate, station, skill, level, change, mech, repl, notes: r.append(
        [V, item, name, kind, act, gate, station, skill, level, change, mech, repl, notes])
    add("vinery:*", "", "item", 1, "Fallback: Act 1, the vineyard and the barrel", "", "", "", "keep", "none", "",
        "Fallback for every Vinery id; specific rows below")
    add("vinery:*grape*", "Grapes, seeds, bushes and bags", "item", 0, "Wild grape bushes by biome; seeds replant them",
        "", "farming", 1, "keep", "none", "",
        "Signature verb: the vine. Grapes grow on bushes, grapevine stems and lattices; Serene Seasons: summer and autumn")
    add("vinery:*_lattice", "Lattices", "block", 0, "Planks and sticks", "", "", "", "keep", "none", "",
        "The trellis a vine climbs; also decor")
    add("vinery:grapevine_stem", "Grapevine Stem", "block", 0, "Planted from seeds", "", "farming", 1, "keep", "none",
        "", "")
    add("vinery:grapevine_pot", "Grapevine Pot", "block", 0, "Slabs and planks", "", "", "", "keep", "none", "",
        "Stomp grapes into juice by jumping (skeuomorphic: no screen)")
    add("vinery:*grapejuice", "Grape juices", "item", 0, "Stomped in the grapevine pot", "vinery:grapevine_pot",
        "", "", "keep", "none", "", "Fruit-group food until fermented")
    add("vinery:fermentation_barrel", "Fermentation Barrel", "block", 1,
        "A barrel, iron hoops (#c:ingots/iron) and stick legs", "exile:carpentry_bench", "construction", 5, "recipe",
        "datapack", "", "Makes wine only (the keg ferments everything else). Cooking XP to its brewer when a wine "
        "finishes (Exile Core VineryBarrelMixin, the kitchen/vessels tag)")
    add("vinery:wine_bottle", "Wine Bottle", "item", 1, "Glass bottles", "", "", "", "keep", "none", "",
        "The empty bottle a wine needs")
    for w, act in WINES.items():
        gate = "Fermented in the barrel from grape juice" + (" with Nether goods (Act 4)" if act == 4 else "") + \
            (" with chorus fruit (the End, Act 7)" if act == 7 else "")
        change = "recipe" if w in ("magnetic_wine", "aegis_wine") else "keep"
        add(f"vinery:{w}", w.replace("_", " ").title(), "item", act, gate, "vinery:fermentation_barrel", "cooking",
            5 if act == 1 else 22 if act == 4 else 46, change, "datapack" if change == "recipe" else "none", "",
            "Ages in a wine rack or wine box (ageOnlyInStorage); never spoils" +
            ("; iron takes #c:ingots/iron" if change == "recipe" else ""))
    add("vinery:*_wine_rack_*", "Wine racks", "block", 1, "Planks and a glass pane", "", "", "", "keep", "none", "",
        "Signature verb: aging. Wine ages only in storage, faster underground or roofed (the cellar)")
    add("vinery:wine_box", "Wine Box", "block", 1, "Slabs and a glass pane", "", "", "", "keep", "none", "",
        "Carries aging wine")
    for d in ("storage_pot", "basket", "flower_box", "flower_pot_big", "stackable_log", "window", "window_block",
              "*_slab", "loam*"):
        add(f"vinery:{d}", "", "block", 0, "Vanilla-style recipe", "", "", "", "keep", "none", "",
            "Decor (furniture catalogue exile_core/exile/furniture/vinery.json)" if "slab" not in d and "loam" not in d
            else "Logical completion for dirt, grass and path")
    add("vinery:apple_*", "Apple juice, mash, wine, wood and leaves", "item", 1, "No source", "", "", "", "hide",
        "datapack", "", "Apple trees are off (Dynamic Trees owns trees); apple wine goes with cider")
    add("vinery:mead", "Mead", "item", 1, "merged", "", "", "", "merge", "datapack", "brewinandchewin:mead",
        "One mead: the keg's")
    add("vinery:apple_cider", "Cider", "item", 1, "merged", "", "", "", "merge", "datapack", "garnished:apple_cider",
        "One cider: Garnished's fluid, which Farmer's Delight's cider already pours from")
    add("vinery:apple_press", "Apple Press", "block", 1, "cut with cider", "", "", "", "cut", "datapack",
        "garnished:apple_cider", "")
    add("vinery:*dark_cherry*", "Dark cherry wood, furniture and barrel", "block", 1, "No source", "", "", "", "hide",
        "datapack", "", "Vinery's trees are off (Dynamic Trees owns trees). Furniture comes from the decor mods")
    add("vinery:*cherry", "Cherries", "item", 1, "No source", "", "", "", "hide", "datapack", "",
        "From dark cherry leaves, which no longer generate")
    add("vinery:cherry_bag", "Cherry Bag", "block", 1, "No source", "", "", "", "hide", "datapack", "", "")
    for w, repl in WINES_CUT.items():
        if w != "apple_wine":
            add(f"vinery:{w}", "", "item", 1, "No source: needs cherries or apple wine", "", "", "", "hide",
                "datapack", repl, "")
    for g in ("straw_hat", "winemaker_apron", "winemaker_leggings", "winemaker_boots"):
        add(f"vinery:{g}", "", "item", "-", "Gear rule: armour comes from Tinkers", "", "", "", "cut", "datapack",
            "Tinkers armour (gear family)", "Info tooltips show without the hat (needStrawHat = false)")
    for e in ("wandering_winemaker_spawn_egg", "mule_spawn_egg", "vinery_standard", "vinery_wall_standard"):
        add(f"vinery:{e}", "", "item", 1, "No source", "", "", "", "hide", "config", "",
            "The winemaker never spawns (Commons merchants carry wine); the banner is an advancement trophy")
    add("mob:vinery:wandering_winemaker", "Wandering Winemaker and its mule", "mob", 1, "Spawn chance 0", "", "", "",
        "config", "config", "exile_commons:merchant", "Merchants replace wandering traders")
    add("mob:vinery:winemaker", "Winemaker villager", "mob", 1, "Becomes a Commons cook", "", "", "", "config",
        "config", "exile_commons:cook", "Its emerald trades are emptied in vinery-common.toml")
    return r


def ledger():
    with open(LEDGER, newline="", encoding="utf-8") as f:
        rows = list(csv.reader(f))
    head, body = rows[0], [x for x in rows[1:] if x and x[0] != V]
    out = io.StringIO()
    w = csv.writer(out, lineterminator="\r\n")  # brewing.csv is CRLF
    w.writerows([head] + body + ledger_rows())
    open(LEDGER, "w", encoding="utf-8").write(out.getvalue())


if __name__ == "__main__":
    jar = sys.argv[1]
    datapack(jar)
    seasons()
    food()
    furniture()
    ledger()
