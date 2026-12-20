#!/usr/bin/env python3
"""Fit the mods the ledger had ids for but no rows (coverage, 2026-12-01). Safe to re-run: rows are upserted by item.

    python3 -I tools/progression/generators/_waves/fit_unplaced_1201.py <index dir>

The index dir is a content index (tools/progression/index_jars.py / index_pack.sh). Stdlib only. Writes rows into the
family CSVs through ledger_rows.upsert (other rows are kept byte for byte):

  fishing.csv   Fish of Thieves' fish, live-fish buckets, variants, baits, fish bone; its plaques cut to Tide's display
  food.csv      Fish of Thieves' cooked fish and fruit; Display Delight's plated dishes (act of the dish they show)
  nature.csv    Fish of Thieves' coconut wood, banana, pineapple, pomegranate, mango leftovers, flowers
  decor.csv     Terramity's ported blocks; Fish of Thieves' pottery sherds
  late-tech.csv Cyberspace (Act 7, Ian 2026-11-29)
  storage.csv   ME Requester
  vanilla.csv   Trading Post (cut)
  ars.csv       Sauce Library and Starbuncle Mania ids (library / compat only)
  aether.csv    Deep Aether ids (compat only; the mod is not installed)
  fauna.csv     Teal Lib's mannequin

The calls are in docs/progression/DESIGN-CALLS.md, "Unledgered mods fitted (2026-12-01)".
"""
import collections
import fnmatch
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
PROG = os.path.normpath(os.path.join(HERE, "../.."))
sys.path.insert(0, PROG)
import build  # noqa: E402  (load_index, read_rows, expand)
from ledger_rows import upsert  # noqa: E402

LEDGER = os.path.join(build.ROOT, "docs/progression/ledger")
ROWS = collections.defaultdict(list)  # family -> rows, in write order (wildcards before the rows that override them)
NAMES, BLOCKS = {}, set()


def name_of(i):
    return NAMES.get(i) or i.split(":", 1)[1].split("/")[-1].replace("_", " ").title()


def add(fam, item, act, gate, change="keep", notes="", station="", skill="", level="", mech="none", rb="", name=None,
        kind=None):
    ROWS[fam].append({"mod": item.split(":")[0], "item": item, "name": name if name is not None else name_of(item),
                      "kind": kind or ("block" if item in BLOCKS else "item"), "act": str(act), "gate": gate,
                      "station": station, "skill": skill, "level": str(level), "change": change, "mechanism": mech,
                      "replaced_by": rb, "notes": notes})


def hide(fam, item, why, act=0, name=None):
    add(fam, item, act, why, "hide", why, name=name)


def load_names(idx_dir):
    for f in os.listdir(idx_dir):
        if not f.endswith(".json"):
            continue
        try:
            d = json.load(open(os.path.join(idx_dir, f), encoding="utf-8"))
        except ValueError:
            continue
        for k, v in d.get("lang", {}).items():
            p = k.split(".")
            if p[0] in ("item", "block") and len(p) == 3:
                NAMES.setdefault(f"{p[1]}:{p[2]}", v)
        BLOCKS.update(d.get("blocks", []))


# ---------------------------------------------------------------- Fish of Thieves
FISH = {  # fish -> (act, where it lives, how Tide's rod finds it)
    "splashtail": (0, "open ocean", "salt water above y40"),
    "plentifin": (0, "open ocean", "salt water above y40"),
    "ancientscale": (0, "open ocean and ocean ruins", "salt water above y40"),
    "islehopper": (0, "coasts", "coastal salt water"),
    "pondie": (0, "rivers and lakes", "fresh water above y40"),
    "wildsplash": (0, "jungle rivers", "jungle fresh water"),
    "devilfish": (1, "dripstone caves below y40", "cave water below y40"),
    "stormfish": (0, "any water in a thunderstorm", "thunderstorms only"),
    "battlegill": (1, "ocean monuments and pillager outposts", "inside those structures"),
    "wrecker": (1, "shipwrecks and ocean ruined portals", "inside those structures"),
}
WOODS = ["acacia", "bamboo", "birch", "cherry", "coconut", "crimson", "dark_oak", "jungle", "mangrove", "oak", "spruce",
         "warped"]
FRAMES = ["", "copper_frame_", "iron_frame_", "golden_frame_", "gilded_"]
WOOD_SET = ["coconut_log", "coconut_wood", "stripped_coconut_log", "stripped_coconut_wood", "coconut_planks",
            "coconut_stairs", "coconut_slab", "coconut_fence", "coconut_fence_gate", "coconut_door", "coconut_trapdoor",
            "coconut_button", "coconut_pressure_plate", "coconut_sign", "coconut_wall_sign", "coconut_boat",
            "coconut_chest_boat"]
PALM_SEGMENTS = ["small_coconut_log", "medium_coconut_log", "small_top_coconut_log", "coconut_fruit_growable_log",
                 "small_coconut_wood", "medium_coconut_wood", "stripped_small_coconut_log",
                 "stripped_small_coconut_wood", "stripped_medium_coconut_log", "stripped_medium_coconut_wood",
                 "vertical_coconut_fronds", "coconut_fruit"]


def fish_of_thieves(ids, pack):
    ns = "fishofthieves"
    real = {i for i in ids if i in NAMES}  # FoT's variant ids are item models with no name: not items
    f = "fishing"
    add(f, f"{ns}:*_bucket", 0, "A water bucket used on a live Fish of Thieves fish", name="Live-fish buckets",
        notes="verb: collect: carries a live fish, its colour variant kept, to a Better Fish Tanks tank or a pond "
              "(the Terraria-style terrarium); act of the water it swims in")
    add(f, f"{ns}:*_spawn_egg", 0, "Creative only", "hide", "Spawn eggs", name="Spawn eggs")
    for fish, (act, where, rod) in FISH.items():
        i = f"{ns}:{fish}"
        add(f, i, act, f"Live fish swim in {where}; Tide's rod hooks it in {rod}", skill="fishing", level=1,
            notes=f"verb: catch: a Tide catch (Tide's fishofthieves data) and a live fish to bucket or kill; raw food "
                  f"in #c:foods/raw_fish. Its Tide water tag is pending (DESIGN-CALLS 1201 call 2)")
        if act:
            add(f, f"{i}_bucket", act, f"A water bucket used on a live {fish} ({where})", notes="verb: collect: "
                "carries the live fish to a tank or pond")
    for i in sorted(ids - real):
        p = i.split(":")[1]
        base = p[:-len("_bucket")] if p.endswith("_bucket") else p
        fish = next((x for x in FISH if base.endswith("_" + x)), None)
        if fish:
            what = f"the {base.rsplit('_', 1)[0].replace('_', ' ')} {fish}" + (" in a bucket" if p.endswith("_bucket") else "")
            hide(f, i, f"Not an item: the item model of {what} (a variant component on {ns}:{fish})")
    hide(f, f"{ns}:shoal", "Not an item: the shoal entity's model id")
    for b, where in (("earthworms", "dirt and grass"), ("grubs", "dirt, sand and gravel"), ("leeches", "mud and clay")):
        add(f, f"{ns}:{b}", 0, f"Dug from {where} (Fish of Thieves' digging drops)", skill="fishing",
            notes="verb: bait: Tide's bait data (data/tide/bait/fishofthieves) makes the next bite come faster")
    add(f, f"{ns}:fish_bone", "-", "Cut: Dusty Decorations' fish bones are the fish skeleton", "cut", "Rule 1: a "
        "second decorative fish skeleton block; Dusty Decorations' (a marine-fossil find) stays. Its beach worldgen "
        "(biome modifier add_fish_bone) and live-fish drop should go too (DESIGN-CALLS 1201 call 1)", mech="datapack",
        rb="dustydecorations:fish_bones")
    for w in WOODS:
        for fr in FRAMES:
            i = f"{ns}:{fr}{w}_fish_plaque"
            add(f, i, "-", "Cut: Tide's fish display mounts a catch", "cut", "Rule 1 as crabbersdelight:fish_plaque: "
                "Tide's fish display (with the Trophy Mounts node) is the pack's fish mount; live fish go in Better "
                "Fish Tanks. The gilded frame also took an emerald (rule 8)", mech="datapack", rb="tide:fish_display")
    # food
    for fish, (act, _, _) in FISH.items():
        add("food", f"{ns}:cooked_{fish}", act, f"A raw {fish} over a campfire, in a smoker or a furnace",
            skill="cooking", level=1, notes="verb: eat: cooked fish (#c:foods/cooked_fish). Needs its food row "
                                            "(exile/foods), follow-up")
    add("food", f"{ns}:coconut", 0, "Coconut palm fronds (1 in 20) and felled crowns", skill="logging",
        notes="verb: eat: the coconut palm's own fruit (DESIGN-CALLS: each palm keeps its fruit)")
    add("food", f"{ns}:banana", 0, "Picked from a ripe banana cluster on its tropical island and in sparse jungle",
        skill="farming", level=1, notes="verb: eat: the banana plant's fruit (#c:fruits/sweet). oritech:banana from "
        "jungle leaves is a second banana: merge call in DESIGN-CALLS 1201 call 4")
    for c in ("underripe", "barely_ripe", "ripe"):
        add("food", f"{ns}:{c}_banana_cluster", 0, "Cut from a banana stem (silk touch keeps the cluster)",
            skill="farming", notes="verb: ripen: a cluster set down ripens to bananas")
    add("food", f"{ns}:pomegranate", 0, "Picked from wild pomegranate bushes in sparse jungle and on its island",
        skill="farming", level=1, notes="verb: eat: the pack's only pomegranate (#c:fruits/sweet); Create Cafe's "
        "pomegranate tea could come back on it (follow-up)")
    add("food", f"{ns}:guardian_fruit", 3, "Budding prismarized logs at Fish of Thieves' guardian fruit tree, beside "
        "ocean monuments", notes="verb: eat: a monument-side fruit (#c:fruits/sweet)")
    sl = "fruitsdelight:pineapple_slice" if "fruitsdelight:pineapple_slice" in pack else "fruitsdelight:pineapple"
    for i, rb in ((f"{ns}:pineapple", "fruitsdelight:pineapple"), (f"{ns}:crownless_pineapple", "fruitsdelight:pineapple"),
                  (f"{ns}:half_pineapple", sl), (f"{ns}:pineapple_seeds", "fruitsdelight:pineapple_sapling"),
                  (f"{ns}:pineapple_crown", "fruitsdelight:pineapple_sapling"),
                  (f"{ns}:ripe_pineapple_block", "fruitsdelight:pineapple"),
                  (f"{ns}:underripe_pineapple_block", "fruitsdelight:pineapple"),
                  (f"{ns}:crownless_ripe_pineapple_block", "fruitsdelight:pineapple")):
        add("food" if "block" not in i and "seeds" not in i and "crown" not in i else "nature", i, 0,
            "Wild pineapple patches on its island and in sparse jungle", "hook", "One pineapple (rule 1), as the "
            "mango (#1314): the wild plants should yield Fruits Delight's; until that loot change lands this stays "
            "playable (DESIGN-CALLS 1201 call 3)", skill="farming", mech="datapack", rb=rb)
    # nature
    n = "nature"
    for p in WOOD_SET:
        add(n, f"{ns}:{p}", 0, "Act 0 carpentry bench, Construction 1", station="exile:carpentry_bench",
            skill="construction", level=1, notes="verb: build: the coconut palm's wood (Dynamic Trees species "
            "exile_core:coconut_palm, #812)")
    for p in ("coconut_hanging_sign", "coconut_wall_hanging_sign"):
        add(n, f"{ns}:{p}", 1, "Act 1 carpentry bench, Construction 5", station="exile:carpentry_bench",
            skill="construction", level=5, notes="verb: build: a hanging sign of coconut wood")
    add(n, f"{ns}:coconut_fronds", 0, "The coconut palm's leaves; shears or silk touch", notes="verb: decorate: the "
        "palm's fronds (the species' primitive leaves)")
    for p in PALM_SEGMENTS:
        hide(n, f"{ns}:{p}", "Not grown: a segment of the static palm, which the Dynamic Trees coconut palm replaces")
    hide(n, f"{ns}:coconut_sapling", "Planted as exile_core:coconut_palm_seed: the species' sapling, hidden as Fruits "
         "Delight's are")
    add(n, f"{ns}:banana_shoots", 0, "Dug from a banana plant; planted on dirt", skill="farming",
        notes="verb: plant: grows a banana plant (a herb on a soft stem, kept static)")
    add(n, f"{ns}:potted_banana_shoots", 0, "Banana shoots in a flower pot", notes="verb: decorate")
    for p in ("banana_stem", "banana_leaves", "banana_blossom"):
        add(n, f"{ns}:{p}", 0, "Part of a banana plant on its island and in sparse jungle",
            notes="verb: decorate" + (": and a purple dye" if p == "banana_blossom" else ""))
    for p in ("banana_blossom_plant", "banana_shoots_plant", "banana_cluster_growable_stem", "vertical_banana_leaves",
              "underripe_banana_cluster_plant", "barely_ripe_banana_cluster_plant", "ripe_banana_cluster_plant",
              "pineapple_crop", "pomegranate_sapling", "mango_fruit", "hanging_mango_fruit", "mango_sapling",
              "mango_pit", "potted_mango_pit", "potted_mango_sapling"):
        hide(n, f"{ns}:{p}", "Not an item: a growth stage or placed form" if "mango" not in p else
             "The island mango is a Dynamic Trees species hanging Fruits Delight's mango (#1314); its seed is "
             "exile_core:thieves_mango_seed")
    add(n, f"{ns}:mango_leaves", 0, "The island mango's leaves; shears or silk touch",
        notes="verb: decorate: the island mango species' primitive leaves")
    for p in ("pomegranate_seeds", "pomegranate_plant", "tall_pomegranate_plant", "potted_pomegranate_plant",
              "potted_pomegranate_sapling"):
        add(n, f"{ns}:{p}", 0, "Wild pomegranate bushes; seeds planted on farmland" if "potted" not in p else
            "In a flower pot", skill="farming" if "potted" not in p else "",
            notes="verb: plant: grows pomegranates in season" if "potted" not in p else "verb: decorate")
    for p in ("light_blue_plumeria", "pink_plumeria", "white_plumeria", "tropical_monstera", "tropical_red_fern"):
        add(n, f"{ns}:{p}", 0, "Its tropical island and sparse jungle", notes="verb: decorate" +
            (": and a dye" if "plumeria" in p else ""))
        add(n, f"{ns}:potted_{p}", 0, "In a flower pot", notes="verb: decorate")
    for p in ("prismarized_log", "budding_prismarized_log"):
        add(n, f"{ns}:{p}", 3, "The guardian fruit tree beside ocean monuments", notes="verb: grow: " +
            ("buds guardian fruit" if p.startswith("budding") else "the guardian fruit tree's trunk"))
    for p in ("great_mouth", "kraken", "megalodon", "stormfish"):
        add("decor", f"{ns}:{p}_pottery_sherd", 1, "Archaeology (Fish of Thieves adds them to suspicious-block loot)",
            skill="exploration", level=5, notes="verb: decorate: a pattern for a decorated pot, as vanilla sherds")


# ---------------------------------------------------------------- Display Delight
DD_SOURCE = {"": "farmersdelight", "bnc": "brewinandchewin", "crd": "crabbersdelight", "ctd": "culturaldelights",
             "ed": "expandeddelight", "md": "minersdelight", "od": "oceansdelight"}
DD_ABSENT = {"abd": "Abnormals Delight", "acd": "Aquaculture Delight", "ad": "Alex's Delight", "cd": "Corn Delight",
             "df": "Delightful", "edd": "End's Delight", "erd": "Ender's Delight", "fd": "Festive Delight",
             "fr": "Farmer's Respite", "lm": "Let's Do Meals", "mnd": "My Nether's Delight", "nd": "Nether's Delight",
             "pd": "Pineapple Delight"}
DD_BASES = {"food_plate": "Wooden slabs", "small_food_plate": "Wooden slabs"}


def display_delight(ids, pack, per_id):
    ns, f = "displaydelight", "food"
    for pre, mod in DD_ABSENT.items():
        add(f, f"{ns}:{pre}_*", 0, f"Shows a dish from {mod}, which is not in the pack", "hide", kind="block",
            name=f"{mod} displays", notes="Its dish can never be placed")
    for p, how in DD_BASES.items():
        add(f, f"{ns}:{p}", 0, f"{how} in the grid", skill="construction", level=1,
            notes="verb: serve: a plate a dish is set on to show it on a table (Display Delight)")
    for p in ("bowl", "glass_showcase", "wood_showcase"):
        hide(f, f"{ns}:{p}", "No recipe ships: a base the mod places under a display, not crafted")
    stats = collections.Counter()
    for i in sorted(ids):
        p = i.split(":")[1]
        pre = p.split("_")[0]
        if pre in DD_ABSENT or p in DD_BASES or p in ("bowl", "glass_showcase", "wood_showcase"):
            continue
        src_ns = DD_SOURCE.get(pre) or DD_SOURCE[""]
        base = p[len(pre) + 1:] if pre in DD_SOURCE else p
        cands = [base] + [base[len(s):] for s in ("small_plated_", "plated_", "plate_of_", "bowl_of_")
                          if base.startswith(s)]
        cands += [c + sfx for c in list(cands) for sfx in ("_slice", "s")] + [c.replace("_side", "_slice") for c in cands]
        nss = [src_ns] + (["minecraft"] if src_ns == "farmersdelight" else [])
        dish = next((f"{n}:{c}" for c in cands for n in nss if f"{n}:{c}" in pack), None)
        src = per_id.get(dish) if dish else None
        if not dish:
            stats["no dish"] += 1
            hide(f, i, "Its dish is not in the pack")
        elif not src or src["change"] in ("cut", "hide", "merge"):
            stats["dish gone"] += 1
            hide(f, i, f"Its dish {dish} is " + ({"cut": "cut", "hide": "hidden", "merge": "merged away"}.get(
                src["change"]) if src else "unplaced") + " in the ledger")
        else:
            stats["kept"] += 1
            add(f, i, src["act"], f"A {name_of(dish)} set on a food plate", skill="cooking", level=1,
                notes=f"verb: serve: shows {dish} on a plate on a table; act of the dish")
    return stats


# ---------------------------------------------------------------- Terramity (our port)
def expand_all(rows, pool):
    """The ids of pool that rows name, exactly or by glob."""
    return {i for r in rows for i in pool if fnmatch.fnmatchcase(i, r["item"])}


def terramity(ids):
    ns, f = "terramity", "decor"
    mason = dict(station="exile:masonry_table", skill="construction")
    add(f, f"{ns}:*igneostone*", 2, "Mined in the Scorched Caves (Act 2), or cobblestone and netherrack; masonry "
        "table for cut forms", level=10, name="Igneostone family", notes="verb: build: the Scorched Caves' stone",
        **mason)
    add(f, f"{ns}:*moonstone*", 3, "Found in Terramity's structures until the Moondrill Cannon ports (#668 S1b); "
        "masonry table for cut forms", level=15, name="Moonstone family", notes="verb: build: the moon-quarried "
        "stone; the Moondrill Cannon is its one source once ported", **mason)
    add(f, f"{ns}:*reinforced*", 4, "Blackstone and polished blackstone (Act 4); masonry table for cut forms", level=22,
        name="Reinforced blackstone family", notes="verb: build: a Nether building stone", **mason)
    add(f, f"{ns}:stone_tile*", 0, "Stone at the masonry table", level=1, name="Stone tiles",
        notes="verb: build: tiled stone", **mason)
    add(f, f"{ns}:*dungeon*", 5, "Not a building set: the Trial Spire's unbreakable walls (#668 S5)", "hide",
        name="Dungeon blocks", notes="Unbreakable as upstream; structure-only")
    for p, act, how, verb in (
            ("amethyst_block", 1, "Nine amethyst shards", "build: polished amethyst, the port's stand-in for cut gem blocks"),
            ("chthonic_crystal_block", 4, "The Chthonian breach (structure only until #668 S7)", "light: a glowing crystal block"),
            ("brimslag", 5, "The Chthonian breach; a diamond-tier pick", "build: a hard slag stone"),
            ("accursed_lamp", 3, "Terramity's structures (recipe pending #668)", "light: a lamp"),
            ("chthonic_lamp", 4, "The Chthonian breach (recipe pending #668)", "light: a lamp"),
            ("omen_lamp", 3, "Terramity's structures (recipe pending #668)", "light: a lamp"),
            ("soul_lamp", 4, "Terramity's structures (recipe pending #668)", "light: a soul-fire lamp"),
            ("one_way_stone", 3, "Terramity's structures (recipe pending #668)", "pass: solid from one side, walk-through from the other"),
            ("permeable_one_way_stone", 3, "Terramity's structures (recipe pending #668)", "pass: the see-through one-way stone"),
            ("fairy_dust", 1, "Shed by a kept fairy every 5 to 10 minutes (caught in a jar)", "glow: the reagent fairies give; makes fairystone"),
            ("fairystone", 1, "Eight stone around fairy dust", "light: a softly glowing stone")):
        add(f, f"{ns}:{p}", act, how, notes=f"verb: {verb}")
    add(f, f"{ns}:grate", "-", "Cut: Quark's grate", "cut", "Rule 1: Quark's grate (forge, Smithing 5) is the pack's "
        "iron grate; its recipe also took plain iron ingots (rule 7). Kept in Terramity's structures as placed",
        mech="datapack", rb="quark:grate")
    hide(f, f"{ns}:blank_void", "Technical: a structure filler block")
    return sorted(set(ids) - expand_all(ROWS[f], ids))


# ---------------------------------------------------------------- the small ones
def cyberspace():
    ns, f = "cyberspace", "late-tech"
    g = dict(station="exile:engineering_bench", skill="engineering", level=46)
    act7 = "Act 7 at the earliest (Ian, 2026-11-29); "
    add(f, f"{ns}:*", 7, act7 + "Cyberspace's parts", "gate", name="Cyberspace (default)", mech="datapack",
        notes="verb: a private pocket world: the Virtual Machine opens a 4096-block per-player dimension with flight. "
              "Its dimension sits behind Exile Core's dimension lock (follow-up, DESIGN-CALLS 1201 call 6)", **g)
    for p, how in (("graphite_blend", "Coal or charcoal smelted"), ("graphite_fiber", "String and graphite blend"),
                   ("graphene_mesh", "Four graphite fibre"), ("graphene_coated_iron_ingot", "Iron and graphene mesh"),
                   ("bounding_acid", "Bone meal, redstone and a bottle"), ("polymer_blend", "Sugar cane and bounding acid"),
                   ("polymer", "Polymer blend smelted")):
        add(f, f"{ns}:{p}", 7, act7 + how, "gate", "Intermediate of the Virtual Machine. Recipe review: graphite "
            "should come from the pack's carbon and polymer is a second plastic (#c:plates/plastic); call 6",
            mech="datapack", **g)
    add(f, f"{ns}:synthetic_capsule", 7, act7 + "Graphene mesh around an emerald", "gate", "Its emerald breaks rule 8 "
        "(emeralds are a gem with three jobs): a recipe rule should swap it (call 6)", mech="datapack", **g)
    for p in ("quantum_core", "virtual_machine_core", "virtual_machine_casing", "terminal", "mobile_terminal",
              "platform_block", "platform_block_slab", "platform_block_stairs", "platform_block_wall",
              "platform_caution_block", "wrench"):
        verb = {"virtual_machine_core": "opens Cyberspace: the core of the Virtual Machine multiblock",
                "virtual_machine_casing": "the Virtual Machine's shell", "terminal": "enters Cyberspace from the machine",
                "mobile_terminal": "enters Cyberspace from anywhere", "wrench": "turns and takes up Cyberspace's blocks",
                "quantum_core": "the processor of the machine and terminals"}.get(p, "build: Cyberspace's platform floor")
        add(f, f"{ns}:{p}", 7, act7 + "its parts", "gate", f"verb: {verb}", mech="datapack", **g)
    for p, why in (("virtual_machine", "Not crafted: the formed Virtual Machine multiblock"),
                   ("virtual_machine_bounding_box", "Technical: the multiblock's bounding box"),
                   ("fabricator", "No recipe ships"), ("cyberblock", "The pocket dimension's ground, not crafted")):
        hide(f, f"{ns}:{p}", why, act=7)


def small_mods():
    g = dict(station="exile:engineering_bench", skill="engineering", level=46)
    add("storage", "merequester:requester", 7, "AE2 parts: an interface, crafting accelerator and engineering "
        "processor (Act 7)", notes="verb: keep stocked: orders autocrafts whenever the network falls below the "
        "amount set per item, so a stock refills itself", **g)
    add("storage", "merequester:requester_terminal", 7, "A requester, an illuminated panel and a logic processor",
        notes="verb: keep stocked: sets every requester on the network from one terminal", **g)
    add("storage", "merequester:wireless_requester_terminal", 9, "Wireless receiver (Act 9)", skill="engineering",
        level=65, station="exile:engineering_bench", notes="verb: keep stocked, from anywhere (AE2 wireless)")
    add("vanilla", "tradingpost:trading_post", "-", "Cut: townsfolk trade at Exile Commons' counters", "cut",
        "Rule 8 and rule 4: it opens vanilla villagers' emerald trade menus from one block, and its recipe takes an "
        "emerald; villagers become Commons townsfolk who trade for coins over shop counters (#25, #26)",
        mech="datapack", rb="exile_commons:market_stall")
    add("ars", "sauce:*", 0, "Library items (Sauce Library, inside Not Enough Glyphs): test and template ids", "hide",
        "Nothing in the pack makes or drops them", name="Sauce Library ids")
    add("ars", "starbunclemania:*", 0, "Not in the pack: ids named by Create Ars Compat's optional data", "hide",
        "Starbuncle Mania is not installed", name="Starbuncle Mania ids")
    add("aether", "deep_aether:*", 0, "Not in the pack: ids named by Integrated Aether's and Ascended Quark's optional "
        "data", "hide", "Deep Aether is not installed", name="Deep Aether ids")
    add("fauna", "teallib:mannequin", 0, "No recipe: Teal Lib's (Spawn's library) test mannequin", "hide",
        "Mannequins' mannequin is the pack's (decor)")


def main(argv):
    sys.exit("Archived one-off wave: later ledger decisions supersede its rows (#1398, #1403). Do not rerun; edit the current ledger instead.")
    if not argv:
        print(__doc__.strip().splitlines()[2].strip())
        return 2
    idx = build.load_index(argv[0])
    if idx is None:
        sys.exit(f"no index at {argv[0]}")
    load_names(argv[0])
    pack = set().union(*idx["ids"].values())
    rows, _ = build.read_rows()
    per_id = {}
    for r in rows:
        for i in build.expand(r["item"], idx):
            per_id[i] = r
    fish_of_thieves(idx["ids"]["fishofthieves"], pack)
    dd = display_delight(idx["ids"]["displaydelight"], pack, per_id)
    left = terramity(idx["ids"]["terramity"])
    cyberspace()
    small_mods()
    for fam, rs in ROWS.items():
        seen = {}
        for r in rs:
            seen[r["item"]] = r  # a later row for the same item in this run wins
        print(fam, upsert(os.path.join(LEDGER, fam + ".csv"), list(seen.values())))
    print("displaydelight:", dict(dd), "terramity left:", left)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
