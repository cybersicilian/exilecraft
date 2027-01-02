"""Run with python3 -B tools/progression/test_gun_training.py. Uses the pack's pinned gun archives."""
import csv
import hashlib
import json
import re
import sys
import unittest
from pathlib import Path
from zipfile import ZipFile

from recipe_rules import IdPatterns

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
TINKERS = ROOT / "mods/exile-tinkers/src/main/resources/data/exile_tinkers"
PLANS = {json.loads(p.read_text())["output"] for p in (TINKERS / "exile_tinkers/gun_plans").glob("*.json")}


def ids(tag):
    return {entry["id"] for entry in json.loads((CORE / "tags" / (tag + ".json")).read_text())["values"]}


def archive(mod):
    pin = (ROOT / f"pack/mods/{mod}.pw.toml").read_text()
    path = ROOT / "pack-run/client/mods" / re.search(r'filename = "(.*?)"', pin)[1]
    if not path.exists():
        raise unittest.SkipTest(f"Missing installed archive {path.name}")
    if hashlib.sha512(path.read_bytes()).hexdigest() != re.search(r'hash = "(.*?)"', pin)[1]:
        raise AssertionError(f"Wrong version of {path.name}")
    return ZipFile(path)


class GunTraining(unittest.TestCase):
    def test_perk_catalog(self):
        sys.path.insert(0, str(ROOT / "tools/skills"))
        import check_mechanics
        with check_mechanics.REVIEW.open() as file:
            rows = [r for r in csv.DictReader(file, delimiter="\t") if r["id"].startswith(("gunsmithing.", "gunnery."))]
        nodes = [(key, text) for key, text in check_mechanics.catalog() if key.startswith(("gunsmithing.", "gunnery."))]
        check_mechanics.validate(rows, nodes, ROOT)
        live = json.loads((CORE / "exile/perk_status/live.json").read_text())
        self.assertTrue(nodes)
        self.assertFalse({key for key, _ in nodes} - set(live["live"]))

    def test_roles(self):
        revolvers = {"irons_artifice:blackpowder_revolver", "irons_artifice:six_shooter"}
        self.assertEqual(PLANS & ids("item/weapons/revolvers"), revolvers)
        self.assertEqual(PLANS & ids("item/weapons/sidearms"), revolvers | {"irons_artifice:flintlock"})
        self.assertEqual(PLANS & ids("item/weapons/heavy_guns"), {"cgs:gatling", "cgs:launcher", "cgs:blazegun"})
        self.assertEqual(PLANS & ids("item/weapons/launchers"), {"cgs:launcher"})

    def test_pinned_ammunition(self):
        guns = ids("item/weapons/guns")
        self.assertIn("#irons_artifice:guns", guns)
        shots = ids("entity_type/projectiles/guns")
        damage = ids("damage_type/gunshots")
        with archive("irons-artifice") as iron, archive("cgs") as create, archive("ntgl") as ntgl:
            guns.update(json.loads(iron.read("data/irons_artifice/tags/item/guns.json"))["values"])
            self.assertFalse(PLANS - guns)
            self.assertIn("irons_artifice:bullet", shots & damage)
            for gun in PLANS:
                if not gun.startswith("cgs:"):
                    continue
                config = create.read("data/cgs/weapons/" + gun.split(":")[1] + ".json").decode()
                rounds = set(re.findall(r'"projectile"\s*:\s*"([^"]+)"', config)) | {"ntgl:projectile"}
                kinds = set(re.findall(r'"damageType"\s*:\s*"([^"]+)"', config)) | {"ntgl:bullet"}
                self.assertFalse(rounds - shots, gun)
                self.assertFalse(kinds - damage, gun)
            for kind in damage:
                ns, name = kind.split(":")
                self.assertIn(f"data/{ns}/damage_type/{name}.json", (iron if ns == "irons_artifice" else ntgl).namelist())
        self.assertFalse({"minecraft:arrow", "ntgl:grenade"} & shots)

    def test_trade_ownership(self):
        rules = [json.loads(p.read_text()) for p in (CORE / "exile/recipe_skills").rglob("*.json")]
        match = [(r["skill"], IdPatterns(r["recipes"])) for r in rules]
        def owners(recipe):
            return [skill for skill, patterns in match if patterns.matches(recipe)]
        recipes = {"irons_artifice:bullet_from_lead", "cgs:sequenced_assembly/round_gatling", "cgs:steel_nail"}
        recipes.update("exile_tinkers:gun_perk/" + p.stem for p in (TINKERS / "recipe/gun_perk").glob("*.json"))
        recipes.update("cgs:mechanical_crafting/" + gun[4:] if gun.startswith("cgs:") else gun for gun in PLANS)
        recipes.update("irons_artifice:" + p.stem for p in
                       (ROOT / "datapacks/exile-progression/data/irons_artifice/recipe").glob("*_modifier.json"))
        for recipe in recipes:
            self.assertEqual(owners(recipe), ["gunsmithing"], recipe)
        for recipe in ("cgs:lead_ingot", "cgs:steel_ingot", "minecraft:bow", "irons_artifice:cowboy_hat"):
            self.assertNotIn("gunsmithing", owners(recipe))


if __name__ == "__main__":
    unittest.main()
