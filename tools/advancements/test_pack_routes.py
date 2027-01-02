"""Availability across the actual pack, the design reference and legacy worlds."""
import json
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/wiki"))
from advancements import Atlas
from views import Site

CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
FRONTIER = "exile_frontier:"


class PackRoutes(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        def atlas(reference):
            data = {"meta": {"reference": reference}, "pages": [], "guides": []}
            return Atlas(Site(data, lambda spec: None))

        cls.public = atlas(False)
        cls.reference = atlas(True)

    def test_fork_optics_are_available(self):
        for path, item in (("wither/mirror", "oritech:laser_mirror"),
                           ("ender_dragon/receiver", "oritech:laser_receiver")):
            rid = FRONTIER + path
            step = self.reference.nodes[rid]
            self.assertIn({"type": "neoforge:item_exists", "item": item}, step["neoforge:conditions"])
            self.assertIn(rid, self.public.nodes)
            self.assertIn(rid, self.public.tabs[self.reference.roots[rid]]["nodes"])
            self.assertIn(rid, self.public.branches[step["parent"]])
            for criterion in step["criteria"].values():
                for prerequisite in criterion.get("conditions", {}).get("advancements", []):
                    self.assertIn(rid, self.public.next[prerequisite])
        aimed = self.public.nodes[FRONTIER + "wither/designator"]
        arm = FRONTIER + "wither/laser"
        self.assertEqual(aimed["parent"], arm)
        self.assertEqual(aimed["criteria"]["after"]["conditions"]["advancements"], [arm])

    def test_landmarks_remain_reachable_without_retired_providers(self):
        for path, tag, old, new in [
            ("first_spark/jungle_temple", "jungle_temples", "betterjungletemples:jungle_temple", "overgrown_reliquary"),
            ("tolling_ring/delve", "mine_workings", "#bettermineshafts:better_mineshafts", "old_workings"),
        ]:
            step = self.public.nodes[FRONTIER + path]
            location = step["criteria"]["c0"]["conditions"]["player"][0]["predicate"]["location"]
            self.assertEqual(location["structures"], "#exile_core:" + tag)
            entries = json.loads((CORE / f"tags/worldgen/structure/{tag}.json").read_text())["values"]
            self.assertNotIn(old, str(entries))
            self.assertIn({"id": "exile_wilderness:" + new, "required": False}, entries)
            base = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness/worldgen"
            self.assertTrue((base / f"structure/{new}.json").is_file())
            places = json.loads((base / f"structure_set/{new}.json").read_text())
            self.assertGreater(places["placement"].get("frequency", 1), 0)
            self.assertIn("exile_wilderness:" + new, [p["structure"] for p in places["structures"]])
        self.assertEqual(step["requirements"], [["c0", "c1"], ["after"]])
        self.assertIn("betterdungeons:skeleton_dungeon", str(step["criteria"]["c1"]))
        self.assertEqual(step["criteria"]["after"]["conditions"]["advancements"], ["exile_core:landfall/turning"])
        spawns = json.loads((CORE / "exile/structure_spawns/mineshafts.json").read_text())["spawns"]
        self.assertEqual([(s["structures"], s["entity"]) for s in spawns],
                         [("#exile_core:mine_workings", "minecraft:cave_spider")])
