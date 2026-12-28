"""Audit the data the game loads. Run with python3 -B tools/advancements/test_act_multiblocks.py."""
import fnmatch
import json
import unittest
from pathlib import Path

from ids import Ids
from walk import load

ROOT = Path(__file__).resolve().parents[2]


def minimum(act):
    return 2 + (act + 1) // 2


def frames():
    for path in sorted(ROOT.glob("mods/*/src/main/resources/data/*/exile/multiblocks/*.json")):
        data = json.loads(path.read_text())
        if "form" not in data:
            continue  # The storehouse and hall are extra, unformed structures.
        namespace = path.parents[2].name
        key = namespace + ":" + path.stem
        family = namespace + ":" + data["form"].get("group", path.stem)
        act = data.get("act", data.get("upgrades", {}).get("act"))
        yield act, family, key, data


def targets(tab, advs, event):
    for node in tab["nodes"]:
        for criterion in advs[node]["criteria"].values():
            c = criterion.get("conditions", {})
            if criterion["trigger"] == "exile_core:hint" and c.get("trigger") == event:
                for match in c.get("match", "").split("|"):
                    yield node, match.strip()


class ActMultiblocks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, tabs = load()
        cls.tabs = {t["act"]: t for t in tabs}
        cls.ids = Ids.load()

    def test_every_registered_act_has_enough_distinct_families(self):
        self.assertEqual(set(range(max(self.tabs) + 1)), self.tabs.keys())
        families = {}
        for act, family, key, data in frames():
            self.assertIn(act, self.tabs, key)
            self.assertEqual(act, families.setdefault(family, act), key)
            self.assertTrue(data["form"].get("parts"), key)
            self.assertGreater(sum(c != " " for layer in data["layers"] for row in layer for c in row), 1, key)
        for act in sorted(self.tabs):
            count = list(families.values()).count(act)
            print(f"Act {act}: {count} families (minimum {minimum(act)})")
            self.assertGreaterEqual(count, minimum(act), act)

    def test_form_or_operation_in_own_act_including_every_size(self):
        for act, family, key, data in frames():
            tab = self.tabs[act]
            process = data["form"].get("process")
            event = "exile_core:worked_frame" if process else "exile_core:formed"
            goals = [node for node, pattern in targets(tab, self.advs, event)
                     if pattern and pattern != "*" and (fnmatch.fnmatchcase(key, pattern)
                         or process and fnmatch.fnmatchcase(family, pattern))]
            self.assertTrue(goals, (act, key, event))
            if process:
                for node in goals:
                    self.assertNotIn(node, tab["required"])
                    self.assertTrue(any(tab["root"] in c.get("conditions", {}).get("advancements", [])
                                        for c in self.advs[node]["criteria"].values()), key)

    def test_ingredients_and_purposes(self):
        operations = {}
        parents = {key: data for _, _, key, data in frames()}
        for act, family, key, data in frames():
            job = data["form"].get("process")
            for symbol, value in data["keys"].items():
                options = value if isinstance(value, list) else [value]
                if options == ["air"]:
                    continue
                rows = [self.ids.look("item", item) for item in options]
                # Tags, fluids and technical blocks can be absent from the item ledger.
                self.assertTrue(any(r is None or (r.change not in ("cut", "merge", "hide")
                                                  and (r.act or 0) <= act) for r in rows), (key, symbol, options))
            if not job:
                continue
            self.assertNotEqual("output" in job, "effect" in job, key)
            result = job.get("output", job.get("effect"))
            operation = (job["input"], result)
            self.assertEqual(operations.setdefault(operation, family), family, key)
            if family != key:
                parent = parents[family]["form"]["process"]
                self.assertEqual(parent["input"], job["input"])
                self.assertEqual(parent.get("output", parent.get("effect")), result)
                if "output" in job:
                    self.assertEqual(parent["cost"] * job["count"], job["cost"] * parent["count"])
                else:
                    self.assertEqual(parent["cost"], job["cost"])
                    self.assertLessEqual(job["seconds"], parent["seconds"] * 2)
            self.assertNotEqual(job["input"], result)
            self.assertGreater(min(job["cost"], job["recovery"], job.get("count", job.get("seconds"))), 0)
            for item in [*data["keys"].values(), job["input"], *([job["output"]] if "output" in job else [])]:
                item = item[0] if isinstance(item, list) else item
                if item == "air":
                    continue
                row = self.ids.look("item", item)
                self.assertIsNotNone(row, (key, item))
                self.assertNotIn(row.change, ("cut", "merge", "hide"), (key, item))
                self.assertLessEqual(row.act or 0, act, (key, item))
                self.assertFalse(self.ids.no_item(item), (key, item))

    def test_connected_frames_and_unobstructed_mechanisms(self):
        for _, _, key, data in frames():
            if "process" not in data["form"]:
                continue
            cells = {(x, y, z): c for y, layer in enumerate(data["layers"])
                     for z, row in enumerate(layer) for x, c in enumerate(row) if c != " " and data["keys"].get(c) != "air"}
            (plate,) = [p for p, c in cells.items() if c == data["controller"]]
            x, y, z = plate
            self.assertEqual(z, len(data["layers"][0]) - 1, key)
            self.assertNotIn((x, y + 1, max(0, z - 1)), cells, key)
            todo = [plate]
            while todo:
                here = todo.pop()
                if cells.pop(here, None):
                    a, b, c = here
                    todo.extend([(a+1,b,c),(a-1,b,c),(a,b+1,c),(a,b-1,c),(a,b,c+1),(a,b,c-1)])
            self.assertEqual(0, len(cells), (key, next(iter(cells), None)))


if __name__ == "__main__":
    unittest.main()
