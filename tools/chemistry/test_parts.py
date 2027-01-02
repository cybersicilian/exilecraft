import json
import unittest
from fractions import Fraction

from balance import audit, vector
from parts import TAGS, resolve, sources
from stock import ASSETS, compile_stock


class PartTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        symbols = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        cls.bills = {k: vector(v, symbols.keys()) for k, v in compile_stock(ASSETS).items()}

    def test_every_resolved_route(self):
        rows = sources()
        resolved = {k: v for k, v in rows.items()
                    if v.get("result", (v.get("results") or [{}])[0])["id"] in self.bills}
        self.assertGreaterEqual(len(resolved), 110)
        self.assertFalse(list(audit(resolved, self.bills, TAGS, {})))
        mounted = [k for k in rows if "_mounted_" in k or k.endswith("_optical_power_receiver")]
        if mounted:
            self.assertEqual(len(mounted), 768)
            self.assertGreaterEqual(sum(k in resolved for k in mounted), 416)

    def test_batch_yields(self):
        copper = self.bills["createaddition:copper_wire"]["Cu"]
        self.assertEqual(self.bills["createaddition:copper_spool"]["Cu"], 4 * copper)
        self.assertEqual(self.bills["createaddition:spool"]["Fe"], Fraction(2560, 24))
        self.assertEqual(self.bills["exile_core:actuator"]["Cu"], copper / 40)
        self.assertEqual(self.bills["exile_core:sapphire_glass_pane"]["Al"], 1533)
        self.assertEqual(self.bills["exile_core:wooden_frame"]["C"],
                         2 * self.bills["minecraft:stick"]["C"] +
                         min(self.bills[k]["C"] for k in TAGS["exile_core:cordage"]))

    def test_unresolved_alternative_blocks_dependents(self):
        rows = sources()
        subset = {k: rows[k] for k in ("shelter/wooden_frame", "joinery/frames", "primitive_power_receiver")}
        bills = self.bills.copy()
        for key in ("exile_core:wooden_frame", "exile_core:primitive_power_receiver", "minecraft:string"):
            del bills[key]
        resolved, pending = resolve(subset, bills, TAGS)
        self.assertFalse(resolved)
        self.assertEqual(len(pending), 2)
