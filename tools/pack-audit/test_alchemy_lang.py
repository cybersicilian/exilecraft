import json
import tempfile
import unittest
from pathlib import Path

from alchemy_lang import missing, scan


class AlchemyLangTests(unittest.TestCase):
    def test_an_effect_needs_name_and_description_and_an_ingredient_its_name(self):
        lang = {"m.alchemy.effect.a": "A", "m.alchemy.effect.a.desc": "Does a", "m.alchemy.effect.b": "B"}
        self.assertEqual(missing(["a", "b"], ["salt"], lang, "m"), ["m.alchemy.effect.b.desc", "m.alchemy.ingredient.salt"])

    def test_scan_reads_the_mod_rosters_against_its_lang(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            res = root / "mods/x/src/main/resources"
            (res / "data/m/exile/alchemy_effects").mkdir(parents=True)
            (res / "data/m/exile/alchemy_ingredients").mkdir(parents=True)
            (res / "assets/m/lang").mkdir(parents=True)
            (res / "data/m/exile/alchemy_effects/roster.json").write_text(json.dumps({"effects": {"a": {}}}))
            (res / "data/m/exile/alchemy_ingredients/roster.json").write_text(json.dumps({"ingredients": {"salt": {}}}))
            (res / "assets/m/lang/en_us.json").write_text(json.dumps({"m.alchemy.effect.a": "A", "m.alchemy.ingredient.salt": "Salt"}))
            self.assertEqual(scan(root), ["mods/x/src/main/resources/assets/m/lang/en_us.json: no m.alchemy.effect.a.desc"])

    def test_the_pack_has_every_name(self):
        self.assertEqual(scan(), [])


if __name__ == "__main__":
    unittest.main()
