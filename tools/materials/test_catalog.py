"""Offline controls for pack-derived data and evidence reporting. Run with python3 -B."""
import unittest
from catalog import DATA, METALS, RES, TARGET, compile_catalog, fixed_inputs, read
from audit import audit


class CatalogTest(unittest.TestCase):
    def test_only_fixed_ingredients_count(self):
        recipe = {
            "type":"exile_core:shaped",
            "pattern":["AA ", "BCA", " D "],
            "key":{"A":{"item":"test:stock"}, "B":{"tag":"test:any"},
                   "C":[{"item":"test:stock"},{"item":"test:other"}],
                   "D":{"item":"test:stock","type":"test:custom"}}
        }
        self.assertEqual(fixed_inputs(recipe),{"fixed":{"test:stock":3},"slots":6})
        with self.assertRaises(ValueError):
            fixed_inputs(dict(recipe, **{"neoforge:conditions":[]}))
        with self.assertRaises(ValueError):
            fixed_inputs(dict(recipe,pattern=["      "]))
        with self.assertRaises(ValueError):
            fixed_inputs(dict(recipe,pattern=["AAAAAA"]*7))
        with self.assertRaises(ValueError):
            fixed_inputs(dict(recipe,type="minecraft:crafting_shapeless"))

    def test_profiles_have_matching_bulk_chemistry(self):
        catalog = compile_catalog()
        self.assertEqual(read(TARGET),catalog)
        rows = read(RES/"assets/exile_core/makeup.json")["items"]
        stock = catalog["stock"]
        for part, form in catalog["forms"].items():
            elements = rows[stock.get(part,part)].split()
            if form=="TIMBER":
                self.assertEqual(elements[0],"C",part)
                self.assertTrue({"H","O"}<=set(elements),part)
            elif form=="METAL":
                self.assertIn(elements[0],METALS,part)
            elif form=="ICE":
                self.assertEqual(set(elements),{"H","O"},part)
            else:
                self.assertTrue({"Si","O"}<=set(elements),part)
                if form in {"FIRED","REFRACTORY","BRICK"}:
                    self.assertIn("Al",elements,part)
        self.assertNotIn("minecraft:iron_chestplate_copper_trim",catalog["forms"])
        self.assertEqual(catalog["forms"]["minecraft:waxed_weathered_cut_copper_slab"],"METAL")

    def test_unfired_earth_retains_dirt(self):
        assets = RES / "assets/exile_core"
        counts = read(assets / "element_counts.json")
        dirt = read(assets / "atom_recipes.json")["minecraft:dirt"]["atoms"]
        expected = {element: str(n) for element, n in dirt.items()}
        for item in ("dirt", "mud", "packed_mud", "mud_bricks"):
            self.assertEqual(counts["minecraft:" + item], expected, item)

    def test_signature_inputs_are_still_required(self):
        coil = read(DATA/"recipe/resonance_coil.json")
        self.assertEqual(fixed_inputs({k:v for k,v in coil.items() if k!="neoforge:conditions"})
                         ["fixed"]["ae2:charged_certus_quartz_crystal"],2)
        cell = read(DATA/"recipe/resonance_cell.json")
        contacts = sum("".join(cell["pattern"]).count(symbol) for symbol,value in cell["key"].items()
                       if value=={"tag":"c:nuggets/electrum"})
        self.assertEqual(contacts,2)
        paint = read(DATA/"recipe/wiring/conduit_facade.json")
        self.assertEqual(fixed_inputs(paint)["fixed"],{"exile_core:conduit_binder":8})

    def test_no_gameplay_claim_from_source(self):
        report = audit()
        self.assertFalse(report["unreferenced"])
        self.assertFalse(report["profileWithoutBase"])
        evidence = report["receipts"]
        self.assertEqual(len(evidence),96)
        for key,row in evidence.items():
            self.assertEqual(row["gameplay"],"unverified",key)
            self.assertEqual(row["pureRules"],"unverified",key)
            self.assertEqual(row["serverWiring"],"unverified",key)
            self.assertEqual(bool(row["anchor"]),row["evidence"]!="open",key)
            self.assertTrue(row["control"],key)
        self.assertEqual(len(report["propertyReceipts"]), 63)
        for prop, receipt in report["propertyReceipts"].items():
            self.assertTrue(receipt["cases"], prop)
            self.assertEqual(receipt["serverWiring"], "unverified", prop)
            for ref in receipt["cases"]:
                self.assertIn(prop, evidence[ref]["properties"])
        self.assertEqual(report["bills"]["exile_core:acid_impeller"]["status"],"partial")
        self.assertEqual(evidence["T06"]["evidence"],"integration")
        self.assertEqual(evidence["T15"]["evidence"],"existing owner")


if __name__=="__main__":
    unittest.main()
