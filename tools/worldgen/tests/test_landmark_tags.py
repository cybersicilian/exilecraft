"""Explorer maps must still find the landmarks when older providers are absent."""
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
WORLD = ROOT / "datapacks/exile-world/data"
WILDERNESS = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness/worldgen"


class LandmarkTags(unittest.TestCase):
    def test_optional_map_targets(self):
        for namespace, tag, landmark in (
            ("ars_additions", "jungle_temple", "overgrown_reliquary"),
            ("goety", "explorer_maps/jungle_temple", "overgrown_reliquary"),
            ("ars_additions", "monument", "drowned_resonator"),
        ):
            with self.subTest(namespace=namespace, tag=tag):
                path = WORLD / namespace / "tags/worldgen/structure" / f"{tag}.json"
                data = json.loads(path.read_text())
                self.assertFalse(data.get("replace", False))
                target = "exile_wilderness:" + landmark
                self.assertIn({"id": target, "required": False}, data["values"])
                self.assertTrue((WILDERNESS / "structure" / f"{landmark}.json").is_file())
                group = json.loads((WILDERNESS / "structure_set" / f"{landmark}.json").read_text())
                self.assertGreater(group["placement"].get("frequency", 1), 0)
                self.assertTrue(any(s["structure"] == target and s["weight"] > 0 for s in group["structures"]))


if __name__ == "__main__":
    unittest.main()
