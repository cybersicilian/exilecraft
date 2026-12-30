#!/usr/bin/env python3
"""Fix-ups the boot tests found, applied after every family generator has run.

    python3 tools/progression/fixup_datapack.py

Family generators copy jar JSON into datapacks/exile-progression. Re-running one can bring back a format or id that
the game refuses. This pass is idempotent; run it last, then datapacks/tools/check_datapacks.py.
  - loot functions from 1.20: minecraft:set_nbt -> minecraft:set_custom_data, set_lore without mode -> mode append
  - fluid ids: ChemLib's source fluids are chemlib:<name>_fluid (plain chemlib:<name> is the liquid block)
  - an item ingredient that names a tag (an "item" value that is a c: tag path) -> {"tag": ...}
  - recipes that name items that don't exist (REMOVE below) -> neoforge:false
  - money in loot tables (coin_worth.py): in a find, a coin item entry becomes an exile_commons:coins entry worth the
    same in copper and an emerald 100 copper (Ian, 2026-12-01; not in block tables); a mob's table holds no money,
    since every hostile mob is paid by Exile Commons' bead drop hook (Ian, 2026-12-14, #3487); a boss's names its beads
  - recipes in the namespace of a mod that is set aside (OPTIONAL_NS) -> neoforge:mod_loaded on that mod, so the
    pack still loads without it (2026-11-29: Create's SequencedRecipe crashed the datapack load without Aeronautics, #203)
Each rule names the boot test that found it (pack-run/server/progression-errors-2.txt, 2026-11-29).
"""
import glob, json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import coin_worth  # noqa: E402

OWNERS = coin_worth.own()   # the creatures whose own table pays their beads (bosses, the hunt's monsters)

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
CHEM_FLUIDS = {"chemlib:hydrogen", "chemlib:oxygen", "chemlib:nitrogen", "chemlib:helium", "chemlib:argon",
               "chemlib:chlorine", "chemlib:fluorine", "chemlib:neon"}
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
# boot test 2: Bits 'n' Bobs nixies are dyed on the placed block and have no yellow item; the fan recipes can't load
# namespace -> mod id. Recipes there only load when that mod does.
OPTIONAL_NS = {"aeronautics": "aeronautics", "simulated": "simulated", "offroad": "offroad",
               "rocketnautics": "rocketnautics",
               # #3751 trial 71 found two overrides that decode missing freeze items.
               "create_diamond_factory": "create_diamond_factory"}
REMOVE_GLOBS = ["bits_n_bobs/recipe/dye_blowing/*/*nixie*.json", "bits_n_bobs/recipe/splashing/undye/*nixie*.json"]


def fix(o, changed):
    if isinstance(o, dict):
        if o.get("function") == "minecraft:set_nbt":
            o["function"] = "minecraft:set_custom_data"; changed.append("set_nbt")
        if o.get("function") == "minecraft:set_lore" and "mode" not in o:
            o["mode"] = "append"; changed.append("set_lore")
        for k in ("fluid", "id"):
            if isinstance(o.get(k), str) and o[k] in CHEM_FLUIDS and "amount" in o:
                o[k] = o[k] + "_fluid"; changed.append("chemlib")
        v = o.get("item")
        if isinstance(v, str) and re.fullmatch(r"c:[a-z0-9_/]+", v) and "/" in v:
            o.pop("item"); o["tag"] = v; changed.append("item-tag")
        for x in o.values():
            fix(x, changed)
    elif isinstance(o, list):
        for x in o:
            fix(x, changed)


def main():
    n = 0
    for p in glob.glob(os.path.join(DP, "*/recipe/**/*.json"), recursive=True) + glob.glob(os.path.join(DP, "*/loot_table/**/*.json"), recursive=True):
        try:
            j = json.load(open(p, encoding="utf-8"))
        except Exception:
            continue
        ch = []
        fix(j, ch)
        if "/loot_table/" in p.replace(os.sep, "/") and not p.endswith(coin_worth.KEEP) and coin_worth.rewrite(j, p, owners=OWNERS):
            ch.append("coin-worth")
        ns = os.path.relpath(p, DP).split(os.sep)[0]
        if ns in OPTIONAL_NS and isinstance(j, dict) and "/recipe/" in p.replace(os.sep, "/") \
                and "neoforge:conditions" not in j:
            j = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": OPTIONAL_NS[ns]}], **j}
            ch.append("optional-mod")
        if ch:
            json.dump(j, open(p, "w", encoding="utf-8"), indent=2); n += 1
    for g in REMOVE_GLOBS:
        for p in glob.glob(os.path.join(DP, g)):
            os.remove(p); n += 1
    print(f"fixed {n} files")


if __name__ == "__main__":
    main()
