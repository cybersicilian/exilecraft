"""Routes Exile Wilderness's chest loot through the pack's loot rules (#499): the vanilla family's fix_table (act-correct
items, no vanilla gear, emeralds, XP bottles, enchanted books or potions) and its structure-chest coin pools, so our
chests follow the same rules as every other structure's. Rewrites data/exile_wilderness/loot_table/chests in place;
rerunning changes nothing.

    python3 mods/exile-wilderness/tools/wild_loot.py
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools/progression/generators/vanilla"))
import vanilla_loot  # noqa: E402

CHESTS = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness/loot_table/chests"
# Each chest's act: its kind's ring (docs/worldgen.md, "The wayside" and "Landmarks"; ledger rows in nature.csv).
ACT = {"apiary": 0, "cold_camp": 0, "hunters_stand": 0, "sheepfold": 0, "survey_post": 1, "tuning_tower": 1, "workshop_ruin": 2,
       "hedge_hut": 1, "observatory": 1, "elder_redwood_chamber": 3, "elder_redwood_cellar": 3}
COINS = {vanilla_loot.coin_item(c) for c in ("copper", "silver", "gold", "diamond")}


def has_coins(table):
    return any(e.get("name") in COINS for p in table.get("pools", []) for e in p.get("entries", []))


def main():
    for path in sorted(CHESTS.glob("*.json")):
        act = ACT[path.stem]  # a new chest must name its act here
        old = json.loads(path.read_text())
        new = vanilla_loot.fix_table(old, act)
        if not has_coins(new):
            new["pools"] = new.get("pools", []) + vanilla_loot.coin_pools(act)
        text = json.dumps(new, indent=2) + "\n"
        if text != path.read_text():
            path.write_text(text)
            print("rewrote", path.name)


if __name__ == "__main__":
    main()
