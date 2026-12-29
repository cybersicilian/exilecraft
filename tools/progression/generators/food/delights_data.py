"""Data for build_food_delights.py: Vinery, Ocean's Delight, Alex's Mobs/Caves Continued Delight (food family, wave 4).

Acts for Alex's Caves inputs are defaults until the depths family places the caves (#574): Primordial, Magnetic and
Candy 3, Abyssal and Toxic 4, Forlorn 5, the Forsaken's drop 6. Re-run the generator after #574 if they move.
"""
import fnmatch

LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75}
# acts by depth and payout, from the depths family (ledger/depths.csv biome rows, #574)
CAVE = {"primordial": 2, "magnetic": 3, "candy": 5, "abyssal": 4, "toxic": 8, "forlorn": 6, "forsaken": 6}
WOOD_ACT = {"oak": 0, "birch": 0}  # every other vanilla wood is Act 1 in the vanilla ledger
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo"]
GRAPES = ["red_grape", "white_grape", "savanna_grapes_red", "savanna_grapes_white", "taiga_grapes_red",
          "taiga_grapes_white", "jungle_grapes_red", "jungle_grapes_white"]
JUICES = ["red_grapejuice", "white_grapejuice", "red_savanna_grapejuice", "white_savanna_grapejuice",
          "red_taiga_grapejuice", "white_taiga_grapejuice", "red_jungle_grapejuice", "white_jungle_grapejuice"]
BUSHES = ["red_grape_bush", "white_grape_bush", "savanna_grape_bush_red", "savanna_grape_bush_white",
          "taiga_grape_bush_red", "taiga_grape_bush_white", "jungle_grape_bush_red", "jungle_grape_bush_white"]

ROWS, FOODS = [], {}
REMOVE, REWRITE, REWRITE_EXTRA, REPLACE = [], {}, {}, {}
BIOME_MODIFIERS_OFF = ["add_apple_tree", "add_cherry_tree"]
CAFE_ROW_EDITS = {}


def food(cal, carbs, protein, fat, vit, tier, group, **extra):
    d = dict(calories=cal, carbs=carbs, protein=protein, fat=fat, vitamins=vit, tier=tier, group=group)
    d.update(extra)
    return d


def L(mod, item, act, gate, change="keep", station="", skill="", level="", mech="none", repl="", notes="",
      kind="item", nm=""):
    ROWS.append(dict(mod=mod, item=item, name=nm, kind=kind, act=act, gate=gate, station=station, skill=skill,
                     level=level, change=change, mechanism=mech, replaced_by=repl, notes=notes))


HOW = {  # how a dish is made -> (station, skill, gate prefix)
    "forage": ("", "farming", "Wild"), "drop": ("", "", "Mob drop"), "craft": ("exile:kitchen", "cooking", "By hand"),
    "cut": ("farmersdelight:cutting_board", "cooking", "Cutting board with a dagger"),
    "campfire": ("minecraft:campfire", "cooking", "Campfire, smoker or furnace"),
    "pot": ("exile:kitchen", "cooking", "Cooking pot"),
    "stomp": ("vinery:grapevine_pot", "cooking", "Stomped in the grapevine pot"),
    "barrel": ("vinery:fermentation_barrel", "cooking", "Fermentation barrel (juice, bottle, ingredients)"),
}


def dish(item, act, how, src, f, change="keep", mech="none", repl="", notes=""):
    mod = item.split(":")[0]
    station, skill, pre = HOW[how]
    lvl = LV[act] + (5 if f and f["tier"] == "complex" else 0) if skill else ""
    note = f"Food row: {f['calories']} kcal, tier {f['tier']}" if f else ""
    if f and f.get("table_effect"):
        note += f", table effect {f['table_effect']}"
    L(mod, item, act, f"{pre}: {src}", change, station, skill, lvl, mech, repl, "; ".join(x for x in (note, notes) if x))
    if f:
        FOODS[item] = f


def init(IX):
    vinery(IX)
    oceans(IX)
    amc(IX)
    acc(IX)
    cafe(IX)


# ===================================================================== Vinery (#572)
def vinery(IX):
    V = "vinery"
    ids = sorted(set(IX[V]["items"]) | set(IX[V]["blocks"]))
    recs = IX[V]["recipes"]
    L(V, "vinery:*", 1, "Fallback: Act 1 vineyard and cellar, Cooking 5", station="exile:kitchen", skill="cooking",
      level=5, kind="block", notes="Fallback for every Vinery id; specific rows below. Lean fit (#572): winemaking plugs into food, brewing and skills")
    # grapes, seeds, bushes, vines
    for g in GRAPES:
        dish(f"vinery:{g}", 0, "forage", "wild grape bushes (forest, plains, taiga, savanna, jungle); farmed from seeds",
             food(70, 4, 0, 0, 6, "raw", "fruit", fresh_days=2, rot_days=5, variety="grapes"),
             notes="Grapes spoil fast (2 fresh, 5 rotten days). In #c:grapes; asks for #c:foods/grape (Cafe grape tea)")
    L(V, "vinery:*_seeds", 0, "From grapes by hand, or wild bushes", skill="farming", level=1,
      notes="Plant on farmland (red/white) or on a grapevine stem/lattice (savanna, taiga, jungle). Serene Seasons: summer and autumn (request)")
    L(V, "vinery:*grape_bush*", 0, "Wild in world generation (kept)", skill="farming", level=1, kind="block",
      mech="none", notes="Harvest pays Farming XP (skill_xp/vinery.json); RightClickHarvest picks them")
    for b in ("grapevine_stem", "grapevine_leaves", "grapevine", "red_grapevine", "empty_red_vine", "red_vine", "white_vine"):
        L(V, f"vinery:{b}", 0, "Grapevine stem: logs at the carpentry bench; vines are its grown forms", "keep",
          "exile:carpentry_bench", "farming", 1, kind="block")
    for w in WOODS:
        a = WOOD_ACT.get(w, 1)
        L(V, f"vinery:{w}_lattice", a, f"{w.replace('_', ' ')} planks and sticks at the carpentry bench", "keep",
          "exile:carpentry_bench", "construction", LV[a], kind="block", notes="Climbing frame for grapes; decor (furniture row)")
        L(V, f"vinery:{w}_wine_rack_*", a, f"{w.replace('_', ' ')} planks at the carpentry bench", "keep",
          "exile:carpentry_bench", "construction", LV[a], kind="block",
          notes="Wine storage: bottles age here (the barrel's verb is aging); furniture row")
    L(V, "vinery:crimson_lattice", 4, "Unfinished in the mod: an item with no block or recipe", "hide", notes="Never obtainable")
    L(V, "vinery:warped_lattice", 4, "Unfinished in the mod: an item with no block or recipe", "hide", notes="Never obtainable")
    # the two stations
    L(V, "vinery:grapevine_pot", 0, "Planks and wooden slabs at the carpentry bench", "keep", "exile:carpentry_bench",
      "construction", 1, kind="block", notes="Stomp grapes into juice bottles. Cooking XP per stomp: hook (#497)")
    L(V, "vinery:fermentation_barrel", 1, "Planks and iron hoops (#c:ingots/iron) at the carpentry bench, like the keg",
      "recipe", "exile:carpentry_bench", "construction", 5, "datapack", kind="block",
      notes="Makes and ages wine only; Brewin' and Chewin's keg is the one fermenter (#572). Was a vanilla barrel and sticks")
    L(V, "vinery:wine_bottle", 0, "Glass bottles", "recipe", "exile:workbench", "", "", "datapack",
      notes="Two glass bottles make two wine bottles (the mod made four: glass from nothing)")
    for j in JUICES:
        dish(f"vinery:{j}", 0, "stomp", "grapes of its kind", food(120, 7, 0, 0, 6, "cooked", "fruit", variety="grape_juice"),
             notes="Poured into the barrel as the wine's base")
    # wines: (id, act, inputs)
    wines = [("red_wine", 1, "red grape juice, sugar"), ("noir_wine", 1, "red grape juice, sweet berries"),
             ("clark_wine", 1, "white jungle juice, sugar"), ("creepers_crush", 1, "white savanna juice, gunpowder"),
             ("cristel_wine", 4, "red juice, sugar, feather, blaze rod (Act 4)"),
             ("eiswein", 1, "white taiga juice, snowball"), ("glowing_wine", 1, "white juice, glow berries"),
             ("jo_special_mixture", 1, "red savanna juice, fermented spider eye"),
             ("kelp_cider", 1, "white savanna juice, kelp"), ("magnetic_wine", 1, "red jungle juice, iron (#c:ingots/iron)"),
             ("mellohi_wine", 4, "white juice, sugar, glowstone dust (Act 4)"),
             ("solaris_wine", 1, "white juice, honey, sweet berries"), ("stal_wine", 1, "red jungle juice, cocoa, sugar"),
             ("strad_wine", 1, "red juice, cocoa, sugar"), ("villagers_fright", 1, "white jungle juice, an arrow (#minecraft:arrows)"),
             ("aegis_wine", 1, "white taiga juice, sugar, kelp, iron (#c:ingots/iron)"),
             ("chenet_wine", 1, "red jungle juice, spider eye, honey"), ("chorus_wine", 8, "red taiga juice, chorus fruit (Act 8)")]
    for w, a, src in wines:
        tagged = w in ("magnetic_wine", "aegis_wine", "villagers_fright")
        dish(f"vinery:{w}", a, "barrel", src, food(180, 6, 0, 0, 1, "cooked", "never"),
             change="recipe" if tagged else "gate", mech="datapack" if tagged else "none",
             notes="Wine never spoils; it ages on the bottle (Vinery's verb)" + ("; ingredient by tag" if tagged else ""))
    for w, src in (("cherry_wine", "red juice, cherries"), ("bolvar_wine", "red taiga juice, honey, cherries"),
                   ("lilitu_wine", "red savanna juice, honey, cherries")):
        dish(f"vinery:{w}", 1, "barrel", src, food(180, 6, 0, 0, 1, "cooked", "never"), change="gate",
             notes="Cherries come from Dynamic Trees cherry leaves (#621); Vinery's own cherry trees are off")
    dish("vinery:bottle_mojang_noir", 1, "barrel", "red juice, honey, cherries, red wine",
         food(220, 7, 0, 0, 1, "complex", "never"), change="config", mech="config",
         notes="Its experience effect is off in config (rule 8: no vanilla XP)")
    dish("vinery:jellie_wine", 1, "barrel", "white juice, clark, chenet and bolvar wine",
         food(220, 7, 0, 0, 1, "complex", "never"), change="recipe", mech="datapack",
         notes="Recipe took apple wine (merged into cider); now clark wine, the other white grape wine")
    REWRITE["vinery:wine_fermentation/jellie_wine"] = [({"item": "vinery:apple_wine"}, {"item": "vinery:clark_wine"})]
    for r in ("magnetic_wine", "aegis_wine"):
        REWRITE[f"vinery:wine_fermentation/{r}"] = [({"item": "minecraft:iron_ingot"}, {"tag": "c:ingots/iron"})]
    REWRITE["vinery:wine_fermentation/villagers_fright"] = [({"item": "minecraft:arrow"}, {"tag": "minecraft:arrows"})]
    # overlaps (#572): one cider, one mead, no apple press
    dish("vinery:apple_cider", 1, "barrel", "merged", food(200, 9, 0, 0, 6, "cooked", "preserved"), change="merge",
         mech="datapack", repl="farmersdelight:apple_cider",
         notes="One cider: Farmer's Delight's, filled from Garnished's cider fluid. Recipe removed")
    dish("vinery:apple_wine", 1, "barrel", "merged", food(200, 9, 0, 0, 6, "cooked", "preserved"), change="merge",
         mech="datapack", repl="farmersdelight:apple_cider", notes="Apple wine is cider; it needed the apple press's juice. Recipe removed")
    dish("vinery:mead", 1, "barrel", "merged", food(250, 14, 0, 0, 1, "cooked", "preserved"), change="merge",
         mech="datapack", repl="brewinandchewin:mead", notes="The keg makes the pack's mead (brewing family). Recipe removed")
    for i in ("apple_press", "apple_juice", "apple_mash"):
        L(V, f"vinery:{i}", 1, "Hidden (#572): one cider", "hide", mech="datapack", kind="block" if i == "apple_press" else "item",
          notes="Apple press, its mashing and fermenting recipes removed; honeycomb-to-honey milling there too (a second honey route)")
    FOODS["vinery:apple_juice"] = food(120, 7, 0, 0, 6, "cooked", "fruit")
    REMOVE.extend(["vinery:wine_press", "vinery:wine_fermentation/apple_cider", "vinery:wine_fermentation/apple_wine",
                   "vinery:wine_fermentation/mead"])
    REMOVE.extend(k for k in recs if k.startswith(("vinery:apple_mashing/", "vinery:apple_fermenting/")))
    L(V, "vinery:applesauce", 1, "Unnamed leftover item; no recipe", "hide", notes="Never obtainable")
    L(V, "vinery:big_bottle", 1, "Unnamed leftover item; no recipe", "hide", notes="Never obtainable")
    for i in ("basket", "flower_box", "flower_pot_big"):
        L(V, f"vinery:{i}", 1, "Item with no recipe in this version", "hide", notes="Never obtainable")
    for i in ("loam", "loam_slab", "loam_stairs"):
        L(V, f"vinery:{i}", 0, "Named in the lang file only; not registered in 1.5.6", "hide", kind="block")
    # cherries: Vinery's trees are off, so Dynamic Trees cherry leaves drop them (#621, the pack's loot table override)
    dish("vinery:cherry", 1, "forage", "Dynamic Trees cherry leaves (cherry groves); Vinery's own cherry trees are off",
         food(50, 3, 0, 0, 5, "raw", "fruit"), change="loot", mech="datapack",
         notes="In #c:berries. dynamictrees:trees/leaves/cherry gains a cherry pool (2% per leaf, more with Fortune)")
    dish("vinery:rotten_cherry", 1, "forage", "a cherry left too long", food(20, 1, 0, 0, 0, "raw", "fruit", poison=0.6))
    L(V, "vinery:cherry_bag", 1, "Nine cherries", "keep", "exile:workbench", "construction", 5, kind="block",
      notes="Crop storage block, like the grape bags")
    L(V, "vinery:*grape_bag", 0, "Nine grapes at the workbench", "keep", "exile:workbench", "construction", 1, kind="block",
      notes="Crop storage blocks (Quark has crop crates but no grape crate); ask #c:storage_blocks/grape")
    L(V, "vinery:apple_bag", 0, "Merged", "merge", mech="datapack", repl="quark:apple_crate", kind="block",
      notes="One apple storage block (Quark's crate, #c:storage_blocks/apple). Bag and unbagging recipes removed")
    REMOVE.extend(["vinery:apple_bag", "vinery:apples"])
    # trees off (#572): apple and dark cherry sets cut
    for i in ("apple_log", "apple_wood", "apple_leaves", "apple_tree_sapling", "potted_apple_tree_sapling"):
        L(V, f"vinery:{i}", "-", "Vinery apple trees are off (Dynamic Trees owns trees)", "cut", mech="datapack",
          repl="minecraft:oak_log", kind="block", notes="Apples come from oak leaves (Dynamic Trees). Log-to-planks recipes removed")
    REMOVE.extend(["vinery:apple_wood", "vinery:oak_planks", "vinery:oak_planks_from_wood"])
    furn = {"dark_cherry_table", "dark_cherry_big_table", "dark_cherry_chair", "dark_cherry_cabinet", "dark_cherry_drawer",
            "dark_cherry_shelf", "dark_cherry_barrel", "dark_cherry_beam", "dark_cherry_floorboard"}
    for i in ids:
        p = i.split(":")[1]
        if not ("dark_cherry" in p) or p in furn:
            continue
        repl = "minecraft:" + p.replace("dark_cherry_wine_rack", "cherry_wine_rack").replace("dark_cherry", "cherry")
        if "wine_rack" in p or "lattice" in p:
            repl = "vinery:" + p.replace("dark_cherry", "cherry")
        if p.endswith("_sapling") or p.startswith("potted"):
            repl = "minecraft:cherry_sapling"
        L(V, i, "-", "Vinery dark cherry trees are off (Dynamic Trees owns trees)", "cut", mech="datapack", repl=repl,
          kind="block", notes="The vanilla cherry set does the job; recipes removed")
    for k in recs:
        p = k.split(":")[1]
        if p.startswith(("dark_cherry", "stripped_dark_cherry")) and p not in furn:
            REMOVE.append(k)
    cherry = [({"item": "vinery:dark_cherry_planks"}, {"item": "minecraft:cherry_planks"}),
              ({"item": "vinery:dark_cherry_slab"}, {"item": "minecraft:cherry_slab"}),
              ({"item": "vinery:dark_cherry_log"}, {"tag": "minecraft:cherry_logs"}),
              ({"item": "minecraft:iron_ingot"}, {"tag": "c:ingots/iron"}),
              ({"item": "minecraft:iron_nugget"}, {"tag": "c:nuggets/iron"})]
    for p in sorted(furn):
        REWRITE[f"vinery:{p}"] = cherry
        L(V, f"vinery:{p}", 1, "Vanilla cherry planks at the carpentry bench (was dark cherry)", "recipe",
          "exile:carpentry_bench", "construction", 5, "datapack", kind="block",
          notes="Vinery's cellar furniture, kept on vanilla cherry wood; furniture row" if p not in ("dark_cherry_beam", "dark_cherry_floorboard") else "Building block, kept on vanilla cherry wood")
    REPLACE["vinery:fermentation_barrel"] = {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "key": {"i": {"tag": "c:ingots/iron"}, "p": {"tag": "minecraft:planks"}},
        "pattern": ["pip", "p p", "pip"], "result": {"count": 1, "id": "vinery:fermentation_barrel"}}
    REPLACE["vinery:wine_bottle"] = {
        "type": "minecraft:crafting_shaped", "group": "wine_bottle", "key": {"#": {"item": "minecraft:glass_bottle"}},
        "pattern": ["#", "#"], "result": {"count": 2, "id": "vinery:wine_bottle"}}
    # building and decor
    for i in ("dirt_slab", "coarse_dirt_slab", "grass_slab", "dirt_path_slab"):
        L(V, f"vinery:{i}", 0, "Three of the block", "keep", "exile:workbench", "construction", 1, kind="block")
    L(V, "vinery:stackable_log", 0, "Logs and a stick", "keep", "exile:carpentry_bench", "construction", 1, kind="block",
      notes="Log pile decor; furniture row")
    L(V, "vinery:storage_pot", 1, "Spruce slabs at the carpentry bench", "keep", "exile:carpentry_bench", "construction", 5,
      kind="block", notes="Furniture row")
    L(V, "vinery:wine_box", 1, "Glass pane and wooden slabs at the carpentry bench", "keep", "exile:carpentry_bench",
      "construction", 5, kind="block", notes="Bottle display; wine ages in it; furniture row")
    L(V, "vinery:window*", 1, "Glass and dyes (stained glass, Act 1)", "keep", "exile:workbench", "construction", 5,
      kind="block")
    L(V, "vinery:*_standard", 1, "Reward for every Vinery advancement (two banners)", "gate", mech="config", kind="block",
      notes="Trophy (furniture row). Its area buff is off by config; the netherite smithing copy is removed (a duplicator)")
    REMOVE.append("vinery:banner_from_smithing_table")
    for i in ("winemaker_apron", "winemaker_leggings", "winemaker_boots"):
        L(V, f"vinery:{i}", "-", "Gear rule: armour is Tinkers", "cut", mech="datapack", repl="Tinkers armour (gear family)")
        REMOVE.append(f"vinery:{i}")
    L(V, "vinery:straw_hat", 0, "Red wool and wheat", "hook", "exile:loom", "tailoring", 1, "core-hook",
      "exile_core vanity slot", notes="A hat, like Alex's Mobs' hats (fauna); info tooltips never need it (config default)")
    L(V, "vinery:*_spawn_egg", 0, "Creative only", "hide")
    L(V, "mob:vinery:wandering_winemaker", "-", "Off by config", "cut", mech="config",
      repl="exile_commons merchants (MerchantCircuits.replaceWanderingTraders)", kind="mob",
      notes="Commons merchants carry the wine trades in coins (request to exile_commons)")
    L(V, "mob:vinery:mule", "-", "Off by config (came with the winemaker)", "cut", mech="config", repl="minecraft:mule", kind="mob")
    L(V, "mechanic:vinery:winemaker_villager", 1, "Villagers take the job at a fermentation barrel", "config", mech="config",
      kind="mechanic", notes="All five trade levels emptied (rule 8: no emerald trades); Commons townsfolk sell wine for coins (request)")
    L(V, "mechanic:vinery:wine_aging", 1, "Bottles age in racks, the wine box and shelves; faster in a roofed cellar",
      "keep", kind="mechanic", notes="Vinery's own verb: a year is 24 days; every 6 years adds a level (max 5). Kept as shipped")
    L(V, "effect:vinery:*", 1, "Drinking wine", "hook", mech="config", kind="effect",
      repl="Exile Core strips food-sourced mob effects (#84), wine exempt",
      notes="Kept, because aging strengthens them (design call); experience effect removed (rule 8); cider, apple wine and mead entries dropped (merged)")
    L(V, "recipe:vinery:wine_fermentation/*", 1, "Fermentation barrel: juice base, ingredients, a wine bottle", "gate",
      "vinery:fermentation_barrel", "cooking", 5, kind="recipe", notes="Cooking XP when the barrel finishes: hook (#497)")
    L(V, "mechanic:vinery:tree_worldgen", "-", "Apple and cherry trees", "cut", mech="datapack", repl="dynamictrees",
      kind="mechanic", notes="biome_modifier add_apple_tree and add_cherry_tree set to neoforge:none; grape bushes kept")
    L(V, "config:vinery-common", 1, "Config", "config", mech="config", kind="config",
      notes="Wandering winemaker and mules off; villager trades empty; wine effects list trimmed; banner buff off")


# ===================================================================== Ocean's Delight (#577)
def oceans(IX):
    O = "oceansdelight"
    L(O, "oceansdelight:*", 1, "Fallback: Act 1 kitchen, Cooking 5", station="exile:kitchen", skill="cooking", level=5,
      notes="Fallback for every Ocean's Delight id; specific rows below")
    dish("oceansdelight:tentacles", 0, "drop", "squid or glow squid killed with a dagger (FD knife tag)",
         food(80, 0, 4, 1, 1, "raw", "raw_fish", poison=0.1, variety="squid"),
         notes="Farmer's Delight loot modifiers in the mod; #farmersdelight:tools/knives holds the Tinkers dagger")
    dish("oceansdelight:cut_tentacles", 0, "cut", "tentacles (three)", food(30, 0, 2, 0, 0, "raw", "raw_fish", poison=0.1, variety="squid"))
    dish("oceansdelight:tentacle_on_a_stick", 0, "craft", "tentacles and a stick", food(80, 0, 4, 1, 1, "raw", "raw_fish", poison=0.1, variety="squid"))
    dish("oceansdelight:baked_tentacle_on_a_stick", 0, "campfire", "tentacle on a stick", food(180, 0, 7, 2, 1, "campfire", "cooked", variety="squid"))
    dish("oceansdelight:stuffed_squid", 0, "craft", "tentacles, rice, kelp", food(220, 6, 4, 1, 3, "raw", "raw_fish", poison=0.1))
    dish("oceansdelight:cooked_stuffed_squid", 0, "campfire", "stuffed squid", food(420, 8, 8, 3, 3, "campfire", "cooked"))
    dish("oceansdelight:stuffed_cod", 0, "craft", "cod, kelp, onion, tomato, mushroom, rope (#c:ropes)",
         food(300, 4, 6, 2, 6, "raw", "raw_fish", poison=0.1), change="recipe", mech="datapack",
         notes="Took farmersdelight:rope (merged into supplementaries:rope); now #c:ropes")
    REWRITE["oceansdelight:stuffed_cod"] = [({"item": "farmersdelight:rope"}, {"tag": "c:ropes"})]
    dish("oceansdelight:cooked_stuffed_cod", 0, "campfire", "stuffed cod", food(550, 6, 10, 4, 6, "campfire", "cooked"))
    dish("oceansdelight:seagrass_salad", 0, "craft", "seagrass in a bowl", food(80, 2, 0, 0, 6, "raw", "fruit"))
    dish("oceansdelight:fugu_slice", 0, "cut", "a pufferfish (six slices)", food(60, 0, 3, 1, 0, "raw", "raw_fish", poison=0.6),
         notes="Badly cut fugu poisons: high poison chance")
    dish("oceansdelight:fugu_roll", 1, "craft", "two fugu slices and cooked rice", food(300, 6, 5, 1, 2, "cooked", "raw_fish", poison=0.2))
    dish("oceansdelight:honey_fried_kelp", 1, "pot", "dried kelp and honey", food(300, 10, 0, 1, 4, "cooked", "cooked"))
    dish("oceansdelight:braised_sea_pickle", 1, "pot", "sea pickle and two brown mushrooms", food(300, 4, 3, 1, 6, "cooked", "cooked"))
    dish("oceansdelight:kelp_encrusted_cod", 1, "pot", "cod slice, egg, kelp", food(400, 2, 8, 3, 4, "cooked", "cooked"))
    dish("oceansdelight:squid_rings", 1, "pot", "cut tentacles and dough", food(450, 10, 7, 4, 1, "cooked", "cooked", variety="squid"))
    dish("oceansdelight:guardian", 5, "drop", "every guardian (ocean monuments, the Elder Guardian's adds)",
         food(300, 0, 10, 3, 1, "raw", "raw_fish", poison=0.3), notes="Whole fish; cut into a tail")
    dish("oceansdelight:guardian_tail", 5, "cut", "a guardian", food(220, 0, 8, 2, 1, "raw", "raw_fish", poison=0.2))
    dish("oceansdelight:cooked_guardian_tail", 5, "campfire", "guardian tail", food(380, 0, 12, 4, 1, "campfire", "cooked"))
    dish("oceansdelight:guardian_soup", 5, "pot", "a guardian, onion, two eggs, two tomatoes (a feast pot)",
         food(3600, 32, 56, 24, 32, "complex", "cooked", table_effect="taut_line"), notes="Placed feast; four bowls")
    dish("oceansdelight:bowl_of_guardian_soup", 5, "pot", "served from the guardian soup",
         food(900, 8, 14, 6, 8, "complex", "cooked", table_effect="taut_line"))
    dish("oceansdelight:elder_guardian_slab", 5, "drop", "the Elder Guardian killed with a dagger (Act 5 boss)",
         food(900, 0, 36, 9, 9, "raw", "raw_fish", poison=0.2), notes="A slab of nine slices")
    dish("oceansdelight:elder_guardian_slice", 5, "cut", "the elder guardian slab (nine)", food(100, 0, 4, 1, 1, "raw", "raw_fish", poison=0.1))
    dish("oceansdelight:cooked_elder_guardian_slice", 5, "campfire", "elder guardian slice", food(170, 0, 7, 2, 1, "campfire", "cooked"))
    dish("oceansdelight:elder_guardian_roll", 5, "craft", "two slices and cooked rice", food(350, 6, 8, 2, 2, "cooked", "raw_fish"))
    dish("oceansdelight:cabbage_wrapped_elder_guardian", 5, "craft", "cooked slice, cabbage, onion, tomato",
         food(550, 6, 10, 3, 10, "cooked", "cooked"))
    L(O, "loot:farmersdelight:guardian_drop", 5, "Guardians drop a whole guardian", "keep", kind="loot",
      notes="Ocean's Delight ships its loot modifiers in the farmersdelight namespace; the knife ones read #farmersdelight:tools/knives")


# ===================================================================== Alex's Mobs Continued Delight (#575)
def amc(IX):
    A = "amcdelight"
    L(A, "amcdelight:*", 1, "Fallback: Act 1 kitchen, Cooking 5", station="exile:kitchen", skill="cooking", level=5,
      notes="Fallback for every Alex's Mobs Delight id; specific rows below. Acts follow each source mob's act (fauna.csv)")
    raw = lambda c, p, poison=0.3, **x: food(c, 0, p, max(1, p // 4), 0, "raw", "raw_meat", poison=poison, **x)
    ckd = lambda c, p, **x: food(c, 0, p, max(1, p // 3), 0, "campfire", "cooked", **x)
    cuts = [("game_cut", 1, "herd game with no meat drop of their own (butchery)"),
            ("predator_cut", 1, "grizzly, snow leopard, sea bear, maned wolf, Tasmanian devil (butchery)"),
            ("fowl_cut", 0, "blue jay, bald eagle (butchery)"), ("reptile_cut", 1, "Komodo dragon, snapping turtle (butchery)"),
            ("small_game_cut", 1, "monkeys, sugar glider, rain frog (butchery); or cut from game and predator cuts"),
            ("kangaroo_cuts", 1, "kangaroo meat, cut"), ("moose_cuts", 2, "moose ribs, cut")]
    for c, a, src in cuts:
        dish(f"amcdelight:{c}", a, "drop" if "butchery" in src else "cut", src, raw(110, 5))
        cc = "cooked_" + c
        dish(f"amcdelight:{cc}", a, "campfire", c.replace("_", " "), ckd(160, 7))
    for c, a, src, grp in (("fish_fillet", 1, "blobfish, flying fish, shark steak, pupfish", "raw_fish"),
                           ("catfish_slice", 0, "raw catfish", "raw_fish"), ("lobster_meat", 3, "lobster tail", "raw_fish"),
                           ("shark_steak", 3, "sharks (butchery)", "raw_fish"), ("cosmic_cod_slice", 8, "cosmic cod", "raw_fish")):
        dish(f"amcdelight:{c}", a, "drop" if "butchery" in src else "cut", src,
             food(100, 0, 4, 1, 1, "raw", grp, poison=0.1))
        if c != "cosmic_cod_slice":
            dish(f"amcdelight:cooked_{c}", a, "campfire" if c != "lobster_meat" else "cut",
                 c.replace("_", " ") if c != "lobster_meat" else "cooked lobster tail, or campfire",
                 food(150, 0, 6, 2, 1, "campfire", "cooked"))
    dish("amcdelight:calamari", 3, "drop", "giant squid and mimic octopus (butchery)",
         food(90, 0, 4, 1, 1, "raw", "raw_fish", poison=0.1, variety="squid"))
    dish("amcdelight:fried_calamari", 3, "campfire", "calamari", food(250, 4, 7, 4, 1, "campfire", "cooked", variety="squid"))
    dish("amcdelight:blubber", 3, "drop", "whales (butchery)", food(200, 0, 1, 12, 1, "raw", "raw_meat", poison=0.2))
    dish("amcdelight:rendered_blubber", 3, "campfire", "blubber", food(300, 0, 2, 14, 1, "campfire", "cooked"))
    L(A, "amcdelight:animal_fat", 1, "Merged", "merge", mech="datapack", repl="naturalist:fat",
      notes="One fat (lard and blubber, fauna family). Cutting blubber, game and predator cuts gives naturalist:fat; confit and jerky take it")
    fat = [({"id": "amcdelight:animal_fat"}, {"id": "naturalist:fat"}), ({"item": "amcdelight:animal_fat"}, {"item": "naturalist:fat"})]
    for r in ("cutting/blubber_to_fat", "cutting/game_cut", "cutting/predator_cut", "cooking/farseer_confit", "tendon_jerky"):
        REWRITE[f"amcdelight:{r}"] = fat
    dish("amcdelight:sliced_banana", 0, "cut", "a banana (three slices)", food(40, 5, 0, 0, 2, "raw", "fruit"))
    dish("amcdelight:banana_bread", 0, "craft", "sliced banana, sugar, wheat", food(500, 18, 3, 2, 3, "cooked", "bread"))
    dish("amcdelight:bug_skewer", 1, "craft", "maggot, centipede leg, mosquito larva, a stick",
         food(150, 1, 6, 2, 0, "raw", "raw_meat", poison=0.3))
    dish("amcdelight:flying_fish_roll", 3, "craft", "flying fish, cooked rice, dried kelp", food(300, 6, 5, 1, 2, "cooked", "raw_fish"))
    dish("amcdelight:tendon_jerky", 3, "craft", "elastic tendon (murmur), cooked predator cut, fat (naturalist:fat)",
         food(400, 0, 14, 6, 0, "cooked", "preserved", variety="jerky"), change="recipe", mech="datapack",
         notes="Animal fat merged into naturalist:fat; ask #c:foods/jerky")
    pot = [("catfish_gumbo", 1, "cooked catfish slice, rice, onion, tomato", food(700, 10, 10, 5, 8, "cooked", "cooked")),
           ("emu_omelette", 1, "emu egg, onion, tomato, cabbage leaf", food(650, 4, 12, 10, 6, "cooked", "cooked", variety="omelette")),
           ("gongylidia_risotto", 1, "gongylidia (leafcutter ants), rice, onion, milk", food(750, 16, 6, 5, 6, "cooked", "cooked")),
           ("serpent_soup", 1, "cooked reptile cut, shed snake skin, onion, carrot", food(600, 6, 10, 4, 8, "cooked", "cooked")),
           ("jungle_fruit_bowl", 1, "sliced banana, sweet berries, apple, melon", food(300, 12, 1, 0, 14, "cooked", "fruit", variety="fruit_salad")),
           ("kangaroo_stew", 2, "cooked kangaroo cuts, carrot, potato, onion", food(1000, 10, 16, 8, 12, "complex", "cooked", table_effect="warm_belly")),
           ("moose_roast", 2, "cooked moose cuts, tomato, onion, potato", food(1100, 10, 18, 10, 10, "complex", "cooked", table_effect="sure_foot")),
           ("tiger_curry", 2, "cooked predator cut, onion, red mushroom, sweet berries", food(1000, 10, 16, 8, 10, "complex", "cooked", table_effect="warm_belly")),
           ("lobster_bisque", 3, "cooked lobster meat, milk, tomato, onion", food(950, 8, 14, 10, 8, "complex", "cooked", table_effect="taut_line")),
           ("orca_platter", 3, "rendered blubber, cooked fish fillet, cooked shark steak, kelp", food(1200, 2, 20, 16, 4, "complex", "cooked", table_effect="taut_line")),
           ("rainbow_jelly_parfait", 3, "rainbow jelly (comb jelly), milk, sweet berries", food(450, 14, 3, 3, 4, "cooked", "cooked")),
           ("sunbird_roast", 4, "cooked fowl cut, glowstone dust (Act 4), golden carrot, onion", food(1100, 8, 18, 8, 10, "complex", "cooked", table_effect="sure_foot")),
           ("hemolymph_jelly", 5, "hemolymph sac (warped mosco), sugar, slime ball, maggot", food(400, 14, 4, 1, 2, "cooked", "cooked")),
           ("soul_broth", 5, "soul heart (soul vulture), cooked game cut, nether wart, mushroom", food(1000, 6, 16, 8, 8, "complex", "cooked", table_effect="warm_belly")),
           ("straddlite_stew", 5, "straddlite (straddler), cooked reptile cut, crimson fungus, magma cream", food(1100, 6, 18, 10, 6, "complex", "cooked", table_effect="sure_foot")),
           ("farseer_confit", 6, "farseer arm, fat (naturalist:fat), cooked small game cut, ender pearl", food(1200, 2, 20, 16, 4, "complex", "cooked", table_effect="keen_nose")),
           ("cosmic_chowder", 8, "cosmic cod slice, potato, milk, chorus fruit", food(1100, 12, 16, 8, 8, "complex", "cooked", table_effect="taut_line")),
           ("mimicream_trifle", 8, "mimicream (mimicube), sliced banana, sugar, sweet berries", food(900, 24, 4, 8, 8, "complex", "cooked", table_effect="steady_hands")),
           ("void_worm_terrine", 8, "void worm eye, cooked predator cut, chorus fruit, ender pearl", food(1300, 4, 22, 14, 6, "complex", "cooked", table_effect="keen_nose"))]
    for d, a, src, f in pot:
        extra = dict(change="recipe", mech="datapack", notes="Animal fat merged into naturalist:fat") if d == "farseer_confit" else {}
        dish(f"amcdelight:{d}", a, "pot", src, f, **extra)
    L(A, "mechanic:amcdelight:butchery", 0, "Alex's Mobs animals with no meat drop a raw cut (config, kept)", "keep",
      kind="mechanic", notes="Hunting feeds the kitchen; drops are the mod's code, chance and max as shipped")
    L(A, "config:amcdelight", 0, "Config", "config", mech="config", kind="config",
      notes="alwaysEdible off (eat only when hungry, like every food); dish effects off (no food buffs: table effects in exile/foods)")


# ===================================================================== Alex's Caves Continued Delight (#575)
def acc(IX):
    C = "accdelight"
    L(C, "accdelight:*", CAVE["primordial"], "Fallback: Alex's Caves kitchen, the Primordial Caves' act", station="exile:kitchen", skill="cooking",
      level=15, notes="Fallback for every Alex's Caves Delight id. Cave acts follow the depths family (#574)")
    P, M, K, AB, T, F = CAVE["primordial"], CAVE["magnetic"], CAVE["candy"], CAVE["abyssal"], CAVE["toxic"], CAVE["forlorn"]
    meats = [("saurian_cutlet", P, "cut", "dinosaur chop (two)", "raw_meat"),
             ("irradiated_cut", T, "drop", "Toxic Caves mobs (butchery)", "raw_meat"),
             ("abyssal_fillet", AB, "cut", "lanternfish, tripodfish, sea pig", "raw_fish"),
             ("gloom_cut", F, "drop", "Forlorn Hollows mobs (butchery)", "raw_meat"),
             ("vesper_strips", F, "cut", "vesper wing", "raw_meat"),
             ("radgill_fillet", T, "cut", "radgill", "raw_fish"),
             ("trilocaris_meat", P, "cut", "trilocaris tail", "raw_fish")]
    for m, a, how, src, grp in meats:
        pois = 0.5 if "irradiated" in m else 0.2
        dish(f"accdelight:{m}", a, how, src, food(110, 0, 5, 1, 0, "raw", grp, poison=pois))
        dish(f"accdelight:cooked_{m}", a, "campfire", m.replace("_", " ") + " (or cut from the cooked whole)",
             food(160, 0, 7, 2, 0, "campfire", "cooked"))
    dish("accdelight:grub_meat", AB, "drop", "gossamer worms of the Abyssal Chasm (butchery)", food(90, 1, 4, 1, 0, "raw", "raw_meat", poison=0.3))
    dish("accdelight:roasted_grub_meat", AB, "campfire", "grub meat", food(150, 1, 6, 2, 0, "campfire", "cooked"))
    dish("accdelight:grub_skewer", T, "craft", "roasted grub meat, toxic paste, a stick", food(300, 2, 10, 3, 0, "cooked", "cooked"))
    dish("accdelight:bone_marrow", P, "cut", "heavy bone (two)", food(200, 0, 3, 12, 1, "raw", "raw_meat", poison=0.1))
    L(C, "accdelight:cave_tallow", F, "Merged", "merge", mech="datapack", repl="naturalist:fat",
      notes="One fat. Cutting gloom cuts and vesper strips gives naturalist:fat; confit and jerky take it")
    fat = [({"id": "accdelight:cave_tallow"}, {"id": "naturalist:fat"}), ({"item": "accdelight:cave_tallow"}, {"item": "naturalist:fat"})]
    for r in ("cutting/gloom_cut_to_tallow", "cutting/vesper_strips_to_tallow", "cooking/gloom_confit"):
        REWRITE[f"accdelight:{r}"] = fat
    REWRITE["accdelight:cooking/gloom_confit"] = fat + [
        ({"item": "accdelight:cooked_vesper_strips"},
         {"type": "neoforge:compound", "children": [{"item": "accdelight:cooked_vesper_strips"},
                                                     {"item": "accdelight:cooked_gloom_cut"}]})]
    REWRITE["accdelight:radgill_jerky"] = fat + [({"item": "alexscaves:sulfur_dust"}, {"tag": "c:dusts/sulfur"})]
    REWRITE["accdelight:cooking/irradiated_goulash"] = [({"item": "alexscaves:uranium_shard"}, {"tag": "c:nuggets/uranium"})]
    REWRITE["accdelight:cooking/magnetic_marrow_stew"] = [({"item": "minecraft:iron_nugget"}, {"tag": "c:nuggets/iron"})]
    dish("accdelight:radgill_jerky", T, "craft", "cooked radgill fillet, fat (naturalist:fat), sulfur (#c:dusts/sulfur)",
         food(400, 0, 14, 6, 0, "cooked", "preserved", variety="jerky"), change="recipe", mech="datapack",
         notes="Tallow merged into naturalist:fat; sulfur by tag (one sulfur)")
    dish("accdelight:candied_nut_brittle", K, "craft", "pine nuts, caramel (caramel cube), sugar", food(350, 16, 3, 6, 1, "cooked", "preserved"))
    dish("accdelight:caramel_apple_slices", K, "cut", "a caramel apple (three)", food(120, 7, 0, 1, 2, "raw", "fruit"))
    dish("accdelight:pewen_nut_loaf", P, "craft", "pine nuts, pewen sap, wheat", food(550, 18, 4, 4, 2, "cooked", "bread"))
    pot = [("pewen_porridge", P, "pine nuts, wheat, pewen sap, sugar", food(500, 16, 3, 3, 2, "cooked", "cooked")),
           ("primordial_stew", P, "cooked saurian cutlet, carrot, potato, onion", food(1000, 10, 16, 8, 12, "complex", "cooked", table_effect="warm_belly")),
           ("saurian_roast", P, "cooked saurian cutlet, bone marrow, onion, baked potato", food(1200, 10, 18, 14, 8, "complex", "cooked", table_effect="sure_foot")),
           ("tremor_roast", P, "cooked saurian cutlet, tough hide, onion, red mushroom", food(1100, 6, 18, 10, 6, "complex", "cooked", table_effect="sure_foot")),
           ("trilocaris_boil", P, "cooked trilocaris meat, kelp, onion, carrot", food(650, 6, 10, 3, 8, "cooked", "cooked")),
           ("magnetic_marrow_stew", M, "bone marrow, cooked saurian cutlet, raw scarlet neodymium, iron nugget (#c:nuggets/iron)", food(1000, 4, 16, 12, 6, "complex", "cooked", table_effect="steady_hands")),
           ("peppermint_parfait", K, "peppermint powder, pink gelatin, sugar, caramel apple slices", food(450, 20, 2, 3, 2, "cooked", "cooked")),
           ("mussel_soup", AB, "cooked mussel, marine snow, onion, kelp", food(550, 4, 9, 3, 6, "cooked", "cooked")),
           ("abyssal_chowder", AB, "cooked abyssal fillet, cooked mussel, potato, onion", food(950, 10, 14, 8, 6, "complex", "cooked", table_effect="taut_line")),
           ("deepsight_broth", AB, "cooked abyssal fillet, pearl, glow ink sac, marine snow", food(900, 4, 14, 6, 8, "complex", "cooked", table_effect="keen_nose")),
           ("hullbreaker_platter", AB, "cooked abyssal fillet, sea glass shards, pearl, kelp", food(1100, 4, 18, 10, 6, "complex", "cooked", table_effect="taut_line")),
           ("gloom_confit", CAVE["forsaken"], "cooked vesper strips or cooked gloom cut, fat (naturalist:fat), pure darkness (the Forsaken), moth dust", food(1200, 2, 20, 16, 4, "complex", "cooked", table_effect="keen_nose")),
           ("irradiated_goulash", 8, "cooked irradiated cut, uranium (#c:nuggets/uranium, Act 8), toxic paste, onion", food(1000, 6, 16, 8, 8, "complex", "cooked", table_effect="warm_belly", poison=0.3))]
    for d, a, src, f in pot:
        extra = {}
        if d in ("gloom_confit", "irradiated_goulash", "magnetic_marrow_stew"):
            extra = dict(change="recipe", mech="datapack", notes={"gloom_confit": "Tallow merged into naturalist:fat",
                         "irradiated_goulash": "Uranium by tag (one uranium, #574); uranium is an Act 8 material",
                         "magnetic_marrow_stew": "Iron nugget by tag"}[d])
        dish(f"accdelight:{d}", a, "pot", src, f, **extra)
    L(C, "mechanic:accdelight:butchery", P, "Alex's Caves mobs with no food drop a raw cut (config, kept)", "keep", kind="mechanic")
    L(C, "config:accdelight", P, "Config", "config", mech="config", kind="config",
      notes="Dish effects off (no food buffs); raw-meal sickness off (Exile Core's raw-food poison chance does that job)")


# ===================================================================== Create Cafe holes (food family's own mod)
def cafe(IX):
    lav = "createcafe:mixing/lavender_tea_mixing"
    REWRITE_EXTRA[lav] = ([({"item": "biomesoplenty:lavender"}, {"item": "minecraft:lilac"}),
                           ({"fluid": "createcafe:melted_sugar"}, {"fluid": "create_confectionery:caramel"})], {"_drop_conditions": True})
    for r in ("createcafe:mixing/lavender_tea_mixing2", "createcafe:mixing/lavender_tea_mixing3",
              "createcafe:mixing/grape_tea_mixing2", "createcafe:mixing/grapes_tea_mixing",
              "createcafe:mixing/grapes_tea_mixing2"):
        REMOVE.append(r)
    REWRITE_EXTRA["createcafe:mixing/grape_tea_mixing"] = (
        [({"tag": "c:foods/grape"}, {"tag": "c:grapes"}), ({"fluid": "createcafe:melted_sugar"}, {"fluid": "create_confectionery:caramel"})],
        {"_drop_conditions": True})
    g = dict(act="3", change="keep", mechanism="datapack", gate="Mixer (heated): grapes (#c:grapes, Vinery), milk, caramel",
             notes="Vinery's grapes fill it (wave 4): grape_tea_mixing takes #c:grapes; the three copies of it are removed")
    CAFE_ROW_EDITS["createcafe:grape_tea*"] = g
    CAFE_ROW_EDITS["createcafe:grape_milk_tea"] = dict(g, gate="Filled from grape tea")
    lv = dict(act="3", change="keep", mechanism="datapack", gate="Mixer (heated): lilac, milk, caramel",
              notes="Lavender is not in the pack; lilac (the vanilla purple flower) stands in (wave 4). Druidcraft and Abundance copies removed")
    CAFE_ROW_EDITS["createcafe:lavender_tea*"] = lv
    CAFE_ROW_EDITS["createcafe:lavender_milk_tea"] = dict(lv, gate="Filled from lavender tea")


def rows():
    return ROWS


# ===================================================================== Exile Core skill XP, furniture, configs
SKILL_XP_VINERY = {"skill": "farming", "entries": {f"vinery:{b}": {"xp": 3, "calories": 2} for b in BUSHES}}
# Bushes only: they carry an age property, so only a ripe bush pays. Stems and lattices may not (placing and
# breaking one would train Farming), so grapes grown on them wait for RightClickHarvest's harvest XP (#101).

FURNITURE_VINERY = {}
for _w in WOODS:
    _a = WOOD_ACT.get(_w, 1)
    FURNITURE_VINERY[f"vinery:{_w}_lattice"] = {"category": "decor", "value": 1, "room": "any", "act": _a}
    for _s, _v in (("small", 2), ("mid", 3), ("big", 4)):
        FURNITURE_VINERY[f"vinery:{_w}_wine_rack_{_s}"] = {"category": "storage", "value": _v, "room": "kitchen", "act": _a}
for _i, _c, _v, _r in (("dark_cherry_table", "table", 3, "any"), ("dark_cherry_big_table", "table", 4, "any"),
                       ("dark_cherry_chair", "seat", 3, "any"), ("dark_cherry_cabinet", "storage", 4, "kitchen"),
                       ("dark_cherry_drawer", "storage", 4, "any"), ("dark_cherry_shelf", "shelf", 4, "kitchen"),
                       ("dark_cherry_barrel", "storage", 3, "kitchen"), ("wine_box", "storage", 3, "kitchen"),
                       ("storage_pot", "storage", 2, "kitchen"), ("vinery_standard", "trophy", 4, "any"),
                       ("vinery_wall_standard", "trophy", 4, "any")):
    FURNITURE_VINERY[f"vinery:{_i}"] = {"category": _c, "value": _v, "room": _r, "act": 1}
FURNITURE_VINERY["vinery:stackable_log"] = {"category": "decor", "value": 1, "room": "any", "act": 0}

_EFFECTS = ["vinery:glowing_wine|minecraft:glowing|0|1800", "vinery:solaris_wine|minecraft:health_boost|0|1800",
            "vinery:kelp_cider|vinery:water_walker|0|1800", "vinery:eiswein|vinery:frosty_armor|0|1800",
            "vinery:aegis_wine|vinery:armor_effect|0|1800", "vinery:villagers_fright|minecraft:bad_omen|0|1800",
            "vinery:clark_wine|vinery:double_jump|0|1800", "vinery:jellie_wine|vinery:jellie|0|1800",
            "vinery:noir_wine|minecraft:jump_boost|0|1800", "vinery:red_wine|minecraft:slow_falling|0|1800",
            "vinery:strad_wine|minecraft:night_vision|0|1800", "vinery:cherry_wine|minecraft:invisibility|0|1800",
            "vinery:cristel_wine|minecraft:water_breathing|0|1800", "vinery:lilitu_wine|vinery:party_effect|0|1800",
            "vinery:jo_special_mixture|vinery:climbing_effect|0|1800", "vinery:bolvar_wine|vinery:lava_walker|0|1800",
            "vinery:magnetic_wine|vinery:magnet|0|1800", "vinery:stal_wine|vinery:health_effect|0|1800",
            "vinery:chenet_wine|vinery:climbing_effect|0|1800", "vinery:chorus_wine|vinery:teleport|0|10",
            "vinery:creepers_crush|vinery:creeper_effect|0|100", "vinery:mellohi_wine|minecraft:instant_health|0|1"]
_trades = "\n".join(f"\tlevel{n}Trades = []" for n in range(1, 6))
CONFIGS = {
    "vinery-common.toml": (
        "# Pack changes only (food family, #572; docs/progression/families/food.md). NeoForge fills in the rest.\n\n"
        "[Wine]\n"
        "\t# The shipped list minus apple cider, apple wine and mead (merged into Farmer's Delight cider and Brewin' and\n"
        "\t# Chewin' mead) and Mojang Noir's experience effect (rule 8: no vanilla XP). Aging still strengthens the rest.\n"
        "\teffects = [" + ", ".join(f'"{e}"' for e in _EFFECTS) + "]\n\n"
        "[\"Wandering Trader\"]\n"
        "\t# Off: Exile Commons merchants replace wandering traders (MerchantCircuits.replaceWanderingTraders)\n"
        "\tspawnChance = 0\n\tspawnWithMules = false\n\n"
        "[\"Villager Trades\"]\n"
        "\t# Rule 8: no emerald trades; townsfolk sell wine for coins (Exile Commons)\n" + _trades + "\n\n"
        "[Effects]\n\n\t[Effects.\"Completionist Banner Effect\"]\n"
        "\t\t# A banner is decor, not a buff aura\n\t\tbannerGiveEffect = false\n"),
    "amcdelight.json": (
        '{\n  "food": {\n    "// pack": "Eat only when hungry, like every other food (Exile Core calories and stomach)",\n'
        '    "alwaysEdible": false\n  },\n  "dishes": {\n'
        '    "// pack": "No food buffs: complex dishes carry Exile Core table effects instead (exile/foods/amcdelight.json, #84)",\n'
        '    "dishEffects": false\n  }\n}\n'),
    "accdelight.json": (
        '{\n  "dishes": {\n'
        '    "// pack": "No food buffs: complex dishes carry Exile Core table effects instead (exile/foods/accdelight.json, #84)",\n'
        '    "dishEffects": false\n  },\n  "rawFood": {\n'
        '    "// pack": "Exile Core rolls raw-food poison per food row; one mechanism",\n'
        '    "rawMealSickness": false\n  }\n}\n'),
}
