"""Optional field work shares real pack materials with the settlement, hunt and industry routes."""
import json
import unittest
from pathlib import Path

from walk import EARNED, Player, load

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core"


class FieldWork(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()
        cls.routes = {t["act"]: [n for n in t["nodes"] if "/fieldwork_" in n] for t in cls.tabs}

    def test_all_acts_have_a_linked_optional_outing(self):
        self.assertEqual(set(range(11)), self.routes.keys())
        for tab in self.tabs:
            with self.subTest(act=tab["act"]):
                start, end = self.routes[tab["act"]]
                for step, wait in ((start, tab["root"]), (end, start)):
                    self.assertNotIn(step, tab["required"])
                    adv = self.advs[step]
                    self.assertNotIn("rewards", adv)
                    criteria = adv["criteria"].values()
                    self.assertIn(wait, [a for c in criteria if c["trigger"] == EARNED
                                         for a in c["conditions"]["advancements"]])
                    self.assertTrue(any(c["trigger"] != EARNED for c in criteria))
                    self.assertNotIn("minecraft:", adv["display"]["icon"]["id"])
                self.assertEqual(self.advs[end]["parent"], start)
                for condition in self.advs[start].get("neoforge:conditions", []):
                    self.assertIn(condition, self.advs[end]["neoforge:conditions"])

    def test_outings_do_not_gate_progress_and_early_actions_stick(self):
        player = Player(self.advs, self.tabs)
        starts = {s for s, _ in self.routes.values()}
        for key in self.advs.keys() - starts:
            player.award_own(key)
        player.settle()
        self.assertEqual(player.act(), 10)
        for tab in self.tabs:
            self.assertFalse([k for k in tab["required"] if not player.has(k)])
            self.assertFalse(any(player.has(k) for k in self.routes[tab["act"]]))
        for start in starts:
            player.award_own(start)
        player.settle()
        for pair in self.routes.values():
            for key in pair:
                self.assertTrue(player.has(key), key)

    def test_warehouse_works_without_drawers(self):
        tab = "exile_frontier:first_spark/"
        for key in ("route_vault", "vault", "storehouse"):
            step = self.advs[tab + key]
            self.assertNotIn("storagedrawers", [c.get("modid") for c in step.get("neoforge:conditions", [])])
            self.assertNotEqual(step.get("parent"), tab + "drawers")
        choices = self.advs[tab + "route_vault"]["criteria"]["c0"]["conditions"]
        self.assertTrue(choices["any"])
        self.assertEqual({tab + k for k in ("vault", "storehouse", "drawer_controller")},
                         set(choices["advancements"]))

    def test_alternatives_do_not_turn_suppliers_into_requirements(self):
        for name, old, new in [
            ("landfall/hunt", "minecraft:cow", "#exile_core:grazers"),
            ("landfall/field_turn", "minecraft:wheat", "#exile_core:ledger/ripe_grain"),
            ("tolling_ring/press_goods", "minecraft:bone_block", "#exile_core:ledger/wet_press"),
            ("foundry_keeper/superheat_press", "minecraft:emerald_block", "#exile_core:ledger/crystal_press"),
            ("construction/paper", "minecraft:paper", "#exile_core:writing_surfaces"),
        ]:
            with self.subTest(step=name):
                step, = (v for k, v in self.advs.items() if k.split(":")[-1] == name)
                self.assertFalse([c for c in step.get("neoforge:conditions", [])
                                  if not c.get("modid", "").startswith("exile_")])
                criterion, = (c for c in step["criteria"].values()
                              if new in c.get("conditions", {}).get("match", "").split("|"))
                rule = criterion["conditions"]
                self.assertIn(old, rule["match"].split("|"))
                if rule["count"] > 1 and criterion["trigger"] != "exile_core:holding":
                    self.assertEqual(rule["tally"], rule["match"].rsplit("|", 1)[0])
        for path in (CORE / "tags").glob("*/ledger/*.json"):
            group = json.loads(path.read_text())
            self.assertFalse(group["replace"])
            self.assertTrue(group["values"])
            self.assertTrue(all(v["required"] is False for v in group["values"]), path)
