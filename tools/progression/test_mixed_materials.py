"""Controls for joint gains, constrained choices and costly processing steps."""
from collections import Counter
from fractions import Fraction
import json
from pathlib import Path
from importlib.util import find_spec
import unittest

from manufacturing.conservation import bills
from manufacturing.flows import Flow, closed, solve, verify_prices, verify_steps
from manufacturing.mixed import FILLED_MOLD, Network, assembly_yields, materials, mold_charge
from test_manufacturing import fixture, grid


class CertificateTest(unittest.TestCase):
    def test_only_replenishable_bills_can_pay_for_a_cycle(self):
        self.assertEqual([], closed([
            Flow("press", {"plank": 1, "chips": -3, "pitch": -1}),
            Flow("grind", {"plank": -1, "chips": 4}),
        ]))

    def test_a_rounding_error_cannot_hide_a_gain(self):
        epsilon = Fraction(1, 10**13)
        with self.assertRaises(ArithmeticError):
            verify_prices([Flow("drift", {"x": -1, "y": 1 + epsilon})], {"x": 1, "y": 1}, set())
        with self.assertRaises(ArithmeticError):
            verify_steps([(1, Flow("drift", {"x": -epsilon, "y": 1}))], set())
        with self.assertRaises(ArithmeticError):
            verify_steps([(1, Flow("selector only", {"choice": 1}))], {"choice"})

    def test_reports_the_smallest_integer_batch(self):
        cut = Flow("cut", {"timber": -1, "stick": 4})
        build = Flow("join", {"stick": -3, "timber": 1})
        witness = verify_steps([(Fraction(3, 7), cut), (Fraction(4, 7), build)], set())
        self.assertEqual([(3, cut), (4, build)], witness.steps)
        self.assertEqual({"timber": 1}, witness.surplus)

    def test_clay_mortar_does_not_increase_a_seared_refund(self):
        for fluid, limit in [("tconstruct:seared_stone", 833), ("tconstruct:molten_clay", 875)]:
            for bonus in [0, 1]:
                def melt(item, n):
                    return {"type": "tconstruct:melting", "ingredient": {"item": item},
                            "result": {"fluid": fluid, "amount": n}}

                rows = {"a:full": melt("m:block", 1000), "a:half": melt("m:slab", 500),
                        "a:wall": melt("m:brick_wall", limit + bonus),
                        "a:join": grid("m:brick_wall", 6, *(["m:block"] * 4), "m:slab", "m:slab",
                                       "minecraft:clay_ball")}
                if fluid.endswith("clay"):
                    rows["a:ball"] = melt("minecraft:clay_ball", 250)
                errors, counts = [], Counter()
                bills(fixture(["m:block", "m:slab", "m:brick_wall", "minecraft:clay_ball"], rows), errors, counts)
                self.assertEqual(1, counts["profile bills"])
                self.assertEqual(bool(bonus), bool(errors), (fluid, errors))

    def test_prepared_mortar_cannot_pay_for_recovered_clay(self):
        for amount in (833, 834):
            def melt(item, n):
                return {"type": "tconstruct:melting", "ingredient": {"item": item},
                        "result": {"fluid": "tconstruct:molten_clay", "amount": n}}

            rows = {"a:full": melt("m:block", 1000), "a:half": melt("m:slab", 500),
                    "a:wall": melt("m:brick_wall", amount),
                    "a:join": grid("m:brick_wall", 6, *(["m:block"] * 4), "m:slab", "m:slab",
                                   "#exile_core:mortar")}
            errors, counts = [], Counter()
            bills(fixture(["m:block", "m:slab", "m:brick_wall"], rows), errors, counts)
            self.assertEqual(1, counts["profile bills"])
            self.assertEqual(amount > 833, bool(errors), errors)

    def test_tripwire_hooks_pay_one_rod_for_the_pair(self):
        for refund in (20, 40):
            recipe = grid("minecraft:tripwire_hook", 2, "#c:rods/iron", "m:plank")
            melt = {"type": "tconstruct:melting", "ingredient": {"item": "minecraft:tripwire_hook"},
                    "result": {"tag": "c:molten_iron", "amount": refund}}
            inv = fixture(["minecraft:tripwire_hook", "minecraft:iron_ingot", "m:plank", "m:rod"],
                          {"a:hook": recipe, "b:recover": melt},
                          {"c:rods/iron": ["m:rod"], "c:ingots/iron": ["minecraft:iron_ingot"]})
            errors = []
            bills(inv, errors, Counter())
            self.assertEqual(refund == 40, bool(errors), errors)

    def test_hanging_sign_salvage_is_disjoint_and_includes_bonus_chips(self):
        root = Path(__file__).resolve().parents[2] / "datapacks/exile-progression/data"
        board, canvas = "exile_core:board_hanging_signs", "farmersdelight:hanging_canvas_signs"
        light = json.loads((root / "exile_core/tags/item/board_hanging_signs.json").read_text())
        boards = {v["id"] for v in light["values"]}
        self.assertTrue({"framedblocks:framed_hanging_sign", "bloomingnature:cactus_hanging_sign"} <= boards)
        cloth = {"farmersdelight:hanging_canvas_sign", "farmersdelight:black_hanging_canvas_sign"}
        whole = {"minecraft:oak_hanging_sign"}
        all_signs = whole | cloth | boards
        tags = fixture(all_signs, {}, {board: boards, canvas: cloth, "minecraft:hanging_signs": all_signs}).tags
        for name, stock, budget in [
            ("createdieselgenerators/recipe/crushing/wood_chip_hanging_signs", whole, 6 * 32),
            ("exile_core/recipe/recycling/board_hanging_signs", boards, 6 * 8),
            ("exile_core/recipe/recycling/canvas_hanging_signs", cloth, 4 * 32),
        ]:
            recipe = json.loads((root / (name + ".json")).read_text())
            self.assertEqual(stock, tags.choices(recipe["ingredients"][0]), name)
            chips = sum(r.get("count", 1) for r in recipe["results"] if r["id"] == "createdieselgenerators:wood_chip")
            self.assertGreater(chips, 0)
            self.assertLessEqual(6 * chips, budget, name)

    def test_weighted_assembly_is_one_draw_with_a_cost_per_loop(self):
        first = {"item": "m:plate"}
        part = {"item": "m:axle"}
        reusable = {"type": "create:deploying", "ingredients": [first, {"tag": "m:tools"}],
                    "keep_held_item": True}
        row = {"type": "create:sequenced_assembly", "loops": 3, "ingredient": first,
               "sequence": [reusable, {"type": "create:deploying", "ingredients": [first, part]}],
               "results": [{"id": "m:gear", "count": 2, "chance": 90}, {"id": "m:scrap", "chance": 10}]}
        self.assertEqual([first, part, part, part], materials(row))
        self.assertEqual({"m:gear": Fraction(9, 5), "m:scrap": Fraction(1, 10)}, dict(assembly_yields(row)))

    def test_uncosted_casts_and_melts_are_in_the_totals(self):
        iron = {"tag": "c:molten_iron", "amount": 90}
        mold = {"type": "tconstruct:casting_table", "fluid": iron, "result": "m:bar"}
        rows = {
            "a:melt": {"type": "tconstruct:melting", "ingredient": {"tag": "m:unknown"}, "result": iron},
            "b:cast": {**mold, "cast_consumed": True, "cast": {"item": "m:missing"}},
            "c:custom": {**mold, "result": {"id": "m:bar", "material": "m:inlay"}},
            "d:unavailable": {**mold, "result": "m:missing"},
            "e:bar": mold,
        }
        net = Network(fixture(["m:bar"], rows)).compile()
        self.assertEqual(1, net.count["foundry"])
        self.assertEqual({"unresolved foundry stock": 3, "component-dependent cast": 1}, net.skipped)

    def test_mould_tint_does_not_change_the_metal(self):
        def filled(fluid):
            return {"id": FILLED_MOLD, "components": {"exile_tinkers:mold_fluid": fluid, "minecraft:dyed_color": {}}}

        iron = filled("tconstruct:molten_iron")
        match = {"type": "neoforge:components", "items": FILLED_MOLD,
                 "components": {"exile_tinkers:mold_fluid": "tconstruct:molten_iron"}}
        self.assertEqual(mold_charge(iron), mold_charge(match))
        self.assertNotEqual(mold_charge(iron), mold_charge(filled("tconstruct:molten_gold")))
        self.assertIsNone(mold_charge({**match, "strict": True}))
        iron["components"]["other:state"] = 42
        self.assertIsNone(mold_charge(iron))

    def test_process_fluids_and_unresolved_stock_are_not_free(self):
        inv = fixture(["m:log"], {"a": grid("m:log", 2, "m:log", "#m:unknown"),
                                   "b": {"type": "create:mixing", "ingredients": [
                                       {"item": "m:log"}, {"amount": 500, "fluid": "m:oil"}],
                                       "results": [{"id": "m:log", "count": 2}]}})
        net = Network(inv).compile()
        self.assertFalse(net.fixed)
        self.assertEqual(2, sum(net.skipped.values()))


@unittest.skipUnless(find_spec("scipy"), "optional material solver needs SciPy")
class MixedTest(unittest.TestCase):
    def test_stair_stock_cannot_pay_for_two_blocks_and_two_slabs(self):
        stair, block, slab, tag = "m:brick_stairs", "m:brick_block", "m:brick_slab", "m:profiles"
        # A slab in the input tag would already double itself at the saw, masking the joint cycle.
        tags = {tag: [stair, block], "minecraft:stairs": [stair], "minecraft:slabs": [slab]}
        for screened in [False, True]:
            slot = {"tag": tag}
            if screened:
                slot = {"type": "neoforge:difference", "base": slot,
                        "subtracted": [{"tag": "minecraft:stairs"}, {"tag": "minecraft:slabs"}]}

            def cut(result, n):
                return {"type": "minecraft:stonecutting", "ingredient": slot, "result": {"id": result, "count": n}}

            rows = {"x:stair": grid(stair, 4, block, block, slab, slab),
                    "y:whole": cut(block, 1), "z:halves": cut(slab, 2)}
            net = Network(fixture([stair, block, slab], rows, tags)).compile()
            finding = solve(net.fixed, net.virtual).finding
            self.assertEqual(not screened, bool(finding))
            if finding:
                self.assertTrue(set(rows) <= {step.name for _, step in finding.steps})

    def test_mould_may_be_drained_or_quenched_without_refunding_both(self):
        mold, metal, ingot = "molten_metals:ingot_mold", "oritech:still_molten_adamant", "m:ingot"
        held = {"exile_tinkers:mold_fluid": metal}
        item = {"type": "neoforge:components", "items": FILLED_MOLD, "components": held}
        for amount, count in [(90, 1), (91, 1), (90, 2)]:
            rows = {
                "a:fill": {"type": "create:filling", "ingredients": [
                    {"item": mold}, {"type": "neoforge:tag", "tag": "c:molten_adamant", "amount": 90}],
                    "results": [{"id": FILLED_MOLD, "components": held}]},
                "b:empty": {"type": "create:emptying", "ingredients": [item],
                            "results": [{"id": mold}, {"id": metal, "amount": amount}]},
                "c:quench": {"type": "create:splashing", "ingredients": [item],
                             "results": [{"id": ingot, "count": count}, {"id": mold}]},
                "d:melt": {"type": "create:mixing", "ingredients": [{"item": ingot}],
                           "results": [{"id": metal, "amount": 90}]},
            }
            net = Network(fixture([mold, ingot, FILLED_MOLD], rows)).compile()
            self.assertEqual(4, len(net.fixed))
            self.assertFalse(net.skipped)
            self.assertEqual(amount > 90 or count > 1, bool(solve(net.fixed, net.virtual).finding))

    def test_reversible_joint_products_and_a_better_refund(self):
        rows = [Flow("split", {"bar": -1, "chip": 2, "ring": 1})]
        for take in (1, 2, 3):
            candidate = rows + [Flow("fold", {"chip": -take, "ring": -1, "bar": 1})]
            self.assertEqual(take == 1, bool(solve(candidate, set()).finding))

    def test_input_and_output_alternatives_do_not_grant_a_free_swap(self):
        rows = {"a": grid("m:red", 2, "m:blue"),
                "b": {"type": "immersiveengineering:metal_press", "input": {"tag": "m:dyes"},
                      "result": {"id": "m:paint"}},
                "c": {"type": "immersiveengineering:crusher", "input": {"item": "m:ore"},
                      "result": {"tag": "m:dyes"}}}
        tags = {"m:dyes": ["m:red", "m:blue"]}
        net = Network(fixture([*tags["m:dyes"], "m:paint", "m:ore"], rows, tags)).compile()
        self.assertFalse(solve(net.fixed, net.virtual).finding)

    def test_probabilistic_byproduct_on_a_returned_input_is_a_gain(self):
        rows = {"test:dig": {"type": "farmersdelight:cutting", "ingredients": [{"item": "minecraft:gravel"}],
                             "result": [{"item": {"id": "minecraft:gravel"}},
                                        {"chance": 0.1, "item": {"id": "minecraft:flint"}}]}}
        net = Network(fixture(["minecraft:flint", "minecraft:gravel"], rows)).compile()
        self.assertFalse(solve(net.fixed, net.virtual).finding)
        self.assertIn("minecraft:flint", solve(net.expected, net.virtual).finding.surplus)

    def test_recast_stairs_across_three_cost_units(self):
        for fluid, block_value in [("tconstruct:molten_clay", 1000), ("tconstruct:seared_stone", 1000),
                                   ("tconstruct:scorched_stone", 1000), ("c:molten_copper", 200),
                                   ("tconstruct:molten_quartz", 400)]:
            for pieces in (3, 4):
                rows = {
                    "m:pour": {"type": "tconstruct:casting_basin", "result": "m:block",
                               "fluid": {"tag": fluid, "amount": block_value}},
                    "m:slabs": grid("m:slab", 2, "m:block"),
                    "m:stairs": grid("m:stairs", 4, "m:block", "m:block", "m:slab", "m:slab"),
                    "m:return": {"type": "tconstruct:melting", "ingredient": {"item": "m:stairs"},
                                 "result": {"fluid": fluid, "amount": pieces * block_value // 4}},
                }
                net = Network(fixture(["m:stairs", "m:block", "m:slab"], rows)).compile()
                self.assertEqual(pieces == 4, bool(solve(net.fixed, net.virtual).finding), (fluid, pieces))

    def test_iron_and_timber_can_pay_one_anothers_costs(self):
        # Each recipe spends two kinds of stock. Neither can fund itself on its own.
        for hooks, chips in [(40, 31), (20, 31), (40, 7), (20, 7)]:
            rows = [Flow("bend and melt", {"iron": 2 * hooks - 45, "chip": -11}),
                    Flow("frame and shred", {"iron": -220, "chip": 6 * chips - 60})]
            self.assertEqual(hooks == 40 and chips == 31, bool(solve(rows, set()).finding))

    def test_consumed_cast_is_real_stock(self):
        rows = {
            "m:pour": {"type": "tconstruct:casting_table", "cast_consumed": True, "cast": {"item": "m:sand"},
                       "fluid": {"tag": "c:molten_zinc", "amount": 90}, "result": "m:bar"},
            "m:melt": {"type": "tconstruct:melting", "ingredient": {"item": "m:bar"},
                       "result": {"fluid": "tconstruct:molten_zinc", "amount": 91}},
        }
        net = Network(fixture(["m:bar", "m:sand"], rows)).compile()
        self.assertFalse(solve(net.fixed, net.virtual).finding)

    def test_an_ingot_and_a_reusable_cast_cannot_pay_twice(self):
        for cost in (45, 44):
            rows = {"m:melt": {"type": "tconstruct:melting", "ingredient": {"item": "m:ingot"},
                               "result": {"tag": "c:molten_tin", "amount": 90}},
                    "m:pour": {"type": "tconstruct:casting_table", "cast": {"item": "m:cast"},
                               "fluid": {"fluid": "tconstruct:molten_tin", "amount": cost}, "result": "m:rod"},
                    "m:fold": grid("m:ingot", 1, "m:rod", "m:rod")}
            net = Network(fixture(["m:cast", "m:ingot", "m:rod"], rows)).compile()
            self.assertEqual(cost < 45, bool(solve(net.fixed, net.virtual).finding))


if __name__ == "__main__":
    unittest.main()
