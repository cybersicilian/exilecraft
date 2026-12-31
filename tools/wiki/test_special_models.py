"""The inventory picture must follow the object's model, layers and tint."""
import unittest
from unittest.mock import patch

import build
import icons
import models
import special_models as art


def solid(color):
    return icons.encode((64, 64, bytearray(color) * (64 * 64)))


class DisplayTests(unittest.TestCase):
    def test_entity_boxes_use_inventory_skin_before_debris(self):
        with patch.object(build, "W", build.Wiki()) as world:
            skin = solid((220, 10, 15, 255))
            world.tex["minecraft:block/oak_planks"] = solid((52, 225, 38, 255))
            for name, key in (("chest", "chest/normal"), ("ender_chest", "chest/ender"),
                              ("red_bed", "bed/red"), ("blue_shulker_box", "shulker/shulker_blue")):
                rid = f"minecraft:{name}"
                texture = "minecraft:entity/" + key
                world.models["minecraft:item/" + name] = {"textures": {"particle": "minecraft:block/oak_planks"}}
                self.assertIsNone(art.model(rid, {}, {}))
                world.tex[texture] = skin
                spec = build.inventory_sprite(rid)
                self.assertEqual(spec, {"q": "display:" + rid})
                quads = world.quads[spec["q"]]
                self.assertTrue(quads and all(q[0] == texture and len(q) == 15 for q in quads))
                _, _, rgba = icons.decode(icons.render(spec, world.tex, world.quads))
                self.assertGreater(max(rgba[0::4]), 150)
                self.assertLess(max(rgba[1::4]), 20)
        self.assertIsNone(art.model("other:red_bed", {"minecraft:entity/bed/red": skin}, {}))

    def test_banner_dyes_keep_separate_atlases(self):
        blank = solid((255, 255, 255, 255))
        tex = {"minecraft:entity/banner_base": blank, "minecraft:entity/banner/base": blank}
        quads = {}
        for color, channel in (("red", 0), ("blue", 2)):
            spec = art.model("minecraft:" + color + "_banner", tex, quads)
            _, _, rgba = icons.decode(icons.render(spec, tex, quads))
            self.assertGreater(max(rgba[channel::4]), max(rgba[(2 - channel)::4]))
        self.assertEqual(blank, tex["minecraft:entity/banner/base"])

    def test_depth_preserves_near_faces_and_sees_through_empty_regions(self):
        tex = {key: (1, 1, bytearray(pixel)) for key, pixel in
               (("near", [255, 0, 0, 255]), ("far", [0, 0, 255, 255]), ("air", [0, 255, 0, 0]))}
        def quad(name, depth):
            return [name, 0, 0, 1, 1, 0, 0, 64, 0, 0, 64, 0, *depth]
        # The first surface intersects the second at the centre.
        faces = [quad("air", [3, 3, 3]), quad("near", [1, -1, 1]), quad("far", [0, 0, 0])]
        for order in (faces, faces[::-1]):
            _, _, px = icons.model(order, tex)
            self.assertEqual(px[64:68], tex["near"][2])
            self.assertEqual(px[448:452], tex["far"][2])

    def test_existing_json_models_remain_compatible(self):
        boxes = [{"from": [0, 0, 0], "to": [16, 16, 16],
                  "faces": {f: {"texture": "rock"} for f in models.NORMAL}}]
        original = models.java_quads(boxes, str)
        self.assertTrue(original and all(len(row) == 12 for row in original))
        self.assertEqual(original, [row[:12] for row in models.java_quads(boxes, str, depth=True)])

    def test_registered_tints_preserve_the_vessel(self):
        elements = [{"name": "sulfur", "color": "b5a510", "matter_state": "solid"}]
        compounds = {"salt": {"name": "salt", "color": "bbccdd"}}
        layers = [f"chemlib:item/element_solid_layer_{i}" for i in (0, 1)]
        tex = {key: b"present" for key in layers + ["chemlib:item/dust"]}
        self.assertEqual(art.chemical("sulfur", None, tex, elements, compounds),
                         {"l": layers, "tints": [0xb5a510 | 0x444444]})
        self.assertEqual(art.chemical("sulfur_dust", None, tex, elements, compounds),
                         {"i": "chemlib:item/dust", "tint": 0xb5a510 | 0x444444})
        self.assertEqual(art.chemical("salt", {"l": layers}, tex, elements, compounds)["tints"], [0xbbccdd])
        self.assertIsNone(art.chemical("strange_dust", None, tex, elements, compounds))

    def test_connected_glass_and_powder_use_registered_colours(self):
        sample = {"loader": "mantle:connected", "colors": [{"color": "9a3783a2"}]}
        self.assertEqual(art.mantle_color(sample), 0x3783a2)
        self.assertIsNone(art.mantle_color({**sample, "loader": "other:connected"}))
        with patch.object(build, "W", build.Wiki()) as world:
            key = "exile_tinkers:item/gem_powder"
            world.tex[key] = solid((255, 255, 255, 255))
            world.models["exile_tinkers:item/blue_gem_powder"] = {"textures": {"layer0": key}}
            self.assertEqual(build.inventory_sprite("exile_tinkers:blue_gem_powder"),
                             {"i": key, "tint": 0x3C44AA})
