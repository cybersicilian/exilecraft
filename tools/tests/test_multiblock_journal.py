"""Check the live data contract for the Ledger, including optional mods and unformed controllers."""
import csv
import json
import re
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

    def test_blueprint_replaces_the_paper_recipe_and_unlocks_with_robots(self):
        res = ROOT / "mods/exile-compat/src/main/resources"
        recipe = res / "data/exile_compat/recipe"
        self.assertFalse((recipe / "multiblock_plan.json").exists())
        bench = "exile_compat:blueprint_workbench"
        legacy = "exile_compat:multiblock_plan"
        self.assertEqual(self.lang["exile_core.ledger.tab.blueprint"], "Blueprint")
        self.assertFalse(any(self.lang.get("exile_core.ledger.frames." + k) for k in ("load", "hold", "robots")))
        table = json.loads((recipe / "blueprint_workbench.json").read_text())
        self.assertEqual(table["result"]["id"], bench)
        self.assertEqual({c["modid"] for c in table["neoforge:conditions"]}, {"minetorio", "exile_core", "create"})
        self.assertEqual(set("".join(table["pattern"])) - {" "}, set(table["key"]))
        ledger = ROOT / "docs/progression/ledger"
        rows = {}
        for family in ("gear", "factory-sim"):
            with (ledger / (family + ".csv")).open() as stream:
                rows.update((r["item"], r) for r in csv.DictReader(stream))
        for field in ("act", "skill", "level", "station"):
            self.assertEqual(rows[bench][field], rows["minetorio:construction_robot"][field])
        self.assertEqual(rows[legacy]["change"], "hide")
        data = json.loads((RES / "data/exile_core/exile/progression/gear.json").read_text())
        gates = {row["id"]: row for row in data["entries"]}
        self.assertEqual(gates[bench]["act"], 6)
        self.assertEqual(gates[bench]["level"], 38)
        self.assertEqual(gates[legacy]["change"], "hide")
        hidden = ROOT / "datapacks/exile-progression/data/c/tags/item/hidden_from_recipe_viewers.json"
        self.assertIn({"id": legacy, "required": False}, json.loads(hidden.read_text())["values"])

    def test_workbench_model_and_survival_drops(self):
        res = ROOT / "mods/exile-compat/src/main/resources"
        assets = res / "assets/exile_compat"
        data = res / "data"
        bench = "exile_compat:blueprint_workbench"
        loot = json.loads((data / "exile_compat/loot_table/blocks/blueprint_workbench.json").read_text())
        self.assertEqual(loot["pools"][0]["entries"][0]["name"], bench)
        tag = json.loads((data / "minecraft/tags/block/mineable/axe.json").read_text())
        self.assertIn({"id": bench, "required": False}, tag["values"])
        state = json.loads((assets / "blockstates/blueprint_workbench.json").read_text())
        item = json.loads((assets / "models/item/blueprint_workbench.json").read_text())
        self.assertEqual(state["variants"][""]["model"], item["parent"])
        model = json.loads((assets / "models/block/blueprint_workbench.json").read_text())
        for element in model["elements"]:
            for lo, hi in zip(element["from"], element["to"]):
                self.assertTrue(0 <= lo < hi <= 16)
            for face in element["faces"].values():
                self.assertIn(face["texture"][1:], model["textures"])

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
        diagram = RES.parent / "java/com/cybersicilian/exile_core/ledger/client/FrameDiagram.java"
        window = int(re.search(r"int WINDOW = (\d+);", diagram.read_text()).group(1))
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
                # FrameDiagram pans large plans and bounds the two-column key to leave 6px per tile.
                width, depth = len(layer[0]), len(layer)
                nav = 14 if max(width, depth) > window else 0
                available = 292 - 52 - 32 - 14 - 32 - nav
                for z in range(0, depth, window):
                    visible = min(window, depth - z)
                    legend = min((len(symbols) + 1) // 2, max(0, (available - visible * 6) // 13))
                    self.assertGreaterEqual((available - 13 * legend) // visible, 6, name)
                # Even a partial last page must expose every instruction, including checked air.
                paged = [row[x:x + window] for z in range(0, depth, window)
                         for row in layer[z:z + window] for x in range(0, width, window)]
                self.assertEqual("".join(paged), "".join(layer), name)


if __name__ == "__main__":
    unittest.main()
