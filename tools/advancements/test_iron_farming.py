"""Follow the generated Ledger from the Wither to a real iron harvest."""
import json
import unittest
from pathlib import Path

from walk import Player, load

ROOT = Path(__file__).resolve().parents[2]
FIELDS = "exile_core:fields/"
STAR = "exile_frontier:ender_dragon/nether_star"
ALTAR = "exile_frontier:ender_dragon/essence_seeds"
MA = "mysticalagriculture:"


class IronFarming(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()
        assets = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/progress"
        cls.recipes = json.loads((assets / "recipes.json").read_text())
        cls.routes = json.loads((assets / "routes.json").read_text())

    def test_ledger_path(self):
        self.assertIn(MA + "prosperity_shard", self.recipes[STAR])
        self.assertIn("exile_core:installation_germination_focus", self.recipes[ALTAR])
        self.assertIn("exile_core:installation_essence_cup", self.recipes[FIELDS + "iron_ring"])
        parent = FIELDS + "sow"
        for step, output in [
            ("star_grit", "prosperity_shard"), ("inferium", "inferium_seeds"),
            ("sifted_grist", "prudentium_essence"), ("fine_grist", "tertium_essence"),
            ("seed_blank", "prosperity_seed_base"), ("iron_ring", "infusion_pedestal"),
            ("iron_seeds", "iron_seeds"), ("iron_harvest", "iron_seeds"),
        ]:
            node = FIELDS + step
            self.assertEqual(self.routes[node]["parent"], parent)
            self.assertIn(MA + output, self.recipes[node])
            parent = node

    def test_early_placement_and_ripe_crop(self):
        player = Player(self.advs, self.tabs)
        ring = FIELDS + "iron_ring"
        harvest = FIELDS + "iron_harvest"
        self.assertEqual(self.advs[ring]["criteria"]["c0"]["conditions"],
                         dict(trigger="place", match=MA + "infusion_pedestal", count=8))
        self.assertEqual(self.advs[harvest]["criteria"]["c0"], {
            "trigger": "exile_core:hint",
            "conditions": dict(trigger="exile_core:replant", match=MA + "iron_crop", count=1),
        })
        for node in [STAR, ALTAR, ring, FIELDS + "star_grit", FIELDS + "inferium",
                     FIELDS + "sifted_grist", FIELDS + "fine_grist", FIELDS + "seed_blank",
                     FIELDS + "iron_seeds", FIELDS + "seed_crop"]:
            player.award_own(node)
        # A player who already reached the Wither can build before making the blank.
        root = "exile_frontier:wither/root"
        player.done[root].update(self.advs[root]["criteria"])
        player.settle()
        self.assertTrue(player.has(ring))
        self.assertTrue(player.has(FIELDS + "iron_seeds"))
        self.assertFalse(player.has(harvest))
        player.award_own(harvest)
        player.settle()
        self.assertTrue(player.has(harvest))
