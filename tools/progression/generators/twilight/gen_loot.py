#!/usr/bin/env python3
"""Rewrite Twilight Forest loot tables for the act ladder; writes only tables that change."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/twilightforest is kept by hand now. A run on 30 Nov changed a file (1+/33- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/twilightforest"), "generators/twilight/gen_loot.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import copy, json, os, re, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
from structure_tables import report, skip  # noqa: E402  (structure chests are structure_loot.py's, #726)

IDX = json.load(open(_IDX + "/twilightforest-1.21.1-4.8.3345-universal.json"))
LT = IDX["loot_tables"]
DP = _REPO + "/datapacks/exile-progression/data/twilightforest/loot_table"
SCR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "loot_changed.json")

def act_of(path):
    if path.startswith(("labyrinth", "stronghold", "entities/minoshroom", "entities/minotaur", "entities/hydra", "entities/knight_phantom", "entities/maze_slime")):
        return 5
    if path.startswith(("blocks/dark_", "blocks/maze_slime")):
        return 5
    if path.startswith(("aurora", "darktower", "entities/ur_ghast", "entities/alpha_yeti", "entities/snow_queen", "entities/yeti", "entities/winter_wolf")):
        return 6
    if path.startswith(("troll", "entities/giant_miner", "entities/armored_giant", "entities/troll")):
        return 7
    return 4

GEAR = re.compile(r"^(minecraft:(\w+_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots)|bow|crossbow|shears|shield|trident|mace)"
                  r"|twilightforest:((ironwood|steeleaf|knightmetal|fiery|arctic|yeti|phantom|naga)_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots|shield)"
                  r"|ice_bow|ender_bow|triple_bow|seeker_bow|ice_sword|glass_sword|giant_sword|giant_pickaxe|mazebreaker_pickaxe|\w*minotaur_axe|block_and_chain"
                  r"|\w+_scepter|cube_of_annihilation))$")
DROP = {"minecraft:experience_bottle", "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:brewing_stand",
        "minecraft:ender_chest", "twilightforest:uncrafting_table", "twilightforest:ore_magnet", "twilightforest:charm_of_keeping_1",
        "twilightforest:charm_of_keeping_2", "twilightforest:charm_of_keeping_3", "twilightforest:charm_of_life_1", "twilightforest:charm_of_life_2",
        "twilightforest:brittle_potion_flask", "twilightforest:greater_potion_flask"}

# wave 3 merges and cuts: loot and block drops give the survivor (old worlds and TF structures still hold the loser)
REPL = {"twilightforest:maze_slime_ball": "minecraft:slime_ball", "twilightforest:maze_slime_block": "minecraft:slime_block",
        "twilightforest:gelatinous_maze_slime_drop": "twilightforest:gelatinous_slime_drop",
        "twilightforest:arctic_fur": "minecraft:leather", "twilightforest:alpha_yeti_fur": "minecraft:leather",
        "twilightforest:arctic_fur_block": "minecraft:white_wool",
        "twilightforest:mangrove_sapling": "minecraft:mangrove_propagule", "twilightforest:mangrove_root": "minecraft:mangrove_roots",
        "twilightforest:mangrove_chest": "minecraft:chest", "twilightforest:mangrove_trapped_chest": "minecraft:trapped_chest",
        "twilightforest:mangrove_banister": "twilightforest:vangrove_banister", "twilightforest:mangrove_drying_rack": "twilightforest:vangrove_drying_rack",
        "twilightforest:hollow_mangrove_log": "quark:hollow_mangrove_log", "twilightforest:hollow_mangrove_log_vertical": "quark:hollow_mangrove_log",
        "twilightforest:hollow_mangrove_log_horizontal": "quark:hollow_mangrove_log", "twilightforest:hollow_mangrove_log_climbable": "quark:hollow_mangrove_log"}
for _p in ("log", "wood", "planks", "stairs", "slab", "fence", "fence_gate", "door", "trapdoor", "pressure_plate", "button", "sign", "hanging_sign",
           "boat", "chest_boat", "leaves"):
    REPL["twilightforest:mangrove_" + _p] = "minecraft:mangrove_" + _p
REPL["twilightforest:stripped_mangrove_log"] = "minecraft:stripped_mangrove_log"
REPL["twilightforest:stripped_mangrove_wood"] = "minecraft:stripped_mangrove_wood"
for _w in ("twilight_oak", "canopy", "dark", "time", "transformation", "mining", "sorting"):
    REPL[f"twilightforest:{_w}_chest"] = "minecraft:chest"
    REPL[f"twilightforest:{_w}_trapped_chest"] = "minecraft:trapped_chest"
DROP.add("twilightforest:tannin")  # folded into treated leather

def coin(act):
    return "exile_commons:topaz_bead" if act <= 4 else "exile_commons:sapphire_bead"

def fix_entries(entries, act, path, log):
    out = []
    for e in entries:
        if not isinstance(e, dict):
            out.append(e); continue
        e = dict(e)
        for k in ("children",):
            if k in e:
                e[k] = fix_entries(e[k], act, path, log)
                if not e[k]:
                    log.append("empty group"); continue
        n = e.get("name")
        if e.get("type") == "minecraft:item" and n in REPL:
            log.append(f"{n}>{REPL[n]}")
            n = e["name"] = REPL[n]
        if e.get("type") == "minecraft:item" and isinstance(n, str) and not path.startswith("blocks/"):
            if GEAR.match(n) or n in DROP:
                log.append("-" + n); continue
            if path == "entities/helmet_crab" and n == "twilightforest:armor_shard":
                log.append("-" + n); continue
            if n in ("minecraft:emerald", "minecraft:emerald_block") or (act < 6 and n in ("minecraft:diamond", "minecraft:diamond_block")):
                new = coin(act)
                log.append(f"{n}>{new}")
                e["name"] = new
                if n.endswith("_block"):
                    e["functions"] = [f for f in e.get("functions", []) if f.get("function") != "minecraft:set_count"] + \
                                     [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 6, "max": 12}}]
        # nested contents (bundles)
        for f in e.get("functions", []) or []:
            if isinstance(f, dict) and isinstance(f.get("entries"), list):
                f["entries"] = fix_entries(f["entries"], act, path, log)
        out.append(e)
    return out

def special(path, t, log):
    if path == "entities/knight_phantom":
        log.append("knight gear>armor_shard_cluster")
        return {"type": "minecraft:entity", "random_sequence": "twilightforest:entities/knight_phantom", "pools": [{"rolls": 1, "bonus_rolls": 0.0, "entries": [
            {"type": "minecraft:item", "name": "twilightforest:armor_shard_cluster", "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}},
                {"function": "minecraft:enchanted_count_increase", "enchantment": "minecraft:looting", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}]}]}
    if path == "entities/giant_miner":
        log.append("giant_pickaxe>giant_cobblestone")
        return {"type": "minecraft:entity", "random_sequence": "twilightforest:entities/giant_miner", "pools": [{"rolls": 1, "bonus_rolls": 0.0, "entries": [
            {"type": "minecraft:item", "name": "twilightforest:giant_cobblestone"}]}]}
    if path == "entities/armored_giant":
        log.append("giant_sword>giant_obsidian")
        return {"type": "minecraft:entity", "random_sequence": "twilightforest:entities/armored_giant", "pools": [{"rolls": 1, "bonus_rolls": 0.0, "entries": [
            {"type": "minecraft:item", "name": "twilightforest:giant_obsidian"}]}]}
    if path == "labyrinth_vault_jackpot":
        t = copy.deepcopy(t)
        for p in t["pools"]:
            for e in p["entries"]:
                if e.get("name") == "twilightforest:mazebreaker_pickaxe":
                    e["name"] = "twilightforest:steeleaf_block"; e.pop("functions", None)
        log.append("mazebreaker>steeleaf_block")
        return t
    return None

changed = {}
for rid, t in sorted(LT.items()):
    path = rid.split(":", 1)[1]
    if t is None or skip(rid, t):
        continue
    act = act_of(path)
    log = []
    new = special(path, t, log)
    if new is None:
        new = copy.deepcopy(t)
        pools = []
        for p in new.get("pools", []):
            p = dict(p)
            p["entries"] = fix_entries(p.get("entries", []), act, path, log)
            if p["entries"]:
                pools.append(p)
            else:
                log.append("pool removed")
        new["pools"] = pools
    if path == "entities/lich":
        # magic family (wave 2): the Lich drops Iron's Spells scrolls in place of the cut scepters
        new["pools"].append({"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:loot_table", "value": "irons_spellbooks:entities/lich_scrolls"}]})
        log.append("+irons_spellbooks:entities/lich_scrolls")
    if path.startswith("blocks/") and not any(">" in x for x in log):
        continue  # block tables are rewritten only for wave 3 merges
    if log:
        out = os.path.join(DP, path + ".json")
        os.makedirs(os.path.dirname(out), exist_ok=True)
        json.dump(new, open(out, "w"), indent=2)
        changed[path] = act
        print(path, act, ", ".join(sorted(set(log))))
json.dump(changed, open(SCR, "w"), indent=1)
print(len(changed), "tables written")
report("twilight gen_loot")
