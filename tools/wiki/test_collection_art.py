"""Exercise actual inventory art and collection-only records."""
import unittest
from unittest.mock import patch
from pathlib import Path
from tempfile import TemporaryDirectory
import json

import build
from collection_art import variant, floating_flower


class CollectionTests(unittest.TestCase):
    def test_verify_variants_before_using_them(self):
        pairs = {
            "butterflies:admiral_caterpillar": "butterflies:item/caterpillar/caterpillar_admiral",
            "garnished:terminite_hatchet_head": "garnished:item/integration/hatchet/terminite_head",
            "minecraft:angler_pottery_shard": "minecraft:item/angler_pottery_sherd",
            "minecraft:pottery_shard_archer": "minecraft:item/archer_pottery_sherd",
        }
        for rid, asset in pairs.items():
            self.assertEqual(variant(rid, {asset: b"png"}), {"i": asset})
            self.assertIsNone(variant(rid, {}))
            self.assertIsNone(variant("other:" + rid.split(":")[1], {asset: b"png"}))
        self.assertEqual(variant("spawn:date_wood", {"spawn:block/date_log": 1}), {"b": ["spawn:block/date_log"] * 2})

    def test_bare_ae2_texture_slot(self):
        self.assertEqual(build.resolve_ref({"plane": "ae2:part/formation_plane"}, "plane"), "ae2:part/formation_plane")
        self.assertEqual(build.resolve_ref({"plane": "ae2:part/formation_plane"}, "#plane"), "ae2:part/formation_plane")
        self.assertEqual(build.resolve_ref({}, "block/stone"), "minecraft:block/stone")

    def test_nested_blockstate_keys(self):
        with TemporaryDirectory() as temp, patch.object(build, "W", build.Wiki()):
            folder = Path(temp) / "assets/test/blockstates/snuffed/pack"
            folder.mkdir(parents=True)
            (folder / "light.json").write_text(json.dumps({"variants": {"": {"model": "test:block/lamp"}}}))
            build.read_assets([("test", Path(temp))])
            self.assertIn("test:snuffed/pack/light", build.W.bsjson)
            self.assertNotIn("test:light", build.W.blockstates)

    def test_flower_uses_both_models_without_changing_sources(self):
        island = [{"from": [4, 6, 4], "to": [12, 9, 12], "faces": {"up": {"texture": "#top"}}}]
        flower = [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": {"north": {"texture": "#cross"}}}]
        def elements(key):
            return flower if key == "botania:block/endoflame" else island
        def layers(key):
            return {"cross": "botania:block/endoflame", "top": "botania:block/island_top"}
        model = {"flower": {"parent": "botania:block/endoflame"}}
        self.assertIsNone(floating_flower(model, elements, layers, {}))
        textures = {k: b"png" for k in layers("").values()}
        art = floating_flower(model, elements, layers, textures)
        self.assertEqual({q[0] for q in art}, set(textures))
        self.assertEqual(flower[0]["from"], [0, 0, 8])

    def test_private_family_schematics_are_independent(self):
        from pack_figures import masonry
        import icons
        textures, quads = {}, {}
        self.assertIsNone(masonry("example:moonstone", textures, quads))
        self.assertIsNone(masonry("terramity:not_stone", textures, quads))
        rendered = set()
        for rid in ("moonstone_slab", "moonstone_stairs", "moonstone_pillar",
                    "igneostone_wall", "reinforced_blackstone_tile_slab"):
            spec = masonry("terramity:" + rid, textures, quads)
            self.assertTrue(spec["q"].startswith("wiki:figure/"))
            result = icons.render(spec, textures, quads)
            self.assertIsNotNone(result)
            self.assertGreater(len(set(icons.decode(result)[2])), 5)
            rendered.add(result)
        self.assertEqual(len(rendered), 5)
        self.assertTrue(all(t.startswith("wiki:figure/") for t in textures))

    def test_sample_and_technical_records_do_not_claim_fixed_art(self):
        from collection_art import example, record
        world = build.Wiki()
        sample = example("chiselsandbits:chiseledrock", world, lambda rid: {"i": rid})
        self.assertEqual(sample, {"i": "minecraft:stone"})
        self.assertIn("example", world.drawn_as["chiselsandbits:chiseledrock"])
        self.assertIsNone(example("another:chiseledrock", world, lambda rid: {"i": rid}))
        self.assertEqual(record("tconstruct:tool/dagger/display", world), "Model Part")
        world.lang["item.other.door"] = "Other Door"
        self.assertEqual(record("other:door", world), "Name Only")

    def test_optional_models_require_an_exact_pack_and_an_absent_dependency(self):
        from collection_art import index_optional, record
        world = build.Wiki()
        world.lang["block.other.stairs"] = "Stairs"
        path = "packs/deep_aether_compatibility_client/assets/other/models/item/stairs.json"
        for ignored in (path.replace("/item/", "/block/"), path.replace("deep_aether", "unknown")):
            index_optional(ignored, world.optional_models)
        self.assertFalse(world.optional_models)
        index_optional(path, world.optional_models)
        self.assertEqual(record("other:stairs", world), "Requires Deep Aether")
        world.jar_mods["deep_aether"] = "Deep Aether"
        self.assertEqual(record("other:stairs", world), "Name Only")
        world.jar_mods.clear()
        world.models["other:item/another"] = {}
        world.blockstates.add("other:stairs")
        self.assertEqual(record("other:stairs", world), "Block State")

    def test_amendments_brackets_use_the_supplied_support(self):
        from collection_art import custom_model
        model = "amendments:block/wall_lantern_template"
        key = "amendments:block/wall_lantern"
        for support, texture in ((model, "brass"), ({"parent": model, "textures": {"1": "copper"}}, "copper")):
            world = build.Wiki()
            world.models[key] = {"loader": "amendments:wall_lantern", "support": support}
            world.models[model] = {"textures": {"1": "brass"}}
            spec = custom_model("amendments:wall_lantern", world, lambda _: [1], lambda name, parts, tiles: tiles)
            self.assertEqual(spec["1"], texture)
            self.assertEqual(world.drawn_as["amendments:wall_lantern"], "Lantern bracket")

    def test_werewolf_oil_is_distinct_from_the_alchemy_coating(self):
        bottle = ["vampirism:item/oil_bottle", "vampirism:item/oil_bottle_overlay"]
        self.assertIsNone(variant("werewolves:silver_oil", {bottle[0]: b"png"}))
        self.assertEqual(variant("werewolves:silver_oil", dict.fromkeys(bottle, b"png")),
                         {"l": bottle, "tints": [None, 0x999999]})

    def test_member_redirects_require_evidence_for_the_active_item(self):
        from inventory_pages import collection_names
        old, current = "vampirism:church_altar", "vampirism:altar_cleansing"
        items = {old: {"t": "Altar of Cleansing", "record": "Name Only"},
                 current: {"t": "Altar of Cleansing", "sp": "altar.png", "s": "altar-of-cleansing"},
                 "other:church_altar": {"t": "Altar of Cleansing", "record": "Name Only"}}
        collection_names(items, {current})
        self.assertNotIn("s", items[old])
        collection_names(items, set())
        self.assertEqual(items[old], items[current])
        self.assertNotIn("s", items["other:church_altar"])
