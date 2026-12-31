"""Offline controls for discoveries, multi-step recovery, mixed batches and powered copies."""
from __future__ import annotations

from collections import Counter
from types import SimpleNamespace
import unittest
from unittest.mock import patch

from manufacturing.inventory import Tags
import regional_routes as routes
import regional_sources as sources


def pack(items=(), recipes=None, groups=None):
    tags = {name.replace(":", ":item/", 1): set(options) for name, options in (groups or {}).items()}
    return SimpleNamespace(items=set(items), tags=tags, last={}, recipes=recipes or {}, disabled=set(),
                           roles=[], resolve=lambda t: tags.get(t, set()), enabled=lambda r: not r.get("off"),
                           possible=lambda r: not r.get("off"))


def mill(feed, result, chance=1):
    return {"type": "create:milling", "ingredients": [{"item": feed}],
            "results": [{"id": result, "chance": chance}]}


def drop(name, *conditions):
    return {"type": "minecraft:item", "name": name, "conditions": list(conditions)}


def ore(target, replacement):
    return {"type": "minecraft:ore", "config": {"targets": [
        {"target": target, "state": {"Name": replacement}}]}}


class Ground(unittest.TestCase):
    def test_new_direct_tagged_and_coastal_replacements(self):
        features = {
            "worldgen/test:configured_feature/first": ore({"block": sources.CLAY}, "test:indigo"),
            "worldgen/test:configured_feature/second": ore({"tag": "minecraft:base_stone_overworld"}, "test:slate"),
            "worldgen/test:configured_feature/shore": {"type": "exile_wilderness:ground_cover",
                "config": {"biome": "test:grey_beach", "layers": [{"state": {"Name": "test:grit"}}]}},
            "worldgen/test:configured_feature/iron": ore({"block": sources.STONE}, "test:iron_ore"),
        }
        self.assertEqual({(sources.CLAY, "test:indigo"), (sources.STONE, "test:slate"), (sources.SAND, "test:grit")},
                         {(a, b) for a, b, key in sources.displacements(features)})

    def test_intact_rock_cannot_hide_a_gap_in_its_ordinary_drop(self):
        features = {"worldgen/test:configured_feature/bed": ore({"block": sources.STONE}, "test:bed")}
        raw, mined = "test:bed", "test:rubble"
        w = pack({raw, mined}, groups={"exile_core:quarried_stone": {raw}})
        silk = {"condition": "minecraft:match_tool", "predicate": {"enchantments": "minecraft:silk_touch"}}
        tables = {"test:blocks/bed": {"entries": [drop(raw, silk), drop(mined)]}}
        def audit():
            return list(sources.deposits(w, Tags(w), tables, features, routes.recovery_routes(w, Tags(w)), Counter()))
        self.assertIn(mined, audit()[0])
        w.tags["exile_core:item/quarried_stone"].add(mined)
        self.assertEqual([], audit())
        tables["test:blocks/bed"]["entries"].pop()
        self.assertIn("ordinary harvest", audit()[0])

    def test_bonus_drops_are_not_a_bulk_source(self):
        rare = {"condition": "minecraft:random_chance", "chance": 0.01}
        table = {"pools": [{"entries": [drop(sources.GRAVEL)], "conditions": [rare]},
                           {"entries": [drop("test:pebble")]}]}
        self.assertEqual(["test:pebble"], list(sources.ordinary_drops(table)))
        rare["chance"] = 1
        self.assertIn(sources.GRAVEL, sources.ordinary_drops(table))

    def test_a_clay_bank_still_needs_an_independent_aggregate_chain(self):
        bank, lump = "test:river_clay", "test:clay_ball"
        w = pack({bank, lump, routes.COBBLE, sources.GRAVEL, sources.SAND},
                 {"test:grind": mill(routes.COBBLE, sources.GRAVEL),
                  "test:crush": mill(sources.GRAVEL, sources.SAND)},
                 {routes.CLAY_BLOCKS: {bank}, routes.CLAY_BALLS: {lump}})
        rows = {"worldgen/test:configured_feature/" + key: ore({"block": target}, bank)
                for key, target in (("gravel", sources.GRAVEL), ("sand", sources.SAND))}
        def problems():
            tags = Tags(w)
            return list(sources.deposits(w, tags, {"test:blocks/river_clay": drop(lump)}, rows,
                                         routes.recovery_routes(w, tags), Counter()))
        self.assertFalse(problems())
        w.disabled.add("test:crush")
        self.assertEqual(1, len(problems()))
        self.assertIn(sources.SAND, problems()[0])
        w.disabled.add("test:grind")
        self.assertEqual(2, len(problems()))

    def test_accept_alternate_processing_but_refuse_free_inputs_chance_and_cycles(self):
        feed, grit = "test:scree", "test:grit"
        w = pack({feed, grit, sources.SAND},
                 {"test:break": mill(feed, grit), "test:clean": mill(grit, sources.SAND)})
        features = {"worldgen/test:configured_feature/coast": ore({"block": sources.SAND}, feed)}
        def problems():
            tags = Tags(w)
            return list(sources.deposits(w, tags, {"test:blocks/scree": drop(feed)}, features,
                                         routes.recovery_routes(w, tags), Counter()))
        self.assertFalse(problems())
        w.disabled.add("test:break")
        self.assertTrue(problems())
        w.disabled.clear()
        for invalid in (mill(grit, feed), mill(grit, sources.SAND, 0.2),
                        dict(mill(grit, sources.SAND), off=True),
                        dict(mill(grit, sources.SAND), ingredients=[{"item": grit}, {"item": sources.SAND}])):
            w.recipes["test:clean"] = invalid
            self.assertTrue(problems())

    def test_nested_create_stacks_can_recover_stock_but_fluids_and_chance_cannot(self):
        raw = "test:iron_sand"
        row = mill(raw, sources.SAND)
        w = pack({raw, sources.SAND}, {"test:wash": row})
        def supplies():
            return routes.recovery_routes(w, Tags(w))[sources.SAND]
        row["results"] = [{"item": {"id": sources.SAND}, "count": 2}]
        self.assertIn(raw, supplies())
        self.assertEqual(2, routes.quantity(row, sources.SAND))
        for result in ({"item": {"id": sources.SAND}, "chance": 0.5},
                       {"id": sources.SAND, "amount": 1000}, {"item": {"id": sources.SAND, "count": 0}}):
            row["results"] = [result]
            self.assertNotIn(raw, supplies())
            self.assertEqual(0, routes.quantity(row, sources.SAND))

    def test_sifter_rejects_mismatched_guards_missing_inputs_and_different_yields(self):
        process = sources.read(sources.CORE / "exile/multiblocks/gravel_riddle.json")["form"]["process"]
        self.assertFalse(list(routes.sifter(process)))
        for row in process["alternatives"]:
            if row["input"] in {sources.SILT, sources.BLACK}:
                for key, value in (("cost", 0), ("count", 2), ("requires_mod", "other")):
                    with patch.dict(row, {key: value}):
                        self.assertIn(row["input"], list(routes.sifter(process))[0])
        process["alternatives"].pop()
        self.assertTrue(list(routes.sifter(process)))

    def test_block_matcher_and_generated_choices_both_count(self):
        expected = {"test:rubble"}
        w = pack(expected)
        w.tags["test:block/rock"] = expected
        frame = {"keys": {"F": ["#test:rock"]}, "layers": [["FFF"]]}
        catalog = {"slots": {"F": {"base": ["#test:rock"], "choices": ["#test:rock"]}}}
        def failures():
            return list(routes.frame(w, "test", frame, catalog, "F", 3, expected))
        self.assertFalse(failures())
        catalog["slots"]["F"]["choices"] = []
        self.assertIn("choices", failures()[0])
        frame["layers"] = [["FF"]]
        self.assertIn("found 2", failures()[0])


class Habitats(unittest.TestCase):
    def test_capybaras_can_feed_on_the_bank_and_keep_their_melons(self):
        meal = "naturalist:capybara_food_items"
        foods = {meal: routes.STALKS | {"minecraft:melon_slice"},
                 "naturalist:boar_food_items": {"minecraft:carrot", "minecraft:beetroot", "minecraft:potato"},
                 "alexsmobs:gazelle_breedables": {"minecraft:wheat"},
                 "minecraft:horse_food": {"minecraft:golden_carrot"}}
        w = pack(set.union(*foods.values()), groups=foods)
        self.assertFalse(list(routes.forage(w, Tags(w))))
        for withheld in ({"minecraft:melon_slice"}, routes.STALKS):
            with patch.dict(w.tags, {"naturalist:item/capybara_food_items": foods[meal] - withheld}):
                self.assertIn(meal, list(routes.forage(w, Tags(w)))[0])

    def test_one_missing_wetland_and_one_blacklisted_species(self):
        capybara = "naturalist:capybara"
        w = pack()
        w.tags.update({"test:worldgen/biome/wetlands": {"test:fen", "test:marsh"},
                       "naturalist:worldgen/biome/has_capybara": {"#test:wetlands"},
                       "naturalist:worldgen/biome/blacklist/blacklist_capybara": {"test:fen"}})
        rows = {"neoforge/test:biome_modifier/cut": {"type": "neoforge:remove_spawns",
                "entity_types": ["minecraft:sheep"], "biomes": "#test:wetlands"},
                "neoforge/test:biome_modifier/fauna": {"type": "naturalist:add_animals"}}
        def findings():
            return list(routes.local_sources(w, Tags(w), {}, rows, {capybara: "test:fur"}, Counter()))
        self.assertEqual(1, len(findings()))
        self.assertIn("test:fen", findings()[0])
        w.tags["naturalist:worldgen/biome/blacklist/blacklist_capybara"].clear()
        self.assertEqual([], findings())
        rows["neoforge/test:biome_modifier/cut"]["entity_types"].append(capybara)
        self.assertEqual(2, len(findings()))

    def test_removal_needs_a_local_plant_that_actually_drops_the_material(self):
        plant = "test:reed"
        for removed, tag in (("minecraft:bamboo_light", "exile_core:scaffold_poles"),
                             ("minecraft:patch_sugar_cane", "exile_core:paper_stalks")):
            w = pack({plant}, groups={tag: {plant}})
            add = {"type": "neoforge:add_features", "features": "test:reeds", "biomes": "test:next_door"}
            cfg = {"type": "minecraft:simple_block", "config": {"to_place": {"state": {"Name": plant}}}}
            rows = {"neoforge/test:biome_modifier/clear": {"type": "neoforge:remove_features",
                    "biomes": "test:home", "features": removed},
                    "neoforge/test:biome_modifier/add": add,
                    "worldgen/test:placed_feature/reeds": {"feature": "test:reeds"},
                    "worldgen/test:configured_feature/reeds": cfg}
            def gaps():
                return list(routes.local_sources(w, Tags(w), {"test:blocks/reed": drop(plant)}, rows, {}, Counter()))
            self.assertIn("test:home", gaps()[0])
            add["biomes"] = "test:home"
            self.assertFalse(gaps())
            add["off"] = True
            self.assertTrue(gaps())
            add["off"] = False
            cfg["config"] = {"predicate": {"state": {"Name": plant}}}
            self.assertTrue(gaps())


class Bills(unittest.TestCase):
    def test_new_role_in_a_generated_machine_and_partial_regression(self):
        original, tag = "test:paste", "test:glue"
        powered = "exile_core:workshop/test/joint"
        group = {"tag": tag}
        w = pack(recipes={"test:joint": {"ingredients": [group, {"item": "test:peg"}]},
                          powered: {"key": {"A": group, "B": {"item": original}}, "pattern": ["AB"]}})
        w.roles = [SimpleNamespace(to=tag, items={original}, tags=set())]
        self.assertIn(powered, list(routes.sibling_gaps(w))[0])
        w.recipes[powered]["key"]["B"] = group
        self.assertFalse(list(routes.sibling_gaps(w)))
        w.recipes[powered]["pattern"] = ["A"]
        self.assertFalse(list(routes.sibling_gaps(w)))  # Additional hand fittings need not survive.

    def test_every_pole_in_the_batch_and_the_whole_yield(self):
        poles = {"test:reed", "minecraft:bamboo"}
        row = {"pattern": ["AAA", "AAB"], "key": {"A": {"tag": "test:poles"}, "B": {"item": "minecraft:bamboo"}},
               "result": {"id": "minecraft:scaffolding", "count": 6}}
        w = pack(poles, {"test:job": row}, {"test:poles": poles})
        def gaps():
            return list(routes.bill(w, Tags(w), "test:job", poles, 6, "minecraft:scaffolding", 6))
        self.assertIn("test:reed", gaps()[0])
        row["key"]["B"] = row["key"]["A"]
        self.assertFalse(gaps())
        row["result"]["count"] = 1
        self.assertIn("guarantee 6", gaps()[0])
        w.disabled.add("test:job")
        self.assertIn("Missing enabled", gaps()[0])

    def test_no_reset_of_saved_plant_tallies(self):
        step = sources.read(sources.CORE / "advancement/landfall/trail_paper.json")
        expected = ("trail_paper", "c0", 3, "minecraft:sugar_cane|#exile_core:ledger/paper_stalks")
        self.assertFalse(list(routes.ledger(*expected, tally="minecraft:sugar_cane")))
        step["criteria"]["c0"]["conditions"].pop("tally")
        with patch.object(routes, "read", return_value=step):
            self.assertTrue(list(routes.ledger(*expected, tally="minecraft:sugar_cane")))

    def test_no_plain_clay_gate_in_the_clay_skills(self):
        java = sources.CORE.parents[2] / "java/com/cybersicilian/exile_core"
        for location in ("skills/FieldCraft", "skills/Workshop", "skills/Hydrology",
                         "skills/OddJobsWaveEightPerks", "pottery/ClayFormingBlockEntity"):
            source = (java / (location + ".java")).read_text()
            self.assertIn("is(PotteryRegistry.CLAY)", source, location)
            self.assertNotRegex(source, r"\.is\((?:[\w.]+\.)?Items\.CLAY_BALL\)")

    def test_wheat_dough_stays_in_the_kitchen(self):
        recipe = sources.read(sources.DATA / "chiselsandbits/recipe/sealant.json")
        common = {"minecraft:slime_ball", "culturaldelights:rice_ball", "exile_core:congealed_blood"}
        dough = {"farmersdelight:wheat_dough", "create:dough"}
        w = pack(common | dough, groups={"exile_core:binders": common | dough, "c:foods/dough/wheat": dough})
        adhesive, honey = recipe["ingredients"]
        self.assertEqual(common, Tags(w).choices(adhesive))
        self.assertEqual({"item": "minecraft:honey_bottle"}, honey)
        self.assertEqual("chiselsandbits:sealant", recipe["result"]["id"])

    def test_brushable_coats_have_items_and_can_be_felted_together(self):
        entries = sources.read(sources.CORE / "data_maps/entity_type/brushable_coats.json")["values"]
        self.assertNotIn("minecraft:sheep", entries)
        assets = sources.CORE.parents[1] / "assets/exile_core"
        english = sources.read(assets / "lang/en_us.json")
        fibres = sources.entries(sources.read(sources.DATA / "exile_core/tags/item/felting_furs.json")["values"])
        for animal, row in entries.items():
            with self.subTest(animal=animal):
                mod = animal.split(":")[0]
                self.assertIn({"type": "neoforge:mod_loaded", "modid": mod}, row["neoforge:conditions"])
                product = row["value"]
                self.assertIn(product, fibres)
                if not product.startswith("exile_core:"):
                    continue
                item = product.split(":")[1]
                self.assertTrue(english["item.exile_core." + item])
                model = sources.read(assets / f"models/item/{item}.json")
                layer = model["textures"]["layer0"]
                self.assertEqual(f"exile_core:item/{item}", layer)
                png = (assets / f"textures/item/{item}.png").read_bytes()
                self.assertEqual(b"\x89PNG\r\n\x1a\n", png[:8])
                self.assertEqual((16, 16), (int.from_bytes(png[16:20], "big"), int.from_bytes(png[20:24], "big")))

    def test_a_chance_drop_cannot_replace_the_sand_or_the_iron(self):
        recipe = sources.read(sources.DATA / "exile_core/recipe/splashing/black_sand.json")
        self.assertEqual(1, routes.quantity(recipe, sources.SAND))
        self.assertEqual(0, routes.quantity(recipe, "chemlib:iron_oxide_dust"))
        self.assertEqual(1, routes.quantity(recipe, "chemlib:iron_oxide_dust", 0.5))
        self.assertEqual(0, routes.quantity(recipe, sources.SAND, 0.5))


if __name__ == "__main__":
    unittest.main()
