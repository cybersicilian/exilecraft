#!/usr/bin/env python3
"""Tests for tools/millenaire (#2508) on a small made-up culture, so they run without Millénaire's files.

    python3 -I tools/millenaire/test_convert.py
"""
import json
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent / "structures"))
import convert  # noqa: E402
import names  # noqa: E402
import nbt_write  # noqa: E402
import plans  # noqa: E402
import templates  # noqa: E402


def make_culture(root: Path) -> Path:
    c = root / "cultures" / "testfolk"
    (c / "buildings" / "houses").mkdir(parents=True)
    (c / "villages").mkdir()
    (c / "namelists").mkdir()
    (c / "culture.json").write_text("{}")
    (c / "buildings" / "houses" / "hut.json").write_text(json.dumps({
        "building_id": "hut", "category": "houses", "max_count": 2, "male": ["lumberman"], "female": ["wife"],
        "variants": [{"variant": "a", "building_orientation": 1, "ground_level": -1, "levels": [
            {"level": 0, "footprint": {}, "priority": 50, "tags": ["home"]},
            {"level": 1, "footprint": {}, "priority": 10},
            {"level": 2, "footprint": {}, "priority": 5}]}]}))
    nbt_write.write_template(c / "buildings" / "houses" / "hut_a_0.nbt", (3, 3, 3), [
        ((0, 0, 0), "millenaire:mud_brick", {}),
        ((1, 0, 0), "millenaire:mock_marker", {"type": "crafting_pos"}),
        ((2, 0, 0), "millenaire:mock_chest", {"chest_type": "main", "facing": "north", "guess": "false"}),
        ((0, 1, 1), "millenaire:straw_bed", {"part": "head", "facing": "south", "occupied": "false"}),
        ((1, 1, 1), "millenaire:unknown_thing", {}),
    ])
    nbt_write.write_template(c / "buildings" / "houses" / "hut_a_1.nbt", (3, 3, 3), [
        ((0, 0, 0), "minecraft:air", {}), ((0, 2, 0), "millenaire:thatch_stairs", {"facing": "east", "half": "bottom"})])
    (c / "villages" / "smallvillage.json").write_text(json.dumps({"weight": 3, "layout": [
        {"plan": "millenaire:testfolk/townhall", "role": "centre"},
        {"plan": "millenaire:testfolk/hut", "role": "start"},
        {"plan": "millenaire:testfolk/hut", "role": "core"}]}))
    (c / "namelists" / "men_names.txt").write_text("\n".join(
        ["Aldric", "Bertram", "Cuthbert", "Dunstan", "Edmund", "Frideric", "Godwin", "Hereward", "Ivo"]))
    (c / "namelists" / "women_names.txt").write_text("\n".join(
        ["Aelfgifu", "Beatrix", "Cyneburh", "Domnoc", "Edith", "Frideswide", "Gytha", "Hild", "Isolde"]))
    (c / "namelists" / "family_names.txt").write_text("de Montfort\nLe Brun\nAnglès\nFitz-Osbern\n")
    return c


class Convert(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        make_culture(self.root)
        self.out = self.root / "out"
        self.assertEqual(0, convert.main([str(self.root), "--out", str(self.out), "--peoples", "testfolk=settler"]))

    def tearDown(self):
        self.tmp.cleanup()

    def test_stages_keep_levels_until_a_missing_one(self):
        bp = json.loads((self.out / "data/exile_command/command_blueprints/testfolk/hut.json").read_text())
        stages = bp["variants"][0]["stages"]
        self.assertEqual([0, 1], [s["stage"] for s in stages])  # level 2 has no template, so it stops there
        self.assertEqual(["woodcutter"], bp["trades"])
        self.assertEqual("workshop", bp["district"])
        self.assertEqual(-1, stages[0]["ground"])
        self.assertEqual(["home"], stages[0]["tags"])

    def test_blocks_mapped_markers_lifted_beds_completed(self):
        root = templates.read_nbt((self.out / "data/exile_command/structure/blueprints/testfolk/hut/a_0.nbt").read_bytes())
        got = {(x, y, z): (n, p) for x, y, z, n, p in templates.blocks_of(root)}
        self.assertEqual("minecraft:mud_bricks", got[(0, 0, 0)][0])
        self.assertEqual(("minecraft:chest", {"facing": "north"}), got[(2, 0, 0)])
        self.assertNotIn((1, 0, 0), got)  # the work marker is a point, not a block
        self.assertNotIn((1, 1, 1), got)  # unmapped: left out, reported
        self.assertEqual("foot", got[(0, 1, 0)][1]["part"])  # head at z=1 facing south: foot one step north
        bp = json.loads((self.out / "data/exile_command/command_blueprints/testfolk/hut.json").read_text())
        stage = bp["variants"][0]["stages"][0]
        self.assertEqual(1, stage["beds"])
        kinds = {p["kind"] for p in stage["points"]}
        self.assertEqual({"work", "store"}, kinds)
        report = json.loads((self.out / "report.json").read_text())
        self.assertEqual({"millenaire:unknown_thing": 1}, report["unmapped_blocks"])

    def test_upgrade_stage_keeps_its_air(self):
        root = templates.read_nbt((self.out / "data/exile_command/structure/blueprints/testfolk/hut/a_1.nbt").read_bytes())
        names_ = sorted(n for *_, n, _ in templates.blocks_of(root))
        self.assertEqual(["minecraft:air", "minecraft:spruce_stairs"], names_)

    def test_layout_slots_in_order_with_tiers(self):
        layout = json.loads((self.out / "data/exile_command/command_town_layouts/testfolk/smallvillage.json").read_text())
        self.assertEqual(["start", "core"], [s["tier"] for s in layout["slots"]])  # no townhall blueprint: dropped
        self.assertEqual(["settler"], layout["peoples"])

    def test_names_culture_is_markov_only(self):
        culture = json.loads((self.out / "data/exile_core/exile/naming/cultures/testfolk.json").read_text())
        kinds = {p["kind"] for k, p in culture["parts"].items() if k != "given"}
        self.assertEqual({"markov"}, kinds)
        self.assertTrue(all(p["novel"] for k, p in culture["parts"].items() if k != "given"))
        self.assertIn("Montfort", culture["corpora"]["family"])
        self.assertIn("Angles", culture["corpora"]["family"])  # accents folded
        self.assertNotIn("de", culture["corpora"]["family"])
        self.assertTrue((self.out / "names/testfolk/male.txt").exists())


class Names(unittest.TestCase):
    def test_corpus_of(self):
        self.assertEqual("female", names.corpus_of("women_names"))
        self.assertEqual("male", names.corpus_of("men_names"))
        self.assertEqual("family", names.corpus_of("noble_family_names"))
        self.assertEqual("anyone", names.corpus_of("merchant_art_first_names"))
        self.assertEqual("place", names.corpus_of("villages"))

    def test_words(self):
        self.assertEqual(["Vif-argent"], names.words("Vif-argent"))
        self.assertEqual(["Weilbourg"], names.words("de Weilbourg"))


class Map(unittest.TestCase):
    def test_block_map_targets_are_vanilla_ids(self):
        data = json.loads((HERE / "block_map.json").read_text())
        for src, rule in data["blocks"].items():
            self.assertTrue(rule["to"].startswith("minecraft:"), src)
        bm = plans.BlockMap(data)
        self.assertEqual(("minecraft:stone_bricks", {}, None), bm.convert("millenaire:mock_free", {"material": "stone_brick"}))
        self.assertEqual((None, {}, None), bm.convert("millenaire:mock_marker", {"type": "preserve_ground"}))


if __name__ == "__main__":
    unittest.main()
