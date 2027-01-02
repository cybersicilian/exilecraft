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
from manufacturing.conservation import examine, gains, split, stacks
from manufacturing.families import family_of
from manufacturing.inventory import Inventory
from manufacturing.generated import add_generated
from manufacturing.stock import joinery_routes, stock_routes, work_finishes
import workshop_stock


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

    def test_workshop_and_joinery_products_must_appear_in_the_export(self):
        for item, family in [
            ("everycomp:sd/iceandfire/dreadwood_half_drawers_1", "joinery"),
            ("everycomp:mcp/iceandfire/dreadwood_planks_path", "joinery"),
            ("everycomp:q/vinery/dark_cherry_hedge", "joinery"),
            ("immersiveengineering:stairs_treated_wood_horizontal", "joinery"),
            ("neovitae:dungeon_brick_slab_st", "joinery"),
            ("nuclearscience:radiationshieldingtrapdoor", "metal"),
            ("supplementaries:vinery/way_sign_dark_cherry", "signs"),
            ("camping:sleeping_bag_yellow", "textiles"),
            ("immersiveengineering:wirecoil_copper_ins", "signals"),
            ("create:metal_bracket", "metal"),
            ("petrolsparts:shaft_half", "mechanics"),
            ("minecraft:brick", "pottery"),
            ("minecraft:stone_bricks", "joinery"),
        ]:
            self.assertEqual(family, family_of(item), item)
        for path in ("workshop/demo", "joinery/assembly/demo"):
            row = grid("mod:unnamed", 1, "mod:stock")
            inv = fixture(["mod:unnamed", "mod:stock"], {"exile_core:" + path: row})
            self.assertIn("no manufacturing family", availability(inv)[0])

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


class FinishTest(unittest.TestCase):
    def test_a_grid_can_clash_even_if_neither_result_has_a_known_suffix(self):
        board, saw = "mod:board", "mod:saw"
        tags = {"minecraft:planks": {board}, "exile_core:tools/saws": {saw}}
        sticks = grid("minecraft:stick", 4, "#minecraft:planks", "#exile_core:tools/saws")
        path = grid("mod:paving", 6, board, "#exile_core:tools/saws")
        path["type"] = sticks["type"] = "exile_core:tool_shapeless"
        prior = {"mod:first": sticks}
        rows = {**prior, "mod:second": path}
        self.assertEqual(["overlap"], [r[0] for r in collisions(fixture([], rows, tags, prior), prior)])
        path["ingredients"].append({"item": "exile_core:wooden_peg"})
        self.assertFalse(collisions(fixture([], rows, tags, prior), prior))

    def test_aliases_of_the_same_compound_keep_all_choices(self):
        inv = fixture(["test:pine", "test:oak"], {})
        for alias in ("children", "ingredients"):
            ingredient = {"type": "neoforge:compound", alias: [{"item": "test:pine"}, {"item": "test:oak"}]}
            self.assertEqual({"test:oak", "test:pine"}, inv.tags.choices(ingredient))

    def test_captured_modules_keep_species_and_finish(self):
        for wood, source, expected in [
            ("createdieselgenerators:chip_wood", "minecraft:oak_log", "createdieselgenerators:chip_wood_beam"),
            ("tconstruct:enderbark", "minecraft:oak_slab", "tconstruct:enderbark_planks_slab"),
            ("garnished:sepia", "minecraft:stripped_oak_log", "garnished:stripped_sepia_stem"),
            ("culturaldelights:beanstalk", "minecraft:oak_log", "culturaldelights:beanstalk"),
            ("ars_nouveau:archwood", "minecraft:oak_log", "ars_nouveau:blue_archwood_log"),
            ("trees:cedar", "mcwbridges:rope_oak_bridge", "everycomp:mcb/trees/rope_cedar_bridge"),
            ("trees:cedar", "mcwfurnitures:stripped_oak_end_table", "everycomp:mcfur/trees/stripped_cedar_end_table"),
            ("trees:cedar", "quark:oak_vertical_slab", "everycomp:q/trees/cedar_vertical_slab"),
        ]:
            part = {"type": "moonlight:block_type_swap", "from": "minecraft:oak", "to": wood,
                    "block_type": "minecraft:wood_type", "ingredient": {"item": source}}
            row = grid("test:stool", 1)
            row["ingredients"].append(part)
            inv = fixture(["test:stool", expected, source], {"x:stool": row})
            self.assertEqual({expected}, inv.tags.choices(part))
            self.assertEqual(expected, inv.after["test:stool"][0].describe(inv.tags))
            self.assertFalse(work_finishes(inv)[0])
            missing = fixture(["test:stool", source], {"x:stool": row})
            self.assertTrue(work_finishes(missing)[0], source)

    def test_a_glazed_table_requires_its_own_coffee_table_and_a_driven_option(self):
        base = "everycomp:mcfur/trees/cedar"
        item, stand = base + "_glass_table", base + "_coffee_table"
        glass = "minecraft:glass"
        stock = [item, stand, glass]
        hand = grid(item, 1, glass, stand, "#exile_core:seals")
        powered = {**grid(item, 1, glass, stand), "type": "create:mechanical_crafting"}
        data = {"a:t": hand, "b:t": powered, "c:t": grid(stand, 1, "trees:cedar_log")}
        self.assertFalse(work_finishes(fixture(stock, data))[0])
        for row in (hand, powered):
            row["ingredients"][0] = {"tag": "c:glass_blocks/colorless"}
        tags = {"c:glass_blocks/colorless": {glass, "create:framed_glass"}}
        self.assertFalse(work_finishes(fixture(stock + ["create:framed_glass"], data, tags))[0])
        powered["ingredients"][0] = {"item": "minecraft:glass_pane"}
        self.assertTrue(work_finishes(fixture(stock, data, tags))[0])
        powered["ingredients"][0] = {"item": glass}
        hand["ingredients"][0] = {"item": glass}
        powered["ingredients"][1]["item"] = "mcwfurnitures:oak_end_table"
        self.assertTrue(work_finishes(fixture(stock, data))[0])
        del data["b:t"]
        self.assertTrue(work_finishes(fixture(stock, data))[0])

    def test_stripping_insulation_cannot_pay_for_an_extra_coil(self):
        bare = "immersiveengineering:wirecoil_copper"
        covered, cloth = bare + "_ins", "farmersdelight:canvas"
        hand = grid(covered, 4, *([cloth] * 5 + [bare] * 4))
        motor = {**grid(covered, 4, *([cloth] * 2 + [bare] * 4)), "type": "create:mechanical_crafting"}
        recipes = {"x:h": hand, "x:m": motor, "x:s": grid(bare, 1, covered, "immersiveengineering:wirecutter")}
        self.assertFalse(work_finishes(fixture([bare, covered, cloth], recipes))[0])
        recipes["x:s"]["result"]["count"] = 2
        self.assertTrue(work_finishes(fixture([bare, covered, cloth], recipes))[0])

    def test_tints_cannot_be_removed_or_cross_between_chair_heights(self):
        seat = "interiors:red_floor_chair"
        source = grid(seat, 1, "#interiors:floor_chairs", "#c:red_dyes")
        tints = {"x:red": grid(seat, 1, "#interiors:floor_chairs", "#c:dyes/red")}
        prior = {"x:old": source}
        self.assertFalse(work_finishes(fixture([seat], tints, prior=prior))[0])
        pigment = tints["x:red"]["ingredients"][1]
        pigment["tag"] = "exile_core:finishes/blue"
        self.assertTrue(work_finishes(fixture([seat], tints, prior=prior))[0])
        pigment["tag"] = "exile_core:finishes/red"
        self.assertFalse(work_finishes(fixture([seat], tints, prior=prior))[0])
        tints["x:red"]["ingredients"][0]["tag"] = "interiors:chairs"
        self.assertTrue(work_finishes(fixture([seat], tints, prior=prior))[0])
        self.assertTrue(work_finishes(fixture([seat], {}, prior=prior))[0])

    def test_paid_block_colours_are_not_interchangeable_with_fluid_or_tool_components(self):
        colour = {"minecraft:block_state": {"color": "red", "dyed": "true"}}
        for parts, tracked in [(colour, True), ({"minecraft:block_state": {"level": "5"}}, False),
                               ({"minecraft:potion_contents": {"potion": "minecraft:water"}}, False)]:
            row = {"result": {"id": "mod:lamp", "count": 2, "components": parts}}
            self.assertEqual([("mod:lamp", 2)] if tracked else [], list(stacks(row)))

    def test_cherry_salvage_preserves_the_cabinet_without_restoring_retired_timber(self):
        import recipe_rules
        rules = recipe_rules.load()
        for suffix in ("cutting/dark_cherry_log", "cutting/dark_cherry_wood",
                       "salvaging/dark_cherry_furniture", "salvaging/dark_cherry_chest_boat"):
            key = "everycomp:fd/vinery/" + suffix
            self.assertTrue(rules.removes_by_id(key), key)
        root = Path(__file__).resolve().parents[2] / "datapacks/exile-progression/data"
        recipe = json.loads((root / "exile_core/recipe/recycling/cherry_cabinet.json").read_text())
        self.assertFalse(rules.removes("exile_core:recycling/cherry_cabinet", recipe))
        self.assertEqual([{"item": "vinery:dark_cherry_cabinet"}], recipe["ingredients"])
        self.assertEqual({"farmersdelight", "vinery"}, {p["modid"] for p in recipe["neoforge:conditions"]})
        self.assertFalse(list(stacks(recipe)))
        self.assertEqual([("minecraft:cherry_planks", 0.75)], list(stacks(recipe, True)))

    def test_purchasable_cloth_is_usable_as_insulation(self):
        economy = Economy.read()
        self.assertIn("cloth", economy.paths())
        self.assertEqual(["farmersdelight:canvas"], economy.items["cloth"])
        self.assertEqual("cloth", economy.jobs["tailor"]["product"])
        self.assertIn("shepherd", economy.orders["cloth"]["sellers"])
        self.assertEqual("village", economy.goods["cloth"]["min_tier"])
        self.assertEqual(36, (5 - 2) * economy.goods["cloth"]["base_value"])


class StockTest(unittest.TestCase):
    def test_shared_rod_is_the_only_output_and_both_tools_keep_their_yield(self):
        rod, old = "createaddition:iron_rod", "immersiveengineering:stick_iron"
        tags = {"c:rods/iron": {rod, old}}
        bill = workshop_stock.worked("files", {"tag": "c:ingots/iron"}, rod, 1)
        mill = workshop_stock.rolled("c:ingots/iron", rod)
        rows = {"test:hand": bill, "test:mill": mill}

        def issues(**extra):
            with patch.multiple(workshop_stock, RODS={"iron": rod}, WIRES={}, PLATES={},
                                outputs=lambda: [("example", bill)]):
                return stock_routes(fixture([rod, old], {**rows, **extra}, tags))

        self.assertFalse(issues())
        self.assertIn(old, str(issues(legacy=grid(old, 1, "minecraft:iron_ingot"))))
        self.assertIn("competing", str(issues(second=mill)))
        self.assertIn("hand route", str(issues(shortcut=grid(rod, 1, "minecraft:iron_ingot"))))
        mill["results"][0]["count"] = 1
        self.assertIn("powered batches", str(issues()))

    def test_species_swaps_must_match_and_no_table_may_copy_the_saw(self):
        product = "trees:cedar_stairs"
        wrapped = {"type": "moonlight:block_type_swap", "from": "minecraft:oak", "to": "trees:cedar",
                   "ingredient": {"item": "minecraft:oak_planks"}}
        hand = grid(product, 4, "exile_core:wooden_peg", "exile_core:wooden_peg", "exile_core:wooden_frame")
        hand["ingredients"].extend([wrapped] * 3)
        saw = {"type": "create:cutting", "ingredients": [wrapped], "processing_time": 50,
               "results": [{"id": product, "count": 1}]}

        def issues(**rows):
            return joinery_routes(fixture([product], {"hand": hand, **rows}))[0]

        self.assertFalse(issues(saw=saw))
        self.assertTrue(issues())
        self.assertTrue(issues(saw=saw, duplicate=saw))
        self.assertTrue(issues(saw=saw, oak={**saw, "type": "minecraft:stonecutting"}))
        self.assertTrue(issues(saw={**saw, "ingredients": [{**wrapped, "to": "trees:pine"}]}))
        self.assertTrue(issues(saw={**saw, "processing_time": 1}))
        saw["results"][0]["count"] = 2
        self.assertTrue(issues(saw=saw))

    def test_sawn_fence_matches_boards_before_and_after_rod_substitution(self):
        fence, board, peg = "trees:cedar_fence", "trees:cedar_planks", "exile_core:wooden_peg"
        tags = {"c:rods/wooden": {"minecraft:stick", "aether:skyroot_stick"}}
        saw = {"type": "create:cutting", "ingredients": [{"item": board}], "processing_time": 50,
               "results": [{"id": fence, "count": 1}]}

        def issues(hand, **routes):
            return joinery_routes(fixture([fence, board], {"hand": hand, **routes}, tags))[0]

        for rod in ("minecraft:stick", "#c:rods/wooden"):
            hand = grid(fence, 4, board, board, peg, peg, rod, rod, rod, rod)
            self.assertFalse(issues(hand, saw=saw))
            self.assertTrue(issues(hand, saw={**saw, "ingredients": [{"item": "trees:pine_planks"}]}))
            self.assertTrue(issues(hand, saw={**saw, "processing_time": 1}))
            self.assertTrue(issues(hand, saw=saw, duplicate=saw))
            part = hand["ingredients"].pop()
            self.assertTrue(issues(hand, saw=saw))
            hand["ingredients"].append([part, {"item": board}])
            self.assertTrue(issues(hand, saw=saw))

    def test_metal_fence_needs_two_screw_sets_and_keeps_both_rails(self):
        fence = "immersiveengineering:alu_fence"
        stock = ["#c:ingots/aluminum", "#c:rods/aluminum", "#c:ingots/aluminum"] * 2
        driven = {**grid(fence, 3, *stock), "type": "create:mechanical_crafting"}

        def audit(*fittings):
            hand = grid(fence, 3, *stock, *fittings)
            return joinery_routes(fixture([], {"hand": hand, "driven": driven}))[0]

        self.assertFalse(audit("#c:screws", "#c:screws"))
        self.assertTrue(audit("minecraft:copper_ingot"))
        self.assertTrue(audit("exile_core:wooden_peg", "exile_core:wooden_peg"))
        self.assertTrue(audit("#c:screws"))
        driven["ingredients"].pop()
        self.assertTrue(audit("#c:screws", "#c:screws"))

    def test_assembled_profiles_require_every_original_part(self):
        for product, parts, joints in (
            ("trees:cedar_bulk_stairs", ["trees:cedar_log", "trees:stripped_cedar_log"] * 3,
             ["exile_core:wooden_frame", "exile_core:wooden_peg", "exile_core:wooden_peg"]),
            ("trees:cedar_wired_fence", ["minecraft:stick", "trees:cedar_log", "minecraft:iron_bars"],
             ["exile_core:wooden_peg", "exile_core:wooden_peg"]),
        ):
            hand = grid(product, 4 if product.endswith("_stairs") else 3, *parts, *joints)
            driven = {**grid(product, len(parts), *parts), "type": "create:mechanical_crafting"}
            rows = {"hand": hand, "driven": driven}
            self.assertFalse(joinery_routes(fixture([], rows))[0])
            driven["ingredients"].pop()
            self.assertTrue(joinery_routes(fixture([], rows))[0])


class RecoveryTest(unittest.TestCase):
    def test_restricting_whole_stone_keeps_only_the_original_mineral_yield(self):
        stone, nugget = "test:ore_stone", "minecraft:iron_nugget"
        tag = "test:stone_types/ore_stone"
        original = {"type": "create:crushing", "ingredients": [{"tag": tag}],
                    "results": [{"id": nugget, "chance": 0.3}]}
        reduced = copy.deepcopy(original)
        reduced["ingredients"] = [{"type": "neoforge:difference", "base": {"tag": tag},
                                   "subtracted": [{"tag": "minecraft:stairs"}]}]

        def review(row):
            inv = fixture([stone, nugget], {"mod:crush": row}, {tag: {stone}}, {"mod:crush": original})
            self.assertIn("mod:crush", inv.changed)
            return examine(inv, EMPTY)[0]

        self.assertFalse(review(reduced))
        choice = reduced["ingredients"][0]
        self.assertFalse(review({**reduced, "ingredients": [[choice]]}))
        self.assertTrue(review({**reduced, "ingredients": [[choice, {"item": "minecraft:dirt"}]]}))
        for more in ({"id": nugget, "chance": 0.4}, {"id": nugget, "chance": 0.3, "count": 2}):
            self.assertTrue(review({**reduced, "results": [more]}))
        reduced["ingredients"][0]["base"] = {"tag": "test:stone_types/other"}
        self.assertTrue(review(reduced))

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

    def test_guide_prices_use_garnet_beads_and_match_the_catalogue(self):
        root = Path(__file__).resolve().parents[2]
        goods = self.original.goods

        def cost(bill):
            return sum(goods[item]["base_value"] * count for item, count in bill.items())

        casement = self.original.orders["casements"]["make"]
        self.assertEqual(1, casement["units"])
        self.assertEqual(["minecraft:copper_ingot"], self.original.items["copper"])
        parts = cost(casement["from"])
        ready = goods["casements"]["base_value"]
        door = cost({"boards": 4, "hinges": 2, "frames": 1, "pegs": 1, "straps": 1})
        canvas = goods["cloth"]["base_value"]
        for path, amounts in (
            ("docs/economy.md", (ready, parts, ready - parts)),
            ("docs/progression/manufacturing.md", (door, parts, door + parts, canvas, 3 * canvas)),
            ("tools/wiki/player/guide-shelter.md", (ready, parts, door + parts)),
            ("tools/wiki/player/guide-crafting.md", (3 * canvas,)),
        ):
            text = (root / path).read_text()
            with self.subTest(guide=path):
                for amount in amounts:
                    self.assertRegex(text, rf"(?<![0-9]){amount} garnet beads")
                self.assertNotRegex(text, r"(?i)\b(?:coppers|prices? (?:are )?in copper|\d+ copper (?:at|apiece|each|per))\b")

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

    def test_only_gathered_goods_can_take_alternative_stocks(self):
        market = copy.deepcopy(self.original)
        market.items["wax"] = ["minecraft:honeycomb", "complicated_bees:beeswax"]
        self.assertEqual([], market.check())
        market.items["wax"].append(market.items["pegs"][0])
        self.assertTrue(any("can be sold as" in error for error in market.check()))
        market.items["pegs"].append("test:unrelated")
        self.assertIn("pegs mixes workshop products", market.check())

    def test_input_bid_cannot_stall_below_one_batch(self):
        market = copy.deepcopy(self.original)
        market.goods["iron_sheet"]["order_size"] = 4
        market.goods["books"]["order_size"] = 3
        problems = "\n".join(market.check())
        self.assertIn("iron_gears needs room for 4 whole iron_sheet", problems)
        self.assertIn("shelves needs room for 3 whole books", problems)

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
