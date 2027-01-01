"""Offline invariants for the .10 anvil, casting table, basin and Machine Shop."""
import json
from pathlib import Path
import sys
import unittest

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/"mods/exile-tinkers/tools"))
import gen_workshop_casts as gen
from stock_patterns import PATTERNS, STOCK
from casting_catalog import CAST_ONLY, EQUIPMENT, EXISTING, GEARS, SHAPES

REC = ROOT/gen.DATA/"recipe"
PARTS = ROOT/gen.FORGE/"parts"


def load(path: Path) -> dict:
    return json.loads(path.read_text())


def connected(row: dict) -> bool:
    pixels = {(x,y) for y,line in enumerate(row["pattern"]) for x,c in enumerate(line) if c=="#"}
    todo = [tuple(row["root"])]
    if todo[0] not in pixels:
        return False
    while todo:
        x,y = todo.pop()
        if (x,y) in pixels:
            pixels.remove((x,y))
            todo.extend(((x-1,y),(x+1,y),(x,y-1),(x,y+1)))
    return not pixels


class CastingTests(unittest.TestCase):
    def test_stock_outputs(self):
        sources = {p.name: p.cuts for p in PATTERNS} | STOCK
        cuts = (ROOT/gen.JAVA/"WorkshopShapes.java").read_text().splitlines()
        filing = set(load(ROOT/gen.RES/"data/exile_core/tags/item/metal_stock/hand_filing.json")["values"])
        for name, metals in sources.items():
            with self.subTest(shape=name):
                row = load(PARTS/f"rough_{name}.json")
                self.assertTrue(connected(row))
                registration, = [line for line in cuts if f'items.register("rough_{name}"' in line]
                for metal, (item, count) in metals.items():
                    material = load(ROOT/gen.FORGE/f"metals/{metal}.json")["material"]
                    self.assertIn(f'"{material}", new Cut("{item}", {count})', registration)
                    self.assertEqual(row["result"] in filing, name not in {"barrel_section", "connecting_rod"})
        for part in PATTERNS:
            row = load(PARTS/f"rough_{part.name}.json")
            self.assertEqual(row["ingots"], part.units)
            if part.assembly:
                recipe = load(REC/f"fitting/{part.name}.json")
                self.assertEqual(recipe["key"]["X"]["item"], "exile_tinkers:fitted_"+part.name)
                self.assertEqual(recipe["result"]["id"], part.assembly[2])
                self.assertEqual(set("".join(recipe["pattern"]))-{" "}, set(recipe["key"]))
        self.assertEqual(STOCK["shaft"]["steel"], ("exile_core:steel_rod", 2))
        self.assertEqual(STOCK["wire_blank"]["electrum"], ("createaddition:electrum_wire", 2))
        self.assertEqual(load(REC/"fitting/shield_boss.json")["extra_materials"], ["tconstruct:iron"])
        piston = load(REC/"fitting/connecting_rod.json")
        self.assertEqual(piston["key"]["P"], {"tag":"c:plates/steel"})
        self.assertEqual(piston["key"]["Z"], {"tag":"c:nuggets/zinc"})

    def test_outlines(self):
        for name in list(EQUIPMENT) + ["rough_"+s.name for s in SHAPES]+["rough_gear"]:
            row = load(PARTS/(name+".json"))
            with self.subTest(name=name):
                self.assertEqual(list(map(len,row["pattern"])),[16]*16)
                self.assertTrue(connected(row))
                self.assertGreater(row["ingots"],0)
        self.assertFalse(connected({"pattern":["#.#"],"root":[0,0]}))

    def test_one_bill_per_cast(self):
        tags = ROOT/gen.DATA/"tags/item/casts"
        strict = set(load(tags/"requires_forge.json")["values"])
        large = set(load(tags/"oversize.json")["values"])
        casts = {}
        for file in (REC/"tools/parts/casting").glob("*.json"):
            recipe = load(file)
            name = recipe["result"].split(":")[1]
            part = load(PARTS/(name+".json"))
            self.assertEqual(part["result"],recipe["result"])
            expected = 8 if name in ("hammer_head","broad_axe_head","broad_blade") else part["ingots"]
            self.assertEqual(expected,recipe["item_cost"],name)
            if name=="rough_gear":
                continue
            cast = recipe["cast"]["item"]
            self.assertNotIn(cast,casts)
            casts[cast] = name
            self.assertEqual(recipe.get("cast_consumed",False),cast.endswith("_sand_cast"))
            self.assertEqual(recipe["type"],"tconstruct:basin_casting_material" if cast in large else "tconstruct:table_casting_material")
            self.assertTrue((REC/"smeltery/casts"/(cast.split(":")[1]+".json")).exists())
            if name!="gun_barrel":
                self.assertIn(cast,strict)
        self.assertTrue(strict <= casts.keys())
        self.assertTrue(set(EXISTING) <= set(casts.values()))
        self.assertEqual({casts[k] for k in large},{'rough_'+s.name for s in SHAPES if s.tier=="oversize"})

    def test_cast_consumption(self):
        for name,tier in list(EXISTING.items())+[(s.name,s.tier) for s in SHAPES]:
            base = REC/"smeltery/casts"
            gold = load(base/(name+"_cast.json"))
            self.assertTrue(gold["cast_consumed"])
            self.assertEqual(gold["fluid"],{"tag":"c:molten_gold","amount":90})
            for sand in ("sand","red_sand"):
                path = base/f"{name}_{sand}_cast.json"
                self.assertEqual(path.exists(),tier=="ordinary")
                if path.exists():
                    data = load(path)
                    self.assertEqual(data["pattern"],gold["cast"])
                    self.assertEqual(data["material"],{"tag":"tconstruct:casts/"+sand})
                    self.assertEqual(data["result"],"exile_tinkers:"+name+"_sand_cast")

    def test_finish_and_fit(self):
        cuts = (ROOT/gen.JAVA/"WorkshopShapes.java").read_text()
        for s in SHAPES:
            with self.subTest(name=s.name):
                self.assertIn('"rough_'+s.name+'"',cuts)
                if s.assembly:
                    recipe = load(REC/f"fitting/{s.name}.json")
                    self.assertEqual(recipe["key"]["X"]["item"],"exile_tinkers:fitted_"+s.name)
                    self.assertEqual(recipe["result"],{"id":s.assembly[1],"count":s.assembly[2]})
                    self.assertEqual(set("".join(recipe["pattern"]))-{" "},set(recipe["key"]))
                    self.assertEqual(len(set(map(len,recipe["pattern"]))),1)
                else:
                    self.assertIn(f'new Cut("{s.output}", {s.count})',cuts)
        for metal in GEARS+CAST_ONLY:
            self.assertIn(f'new Cut("exile_core:{metal}_gear", 1)',cuts)

    def test_metal_identity(self):
        spec = load(ROOT/"tools/progression/generators/_waves/fit_wave_1201_molten.json")
        fluids = {m["fluid"]:m for m in spec["covered"]}
        for file in (REC/"tools/materials/casting").glob("*.json"):
            recipe = load(file)
            metal = load(ROOT/gen.FORGE/"metals"/file.name)
            self.assertEqual(recipe["output"],metal["material"])
            self.assertEqual(recipe["fluid"]["amount"],90)
            name = metal["tag"].split("/")[-1]
            native = REC/f"smeltery/melting/{name}/ingot.json"
            if native.exists():
                original = load(native)
                self.assertEqual(original["result"], {"tag":"c:molten_"+name,"amount":90})
                self.assertEqual(recipe["temperature"],original["temperature"])
                self.assertEqual(recipe["fluid"]["fluid"],"exile_tinkers:molten_"+name)
            else:
                self.assertEqual(fluids[recipe["fluid"]["fluid"]]["metal"],name)
                original = load(ROOT/gen.DP/f"molten_metals/recipe/melting/{name}_from_ingot.json")
            self.assertEqual(recipe["neoforge:conditions"],original["neoforge:conditions"])

    def test_native_ingot_and_clay_exceptions(self):
        entries = []
        for path in (ROOT/"mods/exile-core/src/main/resources/data/exile_core/exile/mould_casting").glob("*.json"):
            entries.extend(load(path)["entries"])
        heads = [e for e in entries if e["result"].get("item","").startswith("tconstruct:")]
        self.assertEqual(len(heads),6)
        for e in heads:
            name = e["result"]["item"].split(":")[1]
            self.assertIn(e["result"]["material"],("tconstruct:copper","tconstruct:bronze"))
            self.assertEqual(e["amount"],load(PARTS/(name+".json"))["ingots"]*90)
        self.assertFalse((PARTS/"tough_handle.json").exists())
        self.assertFalse((ROOT/gen.FORGE/"metals/cast_iron.json").exists())

    def test_gear_metal_and_mould(self):
        for metal in GEARS+CAST_ONLY:
            for kind,consumed in (("sand",True),("gold",False)):
                recipe = load(ROOT/gen.DP/f"tconstruct/recipe/smeltery/casting/metal/{metal}/gear_{kind}_cast.json")
                if metal in GEARS:
                    self.assertEqual(recipe,{"neoforge:conditions":[{"type":"neoforge:false"}]})
                    recipe = load(REC/f"tools/parts/casting/gear_{kind}_cast.json")
                    self.assertEqual(recipe["item_cost"]*90,360)
                    self.assertEqual(recipe["result"],"exile_tinkers:rough_gear")
                else:
                    self.assertEqual(recipe["fluid"],{"amount":360,"tag":"c:molten_"+metal})
                    self.assertEqual(recipe["result"],f"exile_tinkers:rough_{metal}_gear")
                self.assertEqual(recipe.get("cast_consumed",False),consumed)


if __name__=="__main__":
    unittest.main()
