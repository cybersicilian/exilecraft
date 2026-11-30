#!/usr/bin/env python3
"""Generate the decor family's ledger, data pack files, Exile Core furniture rows and configs."""
import csv, fnmatch, json, os, re, collections, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ix import J, load, ids, COL

REPO = "/home/user/friendsgiving-mc-27"
DP = REPO + "/datapacks/exile-progression/data"
FURN = REPO + "/mods/exile-core/src/main/resources/data/exile_core/exile/furniture"
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55}
FALSE = {"neoforge:conditions": [{"type": "neoforge:false"}]}
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"]
DYEDEPOT = ["amber", "aqua", "beige", "coral", "forest", "ginger", "indigo", "maroon", "mint", "navy", "olive", "rose",
            "slate", "tan", "teal", "verdant"]

DATA = {m: load(m) for m in J}
IDS = {m: ids(DATA[m], m) for m in J}


def recipes(m):
    r = dict(DATA[m].get("recipes", {}))
    for sub in DATA[m].get("jarjar", {}).values():
        r.update(sub.get("recipes", {}))
    return r


def lang(m):
    L = dict(DATA[m].get("lang", {}))
    for sub in DATA[m].get("jarjar", {}).values():
        L.update(sub.get("lang", {}))
    return L


ROWS = []


def row(mod, item, act, gate, change, station="", skill="", level=None, name="", kind="", mechanism="", replaced_by="",
        notes=""):
    if level is None and skill and str(act).isdigit():
        level = LV[int(act)]
    if not mechanism:
        mechanism = {"keep": "none", "gate": "datapack", "recipe": "datapack", "retag": "datapack", "config": "config",
                     "loot": "datapack", "hide": "datapack", "cut": "datapack", "merge": "datapack",
                     "hook": "core-hook"}.get(change, "")
    ROWS.append({"mod": mod, "item": item, "name": name, "kind": kind, "act": str(act), "gate": gate,
                 "station": station, "skill": skill, "level": str(level or ""), "change": change,
                 "mechanism": mechanism, "replaced_by": replaced_by, "notes": notes})


WRITES = {}  # path -> json obj


def put(ns, kind, path, obj):
    WRITES[f"{DP}/{ns}/{kind}/{path}.json"] = obj


def remove_recipe(rid):
    ns, p = rid.split(":", 1)
    put(ns, "recipe", p, FALSE)


def result_ids(v):
    out = []
    rs = [v.get("result")] + list(v.get("results", []) or [])
    for x in rs:
        if isinstance(x, str):
            out.append(x)
        elif isinstance(x, dict):
            it = x.get("item")
            out.append(x.get("id") or (it.get("id") if isinstance(it, dict) else it))
    return [o for o in out if isinstance(o, str)]


# Unified-material substitutions (rule 7): another mod's material item -> its c: tag.
SUBST = {
    "create:zinc_ingot": "c:ingots/zinc", "create:brass_ingot": "c:ingots/brass", "create:iron_sheet": "c:plates/iron",
    "create:brass_sheet": "c:plates/brass", "create:copper_sheet": "c:plates/copper", "create:golden_sheet": "c:plates/gold",
    "create:copper_nugget": "c:nuggets/copper", "create:brass_nugget": "c:nuggets/brass", "create:zinc_nugget": "c:nuggets/zinc",
}


def subst(o):
    """Return a copy with SUBST applied to ingredient objects (not results). Counts changes."""
    n = [0]

    def walk(x, in_result=False):
        if isinstance(x, dict):
            if not in_result and set(x.keys()) <= {"item", "count"} and x.get("item") in SUBST:
                n[0] += 1
                y = {"tag": SUBST[x["item"]]}
                if "count" in x:
                    y["count"] = x["count"]
                return y
            return {k: walk(v, in_result or k in ("result", "results")) for k, v in x.items()}
        if isinstance(x, list):
            return [walk(v, in_result) for v in x]
        return x
    return walk(o), n[0]


# ---------------------------------------------------------------------------------------------------------------
# Handcrafted: the furniture mod (audit row: Handcrafted first). Everything kept.
m = "handcrafted"
hc = json.load(open(f"{FURN}/handcrafted.json"))
row(m, "handcrafted:*", 0, "Planks and slabs at the carpentry bench, Construction 1", "keep", "exile:carpentry_bench",
    "construction", name="Handcrafted furniture", kind="block",
    notes="The pack's first furniture mod (design audit: Handcrafted first). Every piece has a furniture row")
row(m, "handcrafted:*_corner_trim", 0, "Stone or planks at the masonry table, Construction 1", "keep",
    "exile:masonry_table", "construction", name="Corner trims", kind="block",
    notes="Trims are building blocks, not furniture: they score as plain blocks. Wood trims at the carpentry bench")
row(m, "handcrafted:*_pillar_trim", 0, "Stone or planks at the masonry table, Construction 1", "keep",
    "exile:masonry_table", "construction", name="Pillar trims", kind="block")
for w in WOODS[:9]:
    row(m, f"handcrafted:{w}_*_trim", 0, "Planks at the carpentry bench, Construction 1", "keep", "exile:carpentry_bench",
        "construction", name=f"{w} trims", kind="block")
row(m, "handcrafted:*_cushion", 0, "Wool at the loom, Tailoring 1", "keep", "exile:loom", "tailoring", name="Cushions",
    kind="block")
row(m, "handcrafted:*_sheet", 0, "Wool at the loom, Tailoring 1", "keep", "exile:loom", "tailoring", name="Bed sheets",
    kind="item", notes="Dyes a fancy bed")
for p in ["*_cup", "*_plate", "*_bowl", "*_crockery_combo", "*_pot", "wood_*"]:
    row(m, f"handcrafted:{p}", 0, "Clay, terracotta or wood at the masonry table, Construction 1", "keep",
        "exile:masonry_table", "construction", name="Crockery and pots", kind="block")
row(m, "handcrafted:wood_*", 0, "Planks at the carpentry bench, Construction 1", "keep", "exile:carpentry_bench",
    "construction", name="Wooden crockery", kind="block")
row(m, "handcrafted:golden_*", 2, "A gold block (gold, Act 2) at the masonry table, Construction 10", "gate",
    "exile:masonry_table", "construction", mechanism="none", name="Golden pots", kind="block",
    notes="Gated by its input, gold (Act 2)")
for w in ("crimson", "warped"):
    row(m, f"handcrafted:{w}_*", 4, "Nether planks (Act 4) at the carpentry bench, Construction 22", "gate",
        "exile:carpentry_bench", "construction", mechanism="none", name=f"{w} furniture", kind="block",
        notes="Nether wood opens at Act 4; furniture rows moved to act 4")
for p in ["blackstone_*", "quartz_*"]:
    row(m, f"handcrafted:{p}", 4, "Nether stone (Act 4) at the masonry table, Construction 22", "gate",
        "exile:masonry_table", "construction", mechanism="none", name="Nether-stone trims", kind="block")
row(m, "handcrafted:*_trophy", 0, "A mob's drop and planks or stone at the carpentry bench, Construction 1", "keep",
    "exile:carpentry_bench", "construction", name="Trophies", kind="block")
for t, a, why in [("blaze_trophy", 4, "a blaze rod (Act 4)"), ("wither_skeleton_trophy", 4, "a wither skeleton skull (Act 4)"),
                  ("evoker_trophy", 5, "a totem of undying (Act 5)"), ("phantom_trophy", 1, "phantom membrane and a chain (Act 1)"),
                  ("skeleton_horse_trophy", 1, "a saddle (Act 1)")]:
    row(m, f"handcrafted:{t}", a, f"Needs {why}, at the carpentry bench", "gate", "exile:carpentry_bench",
        "construction", mechanism="none", kind="block")
# trophies that ate vanilla gear (rule 6): rewrite
r_hc = recipes(m)
for rid, old, new, why in [("handcrafted:pillager_trophy", "minecraft:crossbow", {"tag": "c:strings"}, "string for the crossbow"),
                           ("handcrafted:vindicator_trophy", "minecraft:iron_axe", {"tag": "c:ingots/iron"}, "an iron ingot for the iron axe")]:
    v = json.loads(json.dumps(r_hc[rid]).replace(json.dumps({"item": old}), json.dumps(new)))
    assert old not in json.dumps(v), rid
    put("handcrafted", "recipe", rid.split(":")[1], v)
    row(m, rid.replace("handcrafted:", "handcrafted:"), 1 if "vindicator" in rid else 0,
        f"Recipe takes {why} (no vanilla gear, rule 6); carpentry bench", "recipe", "exile:carpentry_bench",
        "construction", kind="block")
row(m, "handcrafted:hammer", 0, "Planks and sticks at the workbench", "keep", "exile:workbench", "construction",
    name="Hammer", kind="item", notes="Cycles trim shapes; a building tool, not gear")
row(m, "handcrafted:fancy_painting", 0, "At the carpentry bench", "keep", "exile:carpentry_bench", "construction",
    kind="item")
# furniture acts for nether wood / gold. General rule (tools/progression/check_furniture.py --fix): a furniture
# row's tier is never below the act its piece unlocks in; run it after regenerating.
for k, v in hc.items():
    p = k.split(":")[1]
    if p.startswith(("crimson_", "warped_")):
        v["act"] = 4
    if p.startswith("golden_"):
        v["act"] = 2
# tag fallbacks so Every Compat's generated pieces (modded woods) score like their originals; ids win over tags
for tag, ex in [("chairs", "oak_chair"), ("benches", "oak_bench"), ("dining_benches", "oak_dining_bench"),
                ("couches", "oak_couch"), ("tables", "oak_table"), ("desks", "oak_desk"), ("side_tables", "oak_side_table"),
                ("nightstands", "oak_nightstand"), ("drawers", "oak_drawer"), ("cupboards", "oak_cupboard"),
                ("counters", "oak_counter"), ("shelves", "oak_shelf"), ("fancy_beds", "oak_fancy_bed")]:
    if "handcrafted:block/" + tag in DATA[m]["tags"]:
        hc["#handcrafted:" + tag] = dict(hc["handcrafted:" + ex])
WRITES[f"{FURN}/handcrafted.json"] = hc

# ---------------------------------------------------------------------------------------------------------------
# Macaw's: only the pieces Handcrafted lacks (wardrobes, bookshelves, coffee and glass tables, the sink).
m = "mcwfurnitures"
HIDE_MCW = {  # piece -> the Handcrafted (or Farmer's Delight) piece that does its job
    "chair": "handcrafted:*_chair", "modern_chair": "handcrafted:*_chair", "striped_chair": "handcrafted:*_chair",
    "stool_chair": "handcrafted:*_chair", "table": "handcrafted:*_table", "end_table": "handcrafted:*_side_table",
    "desk": "handcrafted:*_desk", "covered_desk": "handcrafted:*_desk", "modern_desk": "handcrafted:*_desk",
    "drawer": "handcrafted:*_drawer", "double_drawer": "handcrafted:*_drawer", "triple_drawer": "handcrafted:*_drawer",
    "lower_triple_drawer": "handcrafted:*_drawer", "large_drawer": "handcrafted:*_drawer",
    "counter": "handcrafted:*_counter", "drawer_counter": "handcrafted:*_counter",
    "double_drawer_counter": "handcrafted:*_counter", "cupboard_counter": "handcrafted:*_counter",
    "kitchen_cabinet": "handcrafted:*_cupboard / farmersdelight:*_cabinet",
    "double_kitchen_cabinet": "handcrafted:*_cupboard / farmersdelight:*_cabinet",
    "glass_kitchen_cabinet": "handcrafted:*_cupboard / farmersdelight:*_cabinet",
}
KEEP_MCW = ["wardrobe", "modern_wardrobe", "double_wardrobe", "bookshelf", "bookshelf_cupboard", "bookshelf_drawer",
            "lower_bookshelf_drawer", "coffee_table", "glass_table", "kitchen_sink"]
mcw = sorted(IDS[m])


def mcw_piece(i):
    p = i.split(":")[1]
    if p.startswith("stripped_"):
        p = p[len("stripped_"):]
    for w in sorted(WOODS, key=len, reverse=True):
        if p.startswith(w + "_"):
            return p[len(w) + 1:], w
    return p, None


hidden_mcw = set()
for piece, rep in HIDE_MCW.items():
    members = [i for i in mcw if mcw_piece(i)[0] == piece]
    hidden_mcw |= set(members)
    row(m, f"mcwfurnitures:*_{piece}" if piece not in ("chair", "table", "drawer", "counter", "desk", "kitchen_cabinet")
        else f"mcwfurnitures:*_{piece}", 1, "Not offered: Handcrafted makes this piece", "hide",
        replaced_by=rep, name=f"Macaw's {piece.replace('_', ' ')}", kind="block",
        notes=f"Duplicate furniture piece (design audit: Macaw's only for pieces Handcrafted lacks); {len(members)} ids, recipes removed")
for p in ("couch", "chaise"):
    members = [i for i in mcw if i.endswith("_" + p)]
    hidden_mcw |= set(members)
    row(m, f"mcwfurnitures:*_{p}", 1, "Not offered: Handcrafted makes couches", "hide",
        replaced_by="handcrafted:*_couch", name=f"Macaw's {p}", kind="block",
        notes="Coloured sofas duplicate Handcrafted's couch; recipes removed")
for piece in KEEP_MCW:
    row(m, f"mcwfurnitures:*_{piece}", 1, "Logs or planks with a cabinet door or glass at the carpentry bench, Construction 5",
        "keep", "exile:carpentry_bench", "construction", name=f"Macaw's {piece.replace('_', ' ')}", kind="block",
        notes="A piece Handcrafted lacks: kept with a furniture row (stripped variants too)")
    for w in ("crimson", "warped"):
        row(m, f"mcwfurnitures:*{w}_{piece}", 4, "Nether wood (Act 4) at the carpentry bench, Construction 22", "gate",
            "exile:carpentry_bench", "construction", mechanism="none", kind="block")
row(m, "mcwfurnitures:cabinet_door", 1, "Crafting part for wardrobes, at the carpentry bench", "keep",
    "exile:carpentry_bench", "construction", kind="item")
row(m, "mcwfurnitures:cabinet_drawer", 1, "Crafting part for bookshelf drawers, at the carpentry bench", "keep",
    "exile:carpentry_bench", "construction", kind="item")
n_rm = 0
EC_TEMPLATES = []
for rid, v in recipes(m).items():
    if any(x in hidden_mcw for x in result_ids(v)):
        if re.match(r"mcwfurnitures:(stripped_)?oak_", rid):
            EC_TEMPLATES.append(rid)  # Every Compat copies the oak recipe for every other wood: leave it whole
            continue
        remove_recipe(rid)
        n_rm += 1
print("mcw recipes removed", n_rm, "hidden ids", len(hidden_mcw))
# loot bug: light gray chaise/couch drop light blue
for p in ("light_gray_chaise", "light_gray_couch"):
    lt = DATA[m]["loot_tables"][f"mcwfurnitures:blocks/{p}"]
    lt = json.loads(json.dumps(lt).replace(p.replace("light_gray", "light_blue"), p))
    put(m, "loot_table", f"blocks/{p}", lt)
row(m, "loot:mcwfurnitures:blocks/light_gray_*", 1, "Block drop", "loot", kind="loot",
    notes="Fixed: the light gray chaise and couch dropped the light blue one")
# furniture rows for every kept piece
mf = json.load(open(f"{FURN}/mcwfurnitures.json"))
CAT = {"wardrobe": ("storage", 5, "bedroom"), "modern_wardrobe": ("storage", 5, "bedroom"),
       "double_wardrobe": ("storage", 5, "bedroom"), "bookshelf": ("shelf", 4, "study"),
       "bookshelf_cupboard": ("shelf", 4, "study"), "bookshelf_drawer": ("shelf", 4, "study"),
       "lower_bookshelf_drawer": ("shelf", 4, "study"), "coffee_table": ("table", 4, "any"),
       "glass_table": ("table", 5, "any"), "kitchen_sink": ("sink", 5, "kitchen")}
for i in mcw:
    piece, w = mcw_piece(i)
    if piece in CAT and i not in mf:
        c, val, room = CAT[piece]
        mf[i] = {"category": c, "value": val, "room": room, "act": 1}
for i, v in mf.items():
    piece, w = mcw_piece(i)
    if w in ("crimson", "warped"):
        v["act"] = 4
    if i in hidden_mcw:
        raise SystemExit("furniture row for hidden " + i)
    if piece in ("bookshelf", "bookshelf_drawer", "lower_bookshelf_drawer", "bookshelf_cupboard") and w is None:
        pass
for tag, ex in [("wadrobe", "oak_wardrobe"), ("modern_wardrobe", "oak_modern_wardrobe"), ("double_wardrobe", "oak_double_wardrobe"),
                ("bookshelf", "oak_bookshelf"), ("bookshelf_cupboard", "oak_bookshelf_cupboard"),
                ("bookshelf_drawer", "oak_bookshelf_drawer"), ("lower_bookshelf_drawer", "oak_lower_bookshelf_drawer"),
                ("coffee_table", "oak_coffee_table"), ("glass_table", "oak_glass_table"), ("kitchen_sink", "oak_kitchen_sink")]:
    if "mcwfurnitures:block/" + tag in DATA[m]["tags"]:
        mf["#mcwfurnitures:" + tag] = dict(mf["mcwfurnitures:" + ex])
WRITES[f"{FURN}/mcwfurnitures.json"] = mf

# ---------------------------------------------------------------------------------------------------------------
# Chipped: the decor-variant mod (#91). Variants follow their base block's act.
m = "chipped"
row(m, "chipped:*", 0, "A base block worked at the matching Chipped bench (allowed menu, #91), Construction 1", "keep",
    "chipped:carpenters_table", "construction", name="Chipped variants", kind="block",
    notes="Default for the ~7000 variants: same act as their base block (overridden below by base)")
BASES = [  # glob, act, bench, why
    ("*_wool", 0, "loom_table", "wool"), ("*_carpet", 0, "loom_table", "wool"),
    ("*glass*", 0, "glassblower", "glass (Fire)"),
    ("*terracotta*", 0, "mason_table", "terracotta"), ("*concrete*", 0, "mason_table", "concrete"),
    ("*leaves*", 0, "botanist_workbench", "leaves"), ("*mushroom*", 0, "botanist_workbench", "mushrooms"),
    ("*iron_bars*", 1, "tinkering_table", "iron (Act 1)"), ("*iron_block*", 1, "alchemy_bench", "iron (Act 1)"),
    ("*lantern*", 1, "tinkering_table", "iron nuggets (Act 1)"), ("*redstone*", 1, "tinkering_table", "redstone (Act 1)"),
    ("*torch*", 0, "carpenters_table", "torches"), ("*redstone_torch*", 1, "tinkering_table", "redstone (Act 1)"),
    ("*redstone_wall_torch*", 1, "tinkering_table", "redstone (Act 1)"),
    ("*jack_o_lantern*", 0, "botanist_workbench", "pumpkins"),
    ("*gold_block*", 2, "alchemy_bench", "gold (Act 2)"), ("*amethyst*", 2, "alchemy_bench", "amethyst (Act 2)"),
    ("*lapis*", 3, "alchemy_bench", "lapis (Act 3)"), ("*diamond_block*", 6, "alchemy_bench", "diamond (Act 6)"),
    ("*netherite*", 5, "alchemy_bench", "netherite (Act 5)"), ("*lodestone*", 5, "alchemy_bench", "netherite (Act 5)"),
    ("*ancient_debris*", 5, "mason_table", "ancient debris (Act 5)"),
    ("*glowstone*", 4, "alchemy_bench", "glowstone (Nether, Act 4)"),
    ("*redstone_lamp*", 4, "tinkering_table", "glowstone (Nether, Act 4)"),
    ("*soul*", 4, "tinkering_table", "soul sand or soil (Nether, Act 4)"),
    ("*sea_lantern*", 5, "tinkering_table", "prismarine (ocean monuments, Act 5)"),
    ("*prismarine*", 5, "mason_table", "prismarine (ocean monuments, Act 5)"),
    ("*sponge*", 5, "alchemy_bench", "sponge (ocean monuments, Act 5)"),
    ("*netherrack*", 4, "mason_table", "netherrack (Act 4)"), ("*basalt*", 4, "mason_table", "basalt (Act 4)"),
    ("*blackstone*", 4, "mason_table", "blackstone (Act 4)"), ("*nether_brick*", 4, "mason_table", "nether bricks (Act 4)"),
    ("*magma*", 4, "mason_table", "magma (Act 4)"), ("*obsidian*", 4, "mason_table", "obsidian (Act 4)"),
    ("*quartz*", 4, "mason_table", "nether quartz (Act 4)"),
    ("*crimson*", 4, "carpenters_table", "Nether wood (Act 4)"), ("*warped*", 4, "carpenters_table", "Nether wood (Act 4)"),
    ("*shroomlight*", 4, "botanist_workbench", "shroomlight (Act 4)"), ("*froglight*", 4, "botanist_workbench", "froglights (magma cubes, Act 4)"),
    ("*nether_wart*", 4, "botanist_workbench", "nether wart (Act 4)"), ("*nether_sprouts*", 4, "botanist_workbench", "Nether plants (Act 4)"),
    ("*end_stone*", 8, "mason_table", "end stone (Act 8)"), ("*purpur*", 8, "mason_table", "purpur (Act 8)"),
]
# truth from Chipped's own tags, to check the globs
tagact = {}
ACT_OF_BASE = {}
d = DATA[m]
members = {k.split("/", 1)[1]: set(x if isinstance(x, str) else x["id"] for x in v) for k, v in d["tags"].items()
           if k.startswith("chipped:item/")}
for g, a, bench, why in BASES:
    row(m, "chipped:" + g, a, f"Variant of {why} at the {bench.replace('_', ' ')}", "keep" if a == 0 else "gate",
        f"chipped:{bench}", "construction", mechanism="none", kind="block")
row(m, "chipped:*emerald_block*", "-", "Cut: emeralds are gone (rule 8)", "cut",
    replaced_by="chipped:*amethyst_block* variants (gem-block decor)", kind="block",
    notes="Unobtainable base; the alchemy bench recipe group drops emerald")
row(m, "chipped:*crying_obsidian*", 4, "Variant of crying obsidian (Act 4) at the alchemy bench", "gate",
    "chipped:alchemy_bench", "construction", mechanism="none", kind="block")
row(m, "chipped:*raw_copper_block*", 0, "Variant of raw copper (Act 0) at the mason table", "keep",
    "chipped:mason_table", "construction", kind="block")
row(m, "chipped:*waxed*", 0, "Variant of waxed copper (copper and honeycomb, Act 0) at the alchemy bench", "keep",
    "chipped:alchemy_bench", "construction", kind="block")
# check globs against Chipped's tags
def chip_act(i):
    a = None
    for r_ in ROWS:
        if r_["mod"] == m and r_["item"].startswith("chipped:") and fnmatch.fnmatchcase(i, r_["item"]):
            a = r_["act"]
    return a
BASE_ACT = {"amethyst_block": "2", "ancient_debris": "5", "basalt": "4", "blackstone": "4", "gilded_blackstone": "4",
            "crimson_door": "4", "crimson_fungus": "4", "crimson_planks": "4", "crimson_roots": "4", "crimson_stem": "4",
            "crimson_trapdoor": "4", "stripped_crimson_stem": "4", "warped_door": "4", "warped_fungus": "4",
            "warped_planks": "4", "warped_roots": "4", "warped_stem": "4", "warped_trapdoor": "4",
            "stripped_warped_stem": "4", "warped_wart_block": "4", "nether_wart_block": "4", "nether_sprouts": "4",
            "crying_obsidian": "4", "obsidian": "4", "dark_prismarine": "5", "prismarine": "5", "sea_lantern": "5",
            "sponge": "5", "diamond_block": "6", "emerald_block": "-", "end_stone": "8", "purpur_block": "8",
            "glowstone": "4", "redstone_lamp": "4", "gold_block": "2", "raw_gold_block": "2", "iron_block": "1",
            "raw_iron_block": "1", "iron_bars": "1", "lantern": "1", "special_lantern": "1", "soul_lantern": "4",
            "special_soul_lantern": "4", "lapis_block": "3", "lodestone": "5", "magma_block": "4",
            "nether_bricks": "4", "red_nether_bricks": "4", "netherite_block": "5", "netherrack": "4",
            "ochre_froglight": "4", "pearlescent_froglight": "4", "verdant_froglight": "4", "quartz_block": "4",
            "redstone_block": "1", "redstone_torch": "1", "shroomlight": "4", "soul_sand": "4"}
BENCH_OF = {}
for rid_, v_ in recipes(m).items():
    if v_.get("type") == "chipped:workbench" and rid_ != "chipped:compat/conversion":
        for x in v_["ingredients"]:
            BENCH_OF[x["tag"].split(":")[1]] = rid_.split(":")[1]
bad = []
for base, mem in members.items():
    want = BASE_ACT.get(base, "0")
    for i in mem:
        if i.startswith("chipped:"):
            got = chip_act(i)
            if got != want:
                bad.append((i, base, want, got))
fix = collections.defaultdict(list)
for i, base, want, got in bad:
    fix[(base, want)].append(i)
for (base, want), lst in sorted(fix.items()):
    for i in sorted(lst):
        bench = BENCH_OF.get(base, "mason_table")
        row(m, i, want if want != "-" else "-", f"Variant of {base.replace('_', ' ')} (Act {want})",
            "gate" if want not in ("0", "-") else "keep", f"chipped:{bench}" if want != "-" else "", "construction" if want != "-" else "",
            mechanism="none", kind="block", notes="Per-id fix where a base glob overmatched")
print("chipped glob fixes", len(bad))
# benches: craftable at Act 0/1/2 from pack materials (no vanilla gear), each its own station
BENCH = {
    "carpenters_table": (0, "Planks, a crafting table and copper, Construction 1", "construction",
                         {"A": {"tag": "c:ingots/copper"}, "I": {"tag": "c:ingots/copper"}}),
    "mason_table": (0, "Bricks, logs, a crafting table and copper, Construction 1", "construction",
                    {"I": {"tag": "c:ingots/copper"}}),
    "loom_table": (0, "Wool, logs and sticks, Tailoring 1", "tailoring", {}),
    "botanist_workbench": (0, "Flower pots and slabs, Farming 1", "farming", {}),
    "glassblower": (1, "Iron, glass, bricks and a blast furnace (Act 1), Construction 5", "construction",
                    {"I": {"tag": "c:ingots/iron"}}),
    "tinkering_table": (1, "Iron and redstone (Act 1), Engineering 5", "engineering",
                        {"I": {"tag": "c:ingots/iron"}, "R": {"tag": "c:dusts/redstone"}}),
    "alchemy_bench": (2, "Amethyst and gold (Act 2) instead of a brewing stand and an enchanting table, Alchemy 10",
                      "alchemy", {"B": {"tag": "c:gems/amethyst"}, "E": {"tag": "c:ingots/gold"}}),
}
rch = recipes(m)
for b, (a, gate, sk, keys) in BENCH.items():
    rid = f"minecraft:workbench/{b}"
    v = json.loads(json.dumps(rch[rid]))
    for k, ing in keys.items():
        assert k in v["key"], (b, k)
        v["key"][k] = ing
    if keys:
        put("minecraft", "recipe", f"workbench/{b}", v)
    row(m, f"chipped:{b}", a, gate, "recipe" if keys else "keep", "exile:workbench", sk, kind="block",
        notes="A Chipped bench: an allowed menu (#91). Recipe file is Chipped's own, under data/minecraft/recipe/workbench/"
        + ("; rewritten to pack materials" if keys else ""))
# the alchemy bench group loses emerald blocks
v = json.loads(json.dumps(rch["chipped:alchemy_bench"]))
v["ingredients"] = [x for x in v["ingredients"] if x.get("tag") != "chipped:emerald_block"]
put("chipped", "recipe", "alchemy_bench", v)
row(m, "recipe:chipped:alchemy_bench", 2, "Alchemy bench variant group", "recipe", "chipped:alchemy_bench",
    "alchemy", kind="recipe", notes="Emerald blocks dropped from the group (rule 8)")
for t, bench in [("saw", "carpenters_table"), ("chisel", "mason_table"), ("needles", "loom_table"),
                 ("multimeter", "tinkering_table"), ("watering_can", "botanist_workbench"), ("alchemy_book", "alchemy_bench")]:
    remove_recipe(f"chipped:{t}")
    row(m, f"chipped:{t}", "-", "Cut: a hand-held copy of a bench's menu", "cut", replaced_by=f"chipped:{bench}",
        kind="item", notes="Skeuomorphic first: variants are made at the placed bench, not from the hand")
remove_recipe("chipped:compat/conversion")
row(m, "recipe:chipped:compat/conversion", 0, "Removed", "cut", replaced_by="almostunified (one item per metal block)",
    kind="recipe", notes="Swapped one mod's metal block for another's; Almost Unified leaves only one of each")
row(m, "mechanic:chipped_bench_skills", 0, "Chipped benches as stations: carpenter's and mason tables train Construction, loom Tailoring, botanist Farming, tinkering Engineering, glassblower needs Hot heat, alchemy bench Alchemy",
    "hook", replaced_by="exile:stations (#20)", kind="mechanic", notes="#91 optional item; Core's station table (#20) names the skill per bench and pays XP per variant")
row(m, "mechanic:chipped_our_stones", 0, "Our stones (Foundry stone, biome stones, Create palette stones, gabbro, dolomite, breccia) need Chipped variant data from our stone generator",
    "hook", replaced_by="stone family generator (#88, #91)", kind="mechanic", notes="Every Compat covers woods only")
row(m, "mechanic:chipped_modded_woods", 0, "Every Compat generates Chipped wood variants for every modded wood (Twilight, Garnished, Quark, Tinkers, redwood)",
    "keep", kind="mechanic", mechanism="config", notes="everycomp-entries.toml entries.wood_type.chipped all on (default); verify redwood in a dev world (#91)")

# ---------------------------------------------------------------------------------------------------------------
# Chisels & Bits: micro-blocks only. One chisel (iron).
m = "chiselsandbits"
row(m, "chiselsandbits:*", 1, "Chisel a placed block into bits with the iron chisel (Act 1), Construction 5", "keep",
    "exile:workbench", "construction", name="Chisels & Bits", kind="block",
    notes="Micro-blocks only (#91). Chiseled blocks score a small capped decoration value (furniture category 'carving')")
for t in ("stone", "gold", "diamond", "netherite"):
    remove_recipe(f"chiselsandbits:chisel_{t}")
    row(m, f"chiselsandbits:chisel_{t}", "-", "Cut: a chisel tier that differs only in durability", "cut",
        replaced_by="chiselsandbits:chisel_iron", kind="item", notes="Verbs, not numbers (rule 2)")
for t in ("stone", "iron", "gold", "diamond", "netherite"):
    row(m, f"chiselsandbits:bitsaw_{t}", 1, "Not offered (no recipe in this build)", "hide", kind="item",
        replaced_by="chiselsandbits:chisel_iron")
row(m, "chiselsandbits:chisel_iron", 1, "Iron and a stick at the workbench (Act 1), Construction 5", "gate",
    "exile:workbench", "construction", mechanism="none", kind="item", notes="The one chisel; a building tool, not gear")
v = json.loads(json.dumps(recipes(m)["chiselsandbits:unseal"]))
v["ingredients"] = [{"tag": "c:sands"}, {"item": "minecraft:paper"}]
put(m, "recipe", "unseal", v)
row(m, "chiselsandbits:unseal", 1, "Sand and paper at the workbench (no sponge, which is Act 5)", "recipe",
    "exile:workbench", "construction", kind="item")
row(m, "chiselsandbits:bit_bag*", 1, "Wool and a bit; holds bits only", "keep", "exile:loom", "tailoring", kind="item",
    notes="Holds only bits (no general storage), so it stays")
row(m, "chiselsandbits:chiseled_printer", 2, "Chisel station: copies chiseled designs from bits you supply", "keep",
    "exile:workbench", "construction", kind="block")

# ---------------------------------------------------------------------------------------------------------------
# FramedBlocks vs Copycats+: one look-copying system. Default: FramedBlocks (the carpentry bench's frames).
m = "framedblocks"
row(m, "framedblocks:*", 0, "Framed cube from planks and sticks, shaped at the carpentry bench, Construction 1", "keep",
    "exile:carpentry_bench", "construction", name="Framed blocks", kind="block",
    notes="The one way to make a block take another block's look (design call: FramedBlocks over Copycats+ shapes)")
for p, a, why in [("framedblocks:framed_iron_*", 1, "iron (Act 1)"), ("framedblocks:*rail*", 1, "rails (iron, Act 1)"),
                  ("framedblocks:framed_gold_*", 2, "gold (Act 2)"), ("framedblocks:framed_waterloggable_gold_*", 2, "gold (Act 2)"),
                  ("framedblocks:framed_obsidian_*", 4, "obsidian (Act 4)"), ("framedblocks:framed_waterloggable_obsidian_*", 4, "obsidian (Act 4)"),
                  ("framedblocks:framed_soul_*", 4, "soul soil (Act 4)"), ("framedblocks:framed_redstone_*", 1, "redstone (Act 1)"),
                  ("framedblocks:framed_glowing_*", 4, "glowstone or glow ink (Act 4)"), ("framedblocks:framed_reinforcement", 4, "obsidian (Act 4)"),
                  ("framedblocks:framed_lantern", 1, "iron nuggets (Act 1)"), ("framedblocks:framed_chain", 1, "iron (Act 1)"),
                  ("framedblocks:framed_bars", 1, "iron (Act 1)"), ("framedblocks:framed_key", 1, "iron nuggets (Act 1)"),
                  ("framedblocks:framed_lightning_rod", 0, "copper (Act 0)"), ("framedblocks:framed_target", 1, "redstone (Act 1)"),
                  ("framedblocks:framed_bouncy_cube", 0, "slime (Act 0)"), ("framedblocks:framed_one_way_window", 0, "tinted glass")]:
    row(m, p, a, f"Needs {why}", "gate", "exile:carpentry_bench", "construction", mechanism="none", kind="block")
row(m, "framedblocks:framed_chest", 0, "Framed cubes; a chest with a look", "keep", "exile:carpentry_bench",
    "construction", kind="block", notes="Follows the storage family's chest ruling (same job as a chest)")
row(m, "framedblocks:framed_secret_storage", 0, "Framed cubes; a hidden chest", "keep", "exile:carpentry_bench",
    "construction", kind="block", notes="Follows the storage family's chest ruling")
cut_fb = {"framedblocks:framing_saw": ("exile:carpentry_bench", "Its own crafting menu; framed shapes are made from framed cubes at the carpentry bench"),
          "framedblocks:powered_framing_saw": ("exile:carpentry_bench", "Menu plus free FE before Act 7"),
          "framedblocks:framed_tank": ("create:fluid_tank", "Fluid storage is Create's tanks"),
          "framedblocks:framed_hopper": ("create:chute", "Item transport is Create's chutes and funnels"),
          "framedblocks:framed_axe": ("tconstruct:hand_axe", "Gear is Tinkers only (rule 6); framedblocks:framed_hammer removes camos"),
          "framedblocks:phantom_paste": ("copycats:copycat_ghost_block", "The intangible feature is off (framedblocks-server enableIntangibleFeature=false)")}
for i, (rep, why) in cut_fb.items():
    row(m, i, "-", "Cut", "cut", replaced_by=rep, kind="item" if "paste" in i or "axe" in i else "block", notes=why)
row(m, "framedblocks:error", 0, "Internal placeholder", "hide", kind="block")
n = 0
for rid, v in recipes(m).items():
    if rid.startswith("framedblocks:framing_saw/") or any(x in cut_fb for x in result_ids(v)):
        remove_recipe(rid)
        n += 1
row(m, "recipe:framedblocks:framing_saw/*", "-", "Removed with the framing saw", "cut", replaced_by="exile:carpentry_bench",
    kind="recipe", notes=f"{n} recipes removed (saw recipes and cut items)")
row(m, "framedblocks:framed_wrench", 0, "Rotates framed blocks", "keep", "exile:workbench", "construction", kind="item",
    notes="Request create-core: if Create's wrench (c:tools/wrench) rotates framed blocks in game, cut this for it")

m = "copycats"
CC_KEEP = {"copycat_cogwheel": 1, "copycat_large_cogwheel": 1, "copycat_shaft": 1, "copycat_fluid_pipe": 1,
           "copycat_glass_fluid_pipe": 1, "copycat_ghost_block": 1, "copycat_base": 1, "wrapped_copycat": 1}
row(m, "copycats:*", "-", "Cut by config: decorative copycat shapes duplicate FramedBlocks", "cut",
    mechanism="config", replaced_by="framedblocks:* (the matching framed shape)", name="Copycats+ shapes", kind="block",
    notes="copycats-common.toml features off; recipes carry copycats:feature_enabled conditions")
for i in CC_KEEP:
    row(m, f"copycats:{i}", 1, "Zinc (Act 1) with the Create part, Engineering 5" if "cog" in i or "shaft" in i or "pipe" in i
        else "Zinc (Act 1) on the stonecutter, Construction 5", "keep", "minecraft:stonecutter" if i == "copycat_ghost_block" else "exile:engineering_bench",
        "engineering" if i != "copycat_ghost_block" else "construction", kind="block",
        notes="Kept: a verb FramedBlocks lacks (a working Create part, or a walk-through block, with another block's look)")
for rid in ("copycats:crafting/copycat_cogwheel", "copycats:crafting/copycat_large_cogwheel", "copycats:crafting/copycat_fluid_pipe"):
    v, k = subst(recipes(m)[rid])
    if k:
        put("copycats", "recipe", rid.split(":")[1], v)
row(m, "recipe:copycats:crafting/copycat_*", 1, "Zinc by tag", "recipe", kind="recipe",
    notes="create:zinc_ingot -> #c:ingots/zinc (rule 7)")

# ---------------------------------------------------------------------------------------------------------------
# Every Compat: wood sets for every wood (#88)
m = "everycomp"
row(m, "everycomp:all_woods", 0, "Creative tab icon", "hide", kind="item")
row(m, "mechanic:everycomp_wood_sets", 0, "Generated wood sets: Chipped, Create windows, Farmer's Delight cabinets, Handcrafted, Macaw's, Quark, Storage Drawers, Twilight, for every detected wood",
    "config", kind="mechanic", notes="Covers Twilight (8 woods), Garnished (sepia, nut), Quark, Tinkers woods; Macaw's pieces that are hidden are switched off in everycomp-entries.toml. Our redwood is detected from its planks and log: verify in a dev world (#88)")
row(m, "mechanic:everycomp_gaps", 0, "Wood sets Every Compat has no module for: Create Deco, Design n' Decor, Interiors (not per-wood), and Things and Misc's sails (per-wood: create-core's)", "hook",
    replaced_by="logical-completion generator (#88, #90)", kind="mechanic",
    notes="Twilight, Garnished (nut, sepia), Quark, Tinkers and our woods lack Things and Misc sails")
row(m, "mechanic:everycomp_drawers_recipe", 3, "Every Compat's generated Storage Drawers must use the Resonium recipe shape storage set for oak drawers", "hook",
    replaced_by="storage family's drawer recipes (#76, #88)", kind="mechanic",
    notes="Storage request: check in game whether EC copies the overridden oak recipe; if not, write per-wood recipes")
row(m, "mechanic:everycomp_mcw_templates", 1, "Macaw's oak and stripped oak recipes for the hidden pieces stay whole: Every Compat copies them for every other wood (boot test: 43 errors when they were off)",
    "config", kind="mechanic", mechanism="config",
    notes="Wave 3 fix. The hidden pieces are not generated for other woods: everycomp-entries.toml entries.wood_type.mcwfurnitures and everycomp-hazardous.toml entryset.blacklist both list them. "
    "The 42 oak recipes stay live, so the hidden oak pieces can still be crafted blind (not in EMI): Core hook to refuse hidden results (hook H7 in families/decor.md)")

# ---------------------------------------------------------------------------------------------------------------
# Create Deco
m = "createdeco"
row(m, "createdeco:*", 1, "Iron, zinc, copper or brass worked at the masonry table or a Create press, Construction 5", "keep",
    "exile:masonry_table", "construction", name="Create Deco", kind="block",
    notes="Metal decor follows its metal's act; bricks follow the stone")
for p, a, why, st in [("*andesite*", 0, "andesite alloy (Act 0)", "exile:masonry_table"), ("*copper*", 0, "copper (Act 0)", "exile:masonry_table"),
                      ("*_bricks", 0, "clay and dye (Act 0)", "exile:masonry_table"), ("*_bricks_*", 0, "clay and dye (Act 0)", "exile:masonry_table"),
                      ("*brick_*", 0, "clay and dye (Act 0)", "exile:masonry_table"),
                      ("*iron*", 1, "iron (Act 1)", "exile:masonry_table"), ("*zinc*", 1, "zinc (Act 1)", "exile:masonry_table"),
                      ("*brass*", 1, "brass (Act 1)", "exile:masonry_table"), ("*industrial_iron*", 1, "industrial iron (Act 1)", "exile:masonry_table"),
                      ("*_placard", 1, "an item frame and a sheet (Act 1)", "exile:carpentry_bench"),
                      ("decal_*", 1, "an iron sheet and dye (Act 1)", "exile:masonry_table"),
                      ("*_shipping_container", 3, "a Create item vault (Act 3)", "exile:engineering_bench"),
                      ("*netherite*", 5, "netherite (Act 5)", "exile:masonry_table")]:
    row(m, "createdeco:" + p, a, f"Needs {why}", "keep" if a == 0 else "gate", st,
        "construction" if "container" not in p else "engineering", mechanism="none", kind="block")
coins = sorted(i for i in IDS[m] if "_coin" in i)
for i in coins:
    pass
row(m, "createdeco:*_coin", "-", "Cut: the pack has four coins", "cut", replaced_by="exile_commons:copper_coin",
    kind="item", notes="Rule 8 / redundancy audit (Money): coins are Exile Commons' copper, silver, gold and platinum")
row(m, "createdeco:*_coinstack", "-", "Cut with the coins", "cut", replaced_by="exile_commons:copper_coin", kind="block")
row(m, "createdeco:netherite_nugget", 5, "Netherite (Act 5)", "keep", kind="item",
    notes="Request materials: one netherite nugget item (#c:nuggets/netherite)")
row(m, "createdeco:zinc_sheet", 1, "Zinc pressed in a Create press (Act 1)", "keep", "create:mechanical_press",
    "engineering", kind="item", notes="Request materials: tag #c:plates/zinc")
row(m, "createdeco:industrial_iron_*", 1, "Industrial iron decor (Create's industrial iron block, Act 1)", "gate",
    "exile:masonry_table", "construction", mechanism="none", kind="block")
for f, tag in (("ingot", "c:ingots/cast_iron"), ("nugget", "c:nuggets/cast_iron"), ("sheet", "c:plates/cast_iron")):
    row(m, f"createdeco:industrial_iron_{f}", 1, "Merged: Almost Unified swaps it for cast iron (materials)", "merge",
        replaced_by="#" + tag, kind="item", notes="Materials folds Create Deco's industrial iron into cast iron; Create's industrial iron block stays")
for rid, v in recipes(m).items():
    if any("_coin" in x for x in result_ids(v)) or rid.startswith("createdeco:pressing/coins/"):
        remove_recipe(rid)

# ---------------------------------------------------------------------------------------------------------------
# Design n' Decor
m = "dndecor"
row(m, "dndecor:*", 1, "Metal, stone or dye at the masonry table or the stonecutter, Construction 5", "keep",
    "exile:masonry_table", "construction", name="Design n' Decor", kind="block",
    notes="Colour skins of Create parts (cogwheels, flywheels, fans, crushing wheels, millstones, display boards) are looks, not new machines")
for p, a, why in [("*copper*", 0, "copper (Act 0)"), ("*andesite*", 0, "andesite (Act 0)"), ("*gabbro*", 0, "granite smelted (Act 0)"),
                  ("*dolomite*", 0, "diorite smelted (Act 0)"), ("*_small_*_tiles", 0, "stone and dye"),
                  ("*cut_*", 0, "stone (Act 0)"), ("*layered_*", 0, "stone (Act 0)"), ("*_pillar", 0, "stone (Act 0)"),
                  ("*_velvet_block", 0, "wool (Act 0)"),
                  ("*_crushing_wheel", 1, "a Create crushing wheel (Act 1)"), ("*_millstone", 1, "a Create millstone (Act 1)"),
                  ("*iron*", 1, "iron (Act 1)"), ("*zinc*", 1, "zinc (Act 1)"), ("*brass*", 1, "brass (Act 1)"),
                  ("*gold*", 2, "gold (Act 2)"), ("*container", 3, "a Create item vault (Act 3)"),
                  ("*blackstone*", 4, "blackstone (Act 4)"), ("*basalt*", 4, "basalt (Act 4)"), ("*netherrack*", 4, "netherrack (Act 4)"),
                  ("*scorchia*", 4, "scorchia"), ("*netherite*", 5, "netherite (Act 5)")]:
    row(m, "dndecor:" + p, a, f"Needs {why}", "keep" if a == 0 else "gate", "exile:masonry_table", "construction",
        mechanism="none", kind="block")
for c in DYEDEPOT:
    for g in (f"{c}_*", f"*_{c}_*"):
        row(m, f"dndecor:{g}", 1, "Not offered: needs Dye Depot, which the pack does not add", "hide", kind="block",
            replaced_by="the 16 vanilla colours", notes="Recipes are conditional on dye_depot and never load")

# ---------------------------------------------------------------------------------------------------------------
# Create: Framed: coloured framed glass, cardboard and windows (not a look-copying mod)
m = "createframed"
row(m, "createframed:*", 1, "Create's framed glass or cardboard with dye at the masonry table, Construction 5", "keep",
    "exile:masonry_table", "construction", name="Create: Framed", kind="block",
    notes="Colours and window styles for Create's framed glass and cardboard: decor, not a second look-copy system")
for p, a, why in [("*_cardboard*", 1, "Create cardboard (Act 1)"), ("*package*", 4, "Create packages (logistics, Act 4)"),
                  ("andesite_alloy_window*", 0, "andesite alloy (Act 0)"), ("copper_window*", 0, "copper (Act 0)"),
                  ("brass_window*", 1, "brass (Act 1)"), ("zinc_window*", 1, "zinc (Act 1)"), ("*quartz_window*", 4, "quartz (Act 4)"),
                  ("*karpboard*", 1, "Create cardboard (Act 1)"), ("pulp_block", 1, "Create pulp (Act 1)")]:
    row(m, "createframed:" + p, a, f"Needs {why}", "gate", "exile:masonry_table", "construction", mechanism="none",
        kind="block")
row(m, "createframed:framed_radon_lamp_*", 1, "Not offered: made from Alex's Caves radon lamps, not in the pack", "hide",
    kind="block", notes="Recipes conditional on alexscaves")
row(m, "createframed:*rare*", 4, "Easter-egg package skins", "hide", kind="item")
for c in DYEDEPOT:
    for g in (f"{c}_*", f"*_{c}_*"):
        row(m, f"createframed:{g}", 1, "Not offered: needs Dye Depot", "hide", kind="block", replaced_by="the 16 vanilla colours")
    row(m, f"createframed:package/rigging/{c}", 1, "Not offered: needs Dye Depot", "hide", kind="item")
    for suf in ("seat", "postbox", "toolbox", "table_cloth", "valve_handle"):
        row(m, f"create:{c}_{suf}", 1, "Not offered: a Dye Depot colour of a Create part, registered by Create: Framed",
            "hide", kind="block", replaced_by=f"create:*_{suf} in the 16 vanilla colours",
            notes="Create namespace id added by createframed")

# ---------------------------------------------------------------------------------------------------------------
# Create: Interiors: seats that ride contraptions
m = "interiors"
row(m, "interiors:*", 1, "Wool and a Create seat at the carpentry bench, Construction 5", "keep", "exile:carpentry_bench",
    "construction", name="Create: Interiors", kind="block",
    notes="Chairs that work as Create seats on contraptions and trains: a verb Handcrafted's chairs lack")
row(m, "interiors:kelp_*", 1, "Dried kelp and a Create seat", "keep", "exile:carpentry_bench", "construction", kind="block")
row(m, "interiors:*_cushion", 0, "Wool at the loom (an upholstery part)", "keep", "exile:loom", "tailoring", kind="item")
row(m, "interiors:seatwood_planks", 1, "Crafting part", "keep", "exile:carpentry_bench", "construction", kind="block")

# ---------------------------------------------------------------------------------------------------------------
# Create: Wooden Sails
m = "create_wooden_sails"
row(m, "create_wooden_sails:*", "-", "Cut: a second set of wooden windmill sails (ruling R5)", "cut",
    replaced_by="create_things_and_misc:*_sail", name="Wooden sails", kind="block",
    notes="Create: Things and Misc's sails (fixed by create-core) are the one set; recipes removed")
for rid in recipes(m):
    remove_recipe(rid)

# ---------------------------------------------------------------------------------------------------------------
# Create: Harmonics: music on rotation; one record
m = "createharmonics"
row(m, "createharmonics:andesite_jukebox", 1, "Andesite alloy, rose quartz and a transmitter (Act 1), Engineering 5", "keep",
    "exile:engineering_bench", "engineering", kind="block", notes="Plays ethereal records on rotation; scores as room decor")
row(m, "createharmonics:ethereal_record_base", 1, "A music disc, amethyst and iron sheets", "keep", "exile:engineering_bench",
    "engineering", kind="item")
row(m, "createharmonics:record_press_base", 1, "Mechanical crafter: brass, electron tubes, a precision mechanism", "keep",
    "create:mechanical_crafter", "engineering", kind="block")
row(m, "createharmonics:brass_ethereal_record", 1, "Brass deployed onto a record base (Act 1)", "recipe", "create:deployer",
    "engineering", kind="item", notes="The one ethereal record")
row(m, "createharmonics:broken_brass_ethereal_record", 1, "A worn-out record; pressed back into amethyst", "keep",
    kind="item")
for t in ("stone", "gold", "emerald", "diamond", "netherite"):
    row(m, f"createharmonics:{t}_ethereal_record", "-", "Cut: a record tier that only lasts longer", "cut",
        replaced_by="createharmonics:brass_ethereal_record", kind="item",
        notes="Verbs, not numbers (rule 2)" + ("; emeralds are gone (rule 8)" if t == "emerald" else ""))
    row(m, f"createharmonics:broken_{t}_ethereal_record", "-", "Cut with its record", "cut",
        replaced_by="createharmonics:broken_brass_ethereal_record", kind="item")
    remove_recipe(f"createharmonics:deploying/ethereal_record/00_crafting/{t}")
    remove_recipe(f"createharmonics:pressing/ethereal_record/{t}")
row(m, "createharmonics:creative_ethereal_record", 1, "Creative only", "hide", kind="item")
row(m, "createharmonics:ethereal_record_block", 1, "Internal block", "hide", kind="block")
for rid in ("createharmonics:deploying/ethereal_record/00_crafting/brass", "createharmonics:base_record",
            "createharmonics:mechanical_crafting/record_press_base"):
    v, k = subst(recipes(m)[rid])
    if k:
        put(m, "recipe", rid.split(":")[1], v)

# ---------------------------------------------------------------------------------------------------------------
# Dreams & Desires: machines checked against Create's processing (one recipe per output)
m = "dndesires"
row(m, "dndesires:*", 1, "Create parts at the engineering bench, Engineering 5", "keep", "exile:engineering_bench",
    "engineering", name="Dreams & Desires", kind="block")
for p, a, why in [("*breccia*", 0, "stone"), ("*asphalt*", 1, "Create's asphalt mix"), ("*bore_block*", 1, "andesite alloy and iron"),
                  ("cog_crank", 0, "a hand crank and a cogwheel"), ("large_cog_crank", 0, "a hand crank and a large cogwheel"),
                  ("inverse_gearshift", 1, "a gearshift"), ("omni_gearbox", 1, "brass casing"), ("omni_speed_controller", 2, "a speed controller"),
                  ("multimeter", 1, "a speedometer and a stressometer"), ("fluid_gauge", 0, "copper"), ("fluid_hatch", 0, "copper"),
                  ("roll_table", 1, "iron and a depot"), ("overburden_casing", 1, "andesite casing and iron"),
                  ("industrial_casing", 1, "copper casing and zinc"), ("industrial_fan", 3, "industrial casing; same fan recipes, faster"),
                  ("hydraulic_press", 3, "a press, a tank and copper; compacts palette stones"),
                  ("gold_mixer", 2, "gold whisk; same mixing recipes, faster"), ("gold_whisk", 2, "gold sheets (Act 2)"),
                  ("stirling_engine", 1, "brass and zinc: a small fuel engine burning from the fuel table"),
                  ("sanding_sail", 1, "sand and cardboard: fan sanding (automates sandpaper and axe scraping)"),
                  ("dragon_breathing_sail", 8, "a dragon head (Act 8): fan dragon breathing"),
                  ("gatling_breaker", 5, "netherite and diamond: a faster drill")]:
    row(m, "dndesires:" + p, a, f"Needs {why}", "gate" if a else "keep", "exile:engineering_bench", "engineering",
        mechanism="none", kind="block")
for p in ("*_milkshake", "*_milkshake_bucket"):
    row(m, "dndesires:" + p, 1, "Sugar, snow and flavour in a Create mixer (Act 1), Cooking 5", "keep", "create:mechanical_mixer",
        "cooking", kind="item", notes="Request food: food-table rows and nutrients for the five milkshakes")
cut_dd = {
    "dndesires:freezing_sail": ("minecraft:packed_ice", "Every freezing recipe makes an output vanilla already makes another way (ice, snow, obsidian, slime)"),
    "dndesires:seething_sail": ("create:crushing_wheel", "Seething doubles crushed ore into ingots: a second ore chain (one chain: Create washing, then smelting)"),
    "dndesires:burner": ("create:blaze_burner", "Only used for the seething sail"),
    "dndesires:blasting_sail": ("minecraft:lava", "Create's fan already blasts in front of lava or fire"),
    "dndesires:smoking_sail": ("minecraft:campfire", "Create's fan already smokes in front of a campfire"),
    "dndesires:splashing_sail": ("minecraft:water", "Create's fan already washes in front of water"),
    "dndesires:haunting_sail": ("minecraft:soul_fire", "Create's fan already haunts in front of soul fire"),
    "dndesires:coal_piece": ("minecraft:coal", "A second coal unit; fuel comes from the one fuel table"),
    "dndesires:diamond_shard": ("minecraft:diamond", "Only came from seething coal"),
    "dndesires:lapis_lazuli_shard": ("minecraft:lapis_lazuli", "Only came from seething calcite"),
    "dndesires:handheld_drill": ("tconstruct:pickaxe", "Gear is Tinkers only (rule 6)"),
    "dndesires:handheld_saw": ("tconstruct:hand_axe", "Gear is Tinkers only (rule 6)"),
    "dndesires:spud_sentry": ("createbigcannons:autocannon_breech", "A weapon block; mounted weapons are Create Big Cannons"),
    "dndesires:smart_hopper": ("create:smart_chute", "Item transport is Create's chutes and funnels"),
}
for i, (rep, why) in cut_dd.items():
    row(m, i, "-", "Cut", "cut", replaced_by=rep, kind="block" if "sail" in i or i.endswith(("burner", "hopper", "sentry")) else "item",
        notes=why)
for p in ("handheld_drill/*", "handheld_saw/*", "gatling_breaker/*"):
    row(m, "dndesires:" + p, 1, "Model part", "hide", kind="item")
row(m, "dndesires:creative_gear_motor", 1, "Creative only", "hide", kind="block")
row(m, "dndesires:powered_flywheel", 1, "No recipe; placed form of a flywheel", "hide", kind="block")
row(m, "dndesires:cardboard_package_*", 4, "Package skins", "hide", kind="item")
row(m, "dndesires:rare_*", 4, "Easter-egg package skins", "hide", kind="item")
rm_dd = 0
for rid, v in recipes(m).items():
    p = rid.split(":")[1]
    res = result_ids(v)
    if (p.startswith(("seething/", "freezing/")) or p in ("hydraulic_compacting/cobblestone_gen", "hydraulic_compacting/stone_gen",
                                                         "hydraulic_compacting/basalt_gen", "crafting/frogport", "crafting/transmitter",
                                                         "crafting/multimeter_speed", "crafting/multimeter_stress")
            or any(x in cut_dd for x in res) or p.startswith("burner_")
            or any(x in json.dumps(v) for x in ['"' + c + '"' for c in cut_dd])):
        remove_recipe(rid)
        rm_dd += 1
    else:
        v2, k = subst(v)
        if k:
            put("dndesires", "recipe", p, v2)
row(m, "recipe:dndesires:seething/*", "-", "Removed", "cut", replaced_by="create:crushing_wheel then splashing and smelting",
    kind="recipe", notes="One ore chain; also removes diamonds from coal, lapis from calcite, debris doubling")
row(m, "recipe:dndesires:freezing/*", "-", "Removed", "cut", replaced_by="vanilla's own recipes for ice, snow, obsidian, slime",
    kind="recipe")
row(m, "recipe:dndesires:hydraulic_compacting/*_gen", "-", "Cobblestone, stone and basalt generators removed", "cut",
    replaced_by="createcobblestone:* (the one early infinite)", kind="recipe",
    notes="Rule 5. The palette-stone, calcite and tuff compacting recipes stay (they consume lava and stone)")
row(m, "recipe:dndesires:crafting/frogport", "-", "Second recipe for a Create output", "cut", replaced_by="create:package_frogport",
    kind="recipe", notes="Also crafting/transmitter (stock link) and the multimeter split recipes")
print("dndesires recipes removed", rm_dd)

# ---------------------------------------------------------------------------------------------------------------
# Bits 'n' Bobs
m = "bits_n_bobs"
row(m, "bits_n_bobs:*", 1, "Create parts and iron at the engineering bench, Engineering 5", "keep", "exile:engineering_bench",
    "engineering", name="Bits 'n' Bobs", kind="block",
    notes="Kinetic extras (flanged cogwheels, chain drives, gigantic cogwheel, flywheel bearing, chain pulley) and decor")
for p, a, why, st, sk in [("andesite_*", 0, "andesite alloy (Act 0)", "exile:engineering_bench", "engineering"),
                          ("brass_*", 1, "brass (Act 1)", "exile:engineering_bench", "engineering"),
                          ("*_tile*", 0, "Create's palette stones", "exile:masonry_table", "construction"),
                          ("*_tiles", 0, "Create's palette stones", "exile:masonry_table", "construction"),
                          ("*nixie*", 1, "glass, iron and redstone (Act 1)", "exile:engineering_bench", "engineering"),
                          ("lightbulb", 1, "glass and iron (Act 1)", "exile:engineering_bench", "engineering"),
                          ("headlamp", 1, "brass (Act 1)", "exile:engineering_bench", "engineering"),
                          ("*scorchia*", 4, "scorchia (Act 4)", "exile:masonry_table", "construction"),
                          ("*scoria*", 4, "scoria (Act 4)", "exile:masonry_table", "construction"),
                          ("*industrial*", 1, "industrial iron (Act 1)", "exile:masonry_table", "construction"),
                          ("*weathered*", 1, "weathered iron (Act 1)", "exile:masonry_table", "construction"),
                          ("*girder*", 1, "Create girders (Act 1)", "exile:masonry_table", "construction")]:
    row(m, "bits_n_bobs:" + p, a, f"Needs {why}", "keep" if a == 0 else "gate", st, sk, mechanism="none", kind="block")
row(m, "bits_n_bobs:*_chair", "-", "Cut by config: a third coloured chair", "cut", mechanism="config",
    replaced_by="interiors:*_chair", kind="block", notes="bits_n_bobs-common.toml featureFlags.blocks.chairs = false")
row(m, "bits_n_bobs:brass_lamp", "-", "Off in the mod's default config", "cut", mechanism="config",
    replaced_by="createdeco:*_brass_lamp", kind="block")
row(m, "bits_n_bobs:test_rope", 1, "Debug item", "hide", kind="item")
row(m, "mechanic:bits_n_bobs:ponderous_planes", 0, "World preset (a flat Create test world)", "keep", kind="mechanic",
    notes="Only shows on world creation; the server uses our world generation")

# ---------------------------------------------------------------------------------------------------------------
# Rule 7 sweep: another mod's material item in a kept recipe -> its c: tag
swept = 0
for mm in J:
    for rid, v in recipes(mm).items():
        ns, p = rid.split(":", 1)
        fp = f"{DP}/{ns}/recipe/{p}.json"
        if fp in WRITES or ns not in (mm, "minecraft") or (ns == "minecraft" and mm not in ("chipped", "createdeco")):
            continue
        v2, k = subst(v)
        if k:
            WRITES[fp] = v2
            swept += 1
print("rule-7 sweep rewrote", swept)
for mm in ("createdeco", "dndecor", "dndesires", "bits_n_bobs", "createframed", "createharmonics", "copycats", "interiors"):
    row(mm, f"recipe:{mm}:*", 1, "Create metals by c: tag", "recipe", kind="recipe",
        notes="create:zinc_ingot, brass_ingot, *_sheet, *_nugget -> #c: tags (rule 7), wherever a kept recipe named them")

# ---------------------------------------------------------------------------------------------------------------
# Furniture rows (Exile Core room scanner) for the other kept pieces
def F(c, v, room, act):
    return {"category": c, "value": v, "room": room, "act": act}
chip = {}
for base, (c, v, room, act) in {"bookshelf": ("shelf", 4, "study", 0), "barrel": ("storage", 2, "any", 0),
                                "lantern": ("lamp", 2, "any", 1), "special_lantern": ("lamp", 2, "any", 1),
                                "soul_lantern": ("lamp", 2, "any", 4), "special_soul_lantern": ("lamp", 2, "any", 4),
                                "redstone_lamp": ("lamp", 3, "any", 4), "sea_lantern": ("lamp", 3, "any", 5)}.items():
    for i in sorted(members[base]):
        if i.startswith("chipped:"):
            chip[i] = F(c, v, room, act)
WRITES[f"{FURN}/chipped.json"] = chip
fb = {"framedblocks:framed_bookshelf": F("shelf", 4, "study", 0), "framedblocks:framed_chiseled_bookshelf": F("shelf", 4, "study", 0),
      "framedblocks:framed_flower_pot": F("decor", 1, "any", 0), "framedblocks:framed_lantern": F("lamp", 2, "any", 1),
      "framedblocks:framed_soul_lantern": F("lamp", 2, "any", 4), "framedblocks:framed_chest": F("storage", 2, "any", 0),
      "framedblocks:framed_secret_storage": F("storage", 2, "any", 0)}
WRITES[f"{FURN}/framedblocks.json"] = fb
cd = {}
for i in sorted(IDS["createdeco"]):
    p = i.split(":")[1]
    if p.endswith("_lamp"):
        a = 0 if "copper" in p or "andesite" in p else 1
        cd[i] = F("lamp", 3, "any", a)
    elif p.endswith("_shipping_container"):
        cd[i] = F("storage", 4, "workshop", 3)
    elif p.endswith("_placard"):
        cd[i] = F("decor", 1, "any", 1)
WRITES[f"{FURN}/createdeco.json"] = cd
dd = {}
for i in sorted(IDS["dndecor"]):
    p = i.split(":")[1]
    if any(p.startswith(c + "_") or ("_" + c + "_") in p for c in DYEDEPOT):
        continue
    if p.endswith(("_lamp", "_frontlight")):
        dd[i] = F("lamp", 3, "any", 0 if "copper" in p else (2 if "gold" in p else (5 if "netherite" in p else 1)))
    elif p.endswith("container"):
        dd[i] = F("storage", 4, "workshop", 3)
WRITES[f"{FURN}/dndecor.json"] = dd
WRITES[f"{FURN}/bits_n_bobs.json"] = {
    "bits_n_bobs:lightbulb": F("lamp", 3, "any", 1), "bits_n_bobs:headlamp": F("lamp", 3, "any", 1),
    **{i: F("decor", 2, "study", 1) for i in sorted(IDS["bits_n_bobs"]) if "nixie" in i}}
WRITES[f"{FURN}/createharmonics.json"] = {"createharmonics:andesite_jukebox": F("decor", 4, "any", 1)}
WRITES[f"{FURN}/chiselsandbits.json"] = {"chiselsandbits:chiseled_block": F("carving", 1, "any", 1)}
# sanity: every furniture key is a real id and not hidden
allids = set().union(*IDS.values())
for fpath, obj in WRITES.items():
    if fpath.startswith(FURN):
        for k in obj:
            if not k.startswith("#") and k not in allids:
                raise SystemExit(f"{fpath}: unknown {k}")

# ---------------------------------------------------------------------------------------------------------------
# Wave 3: consolidation (docs/progression/WAVE3.md). One item per job; looks stay where they differ.
W3 = collections.Counter()
MERGE = {}   # loser id -> survivor (item id or #tag), for retargeting
LOSERS = set()


def w3(mod, item, change, rb, gate, notes="", kind="block", mechanism=""):
    row(mod, item, "-" if change == "cut" else act_of(item), gate, change, kind=kind, replaced_by=rb,
        notes=notes, mechanism=mechanism)
    W3[change] += 1
    LOSERS.add(item)
    if change == "merge" or change == "hide":
        MERGE[item] = rb


# acts for merge/hide rows: take the act the earlier rows gave the id, so the survivor's act is unchanged
def act_of(i):
    a = "0"
    for r_ in ROWS:
        if (r_["item"] == i or fnmatch.fnmatchcase(i, r_["item"])) and r_["act"] != "-":
            a = r_["act"]
    return a


# 1. Chipped exact copies: hidden, the original as replaced_by
CHIP_HIDE = {
    # vanilla (vanilla family's request: 13)
    **{f"chipped:polished_{s}": f"minecraft:polished_{s}" for s in ("andesite", "basalt", "blackstone", "deepslate", "diorite", "granite", "tuff")},
    "chipped:crying_obsidian": "minecraft:crying_obsidian", "chipped:end_stone_bricks": "minecraft:end_stone_bricks",
    "chipped:mud_bricks": "minecraft:mud_bricks", "chipped:muddy_mangrove_roots": "minecraft:muddy_mangrove_roots",
    "chipped:prismarine_bricks": "minecraft:prismarine_bricks", "chipped:tuff_bricks": "minecraft:tuff_bricks",
    # Create's palette blocks (Quark's pillars merged into these too)
    **{f"chipped:{s}_pillar": f"create:{s}_pillar" for s in ("andesite", "calcite", "deepslate", "diorite", "granite", "tuff")},
    **{f"chipped:small_{s}_bricks": f"create:small_{s}_bricks" for s in ("andesite", "calcite", "deepslate", "diorite", "granite", "tuff")},
    # Quark's full brick families (quark family's request: 11)
    **{f"chipped:{s}_bricks": f"quark:{s}_bricks" for s in ("andesite", "calcite", "cobblestone", "diorite", "dirt", "granite",
                                                           "mossy_cobblestone", "netherrack", "red_sandstone", "sandstone")},
    "chipped:polished_calcite": "quark:polished_calcite",
    # Design n' Decor's small bricks (D&D has their slabs, stairs and walls)
    **{f"chipped:small_{s}_bricks": f"dndecor:small_{s}_bricks" for s in ("basalt", "blackstone", "netherrack", "packed_mud", "stone")},
}
for i, rb in sorted(CHIP_HIDE.items()):
    assert i in IDS["chipped"], i
    w3("chipped", i, "hide", rb, "Not offered: an exact copy of " + rb,
       notes="Wave 3: Chipped's copy of an existing block (same name, same look); taken out of its bench group; block drops give " + rb)
# take them out of the bench groups (item and block tags)
d = DATA["chipped"]
for k, v in d["tags"].items():
    if not k.startswith(("chipped:item/", "chipped:block/")):
        continue
    vals = [x for x in v if (x if isinstance(x, str) else x["id"]) not in CHIP_HIDE]
    if len(vals) != len(v):
        kind_, base = k.split(":", 1)[1].split("/", 1)
        WRITES[f"{DP}/chipped/tags/{kind_}/{base}.json"] = {"replace": True, "values": vals}
        W3["chipped tag"] += 1

# 2. Design n' Decor
DD = {}
for s in ("andesite", "brass", "copper", "iron", "zinc"):
    DD[f"dndecor:{s}_catwalk"] = f"createdeco:{s}_catwalk"
    DD[f"dndecor:{s}_sheet_metal"] = f"createdeco:{s}_sheet_metal"
DD["dndecor:industrial_catwalk"] = "createdeco:industrial_iron_catwalk"
DD["dndecor:industrial_sheet_metal"] = "createdeco:industrial_iron_sheet_metal"
for s in ("basalt", "blackstone", "netherrack", "packed_mud", "stone"):
    DD[f"dndecor:{s}_pillar"] = f"chipped:{s}_pillar"
for i, rb in sorted(DD.items()):
    assert i in IDS["dndecor"] and (not rb.startswith("createdeco:") or rb in IDS["createdeco"]), (i, rb)
    job = "catwalk" if "catwalk" in i else "sheet metal" if "sheet_metal" in i else "pillar"
    w3("dndecor", i, "merge", rb, "Merged into " + rb,
       notes=f"Wave 3: one {job} per metal or stone ({'Create Deco owns catwalks and sheet metal' if job != 'pillar' else 'Chipped owns stone variants'}); "
       "recipes off; block drops give the survivor. Gold, netherite and dyed ones stay (no twin)")

# 3. Create Deco
CD = {f"createdeco:{s}_bars": f"create:{s}_bars" for s in ("andesite", "brass", "copper")}
CD.update({f"createdeco:{s}_door": f"create:{s}_door" for s in ("andesite", "brass")})
CD.update({"createdeco:industrial_iron_window": "create:industrial_iron_window",
           "createdeco:industrial_iron_window_pane": "create:industrial_iron_window_pane",
           "createdeco:netherite_nugget": "tconstruct:netherite_nugget",
           "createdeco:zinc_sheet": "chemlib:zinc_plate",
           "createdeco:iron_ladder": "twilightforest:iron_ladder"})
SURV_TAG = {"createdeco:netherite_nugget": "#c:nuggets/netherite", "createdeco:zinc_sheet": "#c:plates/zinc"}
for i, rb in sorted(CD.items()):
    assert i in IDS["createdeco"], i
    w3("createdeco", i, "merge", rb, "Merged into " + rb, kind="item" if "nugget" in i or "sheet" in i else "block",
       notes="Wave 3: " + {"bars": "Create's own metal bars", "door": "Create's sliding door does the door's job (and works on contraptions)",
                          "window": "Create's industrial iron window", "nugget": "Tinkers makes netherite (gear family's request)",
                          "sheet": "c:plates/zinc survivor is ChemLib's plate (materials, create-power)",
                          "ladder": "Twilight's iron ladder is the one iron ladder (Quark's merged there too)"}[
                              next(k for k in ("bars", "door", "window", "nugget", "sheet", "ladder") if k in i)]
       + "; recipes off; uses retargeted" + ("; locked doors now take Create's door" if "door" in i else "")
       + ("; the overlay, zinc and industrial iron bars stay" if "bars" in i else ""))
for i, t in SURV_TAG.items():
    MERGE[i] = t

# 4. Create: Framed windows into Create Deco's
CF = {f"createframed:{s}_window{p}": f"createdeco:{s}_window{p}" for s in ("brass", "copper", "zinc") for p in ("", "_pane")}
CF.update({"createframed:andesite_alloy_window": "createdeco:andesite_window",
           "createframed:andesite_alloy_window_pane": "createdeco:andesite_window_pane"})
for i, rb in sorted(CF.items()):
    assert i in IDS["createframed"] and rb in IDS["createdeco"], (i, rb)
    w3("createframed", i, "merge", rb, "Merged into " + rb,
       notes="Wave 3: one metal window per metal; Create Deco has the full set (andesite, iron, brass, copper, zinc). Cardboard and rose quartz windows stay (no twin)")

# 5. Create: Interiors cushions into Handcrafted's
for c in COL.split("|"):
    i = f"interiors:{c}_cushion"
    if i in IDS["interiors"]:
        w3("interiors", i, "merge", f"handcrafted:{c}_cushion", "Merged into Handcrafted's cushion", kind="block",
           notes="Wave 3: Handcrafted owns furniture; Interiors' cushion is a plain seat pad with no recipe use; chairs stay (Create seats)")

# 6. Bits 'n' Bobs
BB = {}
for metal in ("industrial_iron", "weathered_iron"):
    for p in ("cogwheel", "large_cogwheel", "shaft"):
        BB[f"bits_n_bobs:{metal}_encased_{p}"] = ("merge", f"createcasing:{metal}_encased_{p}",
                                                   "Create Encased is the casing mod (create-core); bits_n_bobs-common.toml industrialIronEncasing/weatheredIronEncasing = false")
    for p, alt in (("flanged_cogwheel", "brass_encased_flanged_cogwheel"), ("large_flanged_cogwheel", "brass_encased_large_flanged_cogwheel"),
                   ("piston_extension_pole", "brass_encased_piston_extension_pole")):
        BB[f"bits_n_bobs:{metal}_encased_{p}"] = ("cut", f"bits_n_bobs:{alt}",
                                                   "Goes with the encasing flag; andesite and brass encased versions stay")
for p in ("tiles", "tile_slab", "tile_stairs", "tile_wall"):
    BB[f"bits_n_bobs:deepslate_{p}"] = ("merge", f"minecraft:deepslate_{p}",
                                        "Vanilla's deepslate tile set (vanilla family's request); the tiles flag covers every stone, so recipes are off by data")
BB["bits_n_bobs:throttle_lever"] = ("merge", "simulated:throttle_lever",
                                    "Only sets a redstone level, as Simulated's does (vehicles' request)")
BB["bits_n_bobs:chain_pulley"] = ("cut", "create:rope_pulley", "A rope pulley with chain: same job; bits_n_bobs-common.toml chainPulley = false")
BB["bits_n_bobs:chain_pulley_magnet"] = ("cut", "create:rope_pulley", "Part of the chain pulley")
for i, (ch, rb, why) in sorted(BB.items()):
    assert i in IDS["bits_n_bobs"], i
    w3("bits_n_bobs", i, ch, rb, ("Merged into " if ch == "merge" else "Cut: ") + rb, notes="Wave 3: " + why,
       mechanism="config" if "flag" in why or "toml" in why else "")

# 7. Design n' Desires
DS = {"dndesires:cog_crank": ("cut", "gnkinetics:cog_crank", "G&N Kinetics' cog crank (create-core's request)"),
      "dndesires:large_cog_crank": ("cut", "gnkinetics:large_cog_crank", "G&N Kinetics' large cog crank"),
      "dndesires:fluid_hatch": ("cut", "create_dragons_plus:fluid_hatch", "Create: Dragons Plus' fluid hatch (create-core's request)"),
      "dndesires:multimeter": ("cut", "create:goggles", "A second meter: goggles read speed and stress (as for Create Stats' multimeter)"),
      "dndesires:omni_gearbox": ("cut", "create:gearbox", "Create's gearbox and vertical gearbox route rotation; no new verb"),
      "dndesires:omni_speed_controller": ("cut", "create:rotation_speed_controller", "Create's speed controller sets speed; no new verb"),
      "dndesires:gold_whisk": ("cut", "dndesires:gold_mixer", "Folded: a one-use step with no new verb; the golden mixer takes the gold plates and andesite alloy directly")}
for i, (ch, rb, why) in DS.items():
    assert i in IDS["dndesires"], i
    w3("dndesires", i, ch, rb, "Cut: " + rb, notes="Wave 3: " + why, kind="item" if "whisk" in i else "block")
put("dndesires", "recipe", "crafting/gold_mixer", {
    "type": "minecraft:crafting_shaped", "category": "misc",
    "key": {"A": {"item": "create:andesite_alloy"}, "P": {"item": "create:precision_mechanism"},
            "B": {"item": "create:brass_casing"}, "G": {"tag": "c:plates/gold"}},
    "pattern": ["APA", "GBG", "GGG"], "result": {"count": 1, "id": "dndesires:gold_mixer"}})
row("dndesires", "recipe:dndesires:crafting/gold_mixer", 2, "Precision mechanism, brass casing, gold plates and andesite alloy",
    "recipe", "exile:engineering_bench", "engineering", kind="recipe", notes="Wave 3: the golden whisk folded in (same inputs)")
W3["fold"] += 1

# 8. Copycats+: its base block repeats Create's
w3("copycats", "copycats:copycat_base", "hide", "create:copycat_base", "Not offered: Create's copycat base",
   notes="Wave 3: same name and job as create:copycat_base")

# Recipes: off where they make a loser, retargeted where they use one
def has_loser_result(v):
    return any(x in LOSERS for x in result_ids(v))


def retarget(o):
    n = [0]

    def walk(x, in_result=False):
        if isinstance(x, dict):
            if not in_result and set(x.keys()) <= {"item", "count"} and x.get("item") in MERGE:
                s = MERGE[x["item"]]
                n[0] += 1
                y = {"tag": s[1:]} if s.startswith("#") else {"item": s}
                if "count" in x:
                    y["count"] = x["count"]
                return y
            return {k: walk(v, in_result or k in ("result", "results")) for k, v in x.items()}
        if isinstance(x, list):
            return [walk(v, in_result) for v in x]
        return x
    return walk(o), n[0]


W3MODS = ("chipped", "dndecor", "createdeco", "createframed", "interiors", "bits_n_bobs", "dndesires", "copycats",
          "handcrafted", "mcwfurnitures", "framedblocks", "createharmonics", "chiselsandbits")
for mm in W3MODS:
    for rid, v in recipes(mm).items():
        ns, p = rid.split(":", 1)
        if ns not in (mm, "minecraft") or (ns == "minecraft" and mm not in ("chipped", "createdeco")):
            continue
        fp = f"{DP}/{ns}/recipe/{p}.json"
        cur = WRITES.get(fp, v)
        if cur == FALSE:
            continue
        if rid == "dndesires:crafting/gold_mixer":
            continue
        if has_loser_result(v):
            WRITES[fp] = FALSE
            W3["recipe off"] += 1
            continue
        v2, k = retarget(cur)
        if k:
            WRITES[fp] = v2
            W3["recipe retarget"] += 1
remove_recipe("createdeco:netherite_ingot")  # nine nuggets to an ingot: Tinkers' own recipe does it
W3["recipe off"] += 1
row("createdeco", "recipe:createdeco:netherite_ingot", "-", "Removed: Tinkers' nugget-to-ingot recipe does it", "cut",
    kind="recipe", replaced_by="tconstruct:netherite_nugget", notes="Wave 3, with the nugget merge")
# block drops give the survivor
for i, s in MERGE.items():
    if s.startswith("#"):
        continue
    ns, p = i.split(":")
    lt = DATA[ns].get("loot_tables", {}).get(f"{ns}:blocks/{p}")
    if lt:
        put(ns, "loot_table", f"blocks/{p}", {"type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0,
            "entries": [{"type": "minecraft:item", "name": s}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
        W3["block drop"] += 1
# no furniture row for a loser
for fpath, obj in WRITES.items():
    if fpath.startswith(FURN):
        for k in list(obj):
            if k in LOSERS:
                del obj[k]
print("wave 3:", dict(W3))

# ---------------------------------------------------------------------------------------------------------------
# Wave 3b: colour framework (families/frameworks.md "Requests to families", decor 1). Every 16-colour set gets fan
# dyeing (Garnished dye blowing through Dragons Plus dye fluid) and fan splashing back to its base.
W3B = collections.Counter()
VCOL = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
        "blue", "brown", "green", "red", "black"]
DYE_SETS = [("handcrafted", "{c}_cushion", None), ("handcrafted", "{c}_sheet", None),
            ("interiors", "{c}_chair", None), ("interiors", "{c}_floor_chair", None),
            ("createdeco", "{c}_placard", "create:placard"), ("createdeco", "{c}_shipping_container", None),
            ("dndecor", "{c}_container", "dndecor:container"), ("dndecor", "solid_{c}_container", None),
            ("dndecor", "{c}_cogwheel", "create:cogwheel"), ("dndecor", "{c}_large_cogwheel", "create:large_cogwheel"),
            ("dndecor", "{c}_industrial_cogwheel", "dndecor:industrial_cogwheel"),
            ("dndecor", "{c}_large_industrial_cogwheel", "dndecor:large_industrial_cogwheel"),
            ("dndecor", "{c}_flywheel", "create:flywheel"), ("dndecor", "{c}_large_fan", "dndecor:large_fan"),
            ("dndecor", "{c}_dark_metal_block", "dndecor:dark_metal_block"),
            ("dndecor", "{c}_dark_metal_plating", "dndecor:dark_metal_plating"),
            ("dndecor", "{c}_display_board", "create:display_board"),
            ("dndecor", "{c}_large_metal_girder", "dndecor:large_metal_girder"), ("dndecor", "{c}_sheet_metal", None),
            ("dndecor", "{c}_small_deepslate_tiles", "dndecor:small_deepslate_tiles"),
            ("dndecor", "{c}_stone_metal", "dndecor:stone_metal"), ("dndecor", "{c}_velvet_block", None),
            ("dndesires", "{c}_asphalt", "createdieselgenerators:asphalt_block"),  # #861: the plain block is Diesel's
            ("bits_n_bobs", "{c}_large_nixie_tube", "bits_n_bobs:large_nixie_tube"),
            ("bits_n_bobs", "{c}_nixie_board", "bits_n_bobs:nixie_board"), ("createframed", "{c}_package", None)]


def final_change(i):
    ch = None
    for r_ in ROWS:
        if r_["item"] == i or fnmatch.fnmatchcase(i, r_["item"]):
            ch = r_["change"]
    return ch


for ns, pat_, base in DYE_SETS:
    members = {c: f"{ns}:{pat_.format(c=c)}" for c in VCOL}
    members = {c: i for c, i in members.items() if i in IDS[ns] and final_change(i) not in ("cut", "hide", "merge")}
    if len(members) < 2:
        continue
    setname = pat_.replace("{c}_", "").replace("_{c}", "")
    if base is None:
        base = members.get("white")
    anyof = [{"item": i} for i in sorted(members.values())] + ([{"item": base}] if base not in members.values() else [])
    for c, i in members.items():
        put(ns, "recipe", f"dye_blowing/{c}/{setname}", {"type": f"garnished:{c}_dye_blowing", "ingredients": [anyof],
                                                         "results": [{"id": i}]})
        W3B["dye_blowing"] += 1
    put(ns, "recipe", f"splashing/undye/{setname}", {"type": "create:splashing",
                                                     "ingredients": [[x for x in anyof if x["item"] != base]],
                                                     "results": [{"id": base}]})
    W3B["splashing"] += 1
    W3B["sets"] += 1
    row(ns, f"recipe:{ns}:dye_blowing/*/{setname}", 1, "Encased fan through a Dragons Plus dye fluid source (Garnished dye blowing)",
        "recipe", "create:encased_fan", "engineering", kind="recipe",
        notes=f"Wave 3b colour framework: bulk dyeing for the {len(members)}-colour {setname} set; splashing/undye/{setname} washes it back to {base}")
print("wave 3b:", dict(W3B))

# ---------------------------------------------------------------------------------------------------------------
# Write everything
os.makedirs(REPO + "/docs/progression/ledger", exist_ok=True)
cols = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
with open(REPO + "/docs/progression/ledger/decor.csv", "w", newline="", encoding="utf-8") as f:
    w = csv.DictWriter(f, fieldnames=cols)
    w.writeheader()
    for r_ in ROWS:
        w.writerow(r_)
kinds = collections.Counter()
for fpath, obj in WRITES.items():
    os.makedirs(os.path.dirname(fpath), exist_ok=True)
    with open(fpath, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    kinds["furniture" if fpath.startswith(FURN) else ("removed recipe" if obj == FALSE else ("loot" if "/loot_table/" in fpath else "recipe rewrite"))] += 1
print(len(ROWS), "rows;", dict(kinds))
