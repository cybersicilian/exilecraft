"""Check related English labels in Core's always-enabled resource pack."""
import json
from pathlib import Path
import unittest


ASSETS = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/resourcepacks/one_name/assets"
COLORS = ("black", "blue", "brown", "cyan", "gray", "green", "light_blue", "light_gray", "lime",
          "magenta", "orange", "pink", "purple", "red", "white", "yellow")


def names(mod):
    return json.loads((ASSETS / mod / "lang/en_us.json").read_text(encoding="utf-8"))


class MaterialNames(unittest.TestCase):
    def test_storage_names_reflect_the_container(self):
        core = names("exile_core")
        labels = set()
        for wood in ("meadow_pine", "spawn_rotten", "goety_rotten", "tconstruct_skyroot", "aether_skyroot"):
            for kind in ("barrel", "chest"):
                label = core[f"block.exile_core.{wood}_{kind}"]
                self.assertIn(kind.title(), label.split())
                self.assertNotIn("Crate", label)
                labels.add(label)
        self.assertEqual(len(labels), 10)
        self.assertNotIn(names("goety")["block.goety.rotten_chest"], labels)

    def test_pixie_dust_names_distinguish_the_sources(self):
        self.assertEqual(names("botania")["item.botania.pixie_dust"], "Resonant Pixie Dust")
        self.assertEqual(names("iceandfire")["item.iceandfire.pixie_dust"], "Village Pixie Dust")

    def test_sapling_pair(self):
        tinker = names("tconstruct")
        sapling = tinker["block.tconstruct.sky_slime_sapling"]
        self.assertEqual(sapling, "Sky Slime Sapling")
        self.assertEqual(tinker["block.tconstruct.potted_sky_slime_sapling"], "Potted " + sapling)

    def test_sample_is_distinct_from_the_fluid_block(self):
        chem = names("chemlib")
        sample = chem["item.chemlib.sulfuric_acid"]
        self.assertEqual(sample, "Sulfuric Acid Sample")
        self.assertNotEqual(chem.get("block.chemlib.sulfuric_acid"), sample)

    def test_color_families(self):
        dye, metal = names("create_dragons_plus"), names("immersiveengineering")
        for color in COLORS:
            word = color.replace("_", " ").title()
            with self.subTest(color=color):
                for kind in ("block", "fluid"):
                    self.assertEqual(dye[f"{kind}.create_dragons_plus.{color}_dye"], word + " Liquid Dye")
                self.assertEqual(metal[f"block.immersiveengineering.sheetmetal_colored_{color}"],
                                 word + " Ribbed Sheet Metal")


if __name__ == "__main__":
    unittest.main()
