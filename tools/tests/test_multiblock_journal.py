"""Check the live data contract for the Ledger, including optional mods and unformed controllers."""
import json
import unittest
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"


class MultiblockJournal(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.lang = json.loads((RES / "assets/exile_core/lang/en_us.json").read_text())
        cls.frames = {}
        cls.families = defaultdict(list)
        for path in ROOT.glob("mods/*/src/main/resources/data/*/exile/multiblocks/*.json"):
            data = json.loads(path.read_text())
            ns = path.parents[2].name
            group = data.get("form", {}).get("group", path.stem)
            cls.frames[ns, path.stem] = data
            cls.families[ns, group].append(path.stem)

    def test_every_family_has_a_job_and_a_single_first_act(self):
        acts = defaultdict(set)
        for (ns, family), sizes in self.families.items():
            job = self.lang[f"{ns}.multiblock.use.{family}"]
            self.assertTrue(job.strip() and not job.startswith("_"), family)
            starts = set()
            for size in sizes:
                data = self.frames[ns, size]
                starts.add(data.get("act", data.get("upgrades", {}).get("act")))
            self.assertEqual(len(starts), 1, family)
            act = starts.pop()
            self.assertIn(act, range(11), family)
            acts[act].add((ns, family))
        self.assertIn(("exile_core", "windmill"), acts[0])
        self.assertIn(("exile_core", "storehouse"), acts[0])
        self.assertIn(("exile_core", "factory_hall"), acts[9])
        self.assertIn(("hbm", "rbmk"), acts[8])
        self.assertIn(("exile_frontier", "rift_stabilizer"), acts[10])
        visible = set()
        for act in range(11):
            self.assertTrue(acts[act])
            visible |= acts[act]
            print(f"Act {act}: {len(visible)} families")
        self.assertEqual(visible, self.families.keys())
        print(f"{len(self.frames)} layouts")

    def test_mirrors_always_have_a_selectable_base_with_the_same_size(self):
        for (ns, group), sizes in self.families.items():
            for name in sizes:
                if not name.endswith("_mirrored"):
                    continue
                base = name.removesuffix("_mirrored")
                self.assertIn(base, sizes, group)
                a = self.frames[ns, name]["layers"]
                b = self.frames[ns, base]["layers"]
                self.assertNotEqual(a, b)
                self.assertEqual([[len(r) for r in layer] for layer in a], [[len(r) for r in layer] for layer in b])
        self.assertIn("kiln_2_mirrored", self.families["exile_core", "kiln"])

    def test_every_layer_has_a_legend_including_controller_cells(self):
        for name, data in self.frames.items():
            keys = dict(data["keys"])
            plan = data.get("properties", {}).get("plan", {})
            if "controller" in plan:
                keys[data.get("controller", "C")] = plan["controller"]
            layers = data["layers"]
            for layer in layers:
                symbols = set("".join(layer)) - {" "}
                self.assertTrue(symbols <= keys.keys(), (name, symbols - keys.keys()))
                self.assertTrue(all(keys[k] for k in symbols), name)
                self.assertEqual(len(layer), len(layers[0]))
                self.assertTrue(all(len(row) == len(layers[0][0]) for row in layer))
                # Minimum 360px Ledger canvas, allowance for headers, three text lines and controls.
                available = 292 - 52 - 32 - 14 - 32 - 13 * ((len(symbols) + 1) // 2)
                self.assertGreaterEqual(available // len(layer), 6, name)


if __name__ == "__main__":
    unittest.main()
