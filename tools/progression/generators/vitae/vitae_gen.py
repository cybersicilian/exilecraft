#!/usr/bin/env python3
"""Generate Neo Vitae's data pack files for the Resonant Art (docs/progression/magic-roots.md).

    python3 -I vitae_gen.py --index DIR      (run vitae_ledger.py first: the cut list comes from vitae.csv)

Writes datapacks/exile-progression/data/neovitae/** (each run removes the files the last run wrote, listed in
vitae_gen_log.json, so files other tools own there, such as gen_slots.py's curios slots, survive):
  - every jar recipe that makes or needs a cut item, or belongs to a cut station, is disabled;
  - altar crafts that are not blood-gated move to botania:mana_infusion, the alchemy table, arrays and soul forge
    crafts that stay move to ars_nouveau:enchanting_apparatus (recipe/resonant/**, mod_loaded on both mods);
  - a few recipes are rewritten to act materials; the altar gains Iron's blood vial;
  - the blood orbs are cut (#767): an orb_tier key becomes that altar tier's own piece (ORB_KEY);
  - Demon Realm loot loses cut items, gear and XP, emeralds become coins; a cut block the rooms still place drops nothing cut;
  - data maps: every ritual but the two dungeon rituals is unpayable and those two cost no LP, blank runes carry the size bonus;
  - the tier 5 capstone tag becomes platinum blocks; First Aid sends self-sacrifice to the arms.
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/neovitae is kept by hand now. It expects neovitae.json in the index (now neovitae-*.json), so it no longer runs as written.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/neovitae"), "generators/vitae/vitae_gen.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import copy, csv, json, os, re, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../../.."))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
import build  # noqa: E402

IDX = sys.argv[sys.argv.index("--index") + 1] if "--index" in sys.argv else _IDX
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
ALTAR_KEEP = {"bucket_life", "sands_of_vitae", "air_tool", "earth_tool", "fire_tool", "water_tool",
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
                  "key": {"s": I("#neovitae:vitae_stone"), "f": I("exile_core:kiln_hatch"), "c": I("#c:ingots/cobalt"),
                          "r": I("#c:dusts/resonium")},
                  "pattern": ["srs", "sfs", "ccc"], "result": {"count": 1, "id": "neovitae:ara_vitae"}},
    "bloodstone_brick": {"type": "minecraft:crafting_shaped", "category": "building",
                         "key": {"s": I("#neovitae:vitae_stone"), "q": I("#c:gems/certus_quartz")},
                         "pattern": ["ss", "sq"], "result": {"count": 4, "id": "neovitae:bloodstone_brick"}},
    "ritual_stone_master": {"type": "minecraft:crafting_shaped", "category": "building",
                            "key": {"c": {"type": "neovitae:orb_tier", "tier": 2}, "o": I("minecraft:obsidian"),
                                    "q": I("#c:gems/certus_quartz"), "s": I("neovitae:ritual_stone")},
                            "pattern": ["oqo", "scs", "oqo"], "result": {"count": 1, "id": "neovitae:master_ritual_stone"}},
    # the dispenser is cut (vanilla.csv); a deployer pushes the spikes out
    "dungeon/spike_trap": {"category": "redstone", "key": {"S": I("neovitae:dungeon_stone"), "d": I("create:deployer"),
                                                           "k": I("neovitae:spikes")},
                           "pattern": ["SkS", "SdS", "SSS"], "result": {"count": 1, "id": "neovitae:spike_trap"},
                           "type": "minecraft:crafting_shaped"},
}
# the orbs are cut (#767): a recipe that wanted an orb of tier N takes that altar tier's own piece instead
ORB_KEY = {0: I("neovitae:sands_of_vitae"), 1: I("neovitae:rune_blank"), 2: I("neovitae:blood_stained_glass"),
           3: I("neovitae:bloodstone_brick"), 4: I("#c:ingots/platinum")}


def unorb(o):
    """o with every neovitae:orb_tier ingredient swapped for ORB_KEY's piece."""
    if isinstance(o, dict):
        if o.get("type") == "neovitae:orb_tier":
            return copy.deepcopy(ORB_KEY[o["tier"]])
        return {k: unorb(v) for k, v in o.items()}
    return [unorb(v) for v in o] if isinstance(o, list) else o

counts = {"off": 0, "kept": 0, "rewritten": 0, "infusion": 0, "apparatus": 0, "altar": 0, "loot": 0}


def without_cut(j):
    """j with every cut alternative dropped from its ingredients, or None when an ingredient would be left empty."""
    def ing(v):
        if isinstance(v, list):
            v = [x for x in v if not (isinstance(x, dict) and x.get("item", x.get("id")) in CUT)]
            return v or None
        return None if isinstance(v, dict) and v.get("item", v.get("id")) in CUT else v
    k = copy.deepcopy(j)
    slots = ([("ingredient", None)] if "ingredient" in k else []) + [("ingredients", i) for i in range(len(k.get("ingredients", [])))] \
        + [("key", c) for c in k.get("key", {})]
    for field, at in slots:
        holder, idx = (k, field) if at is None else (k[field], at)
        holder[idx] = ing(holder[idx])
        if holder[idx] is None:
            return None
    outs, ins = [], []
    ids(k, None, outs, ins)
    return None if any(i in CUT for i in outs + ins) else k


LOG = os.path.join(os.path.dirname(os.path.abspath(__file__)), "vitae_gen_log.json")
for rel in (json.load(open(LOG)) if os.path.exists(LOG) else []):
    if os.path.exists(os.path.join(OUT, rel)):
        os.remove(os.path.join(OUT, rel))
for rid, j in sorted(RECIPES.items()):
    t = j.get("type", "")
    outs, ins = [], []
    ids(j, None, outs, ins)
    if rid in REWRITE:
        w(f"recipe/{rid}.json", unorb(REWRITE[rid])); counts["rewritten"] += 1
        continue
    if t == "neovitae:ara_vitae_recipe":
        name = rid.split("/", 1)[1]
        if name in ALTAR_KEEP:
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
        kept = None if CUT_TYPES.match(t) or rid in OFF_SMELT else without_cut(j)
        if kept:  # a cut item was only one alternative (hellforged blocks in the dungeon metal stonecutting)
            w(f"recipe/{rid}.json", kept); counts["rewritten"] += 1
        else:
            w(f"recipe/{rid}.json", OFF); counts["off"] += 1
    elif unorb(j) != j:
        w(f"recipe/{rid}.json", unorb(j)); counts["rewritten"] += 1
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


PLACED_CUT = {"blocks/dungeon_ore"}  # cut blocks the Demon Realm's rooms still place: they drop no cut item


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
                e["name"] = "exile_commons:diamond_bead" if act >= 8 else "exile_commons:sapphire_bead"
        out.append(e)
    return out


for tid, j in sorted(LOOT.items()):
    if not tid.startswith(("chests/", "entities/")) and tid not in PLACED_CUT:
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
stats = {k: dict(v, activation_cost=2147483647, crystal_level=2) for k, v in rit.items() if k not in DUNGEON_RITUALS}
# no orb fills a network any more (#767), so the two Demon Realm rituals cost no LP (80000 and 150000 in the jar's code);
# the master ritual stone, the Tenebrae stones and the keys stay their gates
stats.update({k: {"activation_cost": 0, "crystal_level": 0, "refresh_cost": 0} for k in DUNGEON_RITUALS})
w("data_maps/neovitae/ritual/ritual_stats.json", {"values": dict(sorted(stats.items()))})
w("data_maps/block/altar_rune_stats.json", {"values": {
    "neovitae:rune_blank": {"capacity_mod": 0.2, "sacrifice_mod": 0.1, "self_sacrifice_mod": 0.1}}})
for kind in ("block", "item"):
    w(f"tags/{kind}/altar/t5_capstones.json", {"replace": True, "values": [{"id": "#c:storage_blocks/platinum", "required": False}]})
w("firstaid/damage_distributions/self_sacrifice.json", {
    "type": "firstaid:static", "damageTypes": ["neovitae:self_sacrifice"],
    "algorithm": {"type": "firstaid:standard", "partMap": {"chest": ["left_arm", "right_arm"]}}})

print(f"{len(written)} files under data/neovitae; " + ", ".join(f"{k} {v}" for k, v in counts.items()))
json.dump(sorted(written), open(LOG, "w"), indent=0)
