"""Every First Run has a separately earnable, machine-specific success event."""
from collections import defaultdict
import json
from pathlib import Path
import unittest

from advancement_plans import catalog
from walk import EARNED, Player, load

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"
OPERATED = "exile_core:operated"
WORKED = "exile_core:worked_frame"
STATION = "exile_core:route_station"
ROUTE = "exile_core:production_route"


class OperatorGoals(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()
        cls.routes = json.loads((RES / "assets/exile_core/progress/routes.json").read_text())
        cls.hosts = {}
        for file in ("operations.json", "installation_operations.json"):
            for host in json.loads(Path(__file__).with_name(file).read_text()):
                key = "exile_core.adv.operation." + host.replace(":", ".").replace("/", ".")
                cls.hosts[key] = host
        cls.goals = defaultdict(list)
        for tab in cls.tabs:
            for step in tab["nodes"]:
                prefix = cls.routes.get(step, {}).get("operation")
                if not prefix:
                    continue
                own = {k: c for k, c in cls.advs[step]["criteria"].items() if c["trigger"] != EARNED}
                if any(c.get("conditions", {}).get("trigger") in {OPERATED, WORKED, STATION, ROUTE}
                       for c in own.values()):
                    cls.goals[cls.hosts[prefix]].append((tab, step, own))

    def test_every_guide_has_one_distinct_success_goal(self):
        layouts = catalog(ROOT)
        self.assertEqual(set(self.goals), set(self.hosts.values()))
        for host, entries in self.goals.items():
            self.assertEqual(len(entries), 1, host)
            tab, step, own = entries[0]
            self.assertNotIn(step, tab["required"])
            for criterion in own.values():
                self.assertEqual(criterion["trigger"], "exile_core:hint", step)
                cond = criterion["conditions"]
                if host == "exile_core:brass_machine_core":
                    self.assertEqual(cond["trigger"], ROUTE)
                elif cond["trigger"] != STATION:
                    self.assertIn(cond["trigger"], (WORKED, OPERATED), step)
                    subject = cond["match"]
                    if cond["trigger"] == WORKED and subject != host:
                        self.assertEqual(layouts[subject], (host, tab["act"]), step)
                    else:
                        self.assertEqual(subject, host, step)
                if plan := self.routes[step].get("plan"):
                    self.assertEqual(plan, {"family": host, "act": tab["act"]})
                    self.assertNotEqual(cond["trigger"], STATION)

    def test_paid_stations_are_real_and_unique(self):
        earliest = {}
        for path in (RES / "data/exile_core/exile/production_routes").glob("*.json"):
            for job in json.loads(path.read_text()).values():
                for alternatives in job["steps"]:
                    for station in alternatives:
                        earliest[station] = min(earliest.get(station, job["act"]), job["act"])
        seen = {}
        for host, entries in self.goals.items():
            tab, step, own = entries[0]
            for criterion in own.values():
                cond = criterion["conditions"]
                if cond["trigger"] != STATION:
                    continue
                mods = {c.get("modid") for c in self.advs[step]["neoforge:conditions"]}
                self.assertIn(host.split(":")[0], mods, step)
                for station in cond["match"].split("|"):
                    self.assertIn(station, earliest, step)
                    self.assertEqual(station.split(":")[0], host.split(":")[0])
                    self.assertNotIn(station, seen, step)
                    seen[station] = step
                    if len(own) == 1:
                        self.assertLessEqual(earliest[station], tab["act"], step)

    def test_a_shared_machine_needs_only_the_act_and_one_success(self):
        p = Player(self.advs, self.tabs)
        for entries in self.goals.values():
            tab, step, own = entries[0]
            if "/operate_" not in step:
                continue
            for name, c in self.advs[step]["criteria"].items():
                if c["trigger"] == EARNED:
                    self.assertEqual(c["conditions"]["advancements"], [tab["root"]], step)
                    p.done[step].add(name)
            self.assertFalse(p.has(step), step)
            for name in own:
                p.done[step].add(name)
                self.assertTrue(p.has(step), step)
                p.done[step].remove(name)
