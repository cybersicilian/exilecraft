"""Research reservations at stations outside normal workshop discovery."""
import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from generators.research import gen_research as research


class ResearchStations(unittest.TestCase):
    def test_reserved_assembly_unlocks_do_not_expand_family_technologies(self):
        spec = json.loads((Path(research.HERE) / "research.json").read_text())
        tech = spec["technologies"]
        reservations = {c["act"]: set(c["unlocks"]) for c in spec["capstones"]}
        families, eligible = research.ledger_items(tech, reservations)
        ordinary, _ = research.ledger_items(dict(tech, capstone_stations=[]), reservations)
        self.assertEqual(ordinary, families)
        for act, reserved in reservations.items():
            self.assertLessEqual(reserved, eligible.get(act, set()), f"Act {act}")
            for (a, _), items in families.items():
                if act == a:
                    self.assertTrue(reserved.isdisjoint(items))

    def test_station_alone_is_insufficient(self):
        spec = dict(stations=["test:bench"], capstone_stations=["test:table"], changes=["keep"],
                    exclude=["test:excluded"], min_items=1, small="workshop")
        with tempfile.TemporaryDirectory() as folder, patch.object(research, "LEDGER", folder):
            (Path(folder) / "parts.csv").write_text(
                "act,kind,change,station,item\n"
                "8,block,keep,test:table,test:core\n"
                "8,item,keep,test:table,test:extra\n"
                "9,item,keep,test:table,test:wrong_act\n"
                "8,item,cut,test:table,test:retired\n"
                "8,item,keep,test:table,test:excluded\n"
                "8,item,keep,test:other,test:other\n"
                "8,item,keep,test:bench,test:regular\n")
            reserved = {8: {"test:core", "test:wrong_act", "test:retired", "test:excluded", "test:other"}}
            families, eligible = research.ledger_items(spec, reserved)
            self.assertEqual({(8, "parts"): ["test:regular"]}, families)
            self.assertEqual({8: {"test:regular", "test:core"}}, eligible)


if __name__ == "__main__":
    unittest.main()
