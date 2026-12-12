import unittest

import audit_tags as a


def index(items, blocks=(), tags=None):
    idx = a.Index()
    idx.items.update(items)
    idx.blocks.update(blocks)
    for k, v in (tags or {}).items():
        idx.tags[k].update(v)
    return idx


def found(idx):
    gaps, _ = a.close(idx)
    return {(g.tag, g.entry) for g in gaps}


class AuditTagsTest(unittest.TestCase):
    def test_sibling_joins_same_named_item(self):
        idx = index(["x:tomato", "y:tomato"], tags={"c:item/foods/tomato": {"x:tomato"}, "c:item/foods": {"#c:foods/tomato"}})
        self.assertIn(("c:item/foods/tomato", "y:tomato"), found(idx))

    def test_shape_needs_an_existing_subtag(self):
        idx = index(["x:tin_ingot", "y:tin_ingot2", "z:copper_gem", "w:tin_dust"],
                    tags={"c:item/ingots/tin": {"x:tin_ingot"}, "c:item/ingots": {"#c:ingots/tin"}})
        gaps = found(idx)
        self.assertNotIn(("c:item/gems/copper", "z:copper_gem"), gaps)   # no c:gems/copper to join
        self.assertNotIn(("c:item/dusts/tin", "w:tin_dust"), gaps)       # no c:dusts/tin either

    def test_ore_and_storage_block_open_subtags_for_a_metal(self):
        idx = index(["m:deepslate_tin_ore", "m:tin_block", "m:raw_tin"], blocks=["m:deepslate_tin_ore", "m:tin_block"],
                    tags={"c:item/ingots/tin": {"x:tin_ingot"}, "c:item/ingots": {"#c:ingots/tin"}})
        gaps = found(idx)
        for want in [("c:item/ores/tin", "m:deepslate_tin_ore"), ("c:block/ores/tin", "m:deepslate_tin_ore"),
                     ("c:item/storage_blocks/tin", "m:tin_block"), ("c:item/raw_materials/tin", "m:raw_tin"),
                     ("c:item/ores", "#c:ores/tin")]:  # the parent link comes on the second round
            self.assertIn(want, gaps)

    def test_deny_list_and_blocks_stay_out(self):
        idx = index(["simplehats:apple", "quark:iron_plate", "x:apple"], blocks=["quark:iron_plate"],
                    tags={"c:item/foods/fruit": {"x:apple"}, "c:item/plates/iron": {"y:iron_plate"},
                          "c:item/ingots/iron": {"minecraft:iron_ingot"}})
        gaps = found(idx)
        self.assertNotIn(("c:item/foods/fruit", "simplehats:apple"), gaps)
        self.assertNotIn(("c:item/plates/iron", "quark:iron_plate"), gaps)

    def test_wood_needs_the_trees_log(self):
        idx = index(["m:pine_log", "m:pine_planks", "m:hollow_pine_log", "n:silo_wood"],
                    blocks=["m:pine_log", "m:pine_planks", "m:hollow_pine_log", "n:silo_wood"])
        gaps = found(idx)
        self.assertIn(("minecraft:item/planks", "m:pine_planks"), gaps)
        self.assertIn(("minecraft:block/logs", "m:pine_log"), gaps)
        self.assertNotIn(("minecraft:item/logs", "m:hollow_pine_log"), gaps)
        self.assertNotIn(("minecraft:item/logs", "n:silo_wood"), gaps)

    def test_hidden_items_are_skipped(self):
        idx = index(["x:tomato", "y:tomato"], tags={"c:item/foods/tomato": {"x:tomato"},
                                                    "c:item/foods": {"#c:foods/tomato"}, a.HIDDEN: {"y:tomato"}})
        self.assertEqual(set(), found(idx))

    def test_closed_index_has_no_gaps(self):
        idx = index(["m:tin_ore", "x:tin_ingot"], blocks=["m:tin_ore"], tags={"c:item/ingots/tin": {"x:tin_ingot"}})
        a.close(idx)
        self.assertEqual([], a.audit(idx)[0])

    def test_false_sibling_dusts_stay_out(self):
        idx = index(
            ["botania:pixie_dust", "iceandfire:pixie_dust", "supplementaries:ash", "iceandfire:ash"],
            blocks=["iceandfire:ash"],
            tags={"c:item/dusts/pixie": {"botania:pixie_dust"}, "c:item/dusts/ash": {"supplementaries:ash"}},
        )
        gaps = found(idx)
        self.assertNotIn(("c:item/dusts/pixie", "iceandfire:pixie_dust"), gaps)
        self.assertNotIn(("c:item/dusts/ash", "iceandfire:ash"), gaps)


if __name__ == "__main__":
    unittest.main()
