"""Check the saved-card order against the item property, visible layers and English help.

Run from the repository root with `python3 tools/art/test_logic_card_faces.py`.
"""
import json
import re
import unittest
from functools import lru_cache
from itertools import product
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
RULES = ROOT / "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/spellcraft"
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"


def constants(file, enum):
    source = (RULES / file).read_text().split(f"enum {enum} {{", 1)[1].split(";", 1)[0]
    code = re.sub(r"/\*.*?\*/|//[^\n]*", "", source, flags=re.S)
    return [name.lower() for name in re.findall(r"\b([A-Z][A-Z_]+)\s*\(", code)]


@lru_cache(None)
def pixels(texture):
    path = ASSETS / "textures" / (texture.removeprefix("exile_core:") + ".png")
    with Image.open(path) as img:
        if img.size != (16, 16):
            raise AssertionError(f"{path.name} does not fit the card")
        rgba = img.convert("RGBA")
        return tuple(rgba.getpixel((x, y)) for y in range(16) for x in range(16))


class LogicFaces(unittest.TestCase):
    def test_every_setting_has_a_distinct_face_and_help(self):
        kinds = constants("LogicCard.java", "Kind")
        checks = constants("Check.java", "Check")
        self.assertEqual((len(kinds), len(checks)), (4, 24))
        lang = json.loads((ASSETS / "lang/en_us.json").read_text())
        base = ASSETS / "models/item/logic_card.json"
        overrides = json.loads(base.read_text())["overrides"]
        self.assertEqual(len(overrides), len(kinds) * len(checks) * 2)
        seen = {}
        for index, (kind, check, inverted) in enumerate(product(kinds, checks, (False, True))):
            with self.subTest(kind=kind, check=check, inverted=inverted):
                key = f"spellcraft.exile_core.check.{check}"
                self.assertTrue(lang[key])
                self.assertTrue(lang[key + (".inverted" if inverted else ".desc")])
                self.assertIn("%s", lang[f"item.exile_core.logic_card.{kind}"])
                face = f"{kind}_{check}" + ("_not" if inverted else "")
                self.assertEqual(overrides[index], {
                    "predicate": {"exile_core:logic": index}, "model": f"exile_core:item/logic_card/{face}"})
                model = json.loads((base.with_suffix("") / f"{face}.json").read_text())
                layers = ["exile_core:item/logic_card", f"exile_core:item/logic_card/kind_{kind}",
                          f"exile_core:item/logic_card/check_{check}"]
                if inverted:
                    layers.append("exile_core:item/logic_card/not")
                self.assertEqual(model["textures"], {f"layer{i}": layer for i, layer in enumerate(layers)})
                # Two different source files can look identical after the ribbon and strike cover part of a sigil.
                visible = tuple(next((p for p in stack if p[3]), None)
                                for stack in zip(*(pixels(layer) for layer in reversed(layers))))
                self.assertIsNone(seen.get(visible), f"{face} looks like {seen.get(visible)}")
                seen[visible] = face


if __name__ == "__main__":
    unittest.main()
