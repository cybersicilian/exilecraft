import unittest

from static_trees import Pack

BIOME = "worldgen/biome"
TAG = "tags/worldgen/biome"


def pack(cancellers, kept=()):
    files = {
        (BIOME, "mod:wood"): {"features": [[], ["minecraft:trees_plains", "mod:fallen_log"]]},
        (BIOME, "minecraft:plains"): {"features": [["minecraft:trees_plains"]]},
        ("worldgen/placed_feature", "mod:fallen_log"): {"feature": "mod:fallen_log"},
        # A landform whose blocks are logs is not a tree: only trunk placers and named features count.
        ("worldgen/configured_feature", "mod:fallen_log"): {"type": "mod:landform", "config": {"body": {"Name": "minecraft:oak_log"}}},
        (TAG, "minecraft:is_overworld"): {"values": ["minecraft:plains"]},
        (TAG, "c:is_overworld"): {"values": ["mod:wood"]},
        ("tags/worldgen/placed_feature", "dynamictrees:feature_canceller_exclusions"): {"values": list(kept)},
    }
    return Pack(files, cancellers)


DT_VANILLA = {"select": {"name": "minecraft:.*", "tag": "#minecraft:is_overworld"}, "cancellers": {"type": "tree", "namespace": "minecraft"}}
EXILE = {"select": {"OR": [{"tag": "#minecraft:is_overworld"}, {"tag": "#c:is_overworld"}], "names": [".*", "!terralith:alpha_islands.*"]},
         "cancellers": {"type": "tree", "namespaces": ["minecraft"]}}


class StaticTreeTests(unittest.TestCase):
    def test_dynamic_trees_alone_misses_a_modded_biome(self):
        p = pack([DT_VANILLA])
        self.assertTrue(p.cancelled("minecraft:plains", p.tree_type("minecraft:trees_plains")))
        self.assertFalse(p.cancelled("mod:wood", p.tree_type("minecraft:trees_plains")))

    def test_the_overworld_canceller_reaches_it_by_either_tag(self):
        p = pack([DT_VANILLA, EXILE])
        self.assertTrue(p.cancelled("mod:wood", "minecraft:tree"))
        self.assertFalse(p.selects(EXILE["select"], "terralith:alpha_islands_winter"))

    def test_block_ids_are_not_trees(self):
        self.assertIsNone(pack([]).tree_type("mod:fallen_log"))

    def test_a_mod_tree_type_without_trunk_placer_is_a_tree(self):
        p = pack([EXILE])
        p.f[("worldgen/placed_feature", "mod:date")] = {"feature": "mod:date"}
        p.f[("worldgen/configured_feature", "mod:date")] = {"type": "mod:date_tree", "config": {}}
        p.f[("worldgen/placed_feature", "mod:reef")] = {"feature": {"type": "mod:deep_coral_tree", "config": {}}}
        self.assertEqual(p.tree_type("mod:date"), "mod:date_tree")
        self.assertFalse(p.cancelled("mod:wood", "mod:date_tree"))
        self.assertIsNone(p.tree_type("mod:reef"))

    def test_inline_placed_features_name_configured_trees(self):
        p = pack([])
        p.f[("worldgen/configured_feature", "mod:tree")] = {"type": "minecraft:tree", "config": {"trunk_placer": {}}}
        p.f[("worldgen/configured_feature", "mod:mix")] = {"type": "minecraft:random_selector", "config": {
            "default": {"feature": "mod:tree", "placement": []}, "features": []}}
        p.f[("worldgen/placed_feature", "mod:mix")] = {"feature": "mod:mix"}
        self.assertEqual(p.tree_type("mod:mix"), "minecraft:tree")

    def test_giant_trees_have_trunk_providers(self):
        p = pack([])
        p.f[("worldgen/placed_feature", "mod:giant")] = {"feature": {"type": "mod:mega_oak", "config": {"trunk_provider": {}}}}
        self.assertEqual(p.tree_type("mod:giant"), "mod:mega_oak")

    def test_tags_nest(self):
        p = pack([])
        p.f[(TAG, "mod:all")] = {"values": ["#minecraft:is_overworld", "#c:is_overworld"]}
        self.assertEqual(p.tag(TAG, "#mod:all"), {"minecraft:plains", "mod:wood"})


if __name__ == "__main__":
    unittest.main()
