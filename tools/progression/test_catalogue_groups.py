"""Check the shipped browse data without needing an installed client."""
import json
from pathlib import Path
import tomllib
import unittest

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
TAGS = ROOT / "datapacks/exile-progression/data/c/tags/item"
GROUPS = json.loads((ASSETS / "catalogue_groups.json").read_text())["groups"]
HIDDEN = {v if isinstance(v, str) else v["id"]
          for v in json.loads((TAGS / "hidden_from_recipe_viewers.json").read_text())["values"]}
ITEMS = {i: key for key, variants in GROUPS.items() for i in variants}


class CatalogueTests(unittest.TestCase):
    def test_single_home(self):
        self.assertEqual(len(ITEMS), sum(map(len, GROUPS.values())))
        for item in ITEMS:
            if item.startswith("createcasing:"):
                self.assertNotIn("creative", item)
                self.assertFalse(item.endswith("_sheet"))

    def test_gearing(self):
        pairs = {k: v for k, v in GROUPS.items() if any(i.startswith(("gnkinetics:", "bits_n_bobs:")) for i in v)}
        self.assertEqual(10, len(pairs))
        for group, ids in pairs.items():
            self.assertEqual(2, len(ids), group)
            self.assertTrue(HIDDEN.isdisjoint(ids), group)
            for shape in ("shaftless", "hollow", "large", "tiny", "flanged"):
                self.assertEqual(shape in ids[0], shape in ids[1], group)
        self.assertEqual(ITEMS["gnkinetics:cogstone"], ITEMS["gnkinetics:industrial_gear"])
        for part in ("petrolsparts:differential", "petrolsparts:planetary_gearset", "petrolsparts:colossal_cogwheel",
                     "gnkinetics:worm_gear", "gnkinetics:planetary_gear", "bits_n_bobs:cogwheel_chain_carriage"):
            self.assertNotIn(part, ITEMS)
            self.assertNotIn(part, HIDDEN)
        self.assertIn("bits_n_bobs:gigantic_cogwheel", HIDDEN)
        self.assertIn("petrolsparts:coaxial_gear", HIDDEN)
        self.assertNotIn("petrolsparts:coaxial_cogwheel", HIDDEN)

    def test_storage_and_protection(self):
        for item in ("create:fluid_tank", "create_connected:fluid_vessel"):
            self.assertEqual(ITEMS[item], "kinetics/fluid_tank")
            self.assertNotIn(item, HIDDEN)
        self.assertEqual(ITEMS["create:item_vault"], "kinetics/item_vault")
        for name in ("shear_pin", "overstress_clutch", "freewheel_clutch"):
            item = "create_connected:" + name
            self.assertNotIn(item, ITEMS)
            self.assertNotIn(item, HIDDEN)

    def test_shapes_and_actions(self):
        for family, names in {
            "kinetics": "gearbox vertical_gearbox encased_cogwheel encased_large_cogwheel clutch "
                        "automatic_clutch smart_fluid_pipe fluid_pipe portable_storage_interface portable_fluid_interface",
            "mcwbridges": "deck rope rail_bridge bridge_pier log_bridge_middle",
            "mcwstairs": "bulk_stairs loft_stairs compact_stairs",
            "mcwroofs": "roof steep_roof attic_roof",
            "interiors": "chair floor_chair",
            "carriage": "seat train_slide train_step",
            "glazing": "framed_glass framed_glass_pane horizontal_framed_glass vertical_framed_glass",
        }.items():
            for name in names.split():
                key = family + "/" + name
                with self.subTest(group=key):
                    self.assertTrue(set(GROUPS[key]) - HIDDEN)

    def test_wireless_modules(self):
        self.assertEqual(set(GROUPS["storage/wireless_terminal"]), {
            "ae2:wireless_crafting_terminal", "ae2wtlib:wireless_pattern_access_terminal",
            "ae2wtlib:wireless_pattern_encoding_terminal", "ae2wtlib:wireless_universal_terminal",
        })
        self.assertNotIn("ae2:wireless_terminal", ITEMS)

    def test_cladding(self):
        config = tomllib.loads((ROOT / "pack/config/copycats-common.toml").read_text())
        keep = {"copycat_" + name for name in ("shaft", "large_cogwheel", "cogwheel", "ghost_block", "fluid_pipe")}
        self.assertEqual({key for key, on in config["features"].items() if on}, keep)
        for name in keep:
            self.assertNotIn("copycats:" + name, HIDDEN)
        for name in ("copycats:copycat_box", "copycats:copycat_catwalk", "create:copycat_panel", "create:copycat_step"):
            self.assertIn(name, HIDDEN)
        for name in ("framedblocks:framed_panel", "framedblocks:framed_slab_edge", "chiselsandbits:chisel_iron"):
            self.assertNotIn(name, HIDDEN)


if __name__ == "__main__":
    unittest.main()
