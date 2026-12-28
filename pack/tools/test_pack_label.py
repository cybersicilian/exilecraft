"""Offline checks for the version line shared by the client loading and title screens."""
import hashlib
import json
from pathlib import Path
import re
import runpy
from tempfile import TemporaryDirectory
import tomllib
import unittest
from zipfile import ZipFile

PACK = Path(__file__).resolve().parents[1]
STAGE = runpy.run_path(str(PACK.parent / "launcher/delivery/pack_version.py"))["stage_label"]
LABEL = "config/exile_core/pack_version.txt"


class PackLabelTest(unittest.TestCase):
    def test_archive_and_checkout_follow_their_own_versions(self):
        with TemporaryDirectory() as temp:
            game = Path(temp)
            manifest = game / "pack.toml"
            manifest.write_text('version = "1.2.3"\n')
            STAGE(manifest, game)
            self.assertEqual((game / LABEL).read_text(), "Exilecraft 1.2.3")
            archive = game / "nightly.mrpack"
            with ZipFile(archive, "w") as pack:
                pack.writestr("modrinth.index.json", json.dumps({"versionId": "1.2.4-alpha.20261227.5-ram8.1"}))
            STAGE(archive, game)
            self.assertEqual((game / LABEL).read_text(), "Exilecraft 1.2.4-alpha.20261227.5-ram8.1")
            manifest.write_text('version = "1.2.3%n%spoof"\n')
            with self.assertRaises(ValueError):
                STAGE(manifest, game)

    def test_shipped_layouts_have_one_version_owner_per_screen(self):
        hashes = {entry["file"]: entry["hash"] for entry in tomllib.loads((PACK / "index.toml").read_text())["files"]}
        for screen in ("title_screen", "loading_overlay"):
            name = f"config/fancymenu/customization/exilecraft_{screen}.txt"
            path = PACK / name
            self.assertEqual(hashlib.sha256(path.read_bytes()).hexdigest(), hashes[name])
            if screen == "title_screen":
                # Core renders the staged label together with FancyMenu's live branding.
                self.assertNotIn(LABEL, path.read_text())
                core = PACK.parent / "mods/exile-core/src/main"
                mixins = json.loads((core / "resources/exile_core.mixins.json").read_text())
                self.assertEqual(mixins["client"].count("ui.TitleBrandingMixin"), 1)
                continue
            blocks = [dict(line.strip().split(" = ", 1) for line in block.splitlines())
                      for block in re.findall(r"^element \{\n(.*?)^\}", path.read_text(), re.M | re.S)]
            label, = (b for b in blocks if b.get("source") == "[source:local]/" + LABEL)
            self.assertEqual((label["element_type"], label["source_mode"]), ("text_v2", "resource"))
            self.assertEqual((label["anchor_point"], label["interactable"]), ("bottom-left", "false"))
            top = int(label["y"])
            self.assertLessEqual(top + 9, 0)
            tip, = (b for b in blocks if b["instance_identifier"] == "exilecraft-loading-lore")
            self.assertGreaterEqual(top, int(tip["y"]) + 9)
