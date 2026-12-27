"""Keep advancement directions consistent with the actions that award them."""
import json
import re
import unittest
from pathlib import Path

import labels

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


class AdvancementCopy(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tabs = {p.stem: read(p) for p in Path(__file__).with_name("tabs").glob("*.json")}

    def test_skill_levels_are_explicit(self):
        # Include skill names without a current goal, e.g. Exploration in a recipe tip.
        skills = [re.escape(p.stem.replace("_", " ").title()) for p in (CORE / "skills").glob("*.json")]
        shorthand = re.compile(r"\b(?:" + "|".join(skills) + r") (?:to )?\d+\b")
        for tab, tree in self.tabs.items():
            for key, node in [("root", tree), *tree["nodes"].items()]:
                where = f"{tab}/{key}"
                criteria = node.get("criteria", node.get("opens", []))
                for text in (node["title"], node["description"], *(labels.label(c) for c in criteria)):
                    self.assertNotRegex(text, shorthand, where)
                for c in criteria:
                    if c["kind"] == "skill":
                        goal = labels.auto(c)
                        self.assertEqual(c["say"], goal, where)
                        self.assertTrue(node["description"].startswith(goal + ". "), where)
                        self.assertTrue(node["description"][len(goal) + 2:].strip(), where)

    def test_haunt_lantern_goal_and_grid(self):
        node = self.tabs["shards_and_steam"]["nodes"]["haunt_lantern"]
        recipe = read(ROOT / "mods/exile-legends/src/main/resources/data/exile_legends/recipe/haunt_lantern.json")
        self.assertEqual([(c["kind"], c["match"]) for c in node["criteria"]], [("have", recipe["result"]["id"])])
        self.assertEqual(recipe["pattern"], [" S ", "GLG", " S "])
        self.assertEqual(recipe["key"], {"S": {"tag": "c:ingots/silver"}, "G": {"tag": "c:glass_panes"},
                                         "L": {"item": "minecraft:soul_lantern"}})
        description = node["description"].lower()
        for term in ("crafting stump", "soul lantern", "silver ingot", "glass pane"):
            self.assertIn(term, description)
        self.assertNotRegex(description, r"exploration|survey desk")

    def test_stump_cost_matches_station(self):
        beads = read(CORE / "stations/crafting_stump.json")["cell_costs"]["3"]["count"]
        self.assertIn(f"{beads} Garnet Beads", self.tabs["landfall"]["nodes"]["inlay"]["description"])
