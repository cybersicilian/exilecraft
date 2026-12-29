import io, json, unittest, zipfile

from static_trees import DATA, Pack, overlays

BIOME = "worldgen/biome"
TAG = "tags/worldgen/biome"


def pack(cancellers, kept=()):
    files = {
        (BIOME, "mod:wood"): {"features": [[]] * 9 + [["minecraft:trees_plains", "mod:fallen_log"]]},
        (BIOME, "minecraft:plains"): {"features": [[]] * 9 + [["minecraft:trees_plains"]]},
        ("worldgen/placed_feature", "mod:fallen_log"): {"feature": "mod:fallen_log"},
        # A landform whose blocks are logs is not a tree: only trunk placers and named features count.
        ("worldgen/configured_feature", "mod:fallen_log"): {"type": "mod:landform", "config": {"body": {"Name": "minecraft:oak_log"}}},
        (TAG, "minecraft:is_overworld"): {"values": ["minecraft:plains"]},
        (TAG, "c:is_overworld"): {"values": ["mod:wood"]},
        ("tags/worldgen/placed_feature", "dynamictrees:feature_canceller_exclusions"): {"values": list(kept)},
    }
    return Pack(files, cancellers)


DT_VANILLA = {"select": {"name": "minecraft:.*", "tag": "#minecraft:is_overworld"}, "cancellers": {"type": "tree", "namespace": "minecraft"}}
EXILE = {"select": {"OR": [{"tag": "#minecraft:is_overworld"}, {"tag": "#c:is_overworld"}], "names": [".*", "!minecraft:lush_caves"]},
         "cancellers": {"type": "tree", "namespaces": ["minecraft"], "stages": ["LAKES", "VEGETAL_DECORATION"]}}
TREE = {"type": "minecraft:tree", "config": {"trunk_placer": {}}}
PLACED = "worldgen/placed_feature"


class StaticTreeTests(unittest.TestCase):
    def test_dynamic_trees_alone_misses_a_modded_biome(self):
        p = pack([DT_VANILLA])
        self.assertTrue(p.cancelled("minecraft:plains", p.tree_type("minecraft:trees_plains")))
        self.assertFalse(p.cancelled("mod:wood", p.tree_type("minecraft:trees_plains")))

    def test_the_overworld_canceller_reaches_it_by_either_tag(self):
        p = pack([DT_VANILLA, EXILE])
        self.assertTrue(p.cancelled("mod:wood", "minecraft:tree"))
        self.assertFalse(p.selects(EXILE["select"], "minecraft:lush_caves"))
        self.assertEqual(list(p.biome_trees()), [])

    def test_a_canceller_without_stages_works_in_vegetal_decoration_only(self):
        p = pack([DT_VANILLA])
        p.f[(BIOME, "minecraft:plains")] = {"features": [[], ["minecraft:trees_plains"]]}
        del p.f[(BIOME, "mod:wood")]
        self.assertEqual(list(p.biome_trees()), ["minecraft:plains: minecraft:trees_plains (minecraft:tree, lakes)"])
        p.cancellers.append(EXILE)
        self.assertEqual(list(p.biome_trees()), [])

    def test_a_tree_in_a_patch_is_hidden_from_the_cancellers(self):
        p = pack([DT_VANILLA, EXILE])
        p.f[(PLACED, "mod:grove")] = {"feature": {"type": "minecraft:random_patch", "config": {
            "feature": {"feature": TREE, "placement": []}}}}
        p.f[(BIOME, "mod:wood")]["features"][9] = ["mod:grove"]
        self.assertEqual(len(list(p.biome_trees())), 1)
        p.f[("neoforge/biome_modifier", "exile_core:no_grove")] = {
            "type": "neoforge:remove_features", "biomes": "mod:wood", "features": "mod:grove"}
        self.assertEqual(list(p.biome_trees()), [])

    def test_a_modifier_of_an_absent_mod_does_nothing(self):
        p = pack([])
        p.mods = {"minecraft"}
        p.f[("neoforge/biome_modifier", "mod:trees")] = {
            "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "mod"}],
            "type": "neoforge:add_features", "biomes": "minecraft:plains", "features": "minecraft:oak", "step": "lakes"}
        self.assertNotIn(("minecraft:oak", "lakes"), p.features()["minecraft:plains"])
        p.mods.add("mod")
        self.assertIn(("minecraft:oak", "lakes"), p.features()["minecraft:plains"])

    def test_a_huge_fungus_needs_the_fungus_canceller(self):
        p = pack([DT_VANILLA])
        p.f[(PLACED, "mod:fungi")] = {"feature": {"type": "minecraft:huge_fungus", "config": {
            "stem_state": {"Name": "mod:sepia_stem"}, "hat_state": {"Name": "mod:sepia_wart_block"}}}}
        self.assertEqual(p.tree_type("mod:fungi"), "minecraft:huge_fungus")
        self.assertFalse(p.cancelled("minecraft:plains", "minecraft:huge_fungus"))

    def test_a_tree_of_stone_is_not_a_tree(self):
        p = pack([])
        p.f[(PLACED, "mod:spike")] = {"feature": {"type": "minecraft:tree", "config": {"trunk_placer": {}, "trunk_provider": {
            "state": {"Name": "minecraft:granite"}}}}}
        self.assertIsNone(p.tree_type("mod:spike"))

    def test_a_placed_feature_may_share_its_configured_features_id(self):
        p = pack([])
        p.f[(PLACED, "mod:oak")] = {"feature": "mod:oak", "placement": []}
        p.f[("worldgen/configured_feature", "mod:oak")] = TREE
        self.assertEqual(p.tree_type("mod:oak"), "minecraft:tree")

    def test_a_template_pool_may_place_a_tree(self):
        p = pack([])
        p.f[("worldgen/template_pool", "mod:decor")] = {"elements": [{"element": {
            "element_type": "minecraft:feature_pool_element", "feature": "minecraft:oak"}, "weight": 1}]}
        self.assertEqual(len(list(p.pool_trees())), 1)

    def test_only_the_overlays_for_this_version_are_read(self):
        raw = io.BytesIO()
        with zipfile.ZipFile(raw, "w") as z:
            z.writestr("pack.mcmeta", json.dumps({"overlays": {"entries": [
                {"formats": [41, 512], "directory": "new"}, {"formats": 57, "directory": "later"},
                {"formats": {"min_inclusive": 15, "max_inclusive": 48}, "directory": "old"}]}}))
        self.assertEqual(overlays(zipfile.ZipFile(raw)), ["", "new/", "old/"])
        self.assertIsNone(DATA.search("disable.trees/data/mod/worldgen/biome/wood.json"))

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

    def test_only_great_and_elder_redwoods_keep_the_landmark_generator(self):
        p = pack([EXILE])
        names = []
        for size, width in (("young", 1), ("mature", 3), ("great", 5), ("elder", 7)):
            name = "exile_wilderness:redwood_" + size
            names.append(name)
            p.f[(PLACED, name)] = {"feature": name}
            p.f[("worldgen/configured_feature", name)] = {
                "type": "exile_wilderness:redwood", "config": {"width": width}}
        p.f[(BIOME, "mod:wood")] = {"features": [[]] * 9 + [names]}
        errors = list(p.biome_trees())
        self.assertEqual(len(errors), 2)
        for name in names[:2]:
            self.assertTrue(any(name in e for e in errors))
        p.f[(PLACED, names[2])] = {"feature": names[0]}
        p.f[("worldgen/configured_feature", names[3])]["config"]["width"] = 3
        self.assertEqual(len(list(p.biome_trees())), 4)

    def test_nonstandard_tree_names_cannot_bypass_the_audit(self):
        p = pack([])
        for kind in ("exile_wilderness:redwood", "the_sift:cave_willow"):
            p.f[("worldgen/configured_feature", "mod:giant")] = {"type": kind, "config": {}}
            self.assertEqual(p.tree_type("mod:giant"), kind)

    def test_giant_trees_have_trunk_providers(self):
        p = pack([])
        p.f[("worldgen/placed_feature", "mod:giant")] = {"feature": {"type": "mod:mega_oak", "config": {"trunk_provider": {}}}}
        self.assertEqual(p.tree_type("mod:giant"), "mod:mega_oak")

    def test_a_tree_placed_from_java_must_be_overridden(self):
        p, key = pack([]), ("worldgen/configured_feature", "bloomingnature:trees/fan_palm/fan_palm")
        self.assertEqual(list(p.code_trees()), [])   # the mod is absent
        p.f[key] = TREE
        self.assertEqual(len(list(p.code_trees())), 1)
        p.f[key] = {"type": "exile_core:species", "config": {"species": "exile_core:fan_palm"}}
        self.assertEqual(list(p.code_trees()), [])

    def test_tags_nest(self):
        p = pack([])
        p.f[(TAG, "mod:all")] = {"values": ["#minecraft:is_overworld", "#c:is_overworld"]}
        self.assertEqual(p.tag(TAG, "#mod:all"), {"minecraft:plains", "mod:wood"})


if __name__ == "__main__":
    unittest.main()
