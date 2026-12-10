"""Regression coverage for Systema-driven butchery of wave 1201-c animals."""
import unittest

import fit_wave_1201_c_meat as meat


class TaxonomyButcheryTest(unittest.TestCase):
    def test_wave_animals_are_classified_without_exceptions(self):
        expected = {
            "crittersandcompanions:otter": "predator",
            "crittersandcompanions:red_panda": "predator",
            "crittersandcompanions:ferret": "predator",
            "crittersandcompanions:shima_enaga": "fowl",
            "hybrid_birds:peacock": "fowl",
            "hybrid_birds:swan": "fowl",
        }
        # Empty loot tables make both namespaces available without claiming existing meat.
        tables = {meat.table_id(entity): {} for entity in expected}
        found = meat.animals(tables)
        self.assertEqual({entity: found.get(entity) for entity in expected}, expected)


if __name__ == "__main__":
    unittest.main()
