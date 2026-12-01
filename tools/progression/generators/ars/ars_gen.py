#!/usr/bin/env python3
"""Write the Ars Nouveau family's data pack files and configs from the content index and ars_data.py.

    python3 -I tools/progression/generators/ars/ars_gen.py --index <content-index dir>

Writes datapacks/exile-progression/data/ars_nouveau/** (cleared first) and pack/config/ars_nouveau*.
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/ars_nouveau is kept by hand now. With the index aliased a run rewrote 21 tracked files, deleted 12 and re-added 293 that recipe_rules.py folded (pack/config/ars_nouveau* is hand-kept too).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
_retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/ars_nouveau"), "generators/ars/ars_gen.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import copy, glob, json, os, shutil, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from ars_data import (AN, APPARATUS_EDIT, BOOK_UPGRADE, GLYPHS, OFF, OFF_TYPES, POOL, REWRITE, T, glyph_item,  # noqa: E402
                      glyph_recipe)

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
DP = os.path.join(REPO, "datapacks/exile-progression/data", AN)
CFG = os.path.join(REPO, "pack/config")
IDX = sys.argv[sys.argv.index("--index") + 1] if "--index" in sys.argv else _IDX
ARS = json.load(open(os.path.join(IDX, "ars-nouveau.json")))
R = ARS["recipes"]
OFF_BODY = {"neoforge:conditions": [{"type": "neoforge:false"}]}
BOTH = [{"type": "neoforge:mod_loaded", "modid": "botania"}, {"type": "neoforge:mod_loaded", "modid": AN}]
written = []


def w(path, obj):
    p = os.path.join(DP, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    written.append(path)


def off(rid):
    assert f"{AN}:{rid}" in R, rid
    w(f"recipe/{rid}.json", OFF_BODY)


def orig(rid):
    assert f"{AN}:{rid}" in R, rid
    return copy.deepcopy(R[f"{AN}:{rid}"])


if os.path.isdir(DP):
    shutil.rmtree(DP)

# ---------------------------------------------------------------- recipes off
for rid in sorted(set(OFF)):
    off(rid)
for k, v in sorted(R.items()):
    if v.get("type") in OFF_TYPES:
        off(k.split(":", 1)[1])

# ---------------------------------------------------------------- glyphs: exp 0 (no vanilla XP), school reagent, cut gear out
for name, (tier, school, cut, inputs, floor, note) in GLYPHS.items():
    rid = glyph_recipe(name)
    if cut:
        off(rid)
        continue
    r = orig(rid)
    assert r["type"] == "ars_nouveau:glyph", rid
    if inputs is not None:
        r["inputs"] = copy.deepcopy(inputs)
    if school:
        r["inputs"].append(T(f"irons_spellbooks:{school}_focus"))
    assert len(r["inputs"]) <= 9, rid
    r["exp"] = 0
    w(f"recipe/{rid}.json", r)

# ---------------------------------------------------------------- the imbuement chamber's recipes, as mana pool infusions
for name, (inp, catalyst, mana, out, replaces) in POOL.items():
    rec = {"type": "botania:mana_infusion", "neoforge:conditions": BOTH, "input": inp, "mana": mana,
           "output": {"count": 1, "id": out}}
    if catalyst:
        rec["catalyst"] = {"type": "botania:block", "block": catalyst}
    w(f"recipe/mana_infusion/{name}.json", rec)
    for rid in replaces:
        off(rid)

# ---------------------------------------------------------------- rewrites
for rid, r in REWRITE.items():
    if f"{AN}:{rid}" in R:
        assert R[f"{AN}:{rid}"]["type"] == r["type"], rid
    w(f"recipe/{rid}.json", r)
for rid, ings in BOOK_UPGRADE.items():
    r = orig(rid)
    r["ingredients"] = ings
    w(f"recipe/{rid}.json", r)
for rid, e in APPARATUS_EDIT.items():
    r = orig(rid)
    if "swap" in e:
        ped = r["pedestalItems"]
        for i, p in enumerate(ped):
            if p.get("tag") in e["swap"]:
                ped[i] = e["swap"][p["tag"]]
                if e.get("once"):
                    break
    if "source" in e:
        r["sourceCost"] = e["source"]
    w(f"recipe/{rid}.json", r)

# ---------------------------------------------------------------- loot
# Ars' dungeon loot modifier puts source gems, shards, caster tomes and warp scrolls in Act 0 chests: never fire it
# (same fields as the jar's file; only the conditions change, so the codec still reads it)
dl = {"type": "ars_nouveau:dungeon_loot", "common_chance": 0.0, "common_rolls": 0, "uncommon_chance": 0.0,
      "uncommon_rolls": 0, "rare_chance": 0.0, "rare_rolls": 0,
      "conditions": [{"condition": "neoforge:loot_table_id", "loot_table_id": "exile_progression:never"}]}
w("loot_modifiers/dungeon_loot.json", dl)


def cnt(lo, hi):
    return [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]


# the Wilden Chimera (Act 5 boss): gold coins, and the three Ars discs that were dungeon loot
w("loot_table/entities/wilden_boss.json", {"type": "minecraft:entity", "random_sequence": f"{AN}:entities/wilden_boss", "pools": [
    {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "exile_commons:gold_coin", "functions": cnt(6, 10)}]},
    {"rolls": 1, "conditions": [{"condition": "minecraft:random_chance", "chance": 0.5}], "entries": [
        {"type": "minecraft:item", "name": f"{AN}:{d}"} for d in
        ("music_disc_aria_biblio", "music_disc_firel_the_wild_hunt", "music_disc_thistle_the_sound_of_glass")]},
]})

# ---------------------------------------------------------------- worldgen: cut workers stop spawning
for bm in ("alakarkinos_spawn", "starbuncle_spawn", "gift_starbuncle_spawn", "whirlisprig_spawn"):  # Starbuncles come from the charm (#1137)
    assert f"neoforge/{AN}:biome_modifier/{bm}" in ARS["worldgen"], bm
    w(f"neoforge/biome_modifier/{bm}.json", {"type": "neoforge:none"})

# ---------------------------------------------------------------- configs
def toml(path, header, sections):
    p = os.path.join(CFG, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    lines = [f"# {header}", "# Written by tools/progression/generators/ars/ars_gen.py; only the keys the pack changes.", ""]
    for sec, keys in sections.items():
        lines.append(f"[{sec}]")
        for k, (v, why) in keys.items():
            lines.append(f"\t# {why}")
            lines.append(f"\t{k} = {json.dumps(v)}")
        lines.append("")
    open(p, "w").write("\n".join(lines))
    return path


cfgs = [
    toml("ars_nouveau-common.toml", "Ars Nouveau common config (Friendsgiving 2027, docs/progression/families/ars.md)", {
        "general": {"spawnBook": (False, "Ars opens at Act 3; the worn notebook is crafted then (lapis and a book)"),
                    "destructiveDiveBomb": (False, "the Wilden Chimera doesn't grief its arena (Iron's griefing is off too)")},
        "drygmy_production": {"drygmyManaCost": (1000, "Ars' own cost: pipes fill Source jars (#384, #509); the Drygmy is Act 7")},
        "item": {"spawnTomes": (False, "caster tomes are cut; Iron's scrolls are the loot spells")},
    }),
    toml("ars_nouveau-server.toml", "Ars Nouveau server config", {
        "warp_portals": {"enableWarpPortals": (False, "Iron's portal frames are the one portal (Act 8); warp scrolls stay")},
    }),
    toml("ars_nouveau-startup.toml", "Ars Nouveau startup config", {
        "mana": {"shadyVillagerEnabled": (False, "the shady wizard trades for emeralds; trade is Exile Commons' market")},
    }),
]
# per-glyph server configs live at config/ars_nouveau/<glyph id>.toml (GlyphRegistry.registerSpell)
gdir = os.path.join(CFG, AN)
for f in glob.glob(os.path.join(gdir, "glyph_*.toml")):
    os.remove(f)
for name, (tier, school, cut, *_rest) in GLYPHS.items():
    if cut:
        sid = glyph_item(name).split(":")[1]
        cfgs.append(toml(f"{AN}/{sid}.toml", f"Ars glyph {sid}: cut ({cut})",
                         {"general": {"enabled": (False, cut), "starter": (False, "not a starter glyph")}}))

print(f"wrote {len(written)} data pack files under data/{AN}/ and {len(cfgs)} config files")
json.dump({"datapack": sorted(written), "config": cfgs}, open(os.path.join(HERE, "ars_gen_log.json"), "w"), indent=1)
