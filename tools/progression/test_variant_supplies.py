"""Offline checks for regional substitutions. Run check_variant_supplies.py against real providers too."""
from __future__ import annotations

from collections import Counter
import unittest

from check_duplicate_recipes import match_multiset
import check_variant_supplies as supplies
from ingredient_rewrite import Entry
import petals
from test_manufacturing import fixture, grid


def batch(name):
    return supplies.read(supplies.DATA / "exile_core/recipe" / (name + ".json"))


def sources(name):
    return supplies.entries(supplies.read(supplies.DATA / "exile_core/tags/item" / (name + ".json"))["values"])


def craft(row, ingredients, groups):
    """Every physical ingredient must occupy its own slot."""
    slots = supplies.slots(row)
    return match_multiset(slots, ingredients, lambda slot, i:
                          i in groups[slot["tag"]] if "tag" in slot else i == slot["item"])


class Flowers(unittest.TestCase):
    def test_hydroangeas_colours_and_yields(self):
        blue = "minecraft:cornflower"
        bluebell = "bloomingnature:bluebell"
        pitcher = "minecraft:pitcher_plant"
        green = "minecraft:green_dye"
        groups = {"exile_core:petal_sources/" + colour: sources("petal_sources/" + colour)
                  for colour in ("blue", "cyan")}
        groups["c:dyes/green"] = {green}
        for key, inputs, colour in (
            ("blue", [bluebell, blue], "blue"),
            ("cyan", [pitcher, pitcher], "cyan"),
            ("cyan_from_blue", [green, bluebell], "cyan"),
        ):
            recipe = batch("petals/" + key)
            self.assertTrue(craft(recipe, inputs, groups))
            self.assertEqual({"id": "botania:" + colour + "_mystical_petal", "count": 2}, recipe["result"])
            self.assertFalse(craft(recipe, [blue], groups))
            self.assertFalse(craft(recipe, [blue, pitcher], groups))
            self.assertFalse(craft(recipe, ["botania:blue_mystical_petal", green], groups))

    def test_no_mystical_recycling_or_colour_drift(self):
        palette = {}
        for path, row in petals.recipes():
            self.assertEqual(row, supplies.read(path))
            if path.parent != petals.WILD or path.stem == "cyan_from_blue":
                continue
            colour = path.stem
            self.assertEqual(row["result"]["count"], len(row["ingredients"]))
            self.assertEqual(row["result"]["id"], "botania:" + colour + "_mystical_petal")
            for item in sources("petal_sources/" + colour):
                self.assertFalse(item.startswith("botania:"))
                self.assertNotIn(item, palette)
                palette[item] = colour
        self.assertEqual("white", palette["minecraft:lily_of_the_valley"])

    def test_both_apothecary_paths_open_the_same_tab(self):
        root = supplies.read(supplies.CORE / "advancement/botany/root.json")
        trigger = root["criteria"]["c0"]["conditions"]
        self.assertEqual(1, trigger["count"])
        for suffix in ("_mystical_flower", "_mystical_petal", "_shimmering_mushroom"):
            self.assertIn("botania:*" + suffix, trigger["match"].split("|"))

    def test_reports_new_dye_flowers_but_skips_disabled_recipes_and_shrubs(self):
        flowers = {"test:blue_star", "test:blue_shrub", "hexalia:nightshade_bush"}
        inv = fixture(flowers, {k: grid("minecraft:blue_dye", 1, k) for k in flowers},
                      {"minecraft:flowers": flowers})
        inv.pack.last = {}
        inv.pack.enabled = lambda r: r != inv.pack.recipes["test:blue_shrub"]
        self.assertEqual([("test:blue_star", "blue")], list(supplies.dye_flowers(inv.pack, inv.tags)))


class Harvest(unittest.TestCase):
    def test_survey_counts_enabled_recipes_once_and_keeps_empty_sources(self):
        a, b = "test:grain", "test:oilseed"
        recipes = {
            "test:bread": grid("test:loaf", 1, a, a),
            "test:flour": {"ingredients": [{"type": "neoforge:difference",
                             "base": {"tag": "test:crops"}, "subtracted": {"item": b}}]},
            "test:liquid": {"ingredients": [{"tag": "test:crops", "amount": 1000}, {"id": b, "amount": 25}]},
            "test:cast": {"cast": {"item": a}, "fluid": {"tag": "test:crops", "amount": 100}},
            "test:disabled": grid("test:food", 1, b),
            "test:uncertain": grid("test:paste", 1, b),
        }
        inv = fixture({a, b}, recipes, {"test:crops": {a, b}})
        inv.pack.disabled = {"test:disabled"}
        inv.pack.enabled = lambda row: row != recipes["test:uncertain"]
        sources = [("test:blocks/crop", "Seed", a), ("test:blocks/shrub", "Seed", b),
                   ("test:entities/beast", "Beast", "")]
        rows = list(supplies.survey_rows(inv.pack, inv.tags, sources))
        self.assertEqual([(a, 3, "test:bread", "Seed", "test:blocks/crop"),
                          ("", 0, "", "Beast", "test:entities/beast"),
                          (b, 0, "", "Seed", "test:blocks/shrub")], rows)

    def test_self_drops_are_consumed(self):
        shears = {"condition": "minecraft:match_tool", "predicate": {"items": ["minecraft:shears"]}}
        row = {"type": "minecraft:item", "name": "test:field_grass", "conditions": [shears]}
        bushes = {"pools": [{"entries": [{"type": "minecraft:alternatives", "children": [row]}]}]}
        self.assertEqual([], list(supplies.hand_drops(bushes)))
        row["conditions"] = [{"condition": "neoforge:can_item_perform_ability", "ability": "shears_dig"}]
        self.assertEqual([], list(supplies.hand_drops(bushes)))
        row["conditions"] = []
        self.assertEqual(["test:field_grass"], list(supplies.hand_drops(bushes)))
        cuts = sources("grass_cuttings")
        self.assertTrue({"bloomingnature:cattail", "bloomingnature:dry_grass", "exile_wilderness:kitegrass"} <= cuts)
        self.assertIn("tconstruct:blood_slime_fern", cuts)
        self.assertNotIn("spawn:short_windswept_grass", cuts)
        self.assertEqual({"count": 1, "id": "exile_tinkers:plant_fibre"}, batch("fibre_from_cuttings")["result"])

    def test_different_slot_requirements_are_not_one_shared_job(self):
        items = {"test:flower", "test:mushroom"}
        inv = fixture(items, {}, {"test:caps": items})
        self.assertFalse(supplies.receives(inv.tags, grid("test:dish", 1, *items), items))
        self.assertTrue(supplies.receives(inv.tags, grid("test:dish", 1, "#test:caps"), items))
        self.assertFalse(supplies.receives(inv.tags, grid("test:dish", 1, "#test:caps"), items, 2))

    def test_overlaps_are_detected_even_with_different_tags(self):
        for inventory, item, path, rival, size in (
            ("petal_sources/yellow", "minecraft:sunflower", "petals/yellow", "spawn:sunflower_seeds", 2),
            ("grass_cuttings", "bloomingnature:cattail", "fibre_from_cuttings", "minecraft:stick", 2),
            ("grass_cuttings", "bloomingnature:reed", "fibre_from_cuttings", "quark:thatch", 4),
        ):
            recipe = "exile_core:" + path
            tag = "exile_core:" + inventory
            recipes = {recipe: batch(path), "test:other": grid(rival, 3, *([item] * size))}
            inv = fixture(sources(inventory), recipes, {tag: sources(inventory)})
            inv.pack.rewrites = []
            self.assertEqual([], list(supplies.supply_grids(inv.pack, inv.tags)))
            recipes[recipe] = grid(recipes[recipe]["result"]["id"], 2, *(["#" + tag] * size))
            self.assertTrue(any("test:other" in s for s in supplies.supply_grids(inv.pack, inv.tags)))

    def test_generated_skyroot_hive_keeps_its_grid(self):
        role = "exile_core/exile/ingredient_roles/workshop_planks.json"
        hive = "minecraft:beehive"
        sky = "everycomp:faf/aether/skyroot_beehive"
        board = "aether:skyroot_planks"
        plank = "minecraft:planks"
        common = "exile_core:workshop_planks"
        self.assertNotIn(hive, supplies.read(supplies.DATA / role)["recipes"])

        def beehive(output, wood):
            return {"type": "minecraft:crafting_shaped", "result": {"id": output},
                    "pattern": ["AAA", "BBB", "AAA"], "key": {"A": wood, "B": {"item": "minecraft:honeycomb"}}}

        swap = {"type": "moonlight:block_type_swap", "from": "minecraft:spruce", "to": "aether:skyroot",
                "block_type": "minecraft:wood_type", "ingredient": {"item": "minecraft:spruce_planks"}}
        items = {board, "minecraft:oak_planks", "minecraft:honeycomb"}
        recipes = {hive: beehive(hive, {"tag": common}), sky: beehive(sky, swap)}
        inv = fixture(items, recipes, {plank: {"minecraft:oak_planks"}, common: items - {"minecraft:honeycomb"}})
        inv.pack.original[hive] = beehive(hive, {"tag": plank})
        inv.pack.rewrites = [Entry(hive, "role", role, "#" + plank, "#" + common, True)]
        self.assertTrue(any(sky in s for s in supplies.supply_grids(inv.pack, inv.tags)))

    def test_missing_mill_and_oil_collision_are_detected(self):
        grain = "farm_and_charm:barley"
        flour = batch("milling/field_grains")
        entries = {"test:mill": flour}
        inv = fixture({grain}, entries, {"exile_core:" + tag: {grain} for tag in
                                        ("flour_grains", "alternative_grains", "quern_grain")})
        def findings():
            return [m for m in supplies.kitchen(inv.pack, inv.tags, Counter()) if m.startswith(grain + " needs")]
        self.assertFalse(findings())
        entries["test:oil"] = {"type": "create:milling", "ingredients": [{"item": grain}],
                               "results": [{"id": "test:oil"}]}
        self.assertTrue(findings())
        entries.clear()
        self.assertTrue(findings())


if __name__ == "__main__":
    unittest.main()
