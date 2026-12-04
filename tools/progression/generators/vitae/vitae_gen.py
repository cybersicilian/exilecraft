#!/usr/bin/env python3
"""Generate Neo Vitae's data pack files for the Resonant Art (docs/progression/magic-roots.md).

    python3 -I vitae_gen.py --index DIR      (run vitae_ledger.py first: the cut list comes from vitae.csv)

Writes datapacks/exile-progression/data/neovitae/** only (wiped and rewritten each run):
  - every jar recipe that makes or needs a cut item, or belongs to a cut station, is disabled;
  - altar crafts that are not blood-gated move to botania:mana_infusion, the alchemy table, arrays and soul forge
    crafts that stay move to ars_nouveau:enchanting_apparatus (recipe/resonant/**, mod_loaded on both mods);
  - a few recipes are rewritten to act materials; the altar gains Iron's blood vial;
  - Demon Realm loot loses cut items, gear and XP, emeralds become coins;
  - data maps: every ritual but the two dungeon rituals is unpayable, blank runes carry the size bonus;
  - the tier 5 capstone tag becomes platinum blocks; First Aid sends self-sacrifice to the arms.
"""
import copy, csv, json, os, re, shutil, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../../.."))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
import build  # noqa: E402

IDX = sys.argv[sys.argv.index("--index") + 1] if "--index" in sys.argv else "/home/user/content-index"
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/neovitae")
NVJ = json.load(open(os.path.join(IDX, "neovitae.json"), encoding="utf-8"))
RECIPES = {k.split(":", 1)[1]: v for k, v in NVJ["recipes"].items()}
LOOT = {k.split(":", 1)[1]: v for k, v in NVJ["loot_tables"].items()}
MAPS = NVJ["data_maps"]
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
written = []


def loaded(*mods):
    return [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]


def w(rel, obj):
    p = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    written.append(rel)


def I(x):
    return {"tag": x[1:]} if x.startswith("#") else {"item": x}


# ------------------------------------------------------------------ cut set from the ledger
idx = build.load_index(IDX)
last = {}
with open(os.path.join(ROOT, "docs/progression/ledger/vitae.csv"), newline="", encoding="utf-8") as f:
    for row in csv.DictReader(f):
        for i in build.expand(row["item"], idx):
            last[i] = row
CUT = {i for i, row in last.items() if row["change"] in ("cut", "merge")}

# ------------------------------------------------------------------ stations and recipes
CUT_TYPES = re.compile(r"neovitae:(alchemytable|array|hellfire_forge.*|athanor.*|flask_.*|sentient_downgrade|meteor|anointment_apply|"
                       r"arcane_scribe_dye|upgrade_tome_combine|sigil_.*|fluid_tiered)$")
ALTAR_KEEP = {"weak_blood_orb", "apprentice_blood_orb", "magician_blood_orb", "master_blood_orb", "archmage_blood_orb",
              "transcendent_blood_orb", "bucket_life", "sands_of_vitae", "air_tool", "earth_tool", "fire_tool", "water_tool",
              "tenebrae_tool", "weak_activation_crystal"}
LE_TO_MANA = 100  # 1 R = 1 Life Essence = 100 Botania mana (magic-roots.md)
POOL_MAX = 1_000_000
INFUSE = {"tabula_rasa", "tabula_robur", "tabula_animata", "blood_lantern", "spikes", "blood_sweat_and_tears_music"}
OFF_SMELT = {"smelting/blood_stained_glass"}  # glass is made at the apparatus (echo shard, Act 6)


def ids(o, key=None, outs=None, ins=None):
    if isinstance(o, dict):
        for k in ("item", "id"):
            v = o.get(k)
            if isinstance(v, str) and ":" in v:
                (outs if key in ("result", "output") else ins).append(v)
        for k, v in o.items():
            if k != "neoforge:conditions":
                ids(v, k if k in ("result", "output") else key, outs, ins)
    elif isinstance(o, list):
        for v in o:
            ids(v, key, outs, ins)


REWRITE = {
    "ara_vitae": {"type": "minecraft:crafting_shaped", "category": "misc",
                  "key": {"s": I("#neovitae:vitae_stone"), "f": I("minecraft:furnace"), "c": I("#c:ingots/cobalt"),
                          "r": I("#c:dusts/resonium")},
                  "pattern": ["srs", "sfs", "ccc"], "result": {"count": 1, "id": "neovitae:ara_vitae"}},
    "bloodstone_brick": {"type": "minecraft:crafting_shaped", "category": "building",
                         "key": {"s": I("#neovitae:vitae_stone"), "q": I("#c:gems/certus_quartz")},
                         "pattern": ["ss", "sq"], "result": {"count": 4, "id": "neovitae:bloodstone_brick"}},
    "ritual_stone_master": {"type": "minecraft:crafting_shaped", "category": "building",
                            "key": {"c": {"type": "neovitae:orb_tier", "tier": 2}, "o": I("minecraft:obsidian"),
                                    "q": I("#c:gems/certus_quartz"), "s": I("neovitae:ritual_stone")},
                            "pattern": ["oqo", "scs", "oqo"], "result": {"count": 1, "id": "neovitae:master_ritual_stone"}},
}
ALTAR_INPUT = {"master_blood_orb": I("#c:storage_blocks/certus_quartz"), "archmage_blood_orb": I("#c:storage_blocks/platinum")}

counts = {"off": 0, "kept": 0, "rewritten": 0, "infusion": 0, "apparatus": 0, "altar": 0, "loot": 0}
if os.path.isdir(OUT):
    shutil.rmtree(OUT)
for rid, j in sorted(RECIPES.items()):
    t = j.get("type", "")
    outs, ins = [], []
    ids(j, None, outs, ins)
    if rid in REWRITE:
        w(f"recipe/{rid}.json", REWRITE[rid]); counts["rewritten"] += 1
        continue
    if t == "neovitae:ara_vitae_recipe":
        name = rid.split("/", 1)[1]
        if name in ALTAR_KEEP:
            if name in ALTAR_INPUT:
                k = copy.deepcopy(j); k["input"] = ALTAR_INPUT[name]
                w(f"recipe/{rid}.json", k); counts["rewritten"] += 1
            else:
                counts["kept"] += 1
            continue
        if name in INFUSE:
            w(f"recipe/resonant/infusion/{name}.json", {
                "neoforge:conditions": loaded("neovitae", "botania"), "type": "botania:mana_infusion",
                "input": j["input"], "mana": min(POOL_MAX, j["bloodNeeded"] * LE_TO_MANA), "output": j["output"]})
            counts["infusion"] += 1
        w(f"recipe/{rid}.json", OFF); counts["off"] += 1
        continue
    if CUT_TYPES.match(t) or rid in OFF_SMELT or any(i in CUT for i in outs + ins):
        w(f"recipe/{rid}.json", OFF); counts["off"] += 1
    else:
        counts["kept"] += 1

# ------------------------------------------------------------------ the apparatus (alchemy table, arrays, soul forge crafts that stay)
BLOOD, ICE = "#irons_spellbooks:blood_focus", "#irons_spellbooks:ice_focus"
APPARATUS = [  # name, reagent, pedestals, result, count, source
    ("sigil_divination", "neovitae:tabula_rasa", ["minecraft:redstone", BLOOD], "neovitae:sigil_divination", 1, 500),
    ("sigil_frost", "neovitae:tabula_robur", ["minecraft:ice", "minecraft:snowball", "minecraft:snowball", ICE, BLOOD], "neovitae:sigil_frost", 1, 2000),
    ("sigil_magnetism", "neovitae:tabula_animata", ["#c:strings", "minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:iron_block", BLOOD],
     "neovitae:sigil_magnetism", 1, 1000),
    ("sigil_void", "neovitae:tabula_robur", ["minecraft:bucket", "#c:strings", "#c:strings", "minecraft:gunpowder", BLOOD], "neovitae:sigil_void", 1, 1000),
    ("sigil_suppression", "neovitae:tabula_animata", ["neovitae:sigil_void", "#c:gems/certus_quartz", "minecraft:gold_ingot", "minecraft:bucket", BLOOD],
     "neovitae:sigil_suppression", 1, 10000),
    ("blood_stained_glass", "neovitae:sands_of_vitae", ["minecraft:echo_shard", "#c:glass_blocks/colorless", "#c:glass_blocks/colorless"],
     "neovitae:blood_stained_glass", 2, 500),
    ("crystal_cluster", "minecraft:nether_star", ["#c:ingots/prometheum", "#c:ingots/prometheum", "minecraft:sculk", "minecraft:sculk",
                                                  "neovitae:tabula_animata"], "neovitae:crystal_cluster", 1, 10000),
    ("simple_key", "#c:ingots/iron", ["#c:ingots/iron", "#c:gems/certus_quartz"], "neovitae:simple_key", 1, 100),
    ("mine_entrance_key", "neovitae:simple_key", ["minecraft:echo_shard", "minecraft:diamond", "#c:ingots/platinum", "neovitae:tabula_animata"],
     "neovitae:mine_entrance_key", 1, 1000),
]
for name, reagent, peds, res, cnt, src in APPARATUS:
    w(f"recipe/resonant/apparatus/{name}.json", {
        "neoforge:conditions": loaded("neovitae", "ars_nouveau"), "type": "ars_nouveau:enchanting_apparatus",
        "keepNbtOfReagent": False, "pedestalItems": [I(p) for p in peds], "reagent": I(reagent),
        "result": {"count": cnt, "id": res}, "sourceCost": src})
    counts["apparatus"] += 1

# the altar makes Iron's blood vial, so Iron's blood cauldron can retire (magic family hook 7)
w("recipe/resonant/altar/blood_vial.json", {
    "neoforge:conditions": loaded("neovitae", "irons_spellbooks"), "type": "neovitae:ara_vitae_recipe",
    "bloodNeeded": 500, "craftSpeed": 5, "drainSpeed": 5, "input": I("minecraft:glass_bottle"), "minTier": 0,
    "output": {"count": 1, "id": "irons_spellbooks:blood_vial"}})
counts["altar"] += 1

# ------------------------------------------------------------------ loot
GEAR = re.compile(r"^minecraft:(.+_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots)|bow|crossbow|trident|shield|mace|elytra|"
                  r"experience_bottle)$")


def table_act(tid):
    return 8 if tid.startswith(("chests/mines/", "chests/foreman/")) else 7


def fix_entries(entries, act, tid):
    out = []
    for e in entries:
        e = copy.deepcopy(e)
        if "children" in e:
            e["children"] = fix_entries(e["children"], act, tid)
            if not e["children"]:
                continue
        if e.get("type") == "minecraft:item":
            nm = e.get("name", "")
            if nm in CUT or GEAR.match(nm) or (nm == "neovitae:mine_entrance_key" and act < 8):
                continue
            if nm == "minecraft:emerald":
                e["name"] = "exile_commons:platinum_coin" if act >= 8 else "exile_commons:gold_coin"
        out.append(e)
    return out


for tid, j in sorted(LOOT.items()):
    if not tid.startswith(("chests/", "entities/")):
        continue
    new = copy.deepcopy(j)
    pools = []
    for p in new.get("pools", []):
        p["entries"] = fix_entries(p.get("entries", []), table_act(tid), tid)
        if p["entries"]:
            pools.append(p)
    new["pools"] = pools
    if new != j:
        w(f"loot_table/{tid}.json", new); counts["loot"] += 1

# ------------------------------------------------------------------ data maps, tags, First Aid
DUNGEON_RITUALS = {"neovitae:simple_dungeon", "neovitae:standard_dungeon"}
rit = MAPS["neovitae:neovitae/ritual/ritual_stats"]["values"]
w("data_maps/neovitae/ritual/ritual_stats.json", {"values": {
    k: dict(v, activation_cost=2147483647, crystal_level=2) for k, v in sorted(rit.items()) if k not in DUNGEON_RITUALS}})
w("data_maps/block/altar_rune_stats.json", {"values": {
    "neovitae:rune_blank": {"capacity_mod": 0.2, "sacrifice_mod": 0.1, "self_sacrifice_mod": 0.1}}})
for kind in ("block", "item"):
    w(f"tags/{kind}/altar/t5_capstones.json", {"replace": True, "values": [{"id": "#c:storage_blocks/platinum", "required": False}]})
w("firstaid/damage_distributions/self_sacrifice.json", {
    "type": "firstaid:static", "damageTypes": ["neovitae:self_sacrifice"],
    "algorithm": {"type": "firstaid:standard", "partMap": {"chest": ["left_arm", "right_arm"]}}})

print(f"{len(written)} files under data/neovitae; " + ", ".join(f"{k} {v}" for k, v in counts.items()))
json.dump(sorted(written), open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "vitae_gen_log.json"), "w"), indent=0)
