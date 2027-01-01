"""Read the shipped Ledger index and simulate builder and operator credit independently."""
import json
import unittest
from pathlib import Path

from advancement_plans import attach
from test_act_multiblocks import frames
from walk import Player, load

ROOT = Path(__file__).resolve().parents[2]
LAND = "exile_core:landfall/"
SIFTER = "exile_core:gravel_riddle"


class AdvancementPlans(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()
        assets = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
        cls.routes = json.loads((assets / "progress/routes.json").read_text())
        cls.plans = {k: v["plan"] for k, v in cls.routes.items() if "plan" in v}
        cls.lang = json.loads((assets / "lang/en_us.json").read_text())

    def test_all_families_and_only_their_unlock_acts(self):
        expected = {(family, act) for act, family, _, _ in frames()}
        expected.update({("exile_core:factory_hall", 9), ("exile_core:storehouse", 0)})
        actual = {(p["family"], p["act"]) for p in self.plans.values()}
        self.assertEqual(expected, actual)
        for key in self.routes:
            if any(c.get("conditions", {}).get("trigger") in {"exile_core:formed", "exile_core:worked_frame"}
                   for c in self.advs[key]["criteria"].values()):
                self.assertIn(key, self.plans)
        for tab in self.tabs:
            plan = self.plans[tab["root"]]
            self.assertEqual(plan["act"], tab["act"])
            self.assertIn(plan["title"], {self.routes[k]["title"] for k in tab["nodes"]
                                         if k in self.plans and self.plans[k]["family"] == plan["family"]})
            self.assertEqual(set(plan), {"act", "family", "title"})

    def test_variants_routes_and_trades(self):
        for step, family, act in (
            ("exile_core:smithing/bloomery", "exile_core:bloomery", 1),
            ("exile_core:kitchen/grain_silo", "exile_core:grain_silo", 2),
            ("exile_frontier:wither/route_hammer", "exile_core:trip_hammer_forge", 6),
            ("exile_frontier:ender_dragon/frame_rbmk", "hbm:rbmk", 8),
            ("exile_frontier:above_the_sky/route_factory", "exile_core:factory_hall", 9),
            ("exile_frontier:hollow_star/frame_storm_ground", "exile_core:storm_ground", 10),
        ):
            self.assertEqual(self.plans[step], {"act": act, "family": family}, step)

    def test_first_build_and_shared_machine(self):
        mesh, frame, work = [LAND + key for key in ("sifter_mesh", "sifter_frame", "frame_gravel_riddle")]
        land = next(t for t in self.tabs if t["act"] == 0)
        self.assertTrue(set(land["required"]).isdisjoint({mesh, frame, work}))
        # Cordage may be absent on a core-only server. Do not hide the whole branch under it.
        self.assertEqual(self.routes[mesh]["links"]["after"], [LAND + "twist"])
        for parent, child in zip([LAND + "root", mesh, frame], [mesh, frame, work]):
            self.assertEqual(self.advs[child]["parent"], parent)
            self.assertEqual(self.plans[child], {"act": 0, "family": SIFTER})
        holding = self.advs[mesh]["criteria"]["c0"]
        self.assertEqual(holding["trigger"], "exile_core:holding")
        self.assertEqual(holding["conditions"]["match"], "exile_core:riddle_mesh")
        for step, event in ((frame, "exile_core:formed"), (work, "exile_core:worked_frame")):
            self.assertEqual(self.advs[step]["criteria"]["c0"]["conditions"],
                             {"trigger": event, "match": SIFTER, "count": 1})
        p = Player(self.advs, self.tabs)
        for key in ("root", "awake", "hands", "edge", "stump", "twist"):
            p.award_own(LAND + key)
        p.settle()
        self.assertFalse(p.has(mesh))
        for step, following in ((mesh, frame), (frame, work)):
            p.award_own(step)
            p.settle()
            self.assertTrue(p.has(step))
            self.assertFalse(p.has(following))
        visitor = Player(self.advs, self.tabs)
        visitor.award_own(LAND + "root")
        visitor.award_own(work)
        visitor.settle()
        self.assertTrue(visitor.has(work))
        self.assertFalse(visitor.has(frame) or visitor.has(mesh))

    def test_no_silent_wrong_or_future_plan(self):
        issues = []
        nodes = {"missing": {"plan": "no:such_layout"}, "late": {"plan": "exile_core:factory_hall"}}
        tab = {"mod": "example", "tab": "start", "act": 0, "nodes": nodes, "plan_step": "late"}
        routes = {"example:start/" + n: {} for n in [*nodes, "root"]}
        attach(str(ROOT), [tab], routes, issues)
        self.assertEqual(len(issues), 2)
        self.assertNotIn("plan", routes["example:start/root"])
        self.assertNotIn("plan", routes["example:start/missing"])

    def test_directions_name_the_live_controls(self):
        desc = " ".join(self.lang[f"exile_core.adv.landfall.{key}.desc"]
                        for key in ("sifter_mesh", "sifter_frame"))
        for key in ("chapter.home", "tab.multiblocks", "frames.stock", "frames.grid", "frames.project"):
            self.assertIn(self.lang["exile_core.ledger." + key].strip("◇ "), desc)
        self.assertIn("Ledger key", desc)
