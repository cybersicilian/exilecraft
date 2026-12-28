"""Regression checks for instructions and playable paths in the generated Ledger."""
import json
import unittest
from pathlib import Path

from walk import EARNED, Player, load

ROOT = Path(__file__).resolve().parents[2]
LAND = "exile_core:landfall/"
STAR = "exile_frontier:hollow_star/"


class GuidanceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.acts = load()
        cls.steps = set()
        cls.lang = {}
        for p in ROOT.glob("mods/*/src/main/resources/data/*/exile/tabs/*.json"):
            tab = json.loads(p.read_text())
            cls.steps.update([tab["root"], *tab["nodes"]])
            ns = tab["root"].split(":")[0]
            if ns not in cls.lang:
                lang = p.parents[4] / "assets" / ns / "lang/en_us.json"
                cls.lang[ns] = json.loads(lang.read_text())

    def test_every_step_has_instructions_and_an_icon(self):
        for key in self.steps:
            display = self.advs[key]["display"]
            self.assertTrue(display["icon"]["id"], key)
            lang = self.lang[key.split(":")[0]]
            desc = lang[display["description"]["translate"]]
            self.assertTrue(desc.strip(), key)
            self.assertNotEqual(desc, lang[display["title"]["translate"]], key)
            self.assertNotRegex(desc, r"Core step \d+|Any one way does it|not in the pack yet", key)

    def test_display_items_are_distinct_within_each_tree(self):
        seen = {}
        for key in sorted(self.steps):
            tab = key.split("/")[0]
            item = self.advs[key]["display"]["icon"]["id"]
            other = seen.setdefault((tab, item), key)
            self.assertEqual(other, key, f"{other} and {key} both display {item}")

    def test_a_new_route_icon_keeps_the_way_and_its_mod_condition(self):
        route = self.advs[LAND + "route_inlay"]
        self.assertEqual(route["display"]["icon"]["id"], "exile_core:oak_crafting_stump")
        self.assertIn({"type": "neoforge:mod_loaded", "modid": "exile_commons"}, route["neoforge:conditions"])
        self.assertEqual(route["criteria"]["c0"]["conditions"]["advancements"], [LAND + "inlay"])

    def test_every_branch_can_close_in_its_act(self):
        # Player.settle grants only earned edges. Simulate each real action once,
        # with trades available, withholding all future story actions.
        player = Player(self.advs, self.acts)
        story = {key for t in self.acts for key in [t["root"], *t["nodes"]]}
        for key in self.steps - story:
            player.award_own(key)
        for t in player.tabs:
            for key in [t["root"], *t["nodes"]]:
                player.award_own(key)
            player.settle()
            missing = [k for k in t["nodes"] if not player.has(k)]
            self.assertFalse(missing, (t["id"], missing))
        self.assertFalse([k for k in self.steps if not player.has(k)])

    def test_sails_and_hub_precede_assembly(self):
        chain = ["mill_loading", "mill_sails", "mill_bearing", "mill_coop"]
        for before, after in zip(chain, chain[1:]):
            step = self.advs[LAND + after]
            self.assertEqual(step["parent"], LAND + before)
            self.assertIn(LAND + before, step["criteria"]["after"]["conditions"]["advancements"])
        for key, item, count in [("mill_sails", "white_sail", 8), ("mill_bearing", "windmill_bearing", 1)]:
            rule = self.advs[LAND + key]["criteria"]["c0"]
            self.assertEqual(rule["conditions"], dict(trigger="craft", match="create:" + item, count=count))
        p = Player(self.advs, self.acts)
        for key in self.steps - {LAND + "mill_sails"}:
            p.award_own(key)
        p.settle()
        self.assertFalse(p.has(LAND + "mill_coop"))
        self.assertTrue(p.has(LAND + "windmill"))
        p.award_own(LAND + "mill_sails")
        p.settle()
        self.assertTrue(p.has(LAND + "mill_coop"))

    def test_inspection_before_crossing_and_combat_on_both_routes(self):
        source = Path(__file__).with_name("tabs") / "hollow_star.json"
        nodes = json.loads(source.read_text(encoding="utf-8"))["nodes"]
        for steps, terms in (
            (("rift_stabilizer", "route_stabilizer"), ("front-left plate", "stand", "cross")),
            (("hollow_star", "route_star"), ("smithing table", "gear", "south")),
        ):
            for step in steps:
                with self.subTest(step=step):
                    key = self.advs[STAR + step]["display"]["description"]["translate"]
                    hint = self.lang["exile_frontier"][key]
                    self.assertEqual(hint, nodes[step]["description"])
                    for term in ("crouch", "both hands empty", *terms):
                        self.assertIn(term, hint.lower())

    def test_frame_requires_each_core_and_firing_precedes_arrival(self):
        step = self.advs[STAR + "route_cores"]
        cores = [c["conditions"]["advancements"] for k, c in step["criteria"].items()
                 if k.startswith("c") and c["trigger"] == EARNED]
        self.assertEqual(cores, [[STAR + boss + "_core"] for boss in ("leviathan", "foreman", "harrier")])
        for key in ("route_rifts", "route_chargers", "route_landing"):
            self.assertNotIn("_pending", str(self.advs[STAR + key]))
        self.assertEqual(self.advs[STAR + "landing"]["criteria"]["c0"]["conditions"]["to"],
                         "exile_frontier:dark_realm")
        self.assertIn(STAR + "route_fire", self.advs[STAR + "route_landing"]["criteria"]["after"]["conditions"]["advancements"])


if __name__ == "__main__":
    unittest.main()
