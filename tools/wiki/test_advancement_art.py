"""Check the entire map including icon-only stacks and partial jar downloads."""
import unittest

from advancement_art import collect
from advancements import Atlas
from views import Site


class AdvancementArt(unittest.TestCase):
    def setUp(self):
        self.data = {"meta": {}, "items": {}, "pages": [], "guides": []}
        self.site = Site(self.data, lambda sp: "drawn.png" if sp else None)
        self.atlas = Atlas(self.site)

    def test_display_items_need_no_wiki_page(self):
        used = []
        specs = collect(self.data, lambda item: {"i": item}, lambda item: None, used.append)
        self.data["adv_icons"] = specs
        items = {node["display"]["icon"]["id"] for node in self.atlas.nodes.values()}
        self.assertEqual(items, {s["i"] for s in used if s["i"] in items})
        for rid, node in self.atlas.nodes.items():
            self.assertEqual(self.atlas.icon(rid), {"i": node["display"]["icon"]["id"]}, rid)
            self.assertTrue(self.atlas.about(rid), rid)
            self.assertNotRegex(self.atlas.about(rid), r"^Reach (?:[A-Z][a-z]+ )+(?:level )?[0-9]+\.", rid)

    def test_failed_model_still_draws_a_ledger_badge(self):
        specs = collect(self.data, lambda item: {"q": item}, lambda item: None, lambda spec: None)
        self.data["adv_icons"] = specs
        self.site.icon = lambda sp: "badge.png" if sp and "i" in sp else None
        assets = self.atlas.assets / "textures"
        for root in self.atlas.tabs:
            texture = specs[root]["i"].split(":")[1]
            self.assertTrue((assets / (texture + ".png")).is_file(), root)
            screen = self.atlas.screen(root)
            self.assertNotIn('class="glyph', screen)
            self.assertNotIn('data-about=""', screen)

    def test_alloy_explains_both_steps(self):
        desc = self.atlas.about("exile_core:landfall/route_alloy")
        for word in ("andesite", "nuggets", "stripped log", "casing"):
            self.assertIn(word, desc)


if __name__ == "__main__":
    unittest.main()
