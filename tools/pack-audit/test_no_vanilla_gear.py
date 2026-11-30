import os
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "progression"))
import no_vanilla_gear as audit  # noqa: E402
import scrub_gear_loot as scrub  # noqa: E402

SWAP = {"minecraft:iron_sword": "tconstruct:sword", "minecraft:bow": "tconstruct:longbow",
        "minecraft:diamond_helmet": "tconstruct:plate_helmet", "minecraft:leather_boots": "tconstruct:travelers_boots"}


def item(name, *functions, **extra):
    return {"type": "minecraft:item", "name": name, "functions": list(functions), **extra}


class ScrubTests(unittest.TestCase):
    def test_a_cut_piece_becomes_its_tinkers_build_and_keeps_count_and_weight(self):
        table = {"type": "minecraft:chest", "pools": [{"entries": [
            item("minecraft:iron_sword", {"function": "minecraft:set_count", "count": 2},
                 {"function": "minecraft:enchant_randomly"}, weight=3),
            item("minecraft:bread")]}]}
        new, n = scrub.scrub(table, SWAP, set())
        self.assertEqual(n, 1)
        sword = new["pools"][0]["entries"][0]
        self.assertEqual((sword["name"], sword["weight"]), ("tconstruct:sword", 3))
        self.assertEqual([f["function"] for f in sword["functions"]], ["minecraft:set_count", "tconstruct:add_tool_data"])
        self.assertEqual([m["material"] for m in sword["functions"][1]["materials"]],
                         ["tconstruct:iron", "tconstruct:wood", "tconstruct:wood"])
        self.assertEqual(new["pools"][0]["entries"][1], item("minecraft:bread"))

    def test_materials_follow_the_vanilla_tier(self):
        mats = lambda v: [m["material"].split(":")[1] for m in scrub.build(v, SWAP[v])]  # noqa: E731
        self.assertEqual(mats("minecraft:diamond_helmet"), ["cobalt", "cobalt"])
        self.assertEqual(mats("minecraft:leather_boots"), ["copper", "leather"])
        self.assertEqual(mats("minecraft:bow"), ["wood", "wood", "wood", "string"])

    def test_worn_ranged_weapons_stay_on_mob_equipment(self):
        worn = {"type": "minecraft:equipment", "pools": [{"entries": [item("minecraft:bow"),
                                                                       item("minecraft:iron_sword")]}]}
        new, n = scrub.scrub(worn, SWAP, scrub.kept(worn))
        self.assertEqual(n, 1)
        self.assertEqual([e["name"] for e in new["pools"][0]["entries"]], ["minecraft:bow", "tconstruct:sword"])
        self.assertEqual(scrub.kept({"type": "minecraft:chest"}), set())

    def test_a_disabled_table_is_skipped(self):
        self.assertTrue(audit.disabled({"neoforge:conditions": [{"type": "neoforge:false"}]}))
        self.assertFalse(audit.disabled({"pools": []}))


if __name__ == "__main__":
    unittest.main()
