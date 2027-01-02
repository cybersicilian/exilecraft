"""Authoring contracts for the production rules in docs/progression/README.md."""
import csv
import json
import re
import unittest
from pathlib import Path

import master_list

ROOT = Path(__file__).resolve().parents[2]
PROGRESSION = ROOT / "docs/progression"
PACKS = "mods/*/src/main/resources/data/*/exile"
# Read the real skill names. Counts, costs, tier numbers and machine settings remain valid prerequisites.
SKILLS = {path.stem.replace("_", " ") for path in ROOT.glob(PACKS + "/skills/*.json")}
LEVEL = re.compile(r"\b(?:" + "|".join(map(re.escape, sorted(SKILLS))) + r")\s+(?:level\s+)?[1-9]\d?\b(?!\.\d)", re.I)


def rows():
    for path in (PROGRESSION / "ledger").glob("*.csv"):
        with path.open(encoding="utf-8", newline="") as stream:
            for line, row in enumerate(csv.DictReader(stream), 2):
                yield f"{path.name}:{line}", row


class ProductionTests(unittest.TestCase):
    def test_recipe_rules_only_describe_training(self):
        rules = sorted(ROOT.glob(PACKS + "/recipe_skills/**/*.json"))
        self.assertTrue(rules)
        for path in rules:
            rule = json.loads(path.read_text(encoding="utf-8"))
            with self.subTest(rule=path.name):
                self.assertNotIn("hard", rule)
                self.assertFalse({"min_level", "required_level", "required_skill", "fail_chance"} & rule.keys())
                self.assertIn("skill", rule)
                self.assertIn("recipes", rule)

    def test_carpentry_saves_time_on_the_same_hand_grid(self):
        path, = ROOT.glob(PACKS + "/skills/construction.json")
        branches = json.loads(path.read_text(encoding="utf-8"))["branches"]
        grants = {node["id"]: node.get("grants", {}) for branch in branches for node in branch["nodes"]}
        for node in grants.values():
            self.assertNotIn("hand_grid.ring", node)
        for perk, saved in (("joinery", 2), ("fine_work", 1)):
            self.assertEqual(saved, grants[perk]["hand_grid.ticks_saved"])

    def test_production_gates_name_actual_requirements(self):
        self.assertIn("engineering", SKILLS)
        self.assertRegex("Requires Engineering 70", LEVEL)
        self.assertNotRegex("Engineering Bench, 12 plates", LEVEL)
        failures = []
        for source, row in rows():
            if row.get("change") in {"cut", "hide", "merge", "loot", "worldgen"}:
                continue
            if not (row.get("station") or row.get("change") == "recipe" or row.get("kind") == "recipe"):
                continue
            gate = row.get("gate") or ""
            if LEVEL.search(gate):
                failures.append(f"{source} {row['item']} — {gate}")
        self.assertEqual([], failures, "Keep practice ratings in skill and level.\n" + "\n".join(failures[:12]))

    def test_references_cannot_infer_a_lock_from_a_rating(self):
        row = {"change": "keep", "act": "7", "gate": "Glass samples", "mechanism": "core-hook",
               "station": "", "skill": "chemistry", "level": "46", "replaced_by": ""}
        for change in ("keep", "gate", "hook", "recipe"):
            for station in ("", "exile:engineering_bench"):
                criterion = master_list.criterion(dict(row, change=change, station=station))
                self.assertNotRegex(criterion, LEVEL)
        self.assertIn("at any skill level", master_list.criterion(dict(row, kind="recipe")))
        self.assertIn("Glass samples", master_list.criterion(dict(row, change="gate")))

    def test_no_skill_minimum_on_forming_a_multiblock(self):
        count = 0
        for path in ROOT.glob(PACKS + "/multiblocks/*.json"):
            data = json.loads(path.read_text(encoding="utf-8"))
            count += 1
            for obj in (data, data.get("form", {})):
                forbidden = {"min_level", "skill_level", "required_level", "required_skill", "min_skill"}
                self.assertFalse(forbidden & obj.keys(), path.name)
                self.assertFalse({"skill", "level"} <= obj.keys(), path.name)
        self.assertGreater(count, 0)

    def test_making_and_power_chains_use_physical_prerequisites(self):
        for path in (PROGRESSION / "ladder/make.json", PROGRESSION / "ladder/power.json"):
            for act, cell in json.loads(path.read_text(encoding="utf-8"))["acts"].items():
                for row in [cell, *cell.get("also", [])]:
                    self.assertNotRegex(row.get("gate", ""), LEVEL, f"{path.stem} Act {act}")


if __name__ == "__main__":
    unittest.main()
