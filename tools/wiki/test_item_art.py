"""Exercise inventory art with the same reader and flat-icon renderer as recipe chains."""
import io
import json
import unittest
import zipfile
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import build
import icons
import sitegen


class ItemArtTests(unittest.TestCase):
    def setUp(self):
        self.world = build.Wiki()
        world = patch.object(build, "W", self.world)
        world.start()
        self.addCleanup(world.stop)

    def test_metal_chain_uses_pack_pixels(self):
        pack = build.ROOT / "mods/exile-core/src/main/resources/resourcepacks/mod_look/assets"
        items = {
            "minecraft": ("raw_iron", "iron_ingot", "iron_nugget", "raw_copper", "copper_ingot",
                          "raw_gold", "gold_ingot", "gold_nugget", "netherite_ingot"),
            "create": ("copper_nugget", "raw_zinc", "zinc_ingot", "zinc_nugget", "brass_ingot",
                       "brass_nugget", "andesite_alloy"),
        }
        build.read_art_packs()
        masks = {}
        for ns, names in items.items():
            for name in names:
                item = f"{ns}:{name}"
                texture = f"{ns}:item/{name}"
                path = pack / ns / "textures/item" / (name + ".png")
                with self.subTest(item=item):
                    self.assertEqual(self.world.tex[texture], path)
                    spec = build.sprite_for(item)
                    self.assertEqual(spec, {"i": texture})
                    raw = path.read_bytes()
                    w, h, pixels = icons.decode(icons.render(spec, {texture: raw}, {}))
                    self.assertEqual((w, h, pixels), icons.decode(raw))
                    self.assertEqual((w, h), (16, 16))
                    mask = bytes(pixels[3::4])
                    self.assertEqual(set(mask), {0, 255})
                    self.assertNotIn(mask, masks, f"{item} has the same silhouette as {masks.get(mask)}")
                    masks[mask] = item
                    colors = {bytes(pixels[i:i+3]) for i in range(0, len(pixels), 4) if pixels[i+3]}
                    self.assertTrue(4 <= len(colors) <= 16)
                    width = len({i % w for i, a in enumerate(mask) if a})
                    self.assertEqual(width, 12 if name.endswith("_nugget") else 16)
                    ink = {(i % w, i // w) for i, value in enumerate(mask) if value}
                    stack = [ink.pop()]
                    while stack:
                        x, y = stack.pop()
                        for xy in ((x-1, y), (x+1, y), (x, y-1), (x, y+1)):
                            if xy in ink:
                                ink.remove(xy)
                                stack.append(xy)
                    self.assertFalse(ink, "Detached pixels outside the silhouette")

    def test_pack_order_and_unrelated_art(self):
        with TemporaryDirectory() as folder:
            config = {"packs": [], "ids": ["test:*_ingot"]}
            for name in ("base", "top"):
                pack = Path(folder).resolve() / name
                config["packs"].append(str(pack))
                for kind, suffix in (("models", ".json"), ("textures", ".png")):
                    path = pack / "assets/test" / kind / "item"
                    path.mkdir(parents=True)
                    for stem in ("soft_ingot", "herb"):
                        (path / (stem + suffix)).write_text(json.dumps({"parent": name}))
            with patch.dict(build.CONF, art_packs=[], game_item_art=config):
                build.read_art_packs()
            self.assertEqual(self.world.models, {"test:item/soft_ingot": {"parent": "top"}})
            self.assertEqual(self.world.tex["test:item/soft_ingot"], pack / "assets/test/textures/item/soft_ingot.png")
            self.assertNotIn("test:item/herb", self.world.tex)

    def test_archive_keeps_missing_art_and_block_replacements(self):
        buf = io.BytesIO()
        with zipfile.ZipFile(buf, "w") as z:
            for name in ("item/test_ingot", "item/missing_ingot", "item/herb", "block/test_ingot"):
                z.writestr(f"assets/example/models/{name}.json", json.dumps({"parent": "old"}))
                z.writestr(f"assets/example/textures/{name}.png", b"archive")
        for name in ("item/test_ingot", "item/herb", "block/test_ingot"):
            self.world.models["example:" + name] = {"parent": "game"}
            self.world.tex["example:" + name] = b"game"
        build.read_jar(buf, override=True)
        self.assertEqual(self.world.models["example:item/test_ingot"]["parent"], "game")
        self.assertEqual(self.world.tex["example:item/test_ingot"], b"game")
        for key in ("example:item/missing_ingot", "example:item/herb", "example:block/test_ingot"):
            self.assertEqual(self.world.models[key]["parent"], "old")
            self.assertEqual(self.world.tex[key], b"archive")

    def test_element_tint_is_per_icon_without_changing_cached_layers(self):
        layer = "chemlib:item/ingot"
        self.world.elements = [{"name": "lead", "color": "34465a"}]
        self.world.models["chemlib:item/lead_ingot"] = {"parent": "chemlib:item/builtin_entity"}
        self.world.tex[layer] = icons.encode((1, 1, bytearray((255, 255, 255, 195))))
        spec = build.sprite_for("chemlib:lead_ingot")
        self.assertEqual(spec, {"i": layer, "tint": 0x74465e})
        self.assertEqual(sitegen._textures_of(dict(reversed(spec.items())), {}), [layer])
        self.assertEqual(build.sprite_texes(spec), [layer])
        cache = {}
        tinted = icons.render(spec, self.world.tex, {}, cache)
        self.assertEqual(icons.decode(tinted)[2], bytes((0x74, 0x46, 0x5e, 195)))
        self.assertEqual(icons.render({"i": layer}, self.world.tex, {}, cache), self.world.tex[layer])
        self.assertNotEqual(icons.key({"i": layer}), icons.key(spec))
        self.world.elements.clear()
        self.assertEqual(build.sprite_for("chemlib:lead_ingot"), {"i": layer})


if __name__ == "__main__":
    unittest.main()
