"""Regression checks for the three field guides. Run with unittest discover -s tools/bestiary."""
import json
import unittest

import gen_cabinet as cabinet
import gen_systema as systema


class FieldGuides(unittest.TestCase):
    def test_cassowary_is_named_and_readable(self):
        entity = "wildernature:cassowary"
        page = json.loads((cabinet.CORE / "data/wildernature/exile/bestiary/cassowary.json").read_text())
        self.assertEqual(page["entity"], entity)
        self.assertEqual(page["kind"], "creature")
        self.assertEqual(json.loads(systema.TOOLTIPS.read_text())["entities"][entity], "Casuarius casuarius")
        for field, namespace in (("lore", "exile_bestiary"), ("behaviour", "exile_core")):
            words = cabinet.CORE / "assets" / namespace / "lang/en_us.json"
            self.assertTrue(json.loads(words.read_text())[page[field]].strip())

    def test_shared_form_must_resolve_to_a_page(self):
        form = "birds:young"
        named = dict.fromkeys([form, "a:hen", "b:hen", "minecraft:chicken"], "Gallus gallus")
        self.assertFalse(systema.has_page(form, named, set()))
        self.assertTrue(systema.has_page(form, named, {"a:hen"}))
        self.assertFalse(systema.has_page(form, named, {"a:hen", "b:hen"}))
        self.assertTrue(systema.has_page(form, named, {"a:hen", "minecraft:chicken"}))

    def test_missing_egg_only_creature_fails(self):
        _, species, _ = systema.load()
        gaps = systema.ledger_gaps(species, {"example:unlisted_bird"})
        self.assertEqual(gaps, ["example:unlisted_bird (pack) has no name in species.csv"])

    def test_missing_specimens_fail_even_if_their_generated_pages_are_removed(self):
        kept = cabinet.verdicts()
        books = {"herbarium": cabinet.plants(kept), "lapidary": cabinet.minerals(kept)}
        for book, item in (("herbarium", "mysticalagriculture:adamant_seeds"), ("lapidary", "exile_core:rough_citrine")):
            page = next(p for p in books[book] if item in p["items"])
            page["items"].remove(item)
        gaps = cabinet.coverage(books, kept)
        self.assertTrue(any("adamant_seeds" in g for g in gaps))
        self.assertIn("no Lapidary page for rough exile_core:rough_citrine", gaps)
