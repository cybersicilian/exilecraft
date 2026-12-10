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
       "hedge_hut": 1, "observatory": 1, "elder_redwood_chamber": 3, "elder_redwood_cellar": 3,
       # Peaks above the clouds (nature.csv): eyrie and trig station Act 2, the 600+ summit's last camp Act 3.
       "eyrie_hoard": 2, "summit_register": 2, "lost_expedition": 3,
       # Major floating islands and sky lakes in the Welkin, Act 4 (docs/welkin.md).
       "sky_aerie": 4, "sky_glasshouse": 4, "airship_salvage": 4, "sky_boathouse": 4}
coin_worth = vanilla_loot.coin_worth  # money by worth (#1523): one exile_commons:coins entry, or a bead by name


def has_coins(table):
    return any(e.get("type") == coin_worth.ENTRY or e.get("name") in coin_worth.WORTH
               for p in table.get("pools", []) for e in p.get("entries", []))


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
