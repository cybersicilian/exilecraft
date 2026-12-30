"""Negative controls for the offline pack checks. No server or development classpath required."""
import copy
import json
from pathlib import Path
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest
from unittest.mock import patch

from check_duplicate_recipes import match_multiset, overlaps
from manufacturing.checks import availability, bypasses, reachable
from manufacturing.commerce import Economy
from manufacturing.conflicts import collisions
from manufacturing.conservation import examine, gains, split
from manufacturing.families import family_of
from manufacturing.inventory import Inventory
from manufacturing.generated import add_generated


def grid(item, count, *parts):
    return {"type": "minecraft:crafting_shapeless", "result": {"id": item, "count": count},
            "ingredients": [{"tag": i[1:]} if i.startswith("#") else {"item": i} for i in parts]}


def fixture(items, recipes, tags=None, prior=None):
    tags = {t.replace(":", ":item/", 1): set(members) for t, members in (tags or {}).items()}
    pack = SimpleNamespace(items=set(items), tags=tags, resolve=lambda t: tags.get(t, set()),
                           recipes=recipes, original={}, cut={}, possible=lambda row: True, enabled=lambda row: True)
    return Inventory(pack, prior or {})


EMPTY = SimpleNamespace(items={})


class TransformTest(unittest.TestCase):
    def test_captured_species_preserves_the_insert_and_the_real_target(self):
        inv = fixture({"trees:cedar_planks", "everycomp:c/trees/cedar_window"}, {},
                      {"c:glass_blocks/colorless": {"minecraft:glass"}})
        swap = {"type": "moonlight:block_type_swap", "from": "minecraft:oak", "to": "trees:cedar",
                "ingredient": {"item": "minecraft:oak_planks"}}
        self.assertEqual({"trees:cedar_planks"}, inv.tags.choices(swap))
        swap["ingredient"] = {"tag": "c:glass_blocks/colorless"}
        self.assertEqual({"minecraft:glass"}, inv.tags.choices(swap))
        swap["ingredient"] = {"item": "create:oak_window"}
        self.assertEqual({"everycomp:c/trees/cedar_window"}, inv.tags.choices(swap))
        swap["to"] = "missing:pine"
        self.assertIs(swap, inv.tags.species(swap))

    def test_two_captures_cannot_silently_overwrite_a_recipe(self):
        with TemporaryDirectory() as d:
            root = Path(d)
            for mod in ("one", "two"):
                path = root / mod / "data/other/recipe/generated/fir.json"
                path.parent.mkdir(parents=True)
                path.write_text(json.dumps(grid("mod:fir_slabs", 2, "mod:fir")))
            with self.assertRaisesRegex(ValueError, "other:generated/fir"):
                add_generated(root, root)

    def test_ids_can_lie(self):
        self.assertEqual("boats", family_of("everycomp:boats/forest/elm_boat"))
        self.assertEqual("mechanics", family_of("create:crushing_wheel"))
        self.assertIsNone(family_of("meadow:goat_cheese_wheel"))
        inv = fixture(["minecraft:bucket", "test:elm_planks", "everycomp:x/elm_boat"], {
            "a:bypass": grid("minecraft:bucket", 1, "minecraft:iron_ingot"),
            "a:different_name": {"type": "minecraft:stonecutting", "ingredient": {"item": "test:elm_planks"},
                                 "result": {"id": "everycomp:x/elm_boat"}},
            "a:assembly": {"type": "create:mechanical_crafting", "key": {"i": {"item": "minecraft:iron_ingot"}},
                           "pattern": ["i i", " i "], "result": {"id": "minecraft:bucket"}},
        })
        findings = bypasses(inv)
        self.assertEqual(2, len(findings))
        self.assertTrue(any("a:different_name" in s for s in findings))
        self.assertFalse(any("a:assembly" in s for s in findings))

    def test_recolour_and_prepared_stock_are_not_free_stock(self):
        pane = "minecraft:red_stained_glass_pane"
        inv = fixture([pane, "minecraft:glass_pane", "minecraft:red_dye"], {
            "other:variant": grid(pane, 8, *(["minecraft:glass_pane"] * 8), "minecraft:red_dye"),
        })
        self.assertEqual([], bypasses(inv))
        self.assertEqual([], examine(inv, EMPTY)[0])
        inv.pack.recipes["other:variant"]["ingredients"].pop(0)
        self.assertTrue(any("1750" in s for s in examine(inv, EMPTY)[0]))

    def test_no_recipe_or_retired_ingredient(self):
        r = grid("minecraft:bucket", 1, "#c:rods/iron")
        missing = fixture(["minecraft:bucket"], {}, prior={"old:bucket": r})
        self.assertTrue(any("Lost" in m for m in availability(missing)))
        dead = fixture(["minecraft:bucket", "x:rod"], {"new:bucket": r}, {"c:rods/iron": ["x:rod"]})
        self.assertEqual([], availability(dead))
        dead.pack.cut["x:rod"] = "cut"
        self.assertTrue(any("live choice" in m for m in availability(dead)))

    def test_cycles_and_future_components_cannot_seed_the_tool_station(self):
        inv = fixture(["a:rod", "a:peg", "a:log"], {
            "x:rod": grid("a:rod", 1, "a:peg"), "x:peg": grid("a:peg", 1, "a:rod"),
        })
        with patch("manufacturing.checks.ledger_acts", return_value={"a:rod": 1}):
            self.assertNotIn("a:rod", reachable(inv, {"a:log"}, 1, {"hand"}))
            self.assertNotIn("a:rod", reachable(inv, {"a:peg"}, 0, {"hand"}))
            self.assertIn("a:rod", reachable(inv, {"a:peg"}, 1, {"hand"}))


class SharedGridTest(unittest.TestCase):
    def test_shapeless_fittings_match_once_even_with_shared_tags(self):
        # The first two slots compete for oak. A viable match moves one of them to pine.
        timber = [{"oak", "pine"}, {"oak", "fir"}, {"fir", "birch"}]
        self.assertTrue(match_multiset(timber, [{"oak"}, {"pine"}, {"fir"}], overlaps))
        self.assertFalse(match_multiset(timber, [{"oak"}, {"birch"}, {"birch"}], overlaps))
        boards = [{"oak"}] * 8
        self.assertFalse(match_multiset(boards + [{"peg"}], boards + [{"screw"}], overlaps))

    @staticmethod
    def shaped(product, pattern, *items, powered=False):
        return {"type": "create:mechanical_crafting" if powered else "minecraft:crafting_shaped",
                "result": {"id": product}, "pattern": pattern.split("/"), "accept_mirrored": False,
                "key": {str(i): {"tag": v[1:]} if v.startswith("#") else {"item": v}
                        for i, v in enumerate(items)}}

    def test_crafter_checks_mirrored_bench_recipes_before_its_own(self):
        tags = {"minecraft:planks": {"test:pine_planks", "test:oak_planks"}}
        bench = self.shaped("test:sawhorse", "00/1 ", "#minecraft:planks", "minecraft:stick")
        machine = self.shaped("test:pine_desk", "00/ 1", "test:pine_planks", "minecraft:stick", powered=True)
        prior = {"test:horse": bench}
        rows = {**prior, "exile_core:workshop/test/desk": machine}
        self.assertEqual(["intercepted"], [r[0] for r in collisions(fixture([], rows, tags, prior), prior)])
        machine["pattern"] = [" 1", "00"]
        self.assertFalse(collisions(fixture([], rows, tags, prior), prior))

    def test_powered_patterns_share_iron_but_do_not_mirror(self):
        deco, tfmg = "createdeco:industrial_iron_ingot", "tfmg:cast_iron_ingot"
        tags = {"c:ingots/industrial_iron": {deco}, "c:ingots/cast_iron": {tfmg}}
        first = self.shaped("createdeco:industrial_iron_ladder", "00/0 ", deco, powered=True)
        second = self.shaped("tfmg:cast_iron_ladder", "00/ 0", tfmg, powered=True)
        rows = {"test:deco": first, "test:tfmg": second}
        self.assertFalse(collisions(fixture([], rows, tags), {}))
        second["pattern"] = first["pattern"]
        self.assertEqual(["overlap"], [r[0] for r in collisions(fixture([], rows, tags), {})])

    def test_skyroot_wool_overlaps_the_slab_tag_for_one_species(self):
        tags = {"minecraft:wool": {"test:red_wool", "test:white_wool"},
                "minecraft:wooden_slabs": {"test:oak_slab", "test:skyroot_slab"}}
        first = self.shaped("test:skyroot_stool", "000/111", "#minecraft:wool", "test:skyroot_slab")
        second = self.shaped("test:red_stool", "000/111", "test:red_wool", "#minecraft:wooden_slabs")
        rows = {"test:sky": first, "test:red": second}
        self.assertEqual(["overlap"], [r[0] for r in collisions(fixture([], rows, tags), {})])
        self.assertFalse(collisions(fixture([], rows, tags, rows), rows))


class RecoveryTest(unittest.TestCase):
    def test_pressed_slab_composter_crusher_loop(self):
        for chips, safe in [(4, False), (8, True), (9, True)]:
            slab, board, waste, bin_ = "d:chip_wood_slab", "d:chip_wood_block", "d:wood_chip", "minecraft:composter"
            inv = fixture([slab, board, waste, bin_], {
                "d:press": grid(board, 1, *([waste] * chips)),
                "d:saw": grid(slab, 4, board, board, "#exile_core:tools/saws"),
                "d:bin": grid(bin_, 1, *(["#minecraft:wooden_slabs"] * 7)),
                "d:mill": {"type": "create:crushing", "ingredients": [{"item": bin_}],
                           "results": [{"id": waste, "count": 27}, {"id": waste, "chance": 0.5}]}
            }, {"minecraft:wooden_slabs": [slab]})
            issues, _ = examine(inv, EMPTY)
            self.assertEqual(safe, not issues)
            if not safe:
                self.assertIn("55/28x", issues[0])
                self.assertIn("27/14x", examine(inv, EMPTY, weighted=False)[0][0])

    def test_gold_cast_and_crucible_share_millibuckets(self):
        inv = fixture(["a:iron_rod"], {
            "a:cast": {"type": "tconstruct:casting_table", "fluid": {"tag": "c:molten_iron", "amount": 40},
                       "result": {"tag": "c:rods/iron"}},
        }, {"c:rods/iron": ["a:iron_rod"]})
        inv.recovery_rows = [("a:crucible", {"type": "tconstruct:melting", "ingredient": {"item": "a:iron_rod"},
                                             "result": {"fluid": "tconstruct:molten_iron", "amount": 45}})]
        self.assertIn("recovers 45", examine(inv, EMPTY)[0][0])

    def test_melting_yield_comes_from_the_current_pack(self):
        for n, refund, safe in [(18, 30, True), (19, 30, False), (18, 31, False)]:
            with self.subTest(n=n, refund=refund):
                inv = fixture(["minecraft:rail", "minecraft:iron_ingot", "minecraft:stick"], {
                    "x:make": {"type": "create:mechanical_crafting", "pattern": ["I I", "ISI", "I I"],
                               "key": {"I": {"item": "minecraft:iron_ingot"}, "S": {"item": "minecraft:stick"}},
                               "result": {"id": "minecraft:rail", "count": n}},
                    "x:reclaim": {"type": "tconstruct:melting", "ingredient": [{"item": "minecraft:rail"}],
                                  "result": {"tag": "c:molten_iron", "amount": refund}},
                })
                self.assertEqual(safe, not examine(inv, EMPTY)[0])

    def test_power_and_cutting_get_credit_for_what_they_paid(self):
        glass, pane = "minecraft:glass", "minecraft:glass_pane"
        for n, safe in [(20, True), (24, True), (25, False)]:
            row = {"type": "create:cutting", "ingredients": [{"item": glass}] * 6,
                   "results": [{"item": {"id": pane, "count": n}}]}
            inv = fixture([glass, pane], {"other:mill": row})
            self.assertEqual(n, inv.after[pane][0].count)
            self.assertEqual(safe, not examine(inv, EMPTY)[0])

    def test_feedback_can_cross_a_chipped_group_and_a_tag(self):
        a, b, c = "x:axle", "x:oak_axle", "x:shaft"
        for n, safe in [(2, True), (3, False)]:
            recipes = {
                "chip:colors": {"type": "chipped:workbench", "ingredients": [{"tag": "x:axles"}]},
                "mill:cut": {"type": "create:cutting", "ingredients": [{"item": b}],
                             "results": [{"id": c, "count": n}]},
                "other:assemble": grid(a, 1, "#x:shafts", "#x:shafts"),
            }
            inv = fixture([a, b, c], recipes, {"x:axles": [a, b], "x:shafts": [c]})
            problems, stats = examine(inv, EMPTY)
            self.assertEqual(1, stats["decorative groups"])
            self.assertEqual(safe, not problems)
            if not safe:
                self.assertIn("3/2x", problems[0])

    def test_disconnected_items_do_not_share_a_cycle(self):
        g = {"a": {"b": (1, "ab")}, "b": {"a": (1, "ba"), "c": (2, "bc")}, "c": {}}
        self.assertEqual({frozenset("ab"), frozenset("c")}, {frozenset(c) for c in split(g)})
        self.assertIsNone(gains(g, {"a", "b"}))


class EconomyTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.original = Economy.read()

    def test_actual_stock(self):
        self.assertEqual([], self.original.check())

    def test_optional_inventory_requires_the_whole_set(self):
        basic = Economy.read(present=lambda _: False)
        partial = Economy.read(present=lambda i: i != "exile_core:brass_foil")
        full = Economy.read(present=lambda _: True)
        self.assertEqual([], basic.check())
        self.assertEqual([], full.check())
        self.assertEqual(basic.orders, partial.orders)
        self.assertEqual(set(full.orders) - set(basic.orders), set(basic.absent))
        self.assertEqual(6, len(basic.absent))
        for market in (basic, full):
            uses = market.orders["redstone_contacts"]["make"]["from"]
            self.assertEqual("copper_springs" in market.goods, "copper_springs" in uses)

    def test_broken_bill_and_missing_trade(self):
        market = copy.deepcopy(self.original)
        market.orders["pegs"]["make"]["from"] = {"frames": 4}
        market.orders["frames"]["make"]["from"] = {"pegs": 20}
        market.orders["panes"]["buyers"] = {}
        market.goods["hinges"]["min_act"] = 3
        market.goods["iron_sheet"]["base_value"] = 1
        problems = "\n".join(market.check())
        for problem in ("pegs has no complete", "frames has no complete", "panes has missing",
                        "iron_sheet intake", "opens before hinges"):
            self.assertIn(problem, problems)

    def test_renaming_outputs_cannot_merge_shelf_prices(self):
        market = copy.deepcopy(self.original)
        market.items["brass_sheet"] = market.items["iron_sheet"]
        self.assertTrue(any("can be sold as" in s for s in market.check()))


if __name__ == "__main__":
    unittest.main()
