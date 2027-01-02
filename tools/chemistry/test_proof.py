from hashlib import sha256
import json
import unittest
from proof import verify
from stock import ASSETS


class Proof(unittest.TestCase):
    def setUp(self):
        data = (ASSETS / "element_counts.json").read_bytes()
        rows = json.loads(data)
        self.pin = dict(version="0.10.2", archive="a"*64, manifest="b"*64, counts=sha256(data).hexdigest(),
                        itemCount=2, recipeCount=1)
        self.recipe = dict(type="minecraft:crafting_shapeless", ingredients=["minecraft:iron_ingot"],
                           result=dict(id="minecraft:iron_nugget", count=9))
        items = {"minecraft:iron_ingot": ["Fe"], "minecraft:iron_nugget": ["Fe"]}
        self.report = dict(self.pin, generated=True, components=True, tooltips=True, providers=True,
                           items=items, recipes={"test:iron": self.recipe}, remainders={}, tags={},
                           resolved={k: rows[k] for k in items})

    def verify(self):
        data = json.dumps(self.report).encode()
        verify(data, dict(self.pin, evidence=sha256(data).hexdigest()))

    def test_replay(self):
        self.verify()
        self.recipe["result"]["count"] = 8
        self.verify()
        self.recipe["result"]["count"] = 10
        with self.assertRaisesRegex(ValueError, "unbalanced"):
            self.verify()
        self.recipe["type"] = "unknown:machine"
        with self.assertRaisesRegex(ValueError, "unsupported"):
            self.verify()

    def test_missing_or_stale(self):
        with self.assertRaisesRegex(ValueError, "stale evidence"):
            verify(b"{}", dict(self.pin, evidence="0"*64))
        self.report["archive"] = "c"*64
        with self.assertRaisesRegex(ValueError, "wrong candidate"):
            self.verify()
        self.report["archive"] = self.pin["archive"]
        self.report["resolved"].pop("minecraft:iron_ingot")
        with self.assertRaisesRegex(ValueError, "incomplete"):
            self.verify()


if __name__ == "__main__":
    unittest.main()
