"""Offline station, recipe and model contracts for the Heartblood Altar (#3712)."""
import json
import sys
import unittest
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/progression"))
from recipe_stations import StationModel

CORE = ROOT / "mods/exile-core/src/main/resources"
DATA = CORE / "data/exile_core"
ASSETS = CORE / "assets/exile_core"
FRONTIER = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/recipe"
ALTAR = "exile_core:heartblood_altar"


def read(path):
    return json.loads(path.read_text())


class NoTags:
    """Exercise exact assignments and general grid fallback without loading a pack index."""
    def items(self, tag):
        return ()


class HeartbloodAltar(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.stations = StationModel(NoTags(), [CORE / "data"])
        cls.recipes = read(DATA / "exile/stations/heartblood_altar.json")["recipes"]
        cls.tier = read(DATA / "exile/station_ladders/heartblood.json")["tiers"][0]
        cls.ledger = {r["id"]: r for r in read(DATA / "exile/progression/bosses.json")["entries"]}

    def test_first_call_needs_no_boss_drop(self):
        build = read(DATA / "recipe/station/heartblood_altar.json")
        self.assertEqual(build["result"]["id"], ALTAR)
        self.assertEqual({v for entry in build["key"].values() for v in entry.values()},
                         {"c:ingots/copper", "c:dyes/red", "c:gems/amethyst", "minecraft:stone_bricks"})
        self.assertEqual(self.stations.assign("exile_core:station/heartblood_altar", ALTAR, 3)[0],
                         "exile_core:crafting_stump")
        self.assertEqual(self.tier["station"], ALTAR)
        self.assertEqual(self.tier["places"], 6)
        self.assertEqual(self.tier["act"], self.ledger[ALTAR]["act"])
        self.assertEqual(self.tier["act"], 1)
        self.assertFalse(self.tier["parts"] or self.tier["workroom"])
        for name in ("cracked_tuning_fork", "cracked_tuning_fork_without_create", "sounding_weight"):
            self.assertIn("exile_frontier:" + name, self.recipes)
        for suffix in ("", "_without_create"):
            fork = read(FRONTIER / ("cracked_tuning_fork" + suffix + ".json"))
            units = "".join(fork["pattern"]).replace(" ", "")
            self.assertEqual(sorted(Counter(units).values()), [1, 1, 4])
            self.assertEqual(self.tier["units_per_stroke"], 3)

    def test_only_altar_owns_each_call_and_every_bill_fits(self):
        assignments = Counter(r for path in (DATA / "exile/stations").glob("*.json")
                              for r in read(path).get("recipes", []))
        self.assertEqual(self.stations.grids(ALTAR), {ALTAR})
        outputs = set()
        for rid in self.recipes:
            with self.subTest(recipe=rid):
                r = read(FRONTIER / (rid.split(":")[1] + ".json"))
                self.assertIn(r["type"], {"minecraft:crafting_shaped", "minecraft:crafting_shapeless"})
                ingredients = r["ingredients"] if "ingredients" in r else r["key"].values()
                self.assertLessEqual(len({json.dumps(i, sort_keys=True) for i in ingredients}), self.tier["places"])
                output = r["result"]["id"]
                outputs.add(output)
                self.assertEqual(assignments[rid], 1)
                self.assertEqual(self.stations.assign(rid, output, 3), (ALTAR, True))
                self.assertGreaterEqual(self.ledger[output]["act"], self.tier["act"])
        self.assertEqual(outputs, {key for key, v in self.ledger.items() if v.get("station") == "exile:heartblood_altar"})
        self.assertTrue({"exile_frontier:" + name for name in
                         ("keepers_crucible", "seal_harness", "starwatch_chart_voice", "cannon_frame")} <= outputs)
        self.assertEqual(self.stations.assign("exile_frontier:sounding_charge", "exile_frontier:sounding_charge", 5)[0],
                         "exile_core:engineering_bench")
        for name in ("winding_key", "work_order", "gorging_cask", "hangar_key", "fulgurium_wire"):
            self.assertNotIn("exile_frontier:" + name, self.recipes)

    def test_circle_keeps_the_real_altar_and_matches_the_plan(self):
        frame = read(DATA / "exile/multiblocks/heartblood_circle.json")
        self.assertEqual(frame["layers"], [["GSG", "SCS", "GSG"], ["   ", " A ", "   "]])
        self.assertEqual(frame["controller"], "C")
        self.assertEqual(frame["keys"], {"A": ALTAR, "G": "minecraft:copper_grate",
                                         "S": "minecraft:stone_bricks", "C": "minecraft:chiseled_stone_bricks"})
        self.assertEqual(frame["form"]["keep"], ["A"])
        self.assertEqual(frame["upgrades"]["act"], self.tier["act"])
        model = read(ASSETS / ("models/" + frame["form"]["model"].split(":")[1] + ".json"))
        self.assertEqual(frame["form"]["body"]["at"], [8, 8, 8])
        self.assertEqual(max(e["to"][1] for e in model["elements"]), 16, "leave the altar exposed")
        self.assertEqual({tuple(int((e["from"][i] + 16) // 16) for i in (0, 2)) for e in model["elements"]},
                         {(x, z) for x in range(3) for z in range(3)})
        for tex in model["textures"].values():
            self.assertTrue((ASSETS / ("textures/" + tex.split(":")[1] + ".png")).is_file(), tex)

    def test_first_rites_have_costs_and_complete_player_text(self):
        rites = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]["rites"]
        lang = read(ASSETS / "lang/en_us.json")
        self.assertEqual(set(rites), {"storm_sight", "featherfall"})
        self.assertEqual({r["school"] for r in rites.values()}, {"lightning", "evocation"})
        self.assertEqual({r["offering"] for r in rites.values()}, {"minecraft:copper_ingot", "minecraft:feather"})
        self.assertTrue(1 <= rites["storm_sight"]["radius"] <= 32)
        for name, r in rites.items():
            self.assertTrue(1 <= r["seconds"] <= 600)
            self.assertIn("exile_core.spellcraft.school." + r["school"], lang)
            for suffix in ("", ".detail", ".cast"):
                self.assertIn("exile_core.heartblood." + name + suffix, lang)

    def test_model_tracks_the_six_hit_centres(self):
        model = read(ASSETS / "models/block/heartblood_altar.json")
        for texture in model["textures"].values():
            self.assertTrue((ASSETS / "textures" / (texture.split(":")[1] + ".png")).is_file(), texture)
        centres = set()
        for box in model["elements"]:
            for face in box["faces"].values():
                self.assertIn(face["texture"][1:], model["textures"])
            if box["faces"].get("up", {}).get("texture") == "#kerf":
                centres.add(tuple((box["from"][i] + box["to"][i]) / 2 for i in (0, 2)))
        self.assertEqual(centres, {(x, z) for z in (8, 12) for x in (4, 8, 12)})
        variants = read(ASSETS / "blockstates/heartblood_altar.json")["variants"]
        for i, facing in enumerate(("north", "east", "south", "west")):
            self.assertEqual(variants["facing=" + facing].get("y", 0), i * 90)


if __name__ == "__main__":
    unittest.main()
