import json
import unittest
from pathlib import Path

from balance import audit, vector
from stock import ASSETS, compile_stock

ROOT = Path(__file__).resolve().parents[2]


class HardwareTests(unittest.TestCase):
    def test_routes(self):
        symbols = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        bills = {k: vector(v, symbols.keys()) for k, v in compile_stock(ASSETS).items()}
        family = ROOT / "datapacks/exile-progression/data/exile_core/recipe/metal_family"
        frame = ROOT / "mods/exile-core/src/main/resources/data/exile_core/recipe/frame_stock"
        rows = {}
        for path in [*family.glob("*/*.json"), *frame.glob("*.json")]:
            row = json.loads(path.read_text())
            # Exercise conditional routes even when the provider is disabled.
            row.pop("neoforge:conditions", None)
            rows[path.parent.name + "/" + path.name] = row
        self.assertEqual(len(rows), 167)
        # Reference alternatives only. The live audit supplies full tag membership.
        tags = {"c:glass_panes": ["minecraft:glass_pane"], "exile_core:tools": ["test:tool"]}
        bills["test:tool"] = {"Fe": 100}
        tags["c:storage_blocks/tin"] = ["chemlib:tin_metal_block"]
        tags["c:wires/steel"] = ["immersiveengineering:wire_steel"]
        for tool in ("files", "soft_mallets", "wire_cutters"):
            tags["exile_core:tools/" + tool] = ["test:tool"]
        for key in bills:
            name = key.split(":")[-1]
            for form in ("ingot", "plate", "sheet", "nugget", "wire", "rod", "block"):
                if name.endswith("_" + form):
                    group = {"sheet": "plates", "block": "storage_blocks"}.get(form, form + "s")
                    tags.setdefault("c:" + group + "/" + name[:-len(form)-1], []).append(key)
        errors = list(audit(rows, bills, tags, {}))
        self.assertFalse(errors, errors[:12])

    def test_worn_tool_cannot_supply_metal(self):
        row = {"type": "exile_core:tool_shapeless", "ingredients": [{"item": "test:file"}],
               "result": {"id": "test:chip"}}
        bills = {"test:file": {"Fe": 20}, "test:chip": {"Fe": 1}}
        tags = {"exile_core:tools": ["test:file"]}
        self.assertEqual(next(audit({"r": row}, bills, tags, {}))[2], "unbalanced")
        self.assertEqual(next(audit({"r": row}, bills, {}, {}))[2], "unsupported")
        del bills["test:file"]
        self.assertEqual(next(audit({"r": row}, bills, tags, {}))[2], "missing")
