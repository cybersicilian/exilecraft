"""The Bathhouse must be demonstrable without optional bath furniture."""
import json
import unittest

import gen_room_ponder as rooms


class RoomScenesTest(unittest.TestCase):
    def test_bathhouse_uses_the_hot_pool_and_two_basins(self):
        scenes, skipped = rooms.build()
        self.assertFalse(skipped)
        scene = scenes["scenes"]["room_bathhouse"]
        self.assertEqual(scene["components"], ["minecraft:magma_block", "exile_core:plumbed_basin"])
        self.assertNotIn("decocraft:", json.dumps(scene))
        pool, basins = scene["beats"][1:3]
        floor = {tuple(b["at"]) for b in pool["set"] if b["id"] == "minecraft:magma_block"}
        wet = {(x, y - 1, z) for b in pool["show"] if b["id"] == "minecraft:water"
               for x, y, z in [b["at"]]}
        self.assertEqual(len(floor), 2)
        self.assertEqual(floor, wet)
        self.assertEqual(sum(b["id"] == "exile_core:plumbed_basin" for b in basins["show"]), 2)
        self.assertIn("exile_core:plumbed_basin", rooms.furniture()["sink"])
