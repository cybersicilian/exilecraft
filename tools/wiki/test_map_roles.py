"""The Ledger index governs every map marker, including ways in trade tabs."""
import unittest

from advancements import Atlas, slug
from views import Site


class MapRoles(unittest.TestCase):
    def test_rendered_branches_and_labels(self):
        site = Site({"meta": {}, "pages": [], "guides": [], "items": {}}, lambda spec: None)
        atlas = Atlas(site)
        for root, tab in atlas.tabs.items():
            screen = atlas.screen(root)
            self.assertIn('class="adv-legend"', screen)
            self.assertEqual(screen.count('class="adv-node '), len(tab["nodes"]) + 1)
            for rid in tab["nodes"]:
                role = atlas.roles.get(rid, "side")
                self.assertIn(f' {role}" href="{slug(rid)}.html" id="node-', screen)
                self.assertIn(f'href="#paths-{role}"', screen)
        land = atlas.screen("exile_core:landfall/root")
        for text in ("Main path", "Route option", "Side quest"):
            self.assertIn(f" · {text}\"", land)
        self.assertIn("Main path", atlas.hub("exile_core:smithing/cast"))
        self.assertIn("Route option", atlas.hub("exile_core:landfall/spear"))
        self.assertIn("Side quest", atlas.hub("exile_core:landfall/belt"))


if __name__ == "__main__":
    unittest.main()
