"""The Ledger should teach both routes without requiring the vise or an addon."""
import json
import unittest
from pathlib import Path

from walk import EARNED, Player, load

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"
TAGS = RES / "data/exile_core/tags"
BRANCHES = {
    "smithing": ("rods screws fasten", "rods pail", "rods links", "stock_press cut_wire",
                 "stock_press seat_gear", "cast vise draw_bench"),
    "construction": ("timber steps", "fence gate", "dress cap_wall", "glaze lantern",
                     "notice hanging", "notice display", "weave_floor banner",
                     "paper bind_book shelve", "pottery plant_pot"),
    "engineering": ("hull cargo", "tracks cart freight", "switch contact", "switch note play",
                    "woodwind ensemble"),
    "fields": ("sow compost meal",),
    "husbandry": ("lead water_trough",),
    "landfall": ("stump hand_file", "pegs rope_hinge", "twist ladder", "pegs bowl"),
}


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def path(tab, key):
    return "exile_core:" + tab + "/" + key


class WorkshopProgress(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.acts = load()
        cls.links = read(RES / "assets/exile_core/progress/recipes.json")
        hidden = ROOT / "datapacks/exile-progression/data/c/tags/item/hidden_from_recipe_viewers.json"
        cls.hidden = {i["id"] for i in read(hidden)["values"]}

    def test_lessons_are_ordered_and_link_to_offered_stock(self):
        for tab, chains in BRANCHES.items():
            for chain in chains:
                nodes = [path(tab, key) for key in chain.split()]
                for parent, step in zip(nodes, nodes[1:]):
                    with self.subTest(step=step):
                        data = self.advs[step]
                        self.assertEqual(data["parent"], parent)
                        waits = [i for c in data["criteria"].values() if c["trigger"] == EARNED
                                 for i in c["conditions"]["advancements"]]
                        self.assertIn(parent, waits)
                        self.assertTrue(self.links[step])
                        self.assertFalse(self.hidden.intersection(self.links[step]))
                        self.assertNotIn(step, self.acts[0]["required"])

    def test_previously_made_products_count_without_any_vise_or_hand_tool_gate(self):
        # Pick up a machine-made batch first. The product step remembers it
        # while the player learns what the machine was fed.
        for line in ("rods screws fasten", "stock_press cut_wire", "stock_press seat_gear"):
            with self.subTest(line=line):
                p = Player(self.advs, self.acts)
                branch = [path("smithing", k) for k in line.split()]
                p.award_own(path("smithing", "root"))
                for step in reversed(branch[1:]):
                    p.award_own(step)
                p.settle()
                self.assertFalse(p.has(branch[-1]))
                p.award_own(branch[0])
                p.settle()
                self.assertTrue(all(p.has(i) for i in branch))
                self.assertFalse(p.has(path("smithing", "vise")))
                self.assertFalse(p.has(path("landfall", "hand_file")))

    def test_equivalent_stock_and_optional_addons(self):
        for name, match in {"rods": "#exile_core:metal_stock/rods", "screws": "#c:screws",
                            "cut_wire": "#c:wires/copper"}.items():
            c = self.advs[path("smithing", name)]["criteria"]["c0"]
            self.assertEqual(c["trigger"], "exile_core:holding")
            self.assertEqual(c["conditions"]["match"], match)
        for key in ("construction/lantern", "construction/plant_pot", "construction/display",
                    "engineering/tracks", "engineering/switch", "engineering/contact"):
            data = self.advs["exile_core:" + key]
            self.assertFalse(data.get("neoforge:conditions"), key)
            action = data["criteria"]["c0"]["conditions"]
            kind = "block" if action.get("trigger") == "place" else "item"
            tag = action["match"].split("|")[0].removeprefix("#exile_core:")
            members = read(TAGS / kind / (tag + ".json"))["values"]
            self.assertTrue(any(isinstance(i, str) and "minecraft:" in i for i in members))
            optional = [i for i in members if isinstance(i, dict)]
            self.assertTrue(optional and all(not i["required"] for i in optional))

    def test_lesson_links_cover_hand_and_drive(self):
        for step, items in {
            "landfall/pegs": ["exile_core:wooden_peg", "exile_tinkers:saw"],
            "smithing/rods": ["exile_tinkers:file", "createaddition:rolling_mill"],
            "smithing/cut_wire": ["exile_tinkers:wire_cutters", "createaddition:rolling_mill"],
            "smithing/screws": ["exile_tinkers:file", "create:mechanical_saw"],
            "smithing/seat_gear": ["exile_tinkers:soft_mallet", "exile_core:iron_gear"],
            "smithing/fasten": ["exile_tinkers:screwdriver", "create:chute"],
            "construction/steps": ["exile_core:wooden_frame", "create:mechanical_saw"],
            "engineering/crafter": ["create:mechanical_crafter", "exile_core:iron_gear"],
        }.items():
            self.assertLessEqual(set(items), set(self.links["exile_core:" + step]))
