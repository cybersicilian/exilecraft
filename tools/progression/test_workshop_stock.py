"""Check the stock used by the hand grid, vise, Create and casting tables."""
import json
import unittest
from collections import defaultdict
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import check_duplicate_recipes as duplicates
import recipe_rules
import workshop_stock as stock

ROOT = stock.ROOT
DATA = ROOT / stock.DATA
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
TOOLS = ROOT / "mods/exile-tinkers/src/main/resources/data/exile_core/tags/item/tools"
FACTORY = ROOT / "mods/satiscraftory/src/generated/resources/data/satiscraftory"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def entries(path):
    return {x["id"] if isinstance(x, dict) else x for x in read(path)["values"]}


def recipe(rid):
    ns, name = rid.split(":")
    return read(DATA / ns / "recipe" / (name + ".json"))


class WorkshopStock(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.hidden = entries(DATA / "c/tags/item/hidden_from_recipe_viewers.json")
        cls.priorities = read(ROOT / "pack/config/almostunified/unification/materials.json")["priority_overrides"]
        cls.removed = set(read(DATA / "exile_core/exile/recipe_rules/metal_forms.json")["remove"])

    def test_sources_and_generated_data_agree(self):
        outputs = list(stock.outputs())
        self.assertEqual(len(dict(outputs)), len(outputs))
        for path, data in outputs:
            with self.subTest(path=path):
                self.assertEqual(data, read(ROOT / path))

    def test_hand_grid_keeps_the_right_tool(self):
        tools = entries(CORE / "tags/item/tools.json")
        work = [("exile_core:stock/hand/pegs", "saws", {"item": "minecraft:stick"}, stock.PEG, 2),
                (stock.SCREWS, "files", {"tag": stock.METAL_RODS}, stock.SCREWS, 2)]
        for form, source, tool, items in (("rod", "ingots", "files", stock.RODS),
                                         ("wire", "plates", "wire_cutters", stock.WIRES)):
            for metal, item in items.items():
                work.append((f"exile_core:stock/hand/{form}/{metal}", tool, {"tag": f"c:{source}/{metal}"}, item, 1))
        for rid, tool, ingredient, item, amount in work:
            with self.subTest(recipe=rid):
                data = recipe(rid)
                self.assertEqual(data["type"], "exile_core:tool_shapeless")
                self.assertEqual(duplicates.station(data), "grid")
                self.assertCountEqual(data["ingredients"], [ingredient, {"tag": stock.TOOLS + tool}])
                self.assertEqual(data["result"], {"id": item, "count": amount})
                self.assertNotIn(item, self.hidden)
        for name in ("saws", "files", "soft_mallets", "wire_cutters", "screwdrivers", "chisels"):
            self.assertIn("#" + stock.TOOLS + name, tools)
            self.assertTrue(any(i.startswith("exile_tinkers:") for i in entries(TOOLS / (name + ".json"))))
        self.assertIn("immersiveengineering:wirecutter", entries(TOOLS / "wire_cutters.json"))

    def test_threadable_stock_excludes_wood_rebar_and_utility_rods(self):
        rods = entries(CORE / "tags/item/metal_stock/rods.json")
        self.assertEqual(rods, {"#c:rods/" + m for m in stock.RODS})
        self.assertEqual(set(stock.RODS), set(stock.WIRES) | {"netherite"})
        self.assertFalse({"#c:rods/wooden", "#c:rods/all_metal", "tfmg:rebar"} & rods)
        self.assertIn("tfmg:rebar", {x["id"] for x in read(DATA / "c/tags/item/rods/steel.json")["remove"]})

    def test_engineer_loot_uses_the_rod_owners(self):
        # These two provider tables can still name the old rods before the loot pass.
        config = read(ROOT / "pack/config/almostunified/unification/materials.json")
        self.assertTrue(config["loot_unification"])
        self.assertIn("c:rods/{material}", config["tags"])
        for path in ("chests/engineers_house", "entities/fusilier"):
            self.assertNotIn("immersiveengineering:" + path, config["ignored_loot_tables"])
        for metal in ("iron", "steel"):
            self.assertEqual(self.priorities[f"c:rods/{metal}"], stock.RODS[metal].split(":")[0])

    def test_cutting_and_filing_share_one_screw(self):
        self.assertEqual(entries(CORE.parent / "c/tags/item/screws.json"), {stock.SCREWS})
        self.assertTrue(recipe_rules.load().removes_by_id("tfmg:screw_from_ingots_steel_stonecutting"))
        saw = recipe("exile_core:gtnh/cutting/iron_screws")
        self.assertEqual(saw["ingredients"], [{"tag": stock.METAL_RODS}])
        self.assertEqual(saw["results"], [{"id": stock.SCREWS, "count": 4}])
        self.assertEqual(saw["type"], "create:cutting")
        self.assertEqual(read(CORE / "recipe/joinery/pegs.json")["results"], [{"id": stock.PEG, "count": 4}])
        # The overlay shadows the provider recipe at the same ID. Its powered
        # factory process stays separate and accepts the same iron rod as Create.
        self.assertEqual(read(FACTORY / "recipe/screws.json")["result"]["id"], stock.SCREWS)
        machine = read(FACTORY / "machine_recipes/screws.json")
        self.assertEqual(machine["inputs"], [{"amount": 1, "itemId": stock.RODS["iron"]}])
        self.assertEqual(machine["outputs"], [{"amount": 4, "itemId": stock.SCREWS}])

    def test_nonstandard_rolling_and_saw_inputs(self):
        for form, metal, input_form, output, route in [
                ("rod", "aluminum", "ingots", stock.RODS, "cutting"),
                ("wire", "aluminum", "plates", stock.WIRES, "rolling"),
                ("rod", "netherite", "ingots", stock.RODS, "rolling")]:
            r = recipe(f"exile_core:stock/{route}/{metal}_{form}")
            self.assertEqual(r["ingredients"], [{"tag": f"c:{input_form}/{metal}"}])
            self.assertEqual(r["results"], [{"id": output[metal], "count": 2}])
        sheet = recipe("createaddition:rolling/aluminum_sheet")
        self.assertEqual(sheet["results"][0]["id"], stock.PLATES["aluminum"])
        rules = read(DATA / "exile_core/exile/recipe_rules/act9_metals.json")
        self.assertIn("createaddition:compat/immersiveengineering/rolling/aluminum_ingot", rules["remove"])
        for metal in stock.SAWN_WIRE:
            saw = recipe(f"create:cutting/compat/immersiveengineering/wire_{metal}")
            self.assertEqual(saw["results"], [{"id": stock.WIRES[metal], "count": 2}])

    def test_canonical_stacks_survive_casting_pressing_and_rolling(self):
        for kind, (items, amount, times) in stock.CASTS.items():
            for metal in times:
                with self.subTest(form=kind, metal=metal):
                    item = items[metal]
                    self.assertNotIn(item, self.hidden)
                    self.assertEqual(self.priorities[f"c:{kind}s/{metal}"], item.split(":")[0])
                    for mould in ("sand", "gold"):
                        cast = recipe(f"tconstruct:smeltery/casting/metal/{metal}/{kind}_{mould}_cast")
                        self.assertEqual(cast["result"], item)
                        self.assertEqual(cast["fluid"], {"tag": "c:molten_" + metal, "amount": amount})
                        self.assertEqual(cast.get("cast_consumed", False), mould == "sand")
        for metal, rid in stock.PRESSES.items():
            self.assertNotIn(rid, self.removed)
            self.assertEqual(recipe(rid)["results"], [{"id": stock.PLATES[metal]}])
            self.assertEqual(self.priorities["c:plates/" + metal], stock.PLATES[metal].split(":")[0])
        for form, items in [("rod", stock.RODS), ("wire", stock.WIRES)]:
            for metal, item in items.items():
                if item.startswith("exile_core:"):
                    mill = recipe(f"exile_core:metal_family/{form}/{metal}")
                    self.assertEqual(mill["results"], [{"id": item, "count": 2}])

    def test_field_directions_do_not_cite_replaced_recipes(self):
        for source in ("multiblocks/frame_sources.json", "diegetics/supplies.json"):
            routes = read(ROOT / "tools" / source)
            for item, route in routes.items():
                if "recipe" in route:
                    self.assertNotIn(route["recipe"], self.removed, item)

    def test_first_screws_need_no_vise_or_mill(self):
        routes = read(ROOT / "tools/multiblocks/frame_sources.json")
        file = read(TOOLS.parents[3] / "exile_tinkers/recipe/tools/building/file.json")["result"]
        self.assertEqual(file, "exile_tinkers:file")
        self.assertIn("exile_core:oak_crafting_stump", routes[file]["requires"])
        self.assertEqual(routes[stock.RODS["iron"]]["recipe"], "exile_core:stock/hand/rod/iron")
        self.assertEqual(routes[stock.SCREWS]["choose"], [stock.RODS["iron"]])
        self.assertEqual(routes[stock.SCREWS]["recipe"], stock.SCREWS)

    def test_offline_checker_applies_tag_removals(self):
        tag = "c:rods/steel"
        tags = defaultdict(set, {tag: {"tfmg:rebar", "exile_core:steel_rod"}})
        with TemporaryDirectory() as root, patch.object(duplicates, "OUR_ROOTS", [root]):
            path = Path(root) / "c/tags/item/rods/steel.json"
            path.parent.mkdir(parents=True)
            path.write_bytes((DATA / "c/tags/item/rods/steel.json").read_bytes())
            duplicates.load_ours({}, tags, set())
        self.assertEqual(tags[tag], {"exile_core:steel_rod"})

    def test_industrial_stock_uses_the_cast_iron_recipes(self):
        substitutions = read(ROOT / "pack/config/almostunified/tags.json")["tag_substitutions"]
        for form in ("ingots", "nuggets", "plates"):
            self.assertIn(f"c:{form}/industrial_iron", substitutions[f"c:{form}/cast_iron"])
        for rid in ("createdeco:industrial_iron_ingot", "createdeco:industrial_iron_nugget_from_industrial_iron_ingot",
                    "createdeco:pressing/industrial_iron_sheet", "createbigcannons:cast_iron_ingot_from_block",
                    "createbigcannons:cast_iron_ingot_from_nuggets", "createbigcannons:cast_iron_nugget"):
            self.assertIn(rid, self.removed)
        for path in ("pressing/cast_iron_ingot", "crafting/materials/cast_iron_ingot_from_compacting",
                     "crafting/materials/cast_iron_ingot_from_decompacting", "crafting/materials/cast_iron_nugget_from_decompacting"):
            self.assertNotIn("tfmg:" + path, self.removed)
        for item in ("ingot", "nugget", "sheet"):
            self.assertNotIn("tfmg:cast_iron_" + item, self.hidden)
            self.assertIn("createdeco:industrial_iron_" + item, self.hidden)

    def test_aliases_are_hidden_and_shortcuts_are_removed_before_substitution(self):
        for item in ("minetorio:iron_stick", "immersiveengineering:stick_iron", "satiscraftory:iron_rod",
                     "pantographsandwires:iron_rod", "immersiveengineering:stick_steel", "electrodynamics:rodsteel",
                     "minetorio:iron_gear_wheel", "tfmg:screw"):
            self.assertIn(item, self.hidden)
        for metal in ("iron", "steel", "netherite"):
            self.assertIn("immersiveengineering:crafting/stick_" + metal, self.removed)
        for metal in stock.SAWN_WIRE:
            self.assertIn("immersiveengineering:crafting/wire_" + metal, self.removed)
        for rid in ("createaddition:compat/immersiveengineering/rolling/steel_ingot",
                    "createaddition:compat/immersiveengineering/rolling/lead_plate",
                    "createaddition:crafting/zinc_sheet_to_chemlib_zinc_plate",
                    "createcasing:pressing/andesite_alloy", "electrodynamics:item2item/lathe/steel_rod"):
            self.assertIn(rid, self.removed)
