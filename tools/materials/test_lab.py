"""Static controls and repeatable inventory for #3859. Loaded tags and recipients need the pack."""
import json
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"
DATA = RES / "data/exile_core/exile"
RULES = ROOT / "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/matter"


def read(file):
    return json.loads(file.read_text())


def inventory():
    recipes = {}
    for path in sorted((DATA / "workshop_recipes/lab").glob("*.json")):
        for key, row in read(path).items():
            if key.startswith("_"):
                continue
            if key in recipes or not row.get("ingredients"):
                raise ValueError(f"Invalid charge {key}")
            recipes[key] = {"source": str(path.relative_to(ROOT)), **row}
    chart = read(DATA / "element_chart/chart.json")["elements"]
    makeup = read(RES / "assets/exile_core/makeup.json")
    compounds = read(DATA / "makeup/compounds.json")["compounds"]
    family = [symbol for row in re.findall(r'row\("([^"]+)"', (RULES / "Periodic.java").read_text())
              for symbol in row.split()]
    symbols = set(chart) | set(makeup["elements"])
    for row in compounds.values():
        symbols.update(row["elements"].split())
    for row in makeup["items"].values():
        symbols.update(row.split())
    return {"declarations": recipes, "chart": chart, "compounds": compounds, "family": family,
            "hydroactive": read(DATA / "hydroactive/alkali.json")["metals"],
            "unresolved": sorted(symbols - set(family)), "makeupRows": len(makeup["items"])}


class LabControls(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.info = inventory()

    def test_families(self):
        symbols = self.info["family"]
        self.assertEqual(len(symbols), len(set(symbols)))
        self.assertTrue(set("Rs Tn Py Fg Px Nl Ve U235 U238 Rb Cs".split()) <= set(symbols))
        self.assertFalse(self.info["unresolved"])

    def test_hand_work(self):
        rows = self.info["declarations"]
        self.assertGreaterEqual(len(rows), 79)
        potash = rows["exile_core:lab/potash"]
        self.assertEqual([{"tag": "c:dusts/ash", "count": 4}], potash["ingredients"])
        self.assertEqual({"heat", "tub"}, set(potash["needs"]))
        self.assertEqual("chemlib:potassium_carbonate_dust", potash["result"]["item"])
        self.assertEqual(20, potash["seconds"])
        water = rows["exile_core:lab/electrolyse_water"]
        self.assertEqual(["minecraft:water_bucket", "minecraft:bucket"], [x["item"] for x in water["ingredients"]])
        self.assertEqual({"electrolysis", "power"}, set(water["needs"]))
        self.assertEqual("chemlib:hydrogen_bucket", water["result"]["item"])
        self.assertEqual("chemlib:oxygen_bucket", water["byproducts"][0]["item"])

    def test_signatures(self):
        rows = self.info["declarations"]
        wet = self.info["hydroactive"]
        self.assertEqual([1, 2, 3, 4, 5], [v["vigour"] for v in wet])
        lightning = rows["exile_core:lab/shard_bath/starglass_lightning"]
        self.assertEqual({"element": "cu", "school": "lightning"}, lightning["result"]["dope"])
        self.assertIn({"tag": "exile_core:shard_bath/copper"}, lightning["ingredients"])
        self.assertFalse(any("lab_specimen" in str(r) for r in rows.values()))


if __name__ == "__main__":
    import sys
    if "--json" in sys.argv:
        print(json.dumps(inventory(), sort_keys=True, indent=2))
    else:
        unittest.main()
