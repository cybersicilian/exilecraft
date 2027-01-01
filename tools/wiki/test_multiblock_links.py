"""Check the public routes against the live Ledger and both Field Guide editions."""
import re
import unittest
from pathlib import Path
from unittest.mock import patch

from advancements import Atlas, slug
from construction_pages import ConstructionPages, address
from fieldguide import FieldGuide
from multiblock_links import connect
from views import Site


class MultiblockLinks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.site = Site(dict(meta={}, pages=[], guides=[], items={}), lambda _: None)
        cls.atlas = Atlas(cls.site)
        cls.book = FieldGuide(cls.site)
        cls.plans = ConstructionPages(cls.atlas)
        connect(cls.plans, cls.book)
        cls.html = {}

        def write(filename, title, article, description, layout):
            cls.html[filename] = article

        with patch("fieldguide.shutil.copytree"), patch("fieldguide.shutil.copyfile"):
            cls.book.write(write, "Starfall Wiki", Path("unused"))

    def test_names_and_targets_are_current(self):
        for key, plans in self.book.build_plans.items():
            row = self.book.entries[key]
            page = self.html[row["slug"] + ".html"]
            self.assertIn(plans, page)
            for host in re.findall(r'href="(build-[^"]+)\.html"', plans):
                family = next(f for f in self.plans.families if address(f) == host)
                goals = [r for r in self.plans.steps[family] if r != self.atlas.roots[r]]
                self.assertTrue(goals, family)
                for step in goals:
                    self.assertIn(self.plans.step_link(step), page)
                    self.assertNotIn(slug(self.atlas.roots[step]) + ".html", page)
        self.assertIn("Sifter", self.book.build_plans["N011"])
        self.assertIn("frame_power_loom.html", self.book.ledger_links("G046"))
        self.assertIn("grand_assembly", self.book.ledger_links("G025"))
        self.assertIn("Set the Sifter in Place", self.book.ledger_links("E013"))
        self.assertIn("frame_gas_wash_plant.html", self.book.ledger_links("E031"))
        self.assertNotIn("dissolving_plant", self.book.ledger_links("E031"))

    def test_walkthroughs_tables_and_return_paths(self):
        available = {slug(step) for step in self.atlas.nodes}
        for row in self.book.contents:
            if row["section"] not in {"machines", "blueprints", "fittings", "plant", "cairn", "rites"}:
                continue
            body = self.html[row["slug"] + ".html"]
            links = re.findall(r'href="(adv-[^"]+)\.html"', body)
            self.assertTrue(links, row["id"])
            self.assertTrue(set(links) <= available)
            self.assertEqual(len(links), len(set(links)))
            if row.get("newer"):
                self.assertEqual(self.book.advancements[row["id"]], self.book.advancements[row["newer"]])
        for name in ("field-log-hand-machines", "field-log-frame-checks", "field-log-machine-stock",
                     "field-section-machines", "field-gravel-riddle", "field-gravel-riddle-nightly-7"):
            for key in ("sifter_mesh", "sifter_frame", "frame_gravel_riddle"):
                self.assertIn("adv-exile_core-landfall-" + key + ".html", self.html[name + ".html"])
        for step, link in self.atlas.walkthroughs.items():
            self.assertIn(link, self.atlas.hub(step))
            self.assertIn(re.search(r'href="([^"]+)"', link)[1], self.html)
        self.assertIn("field-gravel-riddle.html", self.atlas.hub("exile_core:landfall/frame_gravel_riddle"))
        self.assertIn("frame_escapement_mill.html", self.html["field-escapement-mill-works.html"])
        self.assertNotIn("frame_kiln.html", self.html["field-pit-kiln.html"])

    def test_fortifications_return_to_their_controller(self):
        for host, layouts in self.plans.families.items():
            if not host.startswith("exile_core:fortifications/"):
                continue
            for layout in layouts:
                controller = layout["choices"][layout["ctrl"]]
                guide = next(row for row in self.book.current if controller in row.get("targets", []))
                self.assertIn(self.plans.plan_link(host), self.book.build_plans[guide["id"]])
                for step in self.plans.act_steps(host):
                    self.assertEqual(self.atlas.walkthroughs[step], self.book.item(guide["id"]))
        self.assertNotIn("musket_emplacement", self.book.ledger_links("G103"))
        self.assertNotIn("archers_nest", self.book.ledger_links("G104"))

    def test_shared_recipe_references(self):
        self.assertEqual(self.book.ledger_links("E020", "E037", "N011").count("sifter_mesh.html"), 1)
        for key, step in (("catalytic-plant", "frame_catalytic_plant"), ("ritual-cairn", "frame_heartblood_circle"),
                          ("rite-conditions", "frame_heartblood_circle")):
            self.assertEqual(self.html[f"field-log-{key}.html"].count(step + ".html"), 1)


if __name__ == "__main__":
    unittest.main()
