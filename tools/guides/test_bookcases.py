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
        # Replay BookcaseModel.place for both shelf types, including native centre positions.
        for style in range(len(cases.COVERS)):
            model = cases.binding(style)
            for chiseled, columns, pitch in [(False, 8, 1.25), (True, 9, 1.5)]:
                for index in range(columns * 2):
                    offset = ((columns - 1) / 2 - index % columns) * pitch
                    up = 7.5 if index < columns else 0
                    for side, dx, dz in zip(cases.SIDES, (1, 0, -1, 0), (0, 1, 0, -1)):
                        visible = [e for e in model["elements"] if e["faces"].get(side, {}).get("cullface") == side]
                        self.assertTrue(visible)
                        for part in visible:
                            for key in ("from", "to"):
                                x, y, z = part[key]
                                x, y, z = x + dx * offset, y + up, z + dz * offset
                                u = {"north": 16-x, "east": 16-z, "south": x, "west": z}[side]
                                depth = {"north": z, "east": 16-x, "south": 16-z, "west": x}[side]
                                self.assertTrue(0 < depth < 3)
                                self.assertTrue(1 <= y - up < 7.5)
                                column = math.floor((u - 8) / pitch + columns / 2)
                                self.assertEqual(index, column + (columns if y < 8 else 0))
                                if chiseled and index % 3 == 1:
                                    zone = 0 if u < 6 else 1 if u < 11 else 2
                                    self.assertEqual(index // 3, zone + (3 if y < 8 else 0))

    def test_binding_is_independent_of_face(self):
        for style in range(len(cases.COVERS)):
            elements = cases.binding(style)["elements"]
            north = [p for p in elements if next(iter(p["faces"].values()))["cullface"] == "north"]
            self.assertEqual(elements, [cases.turn(part, i) for i in range(4) for part in north])

    def test_slender_varied_bindings(self):
        self.assertEqual(len(cases.COVERS), 18)
        self.assertGreaterEqual(len(set(cases.COVERS)), 14)
        self.assertGreaterEqual(max(cases.HEIGHTS) - min(cases.HEIGHTS), 1.75)
        for style in range(len(cases.COVERS)):
            shape = cases.binding(style)["elements"][0]
            self.assertLess(shape["to"][0] - shape["from"][0], 1.25)

    def test_oak_has_wooden_posts(self):
        assets = dict(cases.outputs())
        model = assets[cases.RES / "assets/minecraft/models/block/bookshelf.json"]
        self.assertEqual(model["textures"]["trim"], model["textures"]["wood"])
        self.assertEqual(model["textures"]["wood"], "minecraft:block/oak_planks")

    def test_shared_binding_models(self):
        paths = dict(cases.outputs())
        folder = cases.RES / "assets/exile_core/models/block/bookcase"
        for style in range(len(cases.COVERS)):
            self.assertEqual(paths[folder / f"binding_{style}.json"], cases.binding(style))
        self.assertFalse(list(folder.glob("slot_*.json")) + list(folder.glob("chiseled_*.json")))

    def test_chiseled_slots_keep_native_names(self):
        for i in range(6):
            row = ("top", "bottom")[i // 3]
            column = ("left", "mid", "right")[i % 3]
            for state in ("empty", "occupied"):
                path = cases.RES / f"assets/minecraft/models/block/chiseled_bookshelf_{state}_slot_{row}_{column}.json"
                model = json.loads(path.read_text())
                self.assertFalse(model["elements"], "No fixed book behind the dynamic spine")


if __name__ == "__main__":
    unittest.main()
