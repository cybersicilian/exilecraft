"""The Diary navigates the actual earned triggers, including grouped and cross-chapter links."""
import json
import unittest
from pathlib import Path

from walk import EARNED, load

ROOT = Path(__file__).resolve().parents[2]
LAND = "exile_core:landfall/"


class LedgerLinks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        path = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/progress/routes.json"
        cls.routes = json.loads(path.read_text())
        cls.links = {k: v["links"] for k, v in cls.routes.items() if "links" in v}

    def test_exact_criterion_targets(self):
        advancements, _ = load()
        expected = {}
        for path in ROOT.glob("mods/*/src/main/resources/data/*/exile/tabs/*.json"):
            tab = json.loads(path.read_text())
            for step in [tab["root"], *tab["nodes"]]:
                if advancements[step]["display"]["hidden"]:
                    self.assertNotIn(step, self.routes)
                    continue
                self.assertEqual(advancements[step]["requirements"], self.routes[step]["groups"])
                self.assertEqual({name for name, c in advancements[step]["criteria"].items()
                                  if c["trigger"] == EARNED and c["conditions"].get("any")},
                                 set(self.routes[step].get("any", [])))
                for key, rule in advancements[step]["criteria"].items():
                    if rule["trigger"] == EARNED:
                        expected.setdefault(step, {})[key] = rule["conditions"]["advancements"]
        self.assertEqual(self.links.keys(), expected.keys())
        for step, references in expected.items():
            self.assertEqual(self.links[step], references, step)

    def test_alternatives_and_grouped_prerequisites_stay_separate(self):
        self.assertEqual(self.links[LAND + "route_home"]["c0"], [LAND + "roof", "exile_core:construction/bedroom"])
        self.assertEqual(self.links[LAND + "route_home"]["after"], [LAND + "route_keep", LAND + "route_inlay"])

    def test_act_gate_has_every_required_marker_and_trade_uses_its_own_action(self):
        gate = self.links["exile_frontier:tolling_ring/root"]["c0"]
        self.assertIn(LAND + "route_wheel", gate)
        self.assertIn(LAND + "turning", gate)
        self.assertEqual(gate[0], LAND + "root")
        self.assertNotIn("exile_core:foraging/root", self.links)
        self.assertIn(["c0", "c1"], self.routes["exile_core:construction/root"]["groups"])

    def test_split_criterion_retains_its_exact_key(self):
        awake = LAND + "route_awake"
        self.assertEqual(self.links[LAND + "route_stump"]["after:" + awake], [awake])
