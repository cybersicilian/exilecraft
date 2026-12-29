"""Check actual generated prerequisites and the shared map index, including out-of-order actions."""
import json
import unittest
from pathlib import Path

from walk import Player, load, walk

ROOT = Path(__file__).resolve().parents[2]
INDEX = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/progress/tabs.json"


def earlier(adv):
    return {rid for name, c in adv["criteria"].items() if name.startswith("after")
            for rid in c["conditions"]["advancements"]}


class JourneyTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()
        cls.index = json.loads(INDEX.read_text())
        cls.spec = json.loads(Path(__file__).with_name("journeys.json").read_text())

    def test_each_act_has_a_deep_route_and_side_paths(self):
        for tab in self.tabs:
            prefix = tab["root"].removesuffix("root")
            spec = self.spec[prefix.split(":")[1].strip("/")]
            route = {rid for rid in tab["required"] if "/route_" in rid}
            def depth(rid):
                return 1 + max((depth(dep) for dep in earlier(self.advs[rid]) & route), default=0)
            self.assertGreaterEqual(max(map(depth, route)), 8, prefix)
            for rid in route:
                adv = self.advs[rid]
                deps = earlier(adv)
                self.assertTrue(deps & (route | {tab["root"]}), rid)
                # Layout may skip a conditional predecessor, but never invent one.
                ancestors = set(deps)
                todo = list(deps & route)
                while todo:
                    new = earlier(self.advs[todo.pop()]) - ancestors
                    ancestors.update(new)
                    todo.extend(new & route)
                self.assertIn(adv["parent"], ancestors, rid)
            for kind, chains in spec.items():
                for path in chains:
                    ids = [prefix + ("route_" if kind == "route" else "") + k for k in path]
                    for parent, child in zip(ids, ids[1:]):
                        self.assertIn(parent, earlier(self.advs[child]), child)
                        self.assertEqual(child in route, kind == "route")

    def test_landfall_medicine_is_one_ordered_side_path(self):
        base = "exile_core:landfall/"
        awake, kit, patch, craft, medic = [base + k for k in
            ("awake", "basic_medicine", "bandage", "make_splint", "field_medic")]
        self.assertIn(self.advs[kit]["display"]["icon"]["id"],
                      self.advs[kit]["criteria"]["c0"]["conditions"]["match"].split("|"))
        for parent, child in ((awake, kit), (kit, patch), (patch, craft), (craft, medic)):
            self.assertEqual(self.advs[child]["parent"], parent)
            self.assertEqual(earlier(self.advs[child]), {parent})
            self.assertNotIn(child, self.tabs[0]["required"])
        self.assertEqual(self.advs[craft]["criteria"]["c0"]["conditions"],
                         {"trigger": "craft", "match": "exile_core:splint", "count": 1})
        # Make and use a splint first. A second splint cannot stand in for a bandage.
        p = Player(self.advs, self.tabs)
        for rid in (base + "root", awake, kit, craft):
            p.award_own(rid)
        p.settle()
        self.assertTrue(p.has(kit))
        self.assertFalse(p.has(craft))

        def treat(item):
            for rid in (patch, medic):
                for key, c in self.advs[rid]["criteria"].items():
                    cond = c["conditions"]
                    if cond.get("trigger") == "exile_core:limb_treated" and cond.get("match", item) == item:
                        p.done[rid].add(key)
            p.settle()

        treat("exile_core:splint")
        self.assertTrue(p.has(patch) and p.has(craft))
        treat("exile_core:splint")
        self.assertFalse(p.has(medic))
        treat("exile_core:bandage")
        self.assertTrue(p.has(medic))
        self.assertFalse(p.has(base + "first_night"))

    def test_early_work_waits_then_counts_without_repeating(self):
        p = Player(self.advs, self.tabs)
        base = "exile_core:landfall/"
        for name in ("root", "awake", "hands", "edge", "stump", "twist", "hafted", "fire", "keep"):
            p.award_own(base + name)
        p.settle()
        self.assertTrue(p.has(base + "keep"))
        self.assertFalse(p.has(base + "route_keep"))
        p.award_own(base + "first_night")
        p.settle()
        self.assertTrue(p.has(base + "route_keep"))

    def test_index_marks_actions_alternatives_and_optional_steps(self):
        main = {rid for row in self.index for rid in row["main"]}
        choices = {rid for row in self.index for rid in row["choices"]}
        self.assertFalse(main & choices)
        self.assertFalse((main | choices) - self.advs.keys())
        for row in self.index:
            route = row.get("route", [])
            self.assertTrue(set(route) <= main)
            if "act" in row:
                tab = next(t for t in self.tabs if t["root"] == row["root"])
                self.assertEqual(tab["nodes"][:len(route)], route)
                self.assertTrue(set(tab["required"]) <= main)
            for rid in route:
                ways = self.advs[rid]["criteria"]["c0"]["conditions"]["advancements"]
                self.assertTrue(set(ways) <= (main if len(ways) == 1 else main | choices))
        self.assertIn("exile_core:smithing/cast", main)
        self.assertIn("exile_core:landfall/spear", choices)
        self.assertNotIn("exile_core:landfall/belt", main | choices)
        self.assertIn("exile_frontier:hollow_star/cannon_charged", main)

    def test_wayfinder_with_unreleased_steps_omitted(self):
        loaded = {k: v for k, v in self.advs.items()
                  if not any(c.get("item", "").endswith("_pending") for c in v.get("neoforge:conditions", []))}
        steps, problems = walk(loaded, self.tabs)
        self.assertEqual(problems, [])
        self.assertEqual(set(steps), set(range(11)))
        for act, before, after in [(6, "cinderite", "excavator"), (7, "clean_room", "processor"),
                                   (8, "nether_star", "autocraft"), (9, "titanium_alloy", "rocket")]:
            self.assertLess(steps[act].index(before), steps[act].index(after))
