"""End-to-end primitives for registered art, counted inputs and conditional data."""
import struct
import unittest
import zlib
from unittest.mock import patch

import brew_art
import build
import icons
import inventory_art
import jardata


def png(*colors):
    return icons.encode((len(colors), 1, bytearray(value for color in colors for value in color)))


class IconTests(unittest.TestCase):
    def test_public_symbols_use_no_private_art(self):
        import pack_figures as art
        tex, labels = {}, {}
        figures = art.public_symbols(tex, labels, lambda key: {"i": key})
        self.assertEqual(set(figures), set(labels))
        self.assertIn("ingredient", labels["terramity:soul_lamp"])
        self.assertEqual(figures["terramity:accursed_lamp"], {"i": "minecraft:redstone_torch"})
        self.assertTrue(all(t.startswith("wiki:figure/") for t in tex))
        self.assertEqual(len(set(tex.values())), len(tex))
        for name, figure in figures.items():
            if "ingredient" in labels[name]:
                continue
            with self.subTest(id=name):
                raw = icons.render(figure, tex, {})
                self.assertIsNotNone(raw)
                self.assertGreater(len(set(icons.decode(raw)[2])), 4)

    def test_entity_art_uses_only_matching_egg_models(self):
        palette = build.EGG_ART
        for rid, row in palette.items():
            self.assertEqual(len(row["colors"]), 2, rid)
            for color in row["colors"]:
                self.assertRegex(color, r"^#[0-9a-f]{6}$", rid)
        base, spots = "minecraft:item/spawn_egg", "minecraft:item/spawn_egg_overlay"
        textures = {base: b"", spots: b""}
        rid = "aether:slider"
        models = {"aether:item/slider_spawn_egg": {"parent": "minecraft:item/template_spawn_egg"}}
        egg = inventory_art.spawn_egg
        self.assertIsNone(egg(rid, textures, {}, palette))
        self.assertIsNone(egg("wrong:slider", textures, models, palette))
        self.assertIsNone(egg(rid, {base: b""}, models, palette))
        self.assertEqual(egg(rid, textures, models, palette), {
            "l": [base, spots], "tints": [int(c[1:], 16) for c in palette[rid]["colors"]]})
        image = "aether:item/spawn_egg/slider"
        textures[image] = b""
        self.assertEqual(egg(rid, textures, models, palette), {"i": image})

    def test_emissive_mask_keeps_the_skin_and_rectangular_uvs(self):
        skin = (18, 24, 36, 255)
        coat = (116, 52, 39, 255)
        white = (255, 255, 255, 255)
        black = (0, 0, 0, 255)
        empty = (0, 0, 0, 0)
        textures = {"base": png(skin, skin, empty), "coat": png(empty, coat, empty),
                    "eye": png(black, black, white)}
        plain = inventory_art.skin_overlay("base", "coat", textures)
        lit = inventory_art.skin_overlay("base", "coat", textures, eye_mask="eye")
        self.assertNotEqual(plain, lit)
        self.assertEqual(icons.decode(textures[lit]), (3, 1, bytearray(skin + coat + white)))
        self.assertEqual(icons.decode(textures[plain])[2], bytearray(skin + coat + empty))
        self.assertEqual(textures["eye"], png(black, black, white))

    def test_model_uvs_use_skin_height_but_item_uvs_use_one_frame(self):
        import sitegen
        top, bottom = (240, 0, 0, 255), (0, 180, 0, 255)
        tex = {"t": icons.encode((1, 2, bytearray(top + bottom)))}
        quad = ["t", 0, .5, 1, 1, 0, 0, 64, 0, 0, 64, 0]
        for key, expected in (("geo:creature", bottom), ("block", top)):
            spec, faces = {"q": key}, {key: [quad]}
            w, h, pixels = icons.decode(icons.render(spec, tex, faces))
            center = (h // 2 * w + w // 2) * 4
            self.assertEqual(tuple(pixels[center:center + 4]), expected)
            with patch.object(icons, "uses_atlas", return_value=False):
                old = sitegen.icon_name(spec, tex, faces)
            self.assertEqual(old == sitegen.icon_name(spec, tex, faces), key == "block")

    def test_legacy_extension_inherits_body_and_adds_to_shared_joints(self):
        from models import bedrock_geometry
        parent = {"name": "nose", "pivot": [0, 25, 0], "cubes": [{"uv": [24, 0]}]}
        source = {"geometry.parent": [{"name": "body"}, parent]}
        ext = {"geometry.child:geometry.parent": {"textureheight": 128, "bones": [
            {"name": "nose", "cubes": [{"uv": [0, 0]}]}, {"name": "hat"}]}}
        result = bedrock_geometry(ext, "child", source)["minecraft:geometry"][0]
        self.assertEqual(result["description"]["texture_height"], 128)
        self.assertEqual([b["name"] for b in result["bones"]], ["body", "nose", "hat"])
        self.assertEqual(result["bones"][1]["pivot"], parent["pivot"])
        self.assertEqual(len(result["bones"][1]["cubes"]), 2)
        self.assertEqual(len(parent["cubes"]), 1)

    def test_native_entity_models_and_child_offsets(self):
        from wildlife_models import local_models
        from model_boxes import layer
        from models import geo_quads
        shapes = {(ns, name): model for ns, name, model in local_models()}
        self.assertGreaterEqual(len(shapes), 58)
        for name, boxes in (("meatboy", 16), ("rhev_boul", 12)):
            rig = shapes["exile_legends", name]["minecraft:geometry"][0]
            self.assertEqual(sum(len(bone["cubes"]) for bone in rig["bones"]), boxes)
        for key, model in shapes.items():
            self.assertTrue(geo_quads(model, "test:skin"), key)
        whale = shapes["exile_wilderness", "narwhal"]["minecraft:geometry"][0]
        bones = whale["bones"]
        self.assertEqual(bones[1]["parent"], bones[0]["name"])
        self.assertEqual(bones[2]["pivot"], [0, 9, 15])
        self.assertIn(("exile_scp", "gem_crab"), shapes)
        with self.assertRaises(ValueError):
            layer('root.addOrReplaceChild("head", unknown.addBox(), PartPose.ZERO);', 32, 32)

    def test_rig_keeps_the_back_of_large_models(self):
        import models
        cubes = [{"origin": [n, 0, 0], "size": [1, 1, 1], "uv": [0, 0]} for n in range(82)]
        rig = {"minecraft:geometry": [{"bones": [{"name": "body", "cubes": cubes}]}]}
        self.assertGreater(len(models.geo_quads(rig, "test:skin")), models.MAX_QUADS)

    def test_retired_compatibility_inputs_are_not_material_aliases(self):
        old = "apotheosis:epic_material"
        with patch.object(build, "registered", return_value=False):
            self.assertTrue(build.legacy_material([{"o": [old]}]))
            self.assertFalse(build.legacy_material([{"o": [old, "apotheosis:arcane_sands"]}]))
            self.assertFalse(build.legacy_material([{"o": [old], "tag": "test:materials"}]))
            self.assertFalse(build.legacy_material([{"o": ["test:epic_material"]}]))
        with patch.object(build, "registered", return_value=True):
            self.assertFalse(build.legacy_material([{"o": [old]}]))

    def test_interlaced_inventory(self):
        # Known 3 × 3 fixture, pass order 1, 4, 5, 6, 7. Small passes with
        # empty extents have no filter bytes. The last pass has three pixels.
        def chunk(name, data):
            return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name+data))

        rows = ((1,), (3,), (7, 9), (2,), (8,), (4, 5, 6))
        raw = b"".join(bytes([0, *row]) for row in rows)
        src = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 3, 3, 8, 0, 0, 0, 1))
               + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))
        w, h, rgba = icons.decode(src)
        self.assertEqual((w, h), (3, 3))
        self.assertEqual(list(rgba[::4]), list(range(1, 10)))
        self.assertEqual(list(rgba[3::4]), [255] * 9)

    def test_renderer_invalidates_old_negative_cache_selectively(self):
        import hashlib
        import json
        from sitegen import icon_name

        def legacy(spec, raw):
            h = hashlib.sha1(json.dumps(spec, sort_keys=True).encode())
            h.update(b"tex\0" + hashlib.sha1(raw).digest())
            return h.hexdigest()[:16] + ".png"

        square = png((1, 2, 3, 255))
        wide = png((1, 2, 3, 255), (4, 5, 6, 255))
        interlaced = square[:28] + b"\x01" + square[29:]
        spec = {"l": ["tex"]}
        self.assertEqual(legacy(spec, square), icon_name(spec, {"tex": square}, {}))
        for src in wide, interlaced:
            self.assertNotEqual(legacy(spec, src), icon_name(spec, {"tex": src}, {}))

    def test_brew_tiers_do_not_tint_the_vessel(self):
        self.assertEqual(brew_art.liquid("life_flask_1"), 0x8763cd)
        self.assertEqual(brew_art.liquid("life_flask_2"), 0xa73fa4)
        self.assertEqual(brew_art.liquid("mana_flask_1"), 0xb8913e)
        white, clear, glass = (255, 255, 255, 255), (0, 0, 0, 0), (17, 123, 91, 255)
        source = {"ex:liquid": png(white, white), "ex:vessel": png(clear, glass)}
        spec = {"l": list(source)}
        original = dict(source)
        first = brew_art.bottle("life_flask_1", spec, source)
        second = brew_art.bottle("life_flask_2", spec, source)
        self.assertNotEqual(first, second)
        self.assertEqual(first, brew_art.bottle("life_flask_1", spec, source))
        self.assertEqual(icons.decode(source[first["i"]])[2][:8], bytes([135, 99, 205, 255, *glass]))
        self.assertEqual(icons.decode(source[second["i"]])[2][:8], bytes([167, 63, 164, 255, *glass]))
        self.assertEqual(original, {k: source[k] for k in original})
        self.assertIsNone(brew_art.bottle("no_art", spec, {}))

    def test_bucket_respects_stencil_and_still_tint(self):
        white, empty = (255, 255, 255, 255), (0, 0, 0, 0)
        textures = {"minecraft:item/bucket": png(white, white),
                    "neoforge:item/mask/bucket_fluid": png(empty, white), "ex:still": png(white)}
        still = {"still": "ex:still", "color": "#ff8000ad"}
        spec = inventory_art.bucket({"parent": "neoforge:item/bucket"}, still, textures)
        self.assertEqual(icons.decode(icons.render(spec, textures, {}))[2][:8], bytes([*white, 128, 0, 173, 255]))
        self.assertIsNone(inventory_art.still({"still": "nonexistent"}, textures))

    def test_animal_lead_is_not_a_form_of_lead_metal(self):
        with patch.object(build, "W", build.Wiki()) as world, patch.object(build, "sprite_for", return_value=None):
            tether = world.item_page("minecraft:lead")
            world.item_page("test:lead_ingot")
            world.item_page("test:lead_plate")
            self.assertEqual(build.cluster_materials(), 1)
            metal = world.pages[world.by_id["test:lead_ingot"]]
            self.assertEqual(world.by_id["minecraft:lead"], tether["key"])
            self.assertEqual({v[0] for v in metal["var"]}, {"test:lead_ingot", "test:lead_plate"})
            build.assign_slugs()
            self.assertEqual((metal["slug"], tether["slug"]), ("lead", "lead-item"))
            link = build.resolve_tokens(dict(metal["ib"])["Animal Tether"])
            self.assertIn('id="variant-minecraft:lead"', link)
            self.assertIn("href='#lead-item'", link)
            self.assertIn("href='#lead'", build.resolve_tokens(dict(tether["ib"])["Metal"]))

    def test_liquid_and_same_named_tag_are_distinct(self):
        with patch.object(build, "W", build.Wiki()) as world:
            world.tags["fluid:minecraft:water"] = {"minecraft:water", "example:chocolate"}
            world.tags["fluid:example:chocolate"] = {"minecraft:water"}
            for name in ("minecraft:water", "example:chocolate"):
                world.tex[name.replace(":", ":item/") + "_bucket"] = png((5, 60, 230, 255))
            self.assertEqual(build.fluid_sprite("minecraft:water"), {"i": "minecraft:item/water_bucket"})
            self.assertEqual(build.fluid_sprite("example:chocolate"), {"i": "example:item/chocolate_bucket"})
            self.assertEqual(build.fluid_sprite("fluid:example:chocolate"), {"i": "minecraft:item/water_bucket"})

    def test_a_thrown_item_can_use_its_own_inventory_model(self):
        key = "farmersdelight:rotten_tomato"
        sprite = "farmersdelight:item/rotten_tomato"
        with patch.object(build, "W", build.Wiki()):
            build.W.models[sprite] = {"textures": {"layer0": sprite}}
            build.W.tex[sprite] = png((240, 120, 40, 255))
            self.assertEqual(build.look_sprite(key), {"i": sprite})
            self.assertEqual(build.sprite_for(key), {"i": sprite})
            self.assertFalse(build.W.drawing)

    def test_counted_tag_and_item(self):
        with patch.object(build, "tag_members", return_value=["minecraft:glass_pane"]):
            self.assertEqual(build.slot_from("8 #c:glass_panes"),
                             {"tag": "c:glass_panes", "o": ["minecraft:glass_pane"], "n": 8})
        self.assertEqual(build.slot_from("4 minecraft:redstone"), {"o": ["minecraft:redstone"], "n": 4})

    def test_in_tree_mod_ids_and_separate_tide_resources(self):
        from pathlib import Path
        from tempfile import TemporaryDirectory
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "settings.gradle").write_text("mod('own-mod')\nmod('exile-lens')\n", encoding="utf-8")
            for name in ("own-mod", "exile-lens", "old-mod"):
                folder = root / "mods" / name
                folder.mkdir(parents=True)
                (folder / "gradle.properties").write_text("mod_id=" + name.replace("-", ""), encoding="utf-8")
            tide = root / "mods/tide"
            for suffix in ("1.21.1/resources", "1.21.1/neoforge-resources", "1.20.1/resources"):
                (tide / ("src/generated-" + suffix) / "data").mkdir(parents=True)
            (tide / "build.gradle.kts").touch()
            self.assertEqual(jardata.local_providers(root), {"ownmod", "tide"})
            self.assertEqual(build.resource_roots(tide), [tide / "src/generated-1.21.1/resources",
                                                         tide / "src/generated-1.21.1/neoforge-resources"])
        item = {"id": "ownmod:game_piece", "m": "ownmod", "k": "item", "t": "Game Piece", "ledger": True}
        with patch.object(build, "W", build.Wiki()), patch.object(build, "registered", return_value=True):
            build.W.local_mods.add("ownmod")
            build.W.jar_ns.add("other")
            build.W.pages[item["id"]] = item
            build.drop_removed()
            self.assertIn(item["id"], build.W.pages)

    def test_optional_mod_is_not_its_own_provider(self):
        text = """[[mods]]
modId = 'soils'
displayName = "Soils"
[[dependencies.soils]]
modId = "absent"
[[mods]]
modId = "second"
"""
        expected = {"soils": "Soils", "second": "second"}
        for raw in (text, text + "\ninvalid="):
            self.assertEqual(jardata.mods_toml(raw), expected)

        conditional = {"neoforge:conditions": [{"type": "neoforge:and", "values": [
            {"type": "neoforge:mod_loaded", "modid": "second"},
            {"type": "neoforge:item_exists", "item": "soils:loam"},
            {"type": "neoforge:not", "value": {"type": "neoforge:mod_loaded", "modid": "absent"}}]}]}
        self.assertTrue(jardata.conditions_pass(conditional, expected, {"soils:loam"}.__contains__))
        self.assertFalse(jardata.conditions_pass(conditional, expected, set().__contains__))
        self.assertFalse(jardata.conditions_pass(conditional, {*expected, "absent"}, {"soils:loam"}.__contains__))


class IngredientRegistries(unittest.TestCase):
    def test_pack_recipe_wins_over_old_copies_in_either_archive_order(self):
        import io
        import zipfile

        files = [
            ("recipe/part", '{"key":{"a":{"tag":"c:ingots/gold"}}}'),
            ("recipes/part", '{"key":{"a":{"tag":"forge:ingots/gold"}}}'),
            ("tags/item/metal", '{"values":["sample:bar"]}'),
            ("tags/items/metal", '{"values":["sample:removed"]}'),
        ]
        for entries in (files, files[::-1]):
            archive = io.BytesIO()
            with zipfile.ZipFile(archive, "w") as jar:
                for path, raw in entries:
                    jar.writestr("data/sample/" + path + ".json", raw)
            with patch.object(build, "W", build.Wiki()) as world:
                build.read_jar(archive)
                self.assertEqual(world.jar_tag_data, [("item:sample:metal", {"values": ["sample:bar"]})])
                self.assertEqual(world.jar_recipes, [("sample:part", {"key": {"a": {"tag": "c:ingots/gold"}}}, "sample")])

    def test_fluid_registry_is_selected_by_serializer(self):
        with patch.object(build, "W", build.Wiki()) as world:
            world.jar_mods["tconstruct"] = "Tinkers"
            world.tags["fluid:c:creosote"] = {"demo:oil", "demo:alternate"}
            world.tags["item:c:creosote"] = {"demo:bottle"}
            raw = {"tag": "c:creosote", "amount": 1000}
            self.assertEqual(build.slot_from(raw)["o"], ["demo:bottle"])
            fluid = build.slot_from({"type": "immersiveengineering:fluid_stack", **raw})
            self.assertEqual(fluid, {"n": 1000, "fl": "demo:alternate", "ft": "c:creosote",
                                     "fo": ["demo:alternate", "demo:oil"]})
            build.add_recipe("demo:alloy", {"type": "tconstruct:alloy", "inputs": [raw],
                                            "result": {"fluid": "demo:alloy", "amount": 90}}, "demo")
            self.assertEqual(world.recipes[0]["in"], [fluid])
            self.assertTrue(build.usable_recipe(world.recipes[0]))

    def test_unavailable_tags_and_alternatives(self):
        predicate = {"type": "mantle:tag_filled", "tag": "demo:ore"}
        row = {"neoforge:conditions": [predicate]}
        with patch.object(build, "W", build.Wiki()) as world:
            impossible = {"in": [build.slot_from("#demo:ore")]}
            self.assertTrue(build.usable_recipe(impossible))  # assets-only runs have no pack registry
            world.jar_mods["demo"] = "Demo"
            world.jar_ns.add("demo")
            self.assertFalse(build.usable_recipe(impossible))
            self.assertFalse(build.usable_recipe({"in": [build.slot_from({"fluid_tag": "demo:melt"})]}))
            self.assertTrue(build.usable_recipe({"in": [build.slot_from(["#demo:ore", "demo:rock"])]}))
            self.assertFalse(build.loads(row))
            self.assertTrue(build.loads({"neoforge:conditions": [{"type": "neoforge:not", "value": predicate}]}))
            world.tags["item:demo:ore"] = {"#demo:gold"}
            world.tags["item:demo:gold"] = {"demo:dust"}
            self.assertTrue(build.loads(row))

    def test_station_tables_from_multiple_namespaces(self):
        from pathlib import Path
        from tempfile import TemporaryDirectory

        with TemporaryDirectory() as tmp:
            roots = [Path(tmp, ns, "exile") for ns in ("exile_core", "outside")]
            for root in roots:
                path = root / "crucible_melting" / "metals.json"
                path.parent.mkdir(parents=True)
                path.write_text('{"entries":[{"input":"demo:ore","fluid":"demo:melt","amount":180}]}')
            with patch.object(build.RM, "EXILE", roots[0]):
                records = list(build.station_recipes([*roots, roots[0]]))
            self.assertEqual([row["id"] for row in records],
                             ["station:crucible/metals/demo:ore", "station:outside/crucible/metals/demo:ore"])
            self.assertTrue(all(row["out"] == [{"fl": "demo:melt", "n": 180}] for row in records))

    def test_assembly_unwraps_nested_intermediate_without_consuming_it(self):
        with patch.object(build, "W", build.Wiki()) as world:
            world.jar_mods["create"] = "Create"
            blank = {"item": {"id": "demo:incomplete"}}
            row = {"type": "create:sequenced_assembly", "ingredient": {"item": "demo:sheet"}, "loops": 5,
                   "transitional_item": blank, "results": [{"chance": 100.0, "item": {"id": "demo:mechanism"}}],
                   "sequence": [{"ingredients": [blank, {"item": "demo:gear"}, blank]}]}
            build.add_recipe("demo:assembly", row, "demo")
            result = world.recipes[0]
            self.assertEqual(result["in"], [{"o": ["demo:sheet"]}, {"o": ["demo:gear"], "n": 5}])
            self.assertEqual(result["out"][0]["o"], ["demo:mechanism"])

    def test_salting_routes_distinguish_plain_and_salted_materials(self):
        import recipe_chain
        raw = "minecraft:rotten_flesh"
        salted = {"type": "neoforge:components", "items": raw, "components": {"exile_core:salted": {}}}
        plain = {"type": "neoforge:difference", "base": {"item": raw}, "subtracted": salted}
        self.assertEqual(recipe_chain.keys(build.slot_from(plain)), [raw])
        rows = [{"in": [build.slot_from(salted)]}]
        dust = "chemlib:sodium_chloride_dust"
        def members(key):
            return [dust] if key == "c:dusts/salt" else []
        bill, = build.RM.salt_bills(rows, members, lambda k: k == dust)
        self.assertEqual(recipe_chain.keys(rows[0]["in"][0]), [raw + "|exile_core:salted"])
        self.assertEqual(recipe_chain.results(bill), recipe_chain.keys(rows[0]["in"][0]))
        self.assertEqual(bill["in"][0], {"o": [raw]})
        self.assertEqual(bill["in"][1], {"o": [dust, "exile_core:rock_salt"], "tag": "c:dusts/salt",
                                         "direct": ["exile_core:rock_salt"]})
        self.assertEqual(bill["bench"], "exile_core:crafting_stump")
