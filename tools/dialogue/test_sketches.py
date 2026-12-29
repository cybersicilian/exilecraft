"""Keep the Diary's sketches aligned with packaged sprites and the actual game vocabulary."""
import json
from pathlib import Path
import re
import sys
import unittest

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/gui"))
import diary_sketches as drawings
from PIL import Image

CORE = ROOT / "mods/exile-core/src/main"
JAVA = (CORE / "java/com/cybersicilian/exile_core/ledger/client/DiarySketch.java").read_text()


def lang(mod, namespace):
    return json.loads((ROOT / f"mods/exile-{mod}/src/main/resources/assets/{namespace}/lang/en_us.json").read_text())


class Sketches(unittest.TestCase):
    def test_packaged_pixels(self):
        expected = {f.__name__ for f in drawings.SCENES}
        self.assertEqual({p.stem for p in drawings.DEST.glob("*.png")}, expected)
        for scene in drawings.SCENES:
            with self.subTest(scene=scene.__name__):
                self.assertIn("-> " + scene.__name__.upper() + ";", JAVA)
                with Image.open(drawings.DEST / (scene.__name__ + ".png")) as saved:
                    self.assertEqual((192, 60), saved.size)
                    self.assertEqual(drawings.render(scene).tobytes(), saved.convert("RGBA").tobytes())

    def test_published_keys(self):
        favours = lang("legends", "exile_favours")
        mapped = set(re.findall(r'"(exile_legends\.favours\.[^"]+)"', JAVA))
        self.assertFalse(mapped - favours.keys())
        self.assertEqual({k for k in favours if k.endswith(".title")}, {k for k in mapped if k.endswith(".title")})
        species = json.loads((CORE / "resources/data/exile_core/exile/characters/species.json").read_text())
        for culture in {s["culture"] for s in species["species"]}:
            self.assertIn(f"exile_legends.favours.chat.{culture}.supper.line", mapped)
        trades = lang("commons", "exile_commons")
        for key in trades:
            if re.fullmatch(r"exile_commons\.trade\.[a-z_]+", key):
                self.assertIn('"' + key.split(".")[-1] + '"', JAVA)


if __name__ == "__main__":
    unittest.main()
