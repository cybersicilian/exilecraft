"""Tests for display-only overrides in imported guides."""
import json
import re
import unittest

import power_books as books
from power_words import HAND, book_text


class BookTests(unittest.TestCase):
    def test_manual_anchors_and_item_displays(self):
        self.assertEqual(books.WORKSHOP.keys(), books.DIAGRAMS.keys())
        for key, items in books.DIAGRAMS.items():
            with self.subTest(key=key):
                page = books.IE + "en_us/" + key + ".txt"
                body = book_text(page, "Title\r\nSubtitle\r\nOriginal page\r\n")
                self.assertNotIn("\n", body.replace("\r\n", ""))
                self.assertEqual(set(re.findall(r"<&(\w+)>", body)), items.keys() - {"start"})
                layout = books.IE + key + ".json"
                updated = book_text(layout, json.dumps(dict.fromkeys(items, {})))
                self.assertEqual(json.loads(updated), {
                    anchor: {"type": "item_display", "id": {"id": item}} for anchor, item in items.items()})
                self.assertEqual(book_text(layout, updated), updated)
                self.assertEqual(book_text(page, body), body)

    def test_changed_diagram_requires_review(self):
        with self.assertRaises(ValueError):
            book_text(books.IE + "redstone_probe.json", '{"new_anchor": {}}')

    def test_lexicon_uses_translated_pages_without_retired_recipes(self):
        for path, (icon, key, pages) in books.LEXICON.items():
            with self.subTest(path=path):
                original = {"name": "botania.entry." + key, "category": "botania:devices",
                            "advancement": "botania:main/pure_daisy_pickup", "pages": []}
                output = book_text(books.BOTANIA + path, json.dumps(original))
                data = json.loads(output)
                self.assertEqual(data["icon"], icon)
                self.assertEqual(len(data["pages"]), len(pages))
                for attr in ("name", "category", "advancement"):
                    self.assertEqual(data[attr], original[attr])
                for page in data["pages"]:
                    self.assertEqual(page["type"], "text")
                    self.assertIn(page["text"], HAND["botania"])
                self.assertEqual(output, book_text(books.BOTANIA + path, output))

    def test_comb_guide_uses_the_existing_press(self):
        original = {"icon": "complicated_bees:comb", "category": "complicated_bees:started",
                    "advancement": "complicated_bees:apiary", "pages": [{"recipe": "complicated_bees:furnace_generator"}]}
        output = book_text(books.COMBS, json.dumps(original))
        self.assertIn("Mechanical Press", output)
        self.assertNotIn("furnace_generator", output)
        self.assertEqual(json.loads(output)["advancement"], original["advancement"])
        self.assertEqual(book_text(books.COMBS, output), output)

    def test_option_icon_does_not_change_recipes_or_translated_prose(self):
        original = {"icon": "minecraft:comparator", "item": "minecraft:comparator", "text": "Einstellungen"}
        for path in ("guide.json", "guide_de_de.json"):
            output = book_text("assets/minetorio/guide/" + path, json.dumps(original))
            self.assertEqual(json.loads(output), dict(original, icon="minecraft:lever"))

    def test_links_and_foreign_titles(self):
        text = "Signalweiche\nEffekt\nA description\n"
        self.assertEqual(book_text(books.IE + "de_de/redstone_probe.txt", text), text)
        self.assertEqual(book_text("assets/other/manual/redstone_probe.json", "{}"), "{}")
