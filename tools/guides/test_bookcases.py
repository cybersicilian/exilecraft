"""Offline checks of the actual model output and the first-person slot mapping."""
import json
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
        for chiseled in (True, False):
            sides = cases.SIDES[:1] if chiseled else cases.SIDES
            for index in range(6):
                elements = cases.volume(index, chiseled)["elements"]
                for side in sides:
                    spines = [part for part in elements if part["faces"].get(side, {}).get("texture") == "#cover"
                              and part["faces"][side]["cullface"] == side]
                    self.assertEqual(len(spines), 1)
                    book = spines[0]
                    a, b = book["from"], book["to"]
                    x, y, z = [(lo + hi) / 2 for lo, hi in zip(a, b)]
                    u = {"north": 16-x, "east": 16-z, "south": x, "west": z}[side]
                    depth = {"north": (a[2], b[2]), "east": (16-b[0], 16-a[0]),
                             "south": (16-b[2], 16-a[2]), "west": (a[0], b[0])}[side]
                    self.assertGreater(depth[0], 0)
                    self.assertLess(depth[1], 7 if chiseled else 3)
                    third = 11 if chiseled else 10
                    column = 0 if u < 6 else 1 if u < third else 2
                    self.assertEqual(index, column + (3 if y < 8 else 0), (side, x, y, z))

    def test_chiseled_slots_keep_native_names(self):
        for i in range(6):
            row = ("top", "bottom")[i // 3]
            column = ("left", "mid", "right")[i % 3]
            for state in ("empty", "occupied"):
                path = cases.RES / f"assets/minecraft/models/block/chiseled_bookshelf_{state}_slot_{row}_{column}.json"
                self.assertEqual(bool(json.loads(path.read_text())["elements"]), state == "occupied")


if __name__ == "__main__":
    unittest.main()
