"""Offline station, recipe and model contracts for the Ritual Cairn (#3712)."""
import csv
import json
import sys
import unittest
from itertools import combinations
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
        self.assertEqual(frame["layers"], [["GSG", "SCS", "GSG"], ["P P", " A ", "P P"]])
        self.assertEqual(frame["controller"], "C")
        self.assertEqual(frame["keys"], {"A": ALTAR, "G": "minecraft:copper_grate", "P": "minecraft:flower_pot",
                                         "S": "minecraft:stone_bricks", "C": "minecraft:chiseled_stone_bricks"})
        self.assertEqual(frame["form"]["keep"], ["A"])
        self.assertEqual(frame["upgrades"]["act"], self.tier["act"])
        self.assertEqual(frame["form"]["parts"]["P"], "chalice")
        decorations = frame["form"]["dress"]
        self.assertTrue({f"key:cup_{i}" for i in range(4)} <= {k for d in decorations for k in d.get("when", [])})
        self.assertTrue({f"key:course_{i}" for i in range(2, 6)} <= {k for d in decorations for k in d.get("when", [])})
        body = frame["form"]["body"]
        for piece in [frame["form"], *decorations]:
            model = read(ASSETS / ("models/" + piece["model"].split(":")[1] + ".json"))
            for tex in model["textures"].values():
                self.assertTrue((ASSETS / ("textures/" + tex.split(":")[1] + ".png")).is_file(), tex)
            for e in model["elements"]:
                lo, hi = [[(v-8)*body["scale"]+offset for v,offset in zip(e[k],body["at"])]
                          for k in ("from", "to")]
                if hi[1] > 16.01:
                    self.assertTrue(hi[0] < .01 or lo[0] > 15.99 or hi[2] < .01 or lo[2] > 15.99,
                                    (piece["model"], lo, hi, "keep the altar accessible"))

    def test_cairn_feedback_assets(self):
        sounds = read(ASSETS / "sounds.json")
        lang = read(ASSETS / "lang/en_us.json")
        for name in ("chalice", "tempest_pulse", "tempest_release"):
            event = sounds["ritual."+name]
            self.assertTrue(lang[event["subtitle"]])
            self.assertEqual(event["sounds"], ["exile_core:ritual/"+name])
            data = (ASSETS / "sounds/ritual" / (name+".ogg")).read_bytes()
            self.assertEqual(data[:4], b"OggS")
            header = data.index(b"\x01vorbis")
            self.assertEqual(data[header+11], 1, "positional effects must be mono")
            self.assertEqual(int.from_bytes(data[header+12:header+16], "little"), 48000)
        dress = read(DATA / "exile/multiblocks/heartblood_circle.json")["form"]["dress"]
        for i in range(4):
            cup = next(d for d in dress if d["model"].endswith(f"_cup_{i}"))
            self.assertEqual(cup["when"], [f"key:cup_{i}", f"!until:pour_until_{i}"])

    def test_chalice_surfaces_fit_the_four_bowls(self):
        body = read(DATA / "exile/multiblocks/heartblood_circle.json")["form"]["body"]
        models = ASSETS / "models/formed"
        for index in range(4):
            cup = read(models / f"heartblood_circle_cup_{index}.json")
            # Full depth and all four inlays switch together on one cup key.
            self.assertEqual(len(cup["elements"]), 5)
            def bounds(e):
                return [[(v-8)*body["scale"]+offset for v,offset in zip(e[k],body["at"])]
                        for k in ("from","to")]
            corners = [bounds(e) for e in cup["elements"]]
            lo, hi = max(corners, key=lambda pair: pair[1][1])
            for axis, bit in ((0,1), (2,2)):
                # Same centre as the partial surface and the pulsing stem.
                center = 8 + (14 if index & bit else -14)
                self.assertAlmostEqual(lo[axis], center-4, places=2)
                self.assertAlmostEqual(hi[axis], center+4, places=2)
            self.assertAlmostEqual(lo[1], 26, places=2)
            self.assertAlmostEqual(hi[1], 29.82, places=2)
        # The renderer moves the partial surface, keeping its top below the rim.
        meniscus = read(models / "heartblood_meniscus.json")["elements"][0]
        self.assertEqual(meniscus["from"], [4,7.78,4])
        self.assertEqual(meniscus["to"], [12,8.22,12])

    def test_physical_patterns_are_reversals_and_keep_boss_recipes_distinct(self):
        props = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]
        spells = props["rites"]
        self.assertEqual(spells["storm_sight"]["pattern"], ["CAC", "FAF"])
        self.assertEqual(spells["featherfall"]["pattern"], ["FAF", "CAC"])
        self.assertEqual({k: props["focus"][k] for k in "CAF"}, {"C":"minecraft:copper_ingot","A":"minecraft:amethyst_shard","F":"minecraft:feather"})
        self.assertEqual(set(props["sacrifices"]), {"minecraft:rotten_flesh", "minecraft:spider_eye"})
        # All focus sets contain feathers. No altar-owned boss bill can accept one.
        for rid in self.recipes:
            bill = read(FRONTIER / (rid.split(":")[1] + ".json"))
            self.assertNotIn("feather", json.dumps(bill), rid)
        for name, rite in spells.items():
            self.assertIn(rite["school"], ("evocation", "lightning", "ice", "nature", "holy", "blood", "fire", "eldritch"))
            self.assertIn("F", "".join(rite["pattern"]))
            self.assertTrue(0 < rite["resonance"] <= rite["ticks"])
            lang = read(ASSETS / "lang/en_us.json")
            self.assertIn("exile_core.heartblood." + name, lang)
            detail = "star.range" if name.startswith("star_") else name + ".detail"
            self.assertIn("exile_core.heartblood." + detail, lang)

    def test_materials_fit_the_course_and_school(self):
        props = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]
        # Gold corners open II in Act 2, obsidian opens III in Act 4. A Star
        # already requires a Wither kill. Blood and eldritch open later.
        ledger = {}
        for filename in ("ars", "botania", "create-core", "food", "gear", "magic", "materials", "vanilla"):
            with (ROOT / "docs/progression/ledger" / (filename+".csv")).open() as source:
                for row in csv.DictReader(source):
                    if row["act"].isdigit() and row["change"] in {"keep", "gate", "recipe"}:
                        ledger[row["item"]] = int(row["act"])
        cuts = read(ROOT / "datapacks/exile-progression/data/exile_core/exile/recipe_rules/ledger_cuts.json")
        mods = set()
        for key, rite in props["rites"].items():
            act = max((0,1,2,4,4,4)[rite["tier"]], {"blood":5, "eldritch":6}.get(rite["school"],0),
                      4 if key.startswith("star_") else 0)
            wells = [props["focus"][k] for k in "".join(rite["pattern"])]
            if key not in ("storm_sight", "featherfall"):
                self.assertTrue(any(isinstance(v, dict) for v in wells), key)
            for value in wells + ([rite["offering"]] if "offering" in rite else []):
                item = value if isinstance(value, str) else value["item"]
                mods.add(item.split(":")[0])
                entry = "botania:*_mystical_petal" if item.endswith("_mystical_petal") else item
                self.assertNotIn(item, cuts["remove_outputs"])
                self.assertIn(entry, ledger, key)
                self.assertLessEqual(ledger[entry], act, (key, item))
        self.assertGreaterEqual(len(mods - {"minecraft"}), 6)

    def test_partial_installs_keep_one_distinct_pattern_per_rite(self):
        props = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]
        rites = props["rites"]
        values = list(props["focus"].values()) + [r["offering"] for r in rites.values() if "offering" in r]
        mods = {v["item"].split(":")[0] for v in values if isinstance(v, dict)}
        for n in range(len(mods)+1):
            for installed in combinations(sorted(mods), n):
                def resolve(v):
                    if isinstance(v, str):
                        return v
                    self.assertTrue(v["fallback"].startswith("minecraft:"))
                    return v["item"] if v["item"].split(":")[0] in installed else v["fallback"]
                seen = set()
                for name, rite in rites.items():
                    pattern = tuple(resolve(props["focus"][k]) for k in "".join(rite["pattern"]))
                    self.assertNotIn(pattern, seen, (name, installed))
                    seen.add(pattern)
                    self.assertIn("minecraft:feather", pattern)
                    self.assertNotIn("minecraft:nether_star", pattern)
                    if "offering" in rite:
                        self.assertNotIn(resolve(rite["offering"]), ("minecraft:air", "minecraft:nether_star"))

    def test_each_layer_adds_recognizable_rites_and_a_steeper_sacrifice(self):
        props = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]
        rites = props["rites"]
        self.assertEqual(Counter(r["tier"] for k,r in rites.items() if not k.startswith("star_")), {1:5, 2:5, 3:7, 4:5, 5:5})
        for name, r in rites.items():
            self.assertEqual(list(map(len, r["pattern"])), [3, 3])
            self.assertLessEqual(min(4, r["tier"]), r["blood"])
            self.assertLessEqual(r["blood"], 4)
            self.assertEqual(r.get("count", 0), r["tier"] - 1)
            self.assertEqual("offering" in r, r["tier"] > 1)
            for tier in range(r["tier"], 6):
                radius = r["radius"] + (tier-r["tier"])*r["extra_radius"]
                if radius > 48:
                    self.assertEqual((name, tier, radius), ("storm_sight", 5, 52))
                self.assertLessEqual(r["seconds"] + (tier-r["tier"])*r["extra_seconds"], 600)
        self.assertEqual(rites["heart_ward"]["offering"], "exile_core:congealed_blood")
        self.assertEqual(rites["heart_ward"]["school"], "blood")

    def test_heart_ward_requires_one_act_five_altar_batch(self):
        ward = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]["rites"]["heart_ward"]
        rows = read(DATA / "exile/progression/materials.json")["entries"]
        material = next(r for r in rows if r["id"] == ward["offering"])
        self.assertEqual((material["act"], material["station"]), (5, "neovitae:ara_vitae"))
        recipe = read(ROOT / "datapacks/exile-progression/data/exile_core/recipe/roles/congealed_blood.json")
        self.assertEqual(recipe["type"], "neovitae:ara_vitae_recipe")
        self.assertEqual((recipe["minTier"], recipe["bloodNeeded"]), (1, 500))
        self.assertEqual(recipe["input"], {"tag": "c:dusts/salt"})
        self.assertEqual(recipe["output"], {"id": ward["offering"], "count": ward["count"]})
        self.assertEqual(ward["count"], 2)

    def test_course_models_fit_the_baker_and_keep_their_corner_materials(self):
        formed = ASSETS / "models/formed"
        layers = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]["foundations"]
        for tier, layer in enumerate(layers,2):
            for part in ("ledge","keystone"):
                model = read(formed / f"heartblood_{part}_{tier}.json")
                self.assertIn(layer["corners"].replace(":",":block/"),model["textures"].values())
                for e in model["elements"]:
                    for lo, hi in zip(e["from"],e["to"]):
                        self.assertTrue(-16 <= lo < hi <= 32)
                    for face in e["faces"].values():
                        self.assertIn(face["texture"][1:],model["textures"])
        for part in ("ember","orbit"):
            self.assertTrue(read(formed / f"heartblood_{part}.json")["elements"])

    def test_star_page_uses_the_same_six_wells_and_payments(self):
        props = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]
        labels = read(ASSETS / "lang/en_us.json")
        stars = {k:v for k,v in props["rites"].items() if k.startswith("star_")}
        self.assertEqual({labels["exile_core.heartblood."+k]:r["tier"] for k,r in stars.items()},
                         {"Haste":1, "Speed":1, "Jump Boost":2, "Resistance":2, "Strength":3, "Regeneration":4})
        for rite in stars.values():
            self.assertEqual(rite["seconds"],9)
            self.assertGreater(rite["resonance"],0)
            self.assertGreater(rite["ticks"],0)
            self.assertEqual(rite["blood"],rite["tier"])

    def test_battle_and_peace(self):
        rites = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]["rites"]
        for key in ("battle", "peace"):
            r = rites[key]
            self.assertEqual((r["radius"], r["seconds"], r["tier"]), (48, 600, 3))
        self.assertIn("world.CairnSpawnMixin", read(DATA.parents[1] / "exile_core.mixins.json")["mixins"])

    def test_world_rites_and_book(self):
        rites = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]["rites"]
        self.assertEqual([r["tier"] for k,r in rites.items() if not k.startswith("star_")], [n for n in range(1, 6) for _ in range(7 if n == 3 else 5)])
        for key, tier in (("wolf_call",1),("sunbreak",1),("rain_song",2),("soul_stitch",2),
                          ("iron_oath",3),("tempest",3)):
            self.assertEqual(rites[key]["tier"],tier)
        self.assertEqual(rites["soul_stitch"]["offering"], "minecraft:amethyst_shard")
        for name, size in [("folio",(320,236)), ("illuminations",(96,96))]:
            file = ASSETS / "textures/gui/plinth" / (name+".png")
            import struct
            self.assertEqual(struct.unpack(">II",file.read_bytes()[16:24]),size)
            self.assertFalse(read(Path(str(file)+".mcmeta"))["texture"]["blur"])

    def test_storage_and_station_identity(self):
        lang = read(ASSETS / "lang/en_us.json")
        for k in ["block.exile_core.heartblood_altar", "exile_core.heartblood.title",
                  "exile_core.multiblock.heartblood_circle", "recipe_kind.exile_core.station.exile_core.heartblood_altar"]:
            self.assertEqual(lang[k], "Ritual Cairn")
        self.assertEqual(lang["item.exile_core.blood_vessel"], "Blood Vessel")
        self.assertEqual(self.ledger["exile_core:blood_vessel"]["act"], 1)
        for tex in read(ASSETS / "models/item/blood_vessel.json")["textures"].values():
            self.assertTrue((ASSETS / ("textures/" + tex.split(":")[1] + ".png")).is_file())

    def test_four_complete_lower_courses(self):
        props = read(DATA / "exile/multiblocks/heartblood_circle.json")["properties"]
        self.assertEqual(props["foundations"], [
            {"field":"minecraft:polished_deepslate","corners":"minecraft:gold_block"},
            {"field":"minecraft:blackstone","corners":"minecraft:obsidian"},
            {"field":"minecraft:deepslate_tiles","corners":"minecraft:amethyst_block"},
            {"field":"minecraft:polished_blackstone_bricks","corners":"minecraft:crying_obsidian"}])
        for key, prop, expected in [("storm_sight","radius",[20,28,36]), ("storm_sight","seconds",[12,16,20]),
                                    ("featherfall","seconds",[45,65,85])]:
            r = props["rites"][key]
            self.assertEqual([r[prop] + i*r["extra_" + prop] for i in range(3)], expected)

    def test_star_replaces_beacon_without_losing_saved_route_ids(self):
        dp = ROOT / "datapacks/exile-progression/data"
        old = "minecraft:beacon"
        self.assertIn(old, read(dp / "exile_core/exile/recipe_rules/ledger_cuts.json")["remove_outputs"])
        hidden = read(dp / "c/tags/item/hidden_from_recipe_viewers.json")["values"]
        self.assertIn(old, [v.get("id") if isinstance(v, dict) else v for v in hidden])
        self.assertEqual(read(DATA / "exile/ingredient_swaps/holes.json")["swaps"][old], "minecraft:nether_star")
        self.assertFalse((dp / "minecraft/recipe/beacon.json").exists())
        self.assertFalse((dp / "exile_core/recipe/mechanical/minecraft/beacon.json").exists())
        self.assertNotIn(old, read(dp / "exile/technology/act7/workshop.json")["unlocks"])
        tab = FRONTIER.parent / "advancement/ender_dragon"
        goal = read(tab / "beacon.json")
        self.assertEqual(goal["display"]["icon"]["id"], ALTAR)
        self.assertEqual(goal["criteria"]["c0"]["conditions"],
                         {"trigger": "supercharge", "match": ALTAR, "count": 1})
        route = read(tab / "route_beacon.json")
        self.assertEqual(route["criteria"]["c0"]["conditions"]["advancements"],
                         ["exile_frontier:ender_dragon/beacon"])
        self.assertEqual(read(ASSETS / "progress/recipes.json")["exile_frontier:ender_dragon/route_beacon"], [ALTAR])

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
