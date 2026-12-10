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
import acts  # noqa: E402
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
    (c / "villages" / "smallvillage.json").write_text(json.dumps({"weight": 3, "biome_tags": [
        "#c:is_plains", "#millenaire:is_temperate_forest", "#c:is_forest", "#millenaire:is_meadow"], "layout": [
        {"plan": "millenaire:testfolk/townhall", "role": "centre"},
        {"plan": "millenaire:testfolk/hut", "role": "start"},
        {"plan": "millenaire:testfolk/hut", "role": "core"}]}))
    (c / "namelists" / "men_names.txt").write_text("\n".join(
        ["Aldric", "Bertram", "Cuthbert", "Dunstan", "Edmund", "Frideric", "Godwin", "Hereward", "Ivo"]))
    (c / "namelists" / "women_names.txt").write_text("\n".join(
        ["Aelfgifu", "Beatrix", "Cyneburh", "Domnoc", "Edith", "Frideswide", "Gytha", "Hild", "Isolde"]))
    (c / "namelists" / "family_names.txt").write_text("de Montfort\nLe Brun\nAnglès\nFitz-Osbern\n")
    return c


def make_ledger(root: Path) -> Path:
    """A two-file ledger: exact rows win over globs, the last matching glob wins, a hide row marks an id gone."""
    led = root / "ledger"
    led.mkdir()
    head = "mod,item,name,kind,act,gate,station,skill,level,change,mechanism,replaced_by,notes\n"
    (led / "a.csv").write_text(head + "minecraft,minecraft:mud_brick*,,block,1,,,,,keep,,,\n"
                               "minecraft,minecraft:chest,,block,0,,,,,keep,,,\n")
    (led / "b.csv").write_text(head + "quark,quark:*,,block,3,,,,,keep,,,\n"
                               "quark,quark:thatch*,,block,0,,,,,keep,,,\n"
                               "quark,quark:old_thing,,block,0,,,,,hide,,,\n")
    return led


class Convert(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        make_culture(self.root)
        self.out = self.root / "out"
        self.work = self.root / "work"
        self.assertEqual(0, convert.main([str(self.root), "--out", str(self.out), "--work", str(self.work),
                                          "--ledger", str(make_ledger(self.root)), "--peoples", "testfolk=settler"]))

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
        report = json.loads((self.work / "report.json").read_text())
        self.assertEqual({"millenaire:unknown_thing": 1}, report["unmapped_blocks"])

    def test_upgrade_stage_keeps_its_air(self):
        root = templates.read_nbt((self.out / "data/exile_command/structure/blueprints/testfolk/hut/a_1.nbt").read_bytes())
        names_ = sorted(n for *_, n, _ in templates.blocks_of(root))
        self.assertEqual(["minecraft:air", "quark:thatch_stairs"], names_)

    def test_stage_carries_the_act_its_blocks_need(self):
        bp = json.loads((self.out / "data/exile_command/command_blueprints/testfolk/hut.json").read_text())
        self.assertEqual([1, 0], [s["act"] for s in bp["variants"][0]["stages"]])  # mud bricks are Act 1 here
        report = json.loads((self.work / "report.json").read_text())
        self.assertEqual({"testfolk": {"0": 1, "1": 1}}, report["stage_acts"])
        self.assertIn("meadow:straw_bed", report["unledgered_blocks"])  # no row in the test ledger

    def test_layout_slots_in_order_with_tiers(self):
        layout = json.loads((self.out / "data/exile_command/command_town_layouts/testfolk/smallvillage.json").read_text())
        self.assertEqual(["start", "core"], [s["tier"] for s in layout["slots"]])  # no townhall blueprint: dropped
        self.assertEqual(["settler"], layout["peoples"])
        # his own tags become ones the pack has, without repeats (#2569)
        self.assertEqual(["#c:is_plains", "#c:is_forest", "minecraft:meadow"], layout["biome_tags"])

    def test_names_culture_is_markov_only(self):
        culture = json.loads((self.work / "data/exile_core/exile/naming/cultures/testfolk.json").read_text())
        kinds = {p["kind"] for k, p in culture["parts"].items() if k != "given"}
        self.assertEqual({"markov"}, kinds)
        self.assertTrue(all(p["novel"] for k, p in culture["parts"].items() if k != "given"))
        self.assertIn("Montfort", culture["corpora"]["family"])
        self.assertIn("Angles", culture["corpora"]["family"])  # accents folded
        self.assertNotIn("de", culture["corpora"]["family"])
        self.assertTrue((self.work / "names/testfolk/male.txt").exists())
        self.assertFalse((self.out / "names").exists())  # drawn from his lists: never in the data pack
        self.assertFalse((self.out / "data/exile_core").exists())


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


class Ledger(unittest.TestCase):
    def test_exact_beats_glob_and_last_glob_wins(self):
        with tempfile.TemporaryDirectory() as tmp:
            a = acts.Acts(make_ledger(Path(tmp)))
        self.assertEqual(1, a.act("minecraft:mud_brick_wall"))
        self.assertEqual(0, a.act("quark:thatch_slab"))
        self.assertEqual(3, a.act("quark:paper_wall"))
        self.assertTrue(a.gone("quark:old_thing"))
        self.assertIsNone(a.act("minecraft:stone"))


class Peoples(unittest.TestCase):
    def test_flags_override_the_table_per_style(self):
        got = convert.peoples_of(["norman=starwatch"], {"_comment": "x", "norman": ["settler"], "mayan": ["starwatch"]})
        self.assertEqual({"norman": ["starwatch"], "mayan": ["starwatch"]}, got)

    def test_every_style_has_a_live_culture(self):
        table = json.loads((HERE / "trades.json").read_text())["peoples"]
        cultures = HERE.parent.parent / "mods/exile-core/src/main/resources/data/exile_core/exile/naming/cultures"
        for style, cs in table.items():
            if not style.startswith("_"):
                for c in cs:
                    self.assertTrue((cultures / f"{c}.json").exists(), f"{style}={c}")


class Map(unittest.TestCase):
    def test_block_map_targets_are_ours(self):
        data = json.loads((HERE / "block_map.json").read_text())
        for src, rule in data["blocks"].items():
            self.assertFalse(rule["to"].startswith("millenaire:"), src)
            self.assertIn(":", rule["to"], src)
        bm = plans.BlockMap(data)
        self.assertEqual(("minecraft:campfire", {"facing": "east", "lit": "false"}, "furnace"),
                         bm.convert("millenaire:mock_facing_marker", {"type": "furnace", "facing": "east"}))
        bm = plans.BlockMap(data)
        self.assertEqual(("minecraft:stone_bricks", {}, None), bm.convert("millenaire:mock_free", {"material": "stone_brick"}))
        self.assertEqual((None, {}, None), bm.convert("millenaire:mock_marker", {"type": "preserve_ground"}))


class WorkSpots(unittest.TestCase):
    """trades.json `work_spots` re-marks a boxed-in work spot (#2754), and the converted plans carry it."""

    def test_moves_the_first_work_point_or_adds_one(self):
        pts = [{"kind": "door", "pos": [0, 1, 0]}, {"kind": "work", "pos": [5, 1, 5]}, {"kind": "work", "pos": [6, 1, 6]}]
        got = plans.work_spot(pts, [2, 1, 3])
        self.assertEqual([[0, 1, 0], [2, 1, 3], [6, 1, 6]], [p["pos"] for p in got])
        self.assertEqual([5, 1, 5], pts[1]["pos"])  # the input is left as it was
        self.assertEqual({"kind": "work", "pos": [1, 1, 1]}, plans.work_spot(pts[:1], [1, 1, 1])[0])
        self.assertIs(pts, plans.work_spot(pts, None))

    def test_converted_plans_carry_the_table(self):
        root = HERE.parent.parent / "datapacks/exile-world/data/exile_command/command_blueprints"
        for key, pos in json.loads((HERE / "trades.json").read_text())["work_spots"].items():
            if key.startswith("_"):
                continue
            style, building, vs = key.split("/")
            variant, stage = vs.rsplit("_", 1)
            f = root / style / f"{building}.json"
            if not f.exists():
                continue
            v = next(v for v in json.loads(f.read_text())["variants"] if v["variant"] == variant)
            st = next(s for s in v["stages"] if s["stage"] == int(stage))
            self.assertEqual(pos, next(p["pos"] for p in st["points"] if p["kind"] == "work"), key)


class Orientation(unittest.TestCase):
    """His orientation codes read as 0 north, 1 east, 2 south, 3 west (role/growth/Sites.facing; #2519): in the
    converted plans, the door point (his path start) lies most often on the side each code names."""

    def test_doors_face_the_side_the_code_names(self):
        root = HERE.parent.parent / "datapacks/exile-world/data/exile_command/command_blueprints"
        files = sorted(root.glob("**/*.json"))
        if not files:
            self.skipTest("no converted plans in the data pack")
        sides = {0: "north", 1: "east", 2: "south", 3: "west"}
        tally = {o: {s: 0 for s in sides.values()} for o in sides}
        for f in files:
            for v in json.loads(f.read_text())["variants"]:
                o = int(v.get("orientation", 0))
                sx, _, sz = v["stages"][0]["size"]
                for st in v["stages"]:
                    for p in st.get("points", []):
                        if p["kind"] != "door":
                            continue
                        x, _, z = p["pos"]
                        gaps = {"north": z, "south": sz - 1 - z, "west": x, "east": sx - 1 - x}
                        tally[o][min(gaps, key=gaps.get)] += 1
        for o, side in sides.items():
            if sum(tally[o].values()):
                self.assertEqual(side, max(tally[o], key=tally[o].get), f"orientation {o}: {tally[o]}")


if __name__ == "__main__":
    unittest.main()
