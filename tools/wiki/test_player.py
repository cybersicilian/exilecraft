"""Player and reference guide boundaries. Run with python3 tools/wiki/test_player.py."""
import unittest
from unittest.mock import patch

import build
import layout
from advancements import Atlas
from player_text import gameplay_text
from views import Site


class PlayerWikiTests(unittest.TestCase):
    def test_guide_references_keep_only_named_survivors(self):
        items = [{"id": "q:crate", "change": "keep", "act": 1, "station": "create:mechanical_press"},
                 {"id": "q:replaced", "change": "merge"}, {"id": "q:unused", "change": "keep"},
                 {"id": "q:hidden", "change": "hide"}, {"id": "q:removed", "change": "cut"}]
        rows = build.guide_ledger_rows(items, "q", {"q:crate", "q:replaced", "q:hidden", "q:removed"})
        self.assertEqual(list(rows), [{"item": "q:crate", "_family": "q", "act": "1",
                                       "change": "keep", "station": "create:mechanical_press"}])

    def test_editorial_notes_stay_out_of_requirements(self):
        for suffix in (" (Ian, 28 Nov 2026)", " (Ian, 2026-11-28)", " (#1234)"):
            self.assertEqual(gameplay_text("Steel anvil" + suffix), "Steel anvil")
        self.assertEqual(gameplay_text("Crafted at the mill (Act 3)"), "Crafted at the mill (Act 3)")
        self.assertEqual(gameplay_text("Design call for Ian: add a recipe"), "")
        self.assertEqual(gameplay_text("Planned for the next release"), "")
        self.assertEqual(gameplay_text("Iron (was an emerald)"), "Iron")
        self.assertEqual(gameplay_text("A photo stamps the room it was taken in"), "A photo stamps the room it was taken in")

    def test_public_guides_do_not_depend_on_editorial_copy(self):
        with patch.object(build, "W", build.Wiki()), patch.object(build, "TITLE_MAP", {}):
            build.W.page("set", t="Apotheosis (default)", slug="apotheosis-default")
            build.W.page("mod", t="Apotheosis", slug="apotheosis")
            build.W.page("vise", t="Gunsmith's Vise", slug="gunsmith-s-vise")
            build.W.page("person", t="Gunsmith", slug="gunsmith")
            guides = build.guides(None, False)
            pages = {g["s"]: g["html"] for g in guides}
            self.assertIn("href='#apotheosis'", pages["guide-gear"])
            self.assertIn("Sigil of Socketing", pages["guide-gear"])
            self.assertIn("href='#gunsmith-s-vise'>gunsmith’s vise", pages["guide-gear"])
            self.assertNotIn("href='#gunsmith'", pages["guide-gear"])
            self.assertIn("crafting stump", pages["guide-gear"])
            for station in ("Tinker Station", "smithing table"):
                self.assertNotIn(station, " ".join(pages.values()))
            self.assertNotIn("ledger-design-calls", pages)
            self.assertFalse(any("Ian" in body or "design document" in body for body in pages.values()))
            self.assertTrue(all(g["html"] or g["gen"] for g in guides))

    def test_reference_preserves_design_notes(self):
        doc = build.Doc(build.HERE / build.CONF["design_src"])
        guides = {g["s"]: g for g in build.reference_guides(doc)}
        self.assertIn("Gear rule:", guides["guide-gear"]["html"])
        self.assertIn("ledger-design-calls", guides)

    def test_map_omits_pending_steps_and_links(self):
        atlas = Atlas(Site({"meta": {"reference": False}, "pages": [], "guides": []}, lambda spec: None))
        reference = Atlas(Site({"meta": {"reference": True}, "pages": [], "guides": []}, lambda spec: None))
        self.assertEqual(set(reference.nodes) - set(atlas.nodes), atlas.pending)
        for rid in atlas.pending:
            self.assertNotIn(rid, atlas.next)
            self.assertNotIn(rid, atlas.roots)

    def test_player_ladder_only_links_existing_bosses(self):
        wiki = build.Wiki()
        wiki.item_page("exile_frontier:tolling_ring", "boss")
        resources = build.ROOT / "mods/exile-frontier/src/main/resources"
        with (patch.object(build, "W", wiki), patch.object(build, "ALL_ROOTS", [("frontier", resources)]),
              patch.object(build, "ACT_NAMES", {}), patch.object(build, "TITLE_MAP", {})):
            build.read_player_progression()
            build.assign_slugs()
            data = build.export()
            data["guides"] = build.guides(None, False)
            data["meta"] = {"reference": False}
            site = Site(data, lambda spec: None)
            bodies = {g["s"]: layout.view_guide(site, g) for g in data["guides"]}
            self.assertIn("tolling-ring.html", bodies["guide-boss-ladder"])
            self.assertNotIn("ooze-regent.html", bodies["guide-boss-ladder"])
            self.assertIn("Lodestar", bodies["guide-progression"])
            self.assertNotIn("Ian", bodies["guide-progression"])
            self.assertEqual(len(site.acts), 11)
            mender = site.by_title["mender"]
            self.assertEqual(dict(mender["ib"])["Room"], "Bedroom")


if __name__ == "__main__":
    unittest.main()
