#!/usr/bin/env python3
"""Fit Pam's HarvestCraft 2 into the pack, deduplicated (#2494; Ian, 2026-12-07: "take them all, deduplicate, and make
it cohesive and coherent with all of the systems. But I also want a wild-garden foraging block").

    python3 -I tools/progression/generators/food/fit_harvestcraft.py [--index DIR] [--check]

The calls are harvestcraft_table.py's (DESIGN-CALLS "HarvestCraft 2, deduplicated"); HC2's ids are
harvestcraft_ids.json's. DIR (default pack-run/content-index) is a content index: every kept item named in the tables
must exist in it and not be hidden, and when it holds HC2's jars, every HC2 id the jars add or drop is reported.
Safe to re-run. Writes:
  - HC2's rows in docs/progression/ledger/food.csv (every pamhc2* row is replaced in place), and Twilight's
    blackberry and raspberry merge rows in twilight.csv;
  - the tag bridges (c:crops/<stem>, c:fruits/<stem>, c:seeds/<stem>, c:nuts/<stem> hold the kept item), Serene
    Seasons crop tags and minecraft:crops for the kept crop blocks, compostables, the recipes switched off, Twilight's
    berry loot and the biome modifier that takes HC2's own world generation out, under datapacks/exile-progression;
  - Exile Core's food rows (exile/foods/pamhc2*.json) and ingredient swaps (exile/ingredient_swaps/harvestcraft.json);
  - the wild garden's loot tables (exile_wilderness/loot_table/gameplay/wild_garden/<kind>.json) and world generation;
  - the Dynamic Trees species of HC2's own fruit trees (tools/progression/generators/nature/dt_woods/pamhc2trees.json)
    and their wild placement in Exile Core's trees/exile_core/world_gen/default.json;
  - the orchard (#2521, harvestcraft_orchard.py): each tree's own leaves block, its graft recipe (pamhc2trees:graft/*)
    and recipe skill, picking XP, and the trellis vines' models and loot, under Exile Wilderness, Exile Core and the
    datapack; --check also fails when the orchard is not whole (a tree without leaves, graft or stock);
  - fit_harvestcraft.json beside this file: every file written, for staging by path.
"""
import csv, glob, io, json, os, re, sys
from functools import cache

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "../../../.."))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
import build  # noqa: E402
import ledger_rows as lr  # noqa: E402
import gen_alex_foods as af  # noqa: E402
import harvestcraft_orchard as orchard  # noqa: E402  (the HC2 fruit trees' leaves, grafts, vines and cactus: #2521)
from harvestcraft_table import *  # noqa: E402,F401,F403

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
CORE_DATA = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")
WILD = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness")
DT_WOODS = os.path.join(ROOT, "tools/progression/generators/nature/dt_woods/pamhc2trees.json")
DT_GEN = os.path.join(ROOT, "mods/exile-core/src/main/resources/trees/exile_core/world_gen/default.json")
LEDGER = os.path.join(ROOT, "docs/progression/ledger")
REPORT = os.path.join(HERE, "fit_harvestcraft.json")
DT_SPECIES = os.path.join(os.path.dirname(os.path.dirname(DT_GEN)), "species")
WILD_RES = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources")
ORCHARD_JAVA = os.path.join(ROOT, "mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/block/orchard/OrchardBlocks.java")
_IDS = json.load(open(os.path.join(HERE, "harvestcraft_ids.json"), encoding="utf-8"))
IDS = _IDS["mods"]
UNREGISTERED = set(_IDS["_unregistered"])   # ids the jars' models or lang name but nothing registers (#2522)
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
LEVEL = {0: 1, 1: 5, 2: 10, 3: 15}
WRITTEN = []
CHECK = "--check" in sys.argv
STALE = []

KIND = {**af.KIND,
        "root": {"calories": 60, "carbs": 3, "protein": 1, "fat": 0, "vitamins": 5, "tier": "raw", "group": "root"},
        "grain": {"calories": 100, "carbs": 6, "protein": 3, "fat": 1, "vitamins": 2, "tier": "raw", "group": "preserved"},
        "nut": {"calories": 90, "carbs": 2, "protein": 3, "fat": 5, "vitamins": 1, "tier": "raw", "group": "preserved"},
        "roast": {"calories": 160, "carbs": 7, "protein": 1, "fat": 1, "vitamins": 4, "tier": "campfire", "group": "cooked"},
        "juice": {"calories": 120, "carbs": 7, "protein": 0, "fat": 0, "vitamins": 8, "tier": "cooked", "group": "fruit"},
        "bread": {"calories": 300, "carbs": 14, "protein": 3, "fat": 2, "vitamins": 0, "tier": "cooked", "group": "bread"}}


def write(path, obj):
    text = obj if isinstance(obj, str) else json.dumps(obj, indent=2, ensure_ascii=False) + "\n"
    old = open(path, encoding="utf-8").read() if os.path.exists(path) else None
    if old != text:
        if CHECK:
            STALE.append(os.path.relpath(path, ROOT))
        else:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            open(path, "w", encoding="utf-8").write(text)
    WRITTEN.append(os.path.relpath(path, ROOT))


def merge_tag(path, ids):
    """Add ids to a tag file (kept as {"id", "required": false} entries), leaving the rest as it is."""
    old = json.load(open(path)) if os.path.exists(path) else {"replace": False, "values": []}
    have = {v["id"] if isinstance(v, dict) else v for v in old["values"]}
    write(path, {**old, "values": old["values"] + [{"id": i, "required": False} for i in ids if i not in have]})


def hc2(mod, path):
    return f"{mod}:{path}"


# ---- what is kept -------------------------------------------------------------------------------------------------
class Pack:
    """The content index: ids that exist, and the ones the ledger hides already."""
    def __init__(self, idxdir):
        self.idxdir = idxdir
        self.idx = build.load_index(idxdir)
        if self.idx is None:
            sys.exit(f"no content index at {idxdir}")
        self.ids = set().union(*self.idx["ids"].values())
        rows, _ = build.read_rows()
        self.hidden = {r["item"] for r in rows if r["change"] in ("cut", "hide", "merge") and r["mod"] not in MODS}
        self.has_hc2 = any(self.idx["ids"].get(m) for m in MODS)

    def ok(self, i):
        return i in self.ids and i not in self.hidden

    def need(self, i, why):
        if i not in self.ids:
            sys.exit(f"{why}: {i} is not in the content index")
        return i

    def pick(self, cands):
        return next((c for c in cands if self.ok(c)), None)


def plan_dishes(pack):
    """HC2 dish id -> kept item, for every dish or fruit form the pack already makes."""
    out = {}
    for path, cands in DISH.items():
        mod = CORE if path in IDS[CORE]["items"] else EXT
        kept = pack.pick(cands)
        if kept:
            out[hc2(mod, path)] = kept
    fruits = sorted(set(CROP_KEEP) | set(CROP_MERGE) | set(TREE_KEEP) | set(TREE_MERGE) | {"apple", "melon", "sweetberry"},
                    key=len, reverse=True)
    for mod in (CORE, EXT):
        for path in IDS[mod]["items"]:
            for form, pats in FORMS.items():
                if not path.endswith(form + "item"):
                    continue
                stem = path[: -len(form + "item")]
                if stem not in fruits or hc2(mod, path) in out:
                    continue
                base = FRUIT_BASE.get(stem) or (TREE_MERGE.get(stem) or CROP_MERGE.get(stem, ("",))[0] or stem)
                base = base.split(":")[-1] if ":" in base else base
                kept = pack.pick([p.format(b=b) for b in dict.fromkeys((base, stem)) for p in pats])
                if kept:
                    out[hc2(mod, path)] = kept
    for path, kept in {**ROASTED_NUT, **{k: v for k, v in CROP_DISH_MERGE.items() if v}}.items():
        mod = TREES if path in IDS[TREES]["items"] else CROPS
        if pack.ok(kept):
            out[hc2(mod, path)] = kept
    return out


# ---- ledger rows --------------------------------------------------------------------------------------------------
def grown(stem):
    """Whether dt_species.py has made this HC2 fruit tree a Dynamic Trees species (it needs the HC2 jar: #2522)."""
    return os.path.exists(os.path.join(DT_SPECIES, f"{stem}.json"))


def all_grown():
    """Every kept HC2 tree and the dragon fruit made a Dynamic Trees species (the vines are trellis crops, not trees)."""
    return all(grown(stem) for stem in TREE_KEEP if HABIT.get(stem) != "vine")


def row(mod, item, name, kind, act, gate, station="", skill="", level="", change="keep", mech="none", rb="", notes=""):
    return dict(mod=mod, item=item, name=name, kind=kind, act=str(act), gate=gate, station=station, skill=skill,
                level=str(level), change=change, mechanism=mech, replaced_by=rb, notes=notes)


def ledger_rows(pack, dishes):
    rows = [
        row(CROPS, f"{CROPS}:*", "", "item", 0, "Fallback: wild gardens and fields, Farming 1", skill="farming", level=1,
            notes="Fallback for every HarvestCraft 2 Crops id. Keep: the crops the pack lacked; every crop another mod "
                  "grows is merged into it (rule 1, #2494). Foraged from the wild garden (exile_wilderness:wild_garden)"),
        row(TREES, f"{TREES}:*", "", "item", 0, "Fallback: wild fruit trees (Dynamic Trees species), Farming 1",
            skill="farming", level=1, notes="Fallback for every HarvestCraft 2 Trees id. Its own fruit grow as Dynamic "
                                            "Trees species on a pack wood (dt_woods/pamhc2trees.json); the rest merged"),
        row(CORE, f"{CORE}:*", "", "item", 1, "Fallback: Act 1 kitchen, Cooking 5", "exile:kitchen", "cooking", 5,
            notes="Fallback for every HarvestCraft 2 Food Core id: grid dishes at the prep table. Dishes the pack "
                  "already makes are cut into theirs (fit_harvestcraft.py). Nutrition in exile/foods/pamhc2foodcore.json"),
        row(EXT, f"{EXT}:*", "", "item", 2, "Fallback: Act 2 kitchen, Cooking 10", "exile:kitchen", "cooking", 10,
            notes="Fallback for every HarvestCraft 2 Food Extended id: the second cuisines. Fruit forms another mod "
                  "makes (Fruits Delight's jams and juices) are cut into theirs. Nutrition in exile/foods/pamhc2foodextended.json"),
    ]
    C, T = IDS[CROPS], IDS[TREES]
    for stem, (act, _) in sorted(CROP_KEEP.items()):
        g = next(k for k, v in GARDEN_CROPS.items() if stem in v.split())
        gate = f"Wild garden ({g}){', rich gardens from the Frontier, or a sniffer digs the seed up there' if act >= 3 else ''}; planted on farmland"
        for path, kind, what in ((f"{stem}item", "item", "crop"), (f"{stem}seeditem", "item", "seed"),
                                 (f"pam{stem}crop", "block", "crop block")):
            if path in C["items"] or path in C["blocks"]:
                rows.append(row(CROPS, hc2(CROPS, path), (C["items"] | C["blocks"])[path], kind, act, gate,
                                skill="farming", level=LEVEL[act],
                                notes=f"verb: grow: HC2's own {what}; seasons {'/'.join(GARDENS[g][1])}"))
    for stem, (kept, seed) in sorted(CROP_MERGE.items()):
        for path, kind, to in ((f"{stem}item", "item", kept), (f"{stem}seeditem", "item", seed or kept),
                               (f"pam{stem}crop", "block", seed or kept)):
            if path in C["items"] or path in C["blocks"]:
                rows.append(row(CROPS, hc2(CROPS, path), (C["items"] | C["blocks"])[path], kind, 0,
                                f"Merged into {to}", change="merge", mech="datapack", rb=to,
                                notes=f"One {stem} (rule 1, #2494): HC2's recipes read c:crops/{stem}, which holds {kept}"))
    for kind_, g in sorted(GARDENS.items()):
        rows.append(row(CROPS, hc2(CROPS, g[2]), C["blocks"][g[2]], "block", 0, "Merged into the wild garden",
                        change="merge", mech="datapack", rb="exile_wilderness:wild_garden",
                        notes="One wild garden (#2494): its world generation is off (exile_wilderness/neoforge/"
                              "biome_modifier/harvestcraft_off.json); the pack's wild garden forages the same crops"))
    for stem, kept in sorted(TREE_MERGE.items()):
        for path, kind, to in ((tree_fruit(stem), "item", kept), (f"{stem}_sapling", "block", kept), (f"pam{stem}", "block", kept)):
            if path in T["items"] or path in T["blocks"]:
                rows.append(row(TREES, hc2(TREES, path), (T["items"] | T["blocks"])[path], kind, 0, f"Merged into {to}",
                                change="merge", mech="datapack", rb=to,
                                notes=f"One {stem} (rule 1, settled per fruit, #2494): its tree's world generation goes off with HC2's "
                                      "own trees, once the kept ones are Dynamic Trees species (harvestcraft_off.json, #2522)"))
    rows += orchard_rows(T)
    for stem, (to, why) in sorted(TREE_CUT.items()):
        for path in (f"{stem}_sapling", f"pam{stem}"):
            if path in T["blocks"]:
                rows.append(row(TREES, hc2(TREES, path), T["blocks"][path], "block", "-", "Cut", change="cut",
                                mech="datapack", rb=to, notes=why))
    for path in UTENSILS:
        rows.append(row(CORE, hc2(CORE, path), IDS[CORE]["items"][path], "item", 0,
                        "Act 0 workbench: wood, stone or copper, Cooking 1", "exile:workbench", "cooking", 1,
                        notes="verb: prepare: a grid utensil HC2's dishes keep, used at the prep table like the mortar"))
    for i, kept in sorted(dishes.items()):
        mod, path = i.split(":")
        rows.append(row(mod, i, IDS[mod]["items"].get(path, ""), "item", "-", f"Cut: {kept} is the one", change="cut",
                        mech="datapack", rb=kept, notes="Rule 1 (#2494): the same dish twice; recipes that took it take "
                                                        "the kept one (ingredient_swaps/harvestcraft.json)"))
    for rid, (name, rb, why) in sorted(RECIPES_OFF.items()):
        rows.append(row(rid.split(":")[0], f"recipe:{rid}", name, "recipe", "-", "Not offered: see replaced_by",
                        change="cut", mech="datapack", rb=rb, notes=why))
    return rows


def orchard_rows(T):
    """HC2's kept fruit, their trees' leaves, grafts, vines and cactus (#2521)."""
    rows = []
    for stem, (stock, season, act, _) in sorted(TREE_KEEP.items()):
        name, habit = orchard.nice(stem, T["items"]), HABIT.get(stem, "tree")
        sp = f"exile_core:{stem}_seed"
        where = {"tree": f"a {name.lower()} tree, wild or grafted", "vine": f"a {name.lower()} vine on a trellis",
                 "cactus": "a dragon fruit cactus"}[habit]
        rows.append(row(TREES, hc2(TREES, f"{stem}item"), T["items"][f"{stem}item"], "item", act,
                        f"Picked from {where}, fruits in {season}", skill="farming", level=LEVEL[act],
                        notes="verb: eat and cook: a fruit the pack lacked"))
        if habit == "vine":
            rb = orchard.cutting(stem)
            rows.append(row(TREES, rb, name + " Cutting", "item", act,
                            "Rich tropical wild gardens (Frontier and out); a cut vine", skill="farming", level=LEVEL[act],
                            notes="verb: grow: planted on farmland beside a fence, wall or rope, the vine climbs it and "
                                  "fruits again after each picking (TrellisCropBlock, #2521)"))
            rows.append(row(TREES, orchard.vine_block(stem), name + " Vine", "block", act, f"Planted from {rb}",
                            skill="farming", level=LEVEL[act], notes=f"Trellis crop; fruits in {season} (Serene Seasons)"))
        elif habit == "tree":
            stock_seed = orchard.stock_seed(stock, rootstocks()["species"])
            ga = max(act, orchard.GRAFT_ACT)
            rows.append(row(TREES, orchard.leaves_block(stem), name + " Leaves", "block", act,
                            f"Wild {name.lower()} trees; shears or Silk Touch take a leaf as a scion", skill="farming",
                            level=LEVEL[act], notes="verb: graft: the tree's own leaves, its scion (#2521)"))
            rows.append(row(TREES, sp, name + " Graft", "item", ga,
                            f"Grafted: {name.lower()} leaves on a {stock_seed} with straw; Farming {orchard.GRAFT_LEVEL}",
                            "exile:workbench", "farming", orchard.GRAFT_LEVEL, "recipe", "datapack",
                            notes=f"Its tree grows on the {orchard.STOCK[stock]} wood and drops {stock_seed}, not its own "
                                  "seed: grafting is the way to an orchard, as Fruits Delight's (#2521)"))
        else:
            rows.append(row(TREES, sp, "Dragon Fruit Cutting", "item", act,
                            "Ripe dragon fruit (one in four) and wild dragon fruit cacti in savannas", skill="farming",
                            level=LEVEL[act], notes="verb: grow: comes true from its own cutting, a Dynamic Trees Plus cactus (#2521)"))
        for path in (f"{stem}_sapling", f"pam{stem}"):
            if path not in T["blocks"]:
                continue
            if habit == "vine":
                rows.append(row(TREES, hc2(TREES, path), T["blocks"][path], "block", act, f"Replaced by {orchard.cutting(stem)}",
                                change="hide", rb=orchard.cutting(stem),
                                notes="A vine, not a tree: a trellis crop (#2521); HC2's tree goes with its world generation"))
            elif grown(stem):
                rows.append(row(TREES, hc2(TREES, path), T["blocks"][path], "block", act,
                                f"Dynamic Trees species exile_core:{stem}", change="hide", rb=sp,
                                notes="The tree grows as a Dynamic Trees species hanging this fruit (#812, #2521); its seed is "
                                      f"{sp}"))
            else:
                rows.append(row(TREES, hc2(TREES, path), T["blocks"][path], "block", act,
                                f"HC2's own tree until the Dynamic Trees species exile_core:{stem} is made (#2522)",
                                skill="farming", level=LEVEL[act],
                                notes="Kept so the fruit has a tree meanwhile (rule 9, never leave a hole); hidden for "
                                      f"{sp} once fit_harvestcraft.py runs after dt_species.py"))
    return rows


def twilight_rows():
    return [row("twilightforest", tf, tf.split(":")[1].title(), "item", 4,
                f"None: the Twilight {stem} bush gives HC2's {stem}", skill="farming", level=22, change="merge",
                mech="datapack", rb=hc2(CROPS, f"{stem}item"),
                notes=f"Rule 1 (#2494), as the blueberry (#1403): the bush's berry table gives {hc2(CROPS, stem + 'item')}")
            for stem, tf in sorted(TWILIGHT_BERRIES.items())]


# ---- data ---------------------------------------------------------------------------------------------------------
def write_tags(pack):
    tags = os.path.join(DP, "c/tags/item")
    # A multi-item cooking tag survives a single-item ingredient swap. Include its kept versions explicitly.
    for tag, items in {
        "salt": ["chemlib:sodium_chloride_dust"],
        "pasta": ["farmersdelight:raw_pasta"],
        "peppers": [CROP_MERGE[k][0] for k in ("bellpepper", "chilipepper")],
    }.items():
        merge_tag(os.path.join(tags, tag + ".json"), items)
    for stem, (kept, seed) in CROP_MERGE.items():
        merge_tag(os.path.join(tags, f"crops/{stem}.json"), [kept])
        if seed:
            merge_tag(os.path.join(tags, f"seeds/{stem}.json"), [seed])
        if stem in CROP_FRUIT_TAG:
            merge_tag(os.path.join(tags, f"fruits/{CROP_FRUIT_TAG[stem]}.json"), [kept])
    for stem, kept in TREE_MERGE.items():
        group = "nuts" if kept.startswith("garnished:") or stem in ("pinenut", "acorn") else "fruits"
        for t in (f"crops/{stem}", f"{group}/{stem}"):
            merge_tag(os.path.join(tags, t + ".json"), [kept])
    # Create Cafe's teas whose fruit tag was empty come back with HC2's fruit (fit_fruits_delight's CAFE, extended)
    for stem in TREE_KEEP:
        merge_tag(os.path.join(tags, f"fruits/{stem}.json"), [hc2(TREES, f"{stem}item")])
    vines = [orchard.vine_block(s) for s in sorted(VINE_ID)]   # the trellis vines fruit in their season (#2521)
    merge_tag(os.path.join(DP, "sereneseasons/tags/block/summer_crops.json"), vines)
    blocks = [hc2(CROPS, f"pam{s}crop") for s in sorted(CROP_KEEP)]
    merge_tag(os.path.join(DP, "minecraft/tags/block/crops.json"), blocks)
    for season in ("spring", "summer", "autumn", "winter"):
        crops = [hc2(CROPS, f"pam{s}crop") for s in sorted(CROP_KEEP)
                 if season in GARDENS[next(k for k, v in GARDEN_CROPS.items() if s in v.split())][1]]
        merge_tag(os.path.join(DP, f"sereneseasons/tags/block/{season}_crops.json"), crops)
    for stem, tf in TWILIGHT_BERRIES.items():
        write(os.path.join(DP, f"twilightforest/loot_table/blocks/{stem}_bush_berries.json"), {
            "_comment": f"One {stem} (#2494), as the blueberry (#1403): the Twilight bush gives HC2's.",
            "pools": [{"bonus_rolls": 0.0, "entries": [{"name": hc2(CROPS, f"{stem}item"), "type": "minecraft:item"}],
                       "rolls": 1.0}],
            "random_sequence": f"twilightforest:blocks/{stem}_bush_berries", "type": "minecraft:empty"})


def write_compost():
    path = os.path.join(DP, "neoforge/data_maps/item/compostables.json")
    data = json.load(open(path))
    for stem in CROP_KEEP:
        data["values"][hc2(CROPS, f"{stem}item")] = {"chance": 0.65}
        data["values"][hc2(CROPS, f"{stem}seeditem")] = {"chance": 0.3}
    for stem in TREE_KEEP:
        data["values"][hc2(TREES, f"{stem}item")] = {"chance": 0.65}
    for stem in VINE_ID:
        data["values"][orchard.cutting(stem)] = {"chance": 0.3}
    write(path, data)


def retired_planting_recipes():
    """Only the old conversion recipes. Keep registered items, garden loot and graft recipes intact."""
    # A merged fruit must not craft back into its donor seed. Truffles are dug up and kiwis grow on grafts.
    seeds = {hc2(CROPS, stem + "seeditem") for stem in CROP_MERGE}
    replaced = set(TREE_MERGE) | {s for s in TREE_KEEP if HABIT.get(s) == "vine" or grown(s)}
    saplings = {hc2(TREES, s + "_sapling") for s in replaced if s + "_sapling" in IDS[TREES]["blocks"]}
    return sorted(seeds | saplings)


def write_recipes_off():
    write(os.path.join(DP, "exile_core/exile/recipe_rules/harvestcraft_routes.json"), {
        "_comment": "Generated by fit_harvestcraft.py (#3751). Use the kept planting source. Keep charcoal firing and one honey bottle yield.",
        "remove": retired_planting_recipes() + [hc2(EXT, "charcoal_coconut_x1"), hc2(CORE, "sugar_x8_honey")]})
    for rid in RECIPES_OFF:
        ns, p = rid.split(":")
        write(os.path.join(DP, ns, "recipe", p + ".json"), OFF)
    write(os.path.join(WILD, "neoforge/biome_modifier/harvestcraft_off.json"), {
        "_comment": "HC2's own world generation out (#2494): its gardens are the pack's wild garden, and its fruit trees "
                    "follow once fit_harvestcraft.py finds them made Dynamic Trees species (#2522). "
                    "RemoveNamespaceFeatures drops every placed feature of these mods.",
        "type": "exile_wilderness:remove_namespace_features",
        # HC2's own trees stay wild until every kept one is a Dynamic Trees species, so no fruit is left without a tree.
        "namespaces": [CROPS, TREES] if all_grown() else [CROPS]})


def classify(path):
    p = path.removesuffix("item")
    if re.search(r"juice|smoothie|soda|punch|milk$|tea$|coffee|drink|float|cocoa$", p):
        return "juice"
    if re.search(r"jellytoast|jellysandwich|toast|bread|sandwich|pretzel|cracker|tortilla|chips|popcorn|roll$", p):
        return "bread"
    if re.search(r"jerky", p):
        return "jerky"
    if re.search(r"^ground|^rawtof", p):
        return "raw_meat" if p.startswith("ground") else "cooked"
    if re.search(r"jelly|pie$|cake|muffin|donut|cookie|candy|candied|chocolate|cream|yogurt|pudding|fudge|caramel|"
                 r"marshmellow|gummy|bean[s]?$|marzipan|peppermint|praline|smores|bar[s]?$|snaps|butter$|apple$|"
                 r"crumble|sauce$", p):
        return "sweet"
    return "dish"


def write_foods(pack, dishes):
    gone = set(dishes)
    out = {m: {} for m in MODS}
    for stem, (_, kind) in CROP_KEEP.items():
        out[CROPS][hc2(CROPS, f"{stem}item")] = dict(KIND[kind])
    for path in IDS[CROPS]["items"]:
        if path.startswith(("roasted", "baked", "hot")) and hc2(CROPS, path) not in gone:
            out[CROPS][hc2(CROPS, path)] = dict(KIND["juice" if path.startswith("hot") else "roast"])
    for stem in TREE_KEEP:
        out[TREES][hc2(TREES, f"{stem}item")] = dict(KIND["fruit"])
    for path in IDS[TREES]["items"]:   # roasted pine nuts and acorns; the roasted nuts the pack has are cut
        if path.startswith("roasted") and hc2(TREES, path) not in gone:
            out[TREES][hc2(TREES, path)] = dict(KIND["roast"])
    for mod in (CORE, EXT):
        for path in IDS[mod]["items"]:
            i = hc2(mod, path)
            if i in gone or path in NOT_FOOD or (mod == EXT and path in IDS[CORE]["items"]):
                continue
            out[mod][i] = dict(KIND[classify(path)])
    from harvestcraft_meals import balance
    if not pack.has_hc2:
        sys.exit("HarvestCraft jars are required to read the meals from their recipes")
    balance(pack.idxdir, os.path.join(CORE_DATA, "foods"), out[CROPS] | out[TREES], out[CORE] | out[EXT])
    for mod, rows in out.items():
        write(os.path.join(CORE_DATA, "foods", mod + ".json"), dict(sorted(rows.items())))
    return sum(len(v) for v in out.values())


def write_swaps(dishes):
    swaps = {hc2(CROPS, f"{s}item"): k for s, (k, _) in CROP_MERGE.items()}
    swaps |= {hc2(CROPS, f"{s}seeditem"): sd for s, (_, sd) in CROP_MERGE.items() if sd}
    swaps |= {hc2(TREES, tree_fruit(s)): k for s, k in TREE_MERGE.items()}
    swaps |= dishes
    write(os.path.join(CORE_DATA, "ingredient_swaps/harvestcraft.json"), {
        "_comment": "HarvestCraft 2, deduplicated (#2494, fit_harvestcraft.py): every HC2 crop, fruit, seed or dish the "
                    "pack already has is merged or cut into the one kept item, and a recipe that names the HC2 item takes "
                    "that one. Recipes reading c:crops/<stem> take it through the tag bridges.",
        "swaps": dict(sorted(swaps.items()))})


# ---- the wild garden ----------------------------------------------------------------------------------------------
def kept_crop(stem):
    """The item and seed a garden gives for an HC2 garden crop, after the merges."""
    if stem in CROP_MERGE:
        kept, seed = CROP_MERGE[stem]
        return kept, seed or kept
    if stem in VINE_ID:   # a trellis vine: its fruit, and the cutting it is planted from (#2521)
        return hc2(TREES, f"{stem}item"), orchard.cutting(stem)
    return hc2(CROPS, f"{stem}item"), hc2(CROPS, f"{stem}seeditem")


def crop_act(stem, acts):
    if stem in CROP_KEEP:
        return CROP_KEEP[stem][0]
    if stem in VINE_ID:
        return TREE_KEEP[stem][2]
    a = acts.get(CROP_MERGE[stem][0], "0")
    return int(a) if str(a).isdigit() else 0


def entry(item, n):
    return {"type": "minecraft:item", "name": item, "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": n}}]}


def write_gardens():
    rows, _ = build.read_rows()
    acts = {r["item"]: r["act"] for r in rows}
    for kind, (biomes, seasons, _) in GARDENS.items():
        stems = GARDEN_CROPS[kind].split()
        common = [s for s in stems if crop_act(s, acts) < 3]
        rich = [s for s in stems if crop_act(s, acts) >= 3]
        def pool(ss, rolls, cond=None):
            p = {"rolls": rolls, "bonus_rolls": 0.0, "entries": [e for s in ss for e in (
                {**entry(kept_crop(s)[1], 2), "weight": 2}, {**entry(kept_crop(s)[0], 2), "weight": 1})]}
            return {**p, "conditions": cond} if cond else p
        rich_cond = [{"condition": "minecraft:block_state_property", "block": "exile_wilderness:wild_garden",
                      "properties": {"rich": "true"}}]
        pools = [pool(common, {"type": "minecraft:uniform", "min": 1, "max": 2})]
        if rich:
            pools.append(pool(rich, 1.0, rich_cond))
        write(os.path.join(WILD, f"loot_table/gameplay/wild_garden/{kind}.json"), {
            "type": "minecraft:block", "random_sequence": f"exile_wilderness:gameplay/wild_garden/{kind}", "pools": pools})
        for rich_ in (False, True):
            fid = f"wild_garden/{kind}{'_rich' if rich_ else ''}"
            state = {"Name": "exile_wilderness:wild_garden",
                     "Properties": {"kind": kind, "ripe": "true", "rich": str(rich_).lower()}}
            write(os.path.join(WILD, f"worldgen/configured_feature/{fid}.json"), {
                "type": "minecraft:random_patch", "config": {"tries": 6, "xz_spread": 3, "y_spread": 1, "feature": {
                    "feature": {"type": "minecraft:simple_block",
                                "config": {"to_place": {"type": "minecraft:simple_state_provider", "state": state}}},
                    "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {
                        "type": "minecraft:all_of", "predicates": [
                            {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
                            {"type": "minecraft:would_survive", "state": state}]}}]}}})
            ring = [{"type": "exile_wilderness:ring", "from": GARDEN_RING_RICH}] if rich_ else []
            write(os.path.join(WILD, f"worldgen/placed_feature/{fid}.json"), {
                "feature": f"exile_wilderness:{fid}",
                "placement": [{"type": "minecraft:rarity_filter", "chance": 48 if rich_ else 32},
                              {"type": "minecraft:in_square"},
                              {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"},
                              *ring, {"type": "minecraft:biome"}]})
            write(os.path.join(WILD, f"neoforge/biome_modifier/{fid}.json"), {
                "type": "neoforge:add_features", "biomes": f"#exile_wilderness:has_wild_garden/{kind}",
                "features": f"exile_wilderness:{fid}", "step": "vegetal_decoration"})
        write(os.path.join(WILD, f"tags/worldgen/biome/has_wild_garden/{kind}.json"),
              {"replace": False, "values": [{"id": b, "required": False} for b in biomes]})


# ---- trees --------------------------------------------------------------------------------------------------------
def write_trees():
    write(DT_WOODS, orchard.dt_woods(IDS[TREES]["items"], rootstocks()["species"]))
    mark = "HarvestCraft 2's fruit trees"
    text = "\n".join(l for l in open(DT_GEN, encoding="utf-8").read().rstrip().split("\n") if mark not in l)
    body = text.rstrip().removesuffix("]").rstrip().removesuffix(",")
    by_tag = {}
    for tag, stems in orchard.wild_placement().items():
        # Placed wild only once dt_species.py has made the species (it reads the HC2 jar: #2522); a world_gen
        # entry naming a species Dynamic Trees lacks would fail its whole biome's selection.
        made = [s for s in stems if grown(s)]
        if made:
            by_tag[tag] = made
    lines = [json.dumps({"_comment": f"{mark} (#2494, #2521), wild in their climate's biomes; rates as the Fruits Delight "
                                     "trees'; tune in playtest (rule 10).",
                         "select": {"tag": tag}, "apply": {"species": {"method": "splice_before", "random": {
                             **{f"exile_core:{s}": 1 for s in stems}, "...": 120 * len(stems)}}}})
             for tag, stems in sorted(by_tag.items())]
    tail = "".join(",\n  " + l for l in lines)
    json.loads(body + tail + "\n]")   # still one JSON list
    write(DT_GEN, body + tail + "\n]\n")


def write_orchard():
    """The orchard's own files (#2521): leaves and vine blocks' data, grafts, recipe skill, picking XP, tags."""
    recipes = orchard.grafts(rootstocks()["species"])
    for rid, r in recipes.items():
        ns, p = rid.split(":")
        write(os.path.join(DP, ns, "recipe", p + ".json"), r)
    write(os.path.join(CORE_DATA, "recipe_skills", TREES + ".json"), orchard.recipe_skills())
    write(os.path.join(CORE_DATA, "skill_xp", TREES + ".json"), orchard.skill_xp())
    for path, obj in orchard.wild_files().items():
        write(os.path.join(WILD_RES, path), obj)
    for path, ids in orchard.wild_tags().items():
        merge_tag(os.path.join(WILD_RES, "data", path), ids)
    write(os.path.join(WILD, "tags/block/trellises.json"), orchard.TRELLISES)
    return recipes


@cache
def rootstocks():
    """Read the independent species before generating the orchard, its recipes and the ledger."""
    woods = {}
    for path in sorted(glob.glob(os.path.join(os.path.dirname(DT_WOODS), "*.json"))):
        if path == DT_WOODS:
            continue
        with open(path, encoding="utf-8") as source:
            for section, entries in json.load(source).items():
                if not section.startswith("_"):
                    woods.setdefault(section, {}).update(entries)
    return woods


def orchard_problems(recipes):
    woods = rootstocks()
    sys.path.insert(0, os.path.join(ROOT, "tools/wood"))
    import gen_woods  # noqa: E402
    java = open(ORCHARD_JAVA).read() if os.path.exists(ORCHARD_JAVA) else ""
    return orchard.problems(orchard.dt_woods(IDS[TREES]["items"], woods["species"]),
                            woods, java, gen_woods.WOODS, recipes)


# ---- main ---------------------------------------------------------------------------------------------------------
def check_index(pack, dishes):
    for stem, (kept, seed) in CROP_MERGE.items():
        pack.need(kept, f"crop {stem}")
        if seed:
            pack.need(seed, f"seed of {stem}")
    for stem, kept in TREE_MERGE.items():
        pack.need(kept, f"fruit {stem}")
    if not pack.has_hc2:
        print("note: the index holds no HarvestCraft 2 jar; ids are harvestcraft_ids.json's (run again with one)")
        return
    for mod in MODS:
        jar = pack.idx["ids"].get(mod, set()) - UNREGISTERED
        ours = {hc2(mod, p) for p in (*IDS[mod]["items"], *IDS[mod]["blocks"])}
        if jar - ours:
            print(f"{mod}: {len(jar - ours)} ids in the jar, not in harvestcraft_ids.json (fallback rows cover them): "
                  + " ".join(sorted(jar - ours)[:30]))
        if ours - jar:
            print(f"{mod}: {len(ours - jar)} ids not in the jar: " + " ".join(sorted(ours - jar)[:30]))


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else os.path.join(ROOT, "pack-run/content-index")
    pack = Pack(idxdir)
    dishes = plan_dishes(pack)
    check_index(pack, dishes)
    rows = ledger_rows(pack, dishes)
    for fam, rs, own in (("food", rows, lambda r: r["mod"] in MODS),
                         ("twilight", twilight_rows(), lambda r: False)):
        path = os.path.join(LEDGER, fam + ".csv")
        raw = open(path, newline="", encoding="utf-8").read()
        text, counts = lr.merge(raw, rs, own)
        write(path, text)
        print(f"{fam}.csv: {counts[0]} replaced, {counts[1]} added, {counts[2]} removed")
    write_tags(pack)
    write_compost()
    write_recipes_off()
    foods = write_foods(pack, dishes)
    write_swaps(dishes)
    write_gardens()
    write_trees()
    recipes = write_orchard()
    bad = orchard_problems(recipes)
    for p in bad:
        print("orchard: " + p)
    kept_crops, merged_crops = len(CROP_KEEP), len(CROP_MERGE)
    print(f"crops: {kept_crops} kept, {merged_crops} merged; trees: {len(TREE_KEEP)} kept, {len(TREE_MERGE)} merged, "
          f"{len(TREE_CUT)} cut; dishes: {len(dishes)} cut into kept ones; {foods} food rows; {len(rows)} ledger rows")
    if CHECK:
        print("stale: " + ", ".join(STALE) if STALE else "all outputs match")
        return 1 if STALE or bad else 0
    json.dump({"written": sorted(set(WRITTEN))}, open(REPORT, "w"), indent=1)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
