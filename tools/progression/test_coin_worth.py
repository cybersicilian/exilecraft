#!/usr/bin/env python3
"""Tests for coin_worth.py: a find pays by worth, a mob's table holds no money, a boss's names its beads (#3487).

    python3 tools/progression/test_coin_worth.py
"""
import copy, json, os, sys, tempfile, unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import coin_worth as cw  # noqa: E402

BY_WORTH = {"type": "exile_commons:coins", "value": {"type": "minecraft:uniform", "min": 60000, "max": 100000}}
BONE = {"type": "minecraft:item", "name": "minecraft:bone"}


def table(*pools):
    return {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": copy.deepcopy(list(e))} for e in pools]}


class MobTables(unittest.TestCase):
    MOB = "datapacks/exile-progression/data/goety/loot_table/entities/sorcerer.json"
    BOSS = "datapacks/exile-progression/data/legendary_monsters/loot_table/entities/the_obliterator.json"
    CHEST = "datapacks/exile-progression/data/goety/loot_table/chests/crypt.json"
    OWN = {"legendary_monsters:the_obliterator"}

    def test_a_mob_table_loses_its_money_and_keeps_the_rest(self):
        t = table([BY_WORTH], [BONE])
        self.assertEqual(cw.rewrite(t, self.MOB, owners=self.OWN), 1)
        self.assertEqual(t["pools"], [{"rolls": 1, "entries": [BONE]}])

    def test_beads_and_emeralds_go_from_a_mob_table_too(self):
        t = table([{"type": "minecraft:item", "name": "exile_commons:topaz_bead"}],
                  [{"type": "minecraft:item", "name": "minecraft:emerald"}], [BONE])
        self.assertEqual(cw.rewrite(t, self.MOB, owners=self.OWN), 2)
        self.assertEqual(len(t["pools"]), 1)

    def test_a_shared_pool_keeps_its_odds(self):
        t = table([dict(BY_WORTH, weight=20), dict(BONE, weight=5)])
        cw.rewrite(t, self.MOB, owners=self.OWN)
        self.assertEqual(t["pools"][0]["entries"], [{"type": "minecraft:empty", "weight": 20}, dict(BONE, weight=5)])

    def test_money_inside_a_group_goes(self):
        t = table([{"type": "minecraft:alternatives", "children": [BY_WORTH]}], [BONE])
        self.assertEqual(cw.rewrite(t, self.MOB, owners=self.OWN), 1)
        self.assertEqual(t["pools"], [{"rolls": 1, "entries": [BONE]}])

    def test_a_mob_table_with_no_money_is_left_alone(self):
        t = table([BONE])
        self.assertEqual(cw.rewrite(t, self.MOB, owners=self.OWN), 0)
        self.assertEqual(t, table([BONE]))

    def test_a_boss_names_the_beads_it_was_worth(self):
        t = table([BY_WORTH])
        self.assertEqual(cw.rewrite(t, self.BOSS, owners=self.OWN), 1)
        self.assertEqual(t["pools"][0]["entries"], [{"type": "minecraft:item", "name": "exile_commons:sapphire_bead", "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 6, "max": 10}}]}])
        self.assertEqual(cw.rewrite(t, self.BOSS, owners=self.OWN), 0, "bead entries stay in a boss's table")

    def test_bead_sizes(self):
        def named(value):
            b = cw.beads({"type": "exile_commons:coins", "value": value})
            count = b.get("functions", [{"count": 1}])[0]["count"]
            return b["name"].split(":")[1], count
        self.assertEqual(named(10000), ("sapphire_bead", 1))
        self.assertEqual(named({"type": "minecraft:uniform", "min": 12000000, "max": 20000000}),
                         ("diamond_bead", {"type": "minecraft:uniform", "min": 12, "max": 20}))
        self.assertEqual(named({"type": "minecraft:uniform", "min": 300, "max": 600}),
                         ("topaz_bead", {"type": "minecraft:uniform", "min": 3, "max": 6}))
        self.assertEqual(named({"type": "minecraft:uniform", "min": 5000, "max": 10000}),
                         ("topaz_bead", {"type": "minecraft:uniform", "min": 50, "max": 100}))
        self.assertEqual(named({"type": "minecraft:uniform", "min": 0, "max": 200}),
                         ("topaz_bead", {"type": "minecraft:uniform", "min": 0, "max": 2}))
        self.assertEqual(named({"type": "minecraft:uniform", "min": 150, "max": 250}),
                         ("garnet_bead", {"type": "minecraft:uniform", "min": 150, "max": 250}))
        self.assertIsNone(cw.beads({"type": "exile_commons:coins", "value": {"type": "minecraft:binomial", "n": 3, "p": 0.5}}))

    def test_a_boss_keeps_weight_conditions_and_functions(self):
        looting = {"function": "minecraft:enchanted_count_increase", "enchantment": "minecraft:looting", "count": 1}
        b = cw.beads({"type": "exile_commons:coins", "value": 200, "weight": 3, "functions": [looting]})
        self.assertEqual(b["weight"], 3)
        self.assertEqual(b["functions"], [{"function": "minecraft:set_count", "count": 2}, looting])

    def test_a_boss_emerald_is_a_topaz_bead(self):
        t = table([{"type": "minecraft:item", "name": "minecraft:emerald",
                    "functions": [{"function": "minecraft:set_count", "count": {"min": 2, "max": 4}}]}])
        self.assertEqual(cw.rewrite(t, self.BOSS, owners=self.OWN), 1)
        e = t["pools"][0]["entries"][0]
        self.assertEqual(e["name"], "exile_commons:topaz_bead")
        self.assertEqual(e["functions"][0]["count"], {"type": "minecraft:uniform", "min": 2, "max": 4})

    def test_a_find_still_pays_by_worth(self):
        t = table([{"type": "minecraft:item", "name": "exile_commons:topaz_bead",
                    "functions": [{"function": "minecraft:set_count", "count": 3}]}])
        self.assertEqual(cw.rewrite(t, self.CHEST, owners=self.OWN), 1)
        self.assertEqual(t["pools"][0]["entries"], [{"type": "exile_commons:coins", "value": 300}])

    def test_a_boss_vault_named_by_path_keeps_its_beads(self):
        vault = "mods/exile-frontier/src/main/resources/data/exile_frontier/loot_table/vaults/foundry_keeper.json"
        bead = {"type": "minecraft:item", "name": "exile_commons:topaz_bead",
                "functions": [{"function": "minecraft:set_count", "count": 40}]}
        t = table([bead])
        self.assertEqual(cw.rewrite(t, vault, owners=self.OWN), 0)
        self.assertEqual(t, table([bead]))
        self.assertEqual(cw.main(["--check", os.path.join(cw.ROOT, vault)]), 0)

    def test_a_reward_table_under_entities_is_no_mob(self):
        self.assertIsNone(cw.mob_id("datapacks/exile-progression/data/twilightforest/loot_table/entities/questing_ram_reward_blocks.json"))
        self.assertEqual(cw.mob_id(self.MOB), "goety:sorcerer")
        self.assertIsNone(cw.mob_id(self.CHEST))

    def test_the_check_fails_a_mob_table_that_pays_by_worth(self):
        with tempfile.TemporaryDirectory() as d:
            p = os.path.join(d, "data", "somemod", "loot_table", "entities", "grub.json")
            os.makedirs(os.path.dirname(p))
            json.dump(table([BY_WORTH]), open(p, "w"), indent=2)
            self.assertEqual(cw.main(["--check", p]), 1)
            self.assertIn("exile_commons:coins", open(p).read(), "--check writes nothing")
            self.assertEqual(cw.main([p]), 0)
            self.assertNotIn("exile_commons:coins", open(p).read())
            self.assertEqual(cw.main(["--check", p]), 0)


class Shipped(unittest.TestCase):
    def test_every_ledger_boss_pays_its_own_and_the_tables_agree(self):
        self.assertEqual(cw.mob_money(), [])

    def test_no_shipped_mob_table_holds_money_it_should_not(self):
        self.assertEqual(cw.main(["--check"]), 0)


if __name__ == "__main__":
    unittest.main(warnings="ignore")
