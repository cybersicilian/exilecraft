"""Offline checks of the actual model output and the first-person slot mapping."""
import json
import math
import unittest

import gen_bookcases as cases


class BookcaseModels(unittest.TestCase):
    def test_all_bindings(self):
        files = dict(cases.outputs())
        for path, expected in files.items():
            self.assertEqual(json.loads(path.read_text()), expected, path)
        variants = set(key for key, _, _ in cases.cases())
        self.assertEqual(len(variants), 57)
        for name in ("wake_hall", "foundry_archive", "foundry_deep"):
            path = cases.ROOT / f"mods/exile-frontier/src/main/resources/data/exile_frontier/exile/decor_palettes/{name}.json"
            for role, entries in json.loads(path.read_text())["roles"].items():
                if role == "bookcase" or role.startswith("case_"):
                    for entry in entries:
                        key = entry if isinstance(entry, str) else entry["block"]
                        self.assertIn(key, variants | {"minecraft:chiseled_bookshelf"})
        for path, model in files.items():
            for part in model.get("elements", []):
                for a, b in zip(part["from"], part["to"]):
                    self.assertTrue(0 <= a < b <= 16, path)
                for face in part["faces"].values():
                    self.assertIn(face["texture"][1:], set(model["textures"]) | {"wood", "trim"})

    def test_spines_face_the_hand(self):
        for chiseled, columns, pitch in [(False, 8, 1.25), (True, 9, 1.5)]:
            for index in range(columns * 2):
                model = cases.volume(index, chiseled)
                native = chiseled and index % 3 == 1
                for turn, side in enumerate(cases.SIDES):
                    # Rotate the original six like the game's multipart state.
                    elements = [cases.turn(e, turn) for e in model["elements"]] if native else model["elements"]
                    spines = [part for part in elements if part["faces"].get(side, {}).get("texture", "").startswith("#cover")
                              and part["faces"][side]["cullface"] == side]
                    self.assertEqual(len(spines), 1)
                    a, b = spines[0]["from"], spines[0]["to"]
                    depth = {"north": (a[2], b[2]), "east": (16-b[0], 16-a[0]),
                             "south": (16-b[2], 16-a[2]), "west": (a[0], b[0])}[side]
                    self.assertGreater(depth[0], 0)
                    self.assertLess(depth[1], 7 if chiseled else 3)
                    for x, y, z in (a, b):
                        u = {"north": 16-x, "east": 16-z, "south": x, "west": z}[side]
                        column = math.floor((u - 8) / pitch + columns / 2)
                        self.assertEqual(index, column + (columns if y < 8 else 0), (side, x, y, z))
                        if native:
                            zone = 0 if u < 6 else 1 if u < 11 else 2
                            self.assertEqual(index // 3, zone + (3 if y < 8 else 0))

    def test_slender_varied_rows(self):
        for chiseled, count in [(True, 9), (False, 8)]:
            for row in range(2):
                colors, heights = set(), set()
                for column in range(count):
                    book = cases.volume(row * count + column, chiseled)
                    colors.add(book["textures"]["cover"])
                    shape = book["elements"][0]
                    heights.add(shape["to"][1] - shape["from"][1])
                    self.assertLess(shape["to"][0] - shape["from"][0], 1.5)
                self.assertGreaterEqual(len(colors), 7)
                self.assertGreaterEqual(max(heights) - min(heights), 1.75)

    def test_oak_has_wooden_posts(self):
        assets = dict(cases.outputs())
        model = assets[cases.RES / "assets/minecraft/models/block/bookshelf.json"]
        self.assertEqual(model["textures"]["trim"], model["textures"]["wood"])
        self.assertEqual(model["textures"]["wood"], "minecraft:block/oak_planks")

    def test_all_extra_places_have_a_model(self):
        paths = dict(cases.outputs())
        folder = cases.RES / "assets/exile_core/models/block/bookcase"
        for i in range(16):
            self.assertEqual(paths[folder / f"slot_{i}.json"], cases.volume(i, False))
        for i in range(18):
            if i % 3 != 1:
                self.assertEqual(paths[folder / f"chiseled_{i}.json"], cases.volume(i, True))

    def test_chiseled_slots_keep_native_names(self):
        for i in range(6):
            row = ("top", "bottom")[i // 3]
            column = ("left", "mid", "right")[i % 3]
            for state in ("empty", "occupied"):
                path = cases.RES / f"assets/minecraft/models/block/chiseled_bookshelf_{state}_slot_{row}_{column}.json"
                model = json.loads(path.read_text())
                self.assertEqual(bool(model["elements"]), state == "occupied")
                if state == "occupied":
                    self.assertEqual(model, cases.volume(3 * i + 1, True))


if __name__ == "__main__":
    unittest.main()
