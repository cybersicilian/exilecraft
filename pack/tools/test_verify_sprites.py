"""Release regression tests with nested JARs, including a client-only override."""
import io
import json
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from verify_sprites import (NIGHTLY_7, NIGHTLY_9, RENDERERS, ROOT, advancement_resources,
                            heirloom_count, required, tool_resources, verify)


def jar_bytes(resources):
    data = io.BytesIO()
    with ZipFile(data, "w") as jar:
        for name, blob in resources.items():
            jar.writestr(name, blob)
    return data.getvalue()


class SpriteReleaseTest(unittest.TestCase):
    def check_pack(self, files):
        with tempfile.TemporaryDirectory() as tmp, ZipFile(io.BytesIO(jar_bytes(files))) as pack:
            source = Path(tmp) / "part.png"
            source.write_bytes(b"current")
            return verify(pack, {"test.jar": {"part.png": source}})

    def test_all_heirloom_layers_including_commissions(self):
        assets = required(ROOT)["exile_legends.jar"]
        prefix = "assets/exile_legends/textures/artifact/"
        layers = {name for name in assets if name.startswith(prefix)}
        self.assertGreaterEqual(len(layers), 543)
        self.assertIn(prefix + "blade/head/obsidian.png", layers)
        source = ROOT / "mods/exile-legends/src/main/resources"
        self.assertEqual(layers, {p.relative_to(source).as_posix() for p in (source / prefix).rglob("*.png")})

    def test_nightly_7_inventory_cannot_shrink_or_swap_a_layer(self):
        assets = required(ROOT)["exile_legends.jar"]
        self.assertEqual(heirloom_count(NIGHTLY_7, assets), 543)
        prefix = "assets/exile_legends/textures/artifact/blade/head/"
        removed = assets.pop(prefix + "obsidian.png")
        with self.assertRaisesRegex(ValueError, "543 reviewed"):
            heirloom_count(NIGHTLY_7, assets)
        assets[prefix + "unreviewed.png"] = removed
        with self.assertRaisesRegex(ValueError, "543 reviewed"):
            heirloom_count(NIGHTLY_7, assets)

    def test_nightly_9_named_layers_and_stale_client_jar(self):
        expected = tool_resources(ROOT, NIGHTLY_9)
        assets = expected["exile_tinkers.jar"]
        models = [json.loads(path.read_bytes()) for name, path in assets.items() if name.endswith(".json")]
        self.assertEqual((len(models), sum(len(m["parts"]) for m in models), len(assets)), (102, 262, 145))
        fixed = {key: path.read_bytes() for key, path in assets.items()}
        for renderer in RENDERERS["exile_tinkers.jar"]:
            fixed[f"com/cybersicilian/{renderer}.class"] = b"fixture"
        name = "mods/exile_tinkers.jar"
        files = {"overrides/" + name: jar_bytes(fixed)}
        with ZipFile(io.BytesIO(jar_bytes(files))) as pack:
            self.assertEqual(verify(pack, expected), 145)
        wand = "assets/exile_tinkers/models/item/wand.json"
        old = json.loads(fixed[wand])
        old["parent"] = "minecraft:item/handheld"
        files["client-overrides/" + name] = jar_bytes(fixed | {wand: json.dumps(old).encode()})
        with ZipFile(io.BytesIO(jar_bytes(files))) as pack:
            with self.assertRaisesRegex(ValueError, "client-overrides.*wand.json"):
                verify(pack, expected)

    def test_nightly_9_requires_the_reviewed_inventory(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaisesRegex(ValueError, "102 tool models"):
                tool_resources(Path(tmp), NIGHTLY_9)

    def test_native_gear_textures(self):
        assets = required(ROOT)["exile_tinkers.jar"]
        prefix = "assets/exile_tinkers/textures/item/artefact/"
        self.assertGreaterEqual(sum(name.startswith(prefix) for name in assets), 132)

    def test_override_cannot_drop_the_inlay_renderer(self):
        name = "mods/exile_tinkers.jar"
        shared = jar_bytes({"com/cybersicilian/exile_tinkers/forge/client/HeirloomInlay.class": b"current"})
        files = {"overrides/" + name: shared, "client-overrides/" + name: jar_bytes({})}
        with ZipFile(io.BytesIO(jar_bytes(files))) as pack:
            with self.assertRaisesRegex(ValueError, "HeirloomInlay.*client-overrides"):
                verify(pack, {"exile_tinkers.jar": {}})

    def test_advancements_include_roots_and_steps_in_each_shared_mod(self):
        trees = advancement_resources(ROOT)
        for ns, tab in (("exile_core", "landfall"), ("exile_commons", "commons"), ("exile_frontier", "warden")):
            resources = trees[f"{ns}.jar"]
            self.assertIn(f"data/{ns}/advancement/{tab}/root.json", resources)
            self.assertGreater(len(resources), 1)
        path = "data/exile_core/advancement/landfall/route_food.json"
        self.assertTrue(trees["exile_core.jar"][path].is_file())

    def test_stale_server_tree_cannot_hide_behind_a_current_client(self):
        path = "data/exile_commons/advancement/commons/root.json"
        trees = advancement_resources(ROOT)
        source = trees["exile_commons.jar"][path]
        expected = {"exile_commons.jar": {path: source}}
        files = {"overrides/mods/exile_commons.jar": jar_bytes({path: source.read_bytes()}),
                 "server-overrides/mods/exile_commons.jar": jar_bytes({path: b"old"})}
        with ZipFile(io.BytesIO(jar_bytes(files))) as pack:
            self.assertEqual(verify(pack, expected), 1)
            with self.assertRaisesRegex(ValueError, "server-overrides.*commons/root.json"):
                verify(pack, expected, side="server")

    def test_shared_jar(self):
        self.assertEqual(1, self.check_pack({"overrides/mods/test.jar": jar_bytes({"part.png": b"current"})}))

    def test_stale_client_override_wins(self):
        with self.assertRaisesRegex(ValueError, "client-overrides.*part.png"):
            self.check_pack({"overrides/mods/test.jar": jar_bytes({"part.png": b"current"}),
                             "client-overrides/mods/test.jar": jar_bytes({"part.png": b"old"})})

    def test_missing_layer(self):
        with self.assertRaisesRegex(ValueError, "part.png"):
            self.check_pack({"overrides/mods/test.jar": jar_bytes({})})

    def test_server_only_is_not_enough(self):
        with self.assertRaisesRegex(ValueError, "Missing client mod"):
            self.check_pack({"server-overrides/mods/test.jar": jar_bytes({"part.png": b"current"})})


if __name__ == "__main__":
    unittest.main()
