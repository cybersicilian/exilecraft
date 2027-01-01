"""Keep direct metal recipes, search visibility and unification in agreement."""
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


class MetalForms(unittest.TestCase):
    def setUp(self):
        config = ROOT / "pack/config/almostunified/unification/materials.json"
        self.priority = read(config)["priority_overrides"]
        self.hidden = {i["id"] for i in read(DATA / "c/tags/item/hidden_from_recipe_viewers.json")["values"]}
        self.policy = {e["id"]: e["change"] for e in read(CORE / "progression/materials.json")["entries"]}

    def test_library_recipes(self):
        # Hidden outputs can become visible plates and gears during unification.
        rules = DATA / "exile_core/exile/recipe_rules"
        removed = {rid for name in ("duplicates", "metal_forms")
                   for rid in read(rules / (name + ".json"))["remove"]}
        nuclear = {row["id"]: row for row in read(CORE / "progression/nuclear.json")["entries"]}
        for form, metals in (("plate", ("bronze", "copper", "lead", "iron", "steel")),
                             ("gear", ("bronze", "copper", "tin", "iron", "steel"))):
            for metal in metals:
                with self.subTest(form=form, metal=metal):
                    self.assertIn(f"electrodynamics:{form}_{metal}", removed)
                    self.assertEqual(nuclear[f"electrodynamics:{form}{metal}"]["change"], "hide")
        for name in ("orethorium", "deepslateorethorium", "raworethorium", "raworeblockthorium"):
            item = "electrodynamics:" + name
            self.assertEqual(nuclear[item]["act"], 8)
            self.assertEqual(nuclear[item]["change"], "keep" if name.startswith("raw") else "worldgen")
            self.assertNotIn(item, self.hidden)

    def test_dust(self):
        family = (CORE / "families/pack.json").read_text(encoding="utf-8")
        for metal in ("tin", "zinc", "steel", "bronze"):
            with self.subTest(metal=metal):
                recipe = read(DATA / f"exile_core/recipe/metal_family/dust/{metal}.json")
                owner = self.priority[f"c:dusts/{metal}"]
                target = f"{owner}:{metal}_dust"
                self.assertEqual(recipe["ingredients"], [{"tag": f"c:ingots/{metal}"}])
                self.assertEqual(recipe["results"], [{"id": target, "count": 1}])
                self.assertEqual(self.policy[target], "keep")
                self.assertIn(json.dumps(target), family)
                self.assertNotIn(target, self.hidden)
                if metal in ("tin", "zinc"):
                    alias = f"exile_core:{metal}_dust"
                    self.assertEqual(self.policy[alias], "merge")
                    self.assertIn(alias, self.hidden)
                    self.assertNotIn(json.dumps(alias), family)

    def test_casts(self):
        forms = [("gear", m, 360) for m in ("steel", "bronze", "iron", "copper", "tin")]
        forms += [("rod", "steel", 45), ("wire", "lead", 45)]
        for form, metal, amount in forms:
            key = f"c:{form}s/{metal}"
            target = f"{self.priority[key]}:{metal}_{form}"
            self.assertNotIn(target, self.hidden)
            shop = read(DATA / f"exile_core/recipe/metal_family/{form}/{metal}.json")
            if form == "gear":
                self.assertEqual(shop["pattern"], [" # ", "#/#", " # "])
                self.assertEqual(shop["key"], {"#": {"tag": f"c:plates/{metal}"}, "/": {"tag": f"c:rods/{metal}"}})
                self.assertEqual(shop["result"], {"id": target, "count": 1})
            else:
                self.assertEqual(shop["results"], [{"id": target, "count": 2}])
            for cast in ("sand", "gold"):
                with self.subTest(metal=metal, form=form, cast=cast):
                    path = DATA / f"tconstruct/recipe/smeltery/casting/metal/{metal}/{form}_{cast}_cast.json"
                    recipe = read(path)
                    if form == "gear" and metal != "tin":
                        self.assertEqual(recipe, {"neoforge:conditions": [{"type": "neoforge:false"}]})
                        shared = read(DATA.parents[2] / "mods/exile-tinkers/src/main/resources/data/exile_tinkers/recipe/tools/parts/casting" / f"gear_{cast}_cast.json")
                        self.assertEqual(shared["result"], "exile_tinkers:rough_gear")
                        self.assertEqual(shared["item_cost"] * 90, amount)
                        self.assertEqual(shared.get("cast_consumed", False), cast == "sand")
                        continue
                    self.assertEqual(recipe["result"], "exile_tinkers:rough_tin_gear" if form=="gear" else target)
                    self.assertEqual(recipe["fluid"], {"tag": f"c:molten_{metal}", "amount": amount})
                    self.assertEqual(recipe.get("cast_consumed", False), cast == "sand")
                    if form != "gear":
                        self.assertEqual(recipe["neoforge:conditions"], [{"type": "mantle:tag_filled", "tag": key}])

    def test_rebar(self):
        removed = read(DATA / "c/tags/item/rods/steel.json")["remove"]
        self.assertIn({"id": "tfmg:rebar", "required": False}, removed)
        melt = read(DATA / "exile_core/recipe/recycling/steel_rebar.json")
        self.assertEqual(melt["ingredient"], {"item": "tfmg:rebar"})
        self.assertEqual(melt["result"], {"tag": "c:molten_steel", "amount": 45})
        pile = read(DATA / "exile_core/recipe/pressing/tfmg/rebar_pile.json")
        self.assertEqual(pile["ingredients"], [{"item": "tfmg:rebar"}] * 9)


if __name__ == "__main__":
    unittest.main()
