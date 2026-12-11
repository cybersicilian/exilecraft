import base64
import gzip
import struct
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from cave_volume import count_bands


def export(values):
    data = gzip.compress(struct.pack(f"<{len(values)}H", *values))
    return {"biomes": [{"id": "a"}, {"id": "b"}], "volume": {
        "size": 2, "bands": 2, "minY": -64, "bandHeight": 32,
        "biome": base64.b64encode(data).decode()}}


class CaveVolumeTest(unittest.TestCase):
    def test_bands_missing_and_void(self):
        counts = count_bands(export([0, 1, 65535, 1, 0, 0, 0, 0]), ["a", "b", "missing"])
        self.assertEqual(dict(counts["a"]), {-48: 3, -16: 2})
        self.assertEqual(dict(counts["b"]), {-16: 2})
        self.assertFalse(counts["missing"])

    def test_rejects_quick_or_corrupt_export(self):
        with self.assertRaisesRegex(ValueError, "no volume"):
            count_bands({}, ["a"])
        with self.assertRaisesRegex(ValueError, "grid length"):
            count_bands(export([0]), ["a"])
        with self.assertRaisesRegex(ValueError, "unknown biome"):
            count_bands(export([2] * 8), ["a"])


if __name__ == "__main__":
    unittest.main()
