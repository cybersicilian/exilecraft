"""Check the shipped .11 catalog, including the compound layer read by AtomCatalog."""
import json
from pathlib import Path
import re
import unittest

import item_chemistry as chemistry
import makeup

HERE = Path(__file__).parent
RES = HERE.parents[1] / "mods/exile-core/src/main/resources"
ASSETS = RES / "assets/exile_core"
DATA = RES / "data/exile_core/exile"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


class ItemChemistry(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.table = read(ASSETS / "makeup.json")
        parts = read(DATA / "makeup/compounds.json")
        cls.items = makeup.merge_compounds(cls.table["items"],
            {k: c["elements"] for k, c in parts["compounds"].items()}, parts["items"])
        cls.bills = read(ASSETS / "atom_recipes.json")

    def test_profiles_and_labels(self):
        table = self.table
        for key, row in table["items"].items():
            symbols = row.split()
            self.assertTrue(symbols, key)
            self.assertEqual(symbols, list(dict.fromkeys(symbols)), key)
            self.assertLessEqual(set(self.items[key]), table["elements"].keys(), key)
        materials = read(HERE / "item_materials.json")
        self.assertEqual(table["estimates"], chemistry.estimated_keys(table["items"], materials))
        self.assertFalse(set(table["estimates"]) & self.bills.keys())
        for key, value in table["formulas"].items():
            self.assertEqual(set(re.findall(r"[A-Z][a-z]?", value)), set(table["items"][key].split()), key)
        for key, text in table["minerals"].items():
            self.assertLessEqual(set(chemistry.mineral_symbols(text)), set(self.items[key]), key)
        for sym, entry in read(DATA / "element_chart/chart.json")["elements"].items():
            for key in entry.get("canonical", []) + entry.get("flame", []):
                if not key.startswith("#"):
                    self.assertIn(sym, self.items[key], key)

    def test_elements_and_compounds(self):
        substances = chemistry.chemicals([{"name": "oxygen", "abbreviation": "O"},
                                          {"name": "hydrogen", "abbreviation": "H"}],
            {"water": {"components": [{"name": "hydrogen"}, {"name": "oxygen"}]},
             "hydrated": {"components": [{"name": "water"}, {"name": "oxygen"}]}})
        self.assertEqual(chemistry.chemical_form("hydrated_dust", substances), ["H", "O"])
        with self.assertRaises(ValueError):
            chemistry.chemicals([], {"a": {"components": [{"name": "a"}]}})
        self.assertEqual(self.items["chemlib:sodium_chloride"], ["Na", "Cl"])
        self.assertEqual(self.items["apotheosis:core/breach"], ["C"])
        self.assertEqual(self.items["apotheosis:core/ballast"], ["Fe", "O"])

    def test_atom_conservation(self):
        for key, row in self.bills.items():
            self.assertEqual(set(self.items[key]), row["atoms"].keys(), key)
            self.assertTrue(all(type(n) is int and n > 0 for n in row["atoms"].values()), key)
        for key, row in self.bills.items():
            if not key.endswith("_block"):
                continue
            base = key.removesuffix("_block").removesuffix("_metal")
            unit = base if base in self.bills else base + "_ingot"
            amounts = self.bills[unit]["atoms"]
            self.assertEqual(row["atoms"], {k: 9 * v for k, v in amounts.items()}, key)

    def test_compact_stock(self):
        for block, unit in (("clay", "clay_ball"), ("hay_block", "wheat"), ("slime_block", "slime_ball"),
                            ("bone_block", "bone_meal"), ("coal_block", "coal")):
            self.assertEqual(set(self.items["minecraft:" + block]), set(self.items["minecraft:" + unit]), block)

    def test_retained_progression_items(self):
        # Wildcards need the registry GameTest. Only literal identities can be checked here.
        ledger = read(HERE.parents[1] / "docs/progression/map/ledger.json")
        keys = {row[1] for row in ledger if row[3] in {"item", "machine"}
                and row[6] not in {"cut", "hide", "merge"}
                and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", row[1])}
        self.assertTrue(keys)
        self.assertEqual(sorted(keys - self.items.keys()), [])

    def test_substances_and_assemblies_reject_conflicts(self):
        with self.assertRaises(ValueError):
            chemistry.profiles({"Fe": ["sample:bar"], "Au": ["sample:bar"]})
        with self.assertRaises(ValueError):
            chemistry.assemblies({}, {"a": {"slots": 1, "fixed": {"a": 1}}})
        items = {"bar": ["Cu"], "gear": ["Fe"]}
        chemistry.assemblies(items, {"gear": {"slots": 2, "fixed": {"bar": 1}}})
        self.assertEqual(items["gear"], ["Fe", "Cu"])
        chemistry.assemblies(items, {"gear": {"slots": 1, "fixed": {"bar": 1}}})
        self.assertEqual(items["gear"], ["Cu"])

    def test_generated_materials(self):
        definitions = read(ASSETS / "material_families.json")
        for rule in definitions["families"]:
            self.assertLessEqual(set(rule["stock"]), self.items.keys())
        rows = dict(self.items)
        rows["example:dark_planks"] = ["C", "H", "O"]
        rows["example:dark_oak_planks"] = ["C", "H", "O", "Rs"]
        window = "everycomp:mcw/example/stripped_dark_oak_log_window2"
        drawer = "everycomp:sd/example/dark_full_drawers_2"
        trim = "everycomp:sd/example/dark_trim"
        unknown = "everycomp:other/example/unknown"
        boat = "supplementaries:example/cannon_raft_dark"
        chair = "kaleidoscope_cookery:kalc/example/chair_dark"
        chemistry.generated(rows, [window, drawer, trim, unknown, boat, chair], definitions)
        self.assertEqual(rows[window], ["C", "H", "O", "Rs", "Si"])
        self.assertEqual(rows[drawer], ["C", "H", "O", "Rs"])
        self.assertNotIn(unknown, rows)
        self.assertIn("Fe", rows[boat])
        self.assertEqual(rows[chair], ["C", "H", "O"])
        chemistry.generated(rows, [drawer, trim], definitions, fitted=True)
        self.assertEqual(rows[drawer], ["C", "H", "O", "Rs", "Cu", "Sn"])
        self.assertEqual(rows[trim], ["C", "H", "O"])

    def test_registered_clothes(self):
        clothes = read(RES / "exile_core/clothes.json")["clothes"]
        for piece in clothes:
            self.assertTrue(self.items["exile_core:clothes/" + piece["id"]])

    def test_variants_and_assemblies(self):
        for key, symbols in self.items.items():
            match = re.fullmatch(r"(.+)_(nugget|plate|block|gear|rod|wire|foil|spring|sheet|dust)", key)
            if match and (base := match[1] + "_ingot") in self.items:
                self.assertEqual(set(symbols), set(self.items[base]), key)
        bills = read(DATA / "makeup/structures.json")["assemblies"]
        copy = dict(self.items)
        chemistry.assemblies(copy, bills)
        for key in bills:
            self.assertEqual(set(copy[key]), set(self.items[key]), key)
        for name in ("atomizer", "fabricator", "chemvault", "atom_conduit"):
            recipe = read(RES / f"data/exile_core/recipe/{name}.json")
            required = {s for p in recipe["key"].values() for s in self.items[p["item"]]}
            self.assertEqual(required, set(self.items["exile_core:" + name]), name)

    def test_material_forms(self):
        rows = self.table["items"]
        ingots = {}
        for key, row in rows.items():
            if match := re.fullmatch(r"[^:]+:(.+)_ingot", key):
                ingots.setdefault(match[1], set()).add(row)
        for key, row in rows.items():
            match = re.fullmatch(r"[^:]+:(?:still_)?molten_(.+?)(?:_bucket|_fluid)?", key)
            if match and len(stock := ingots.get(match[1], set())) == 1:
                self.assertIn(row, stock, key)
        for form, stock in [("immersiveengineering:stick_iron", "minecraft:iron_ingot"),
                            ("celestech:placa_niquel", "chemlib:nickel_ingot"),
                            ("undergarden:rogdorium_nugget", "undergarden:rogdorium"),
                            ("createcasing:refined_radiance_sheet", "create:refined_radiance")]:
            self.assertEqual(rows[form], rows[stock], form)

    def test_solver_wont_confuse_fabricator_with_cloth(self):
        solver = makeup.Solver(read(HERE / "makeup.json"))
        self.assertFalse(solver.seed("fabricator", False))
        self.assertIn("C", solver.seed("fabric", False))


if __name__ == "__main__":
    unittest.main()
