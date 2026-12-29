"""Checks for the published, edition-specific Field Guide. No jars or browser needed."""
from __future__ import annotations

import re
import unittest
from collections import Counter
from pathlib import Path
from unittest.mock import patch

from fieldguide import FieldGuide, ROOT
from views import Site


def wiki(*pages, guides=()):
    return Site(dict(pages=list(pages), guides=list(guides), items={}, meta={}), lambda _: None)


def images(node):
    if isinstance(node, list):
        for value in node:
            yield from images(value)
    elif isinstance(node, dict):
        if "img" in node and isinstance(node["img"], list):
            yield node
        for value in node.values():
            yield from images(value)


class FieldGuideTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.book = FieldGuide(wiki())
        cls.html = {}

        def write(filename, title, article, description, layout):
            if filename.casefold() in cls.html:
                raise ValueError("Duplicate guide route " + filename)
            cls.html[filename.casefold()] = article

        with patch("fieldguide.shutil.copytree"), patch("fieldguide.shutil.copyfile"):
            cls.index = cls.book.write(write, "Starfall Wiki", Path("unused"))

    def test_all_editions_are_complete(self):
        b = self.book
        self.assertEqual((len(b.groups), len(b.current), len(b.contents)), (20, 360, 411))
        self.assertEqual(Counter(r["edition"] for r in b.contents), {"BC27": 248, "Nightly .7": 40, "Nightly .8": 123})
        self.assertEqual(sum(len(r["steps"]) for r in b.contents), 1237)
        self.assertEqual(sum(len(r.get("cards", ())) for r in b.contents) + 1, 216)  # Includes Finding the Beat.
        self.assertEqual(len(b.read("controls")["marks"]), 19)
        self.assertEqual(sum(len(g["items"]) for g in b.read("cutting")["tools"]), 48)
        self.assertEqual((len(b.drills), len(b.results)), (128, 80))
        for row in b.contents:
            key = row["id"]
            with self.subTest(key=key):
                self.assertRegex(key, r"^[GNEU]\d{3}$")
                self.assertEqual(len(row["practice"]), 3)
                for field in ("aim", "steps", "figures", "technique", "effect", "finding", "related"):
                    self.assertTrue(row.get(field), field)
                for other in row.get("versions", ()):
                    self.assertIn(key, b.entries[other]["versions"])
                if row.get("newer"):
                    self.assertIn(row["newer"], row["versions"])
                    self.assertNotIn("newer", b.entries[row["newer"]])
                self.assertNotIn(key, row["related"])
                html = self.html[row["slug"] + ".html"]
                self.assertEqual(html.count("<textarea "), 5)
                self.assertIn("Character Skills", html)
                self.assertIn("Player Technique", html)
                self.assertIn('data-log="' + row["slug"] + '"', html)

    def test_evidence_and_safety(self):
        b = self.book
        self.assertEqual(Counter(r["check"] for r in b.contents),
                         {"clear": 112, "repeat": 21, "open": 116, "rules": 39, "review": 123})
        self.assertTrue(all(r["check"] == "review" for r in b.contents if r["edition"] == "Nightly .8"))
        self.assertIn("Lapis Lazuli", str(b.entries["E182"]["supplies"]))
        self.assertIn("Cinnabar Dust", str(b.entries["N070"]["supplies"]))
        for code, alert in [("G149", "Do not hold H"), ("G086", "29 arrows"), ("N003", "Stop before saving")]:
            row = b.entries[code]
            html = self.html[row["slug"] + ".html"]
            self.assertLess(html.index(alert), html.index("<h2>Steps"))
        self.assertIn("field-keg-bc27.html", self.html["field-keg.html"])
        self.assertIn("field-keg.html", self.html["field-keg-bc27.html"])
        skills = b.read("skills")
        self.assertEqual(len(skills), 70)  # 69 skills plus tasks without a skill gate.
        self.assertEqual(len(next(s["guides"] for s in skills if s["name"] == "Engineering")), 33)
        self.assertNotIn("(cont.)", self.html["field-skill-reference.html"])
        self.assertEqual(sum(len(s.get("bonuses", [])) for s in skills), 106)
        self.assertEqual(sum(len(s.get("perks", [])) for s in skills) + len(b.read("extra-perks")), 132)
        self.assertIn("7 flour", self.html["field-rhythm.html"])

    def test_art_provenance_and_safe_local_media(self):
        shots = set()
        for fig in images(self.book.contents):
            filename, width, height = fig["img"]
            self.assertGreater(min(width, height), 0)
            self.assertTrue(fig["alt"].strip())
            if filename.endswith(".webp") and fig["source"] != "Model":
                self.assertRegex(fig["source"], "^(BC27|Nightly .7)")
                shots.add(filename)
        self.assertEqual(len(shots), 257)
        assets = {path.name for path in (ROOT / "media").iterdir()}
        used = set()
        for html in self.html.values():
            used.update(re.findall(r'src="field/([^"]+)"', html))
        self.assertEqual(assets, used)
        self.assertTrue(shots.issubset(used))
        for filename in used:
            self.assertRegex(filename, r"^[a-z0-9-]+\.(webp|svg|png)$")
            path = ROOT / "media" / filename
            self.assertTrue(path.is_file() and not path.is_symlink())
            if filename.endswith(".svg"):
                self.assertNotRegex(path.read_text(), r'(?i)<(script|foreignObject)|\bon\w+=|href="(?!data:image/png;|#)')

    def test_index_links_and_anchors(self):
        slugs = {row[1] + ".html" for row in self.index}
        self.assertEqual(len(slugs), len(self.index))
        self.assertEqual(slugs, self.html.keys())
        self.assertEqual(len(slugs), 648)
        anchors = {}
        for name, html in self.html.items():
            ids = re.findall(r'\bid="([^"]+)"', html)
            anchors[name] = set(ids)
            self.assertEqual(len(ids), len(set(ids)), name)
        for name, html in self.html.items():
            self.assertNotRegex(html, r"(?i)\.pdf\b|/Users/|/private/tmp/|the next page\b|file://|localhost:")
            for href in re.findall(r'href="([^"]*)"', html):
                target, _, anchor = href.partition("#")
                if target == "index.html" or target.startswith("field/"):
                    continue
                here = target or name
                self.assertIn(here, slugs, f"{name} points to {href}")
                if anchor:
                    self.assertIn(anchor, anchors[here], f"{name} points to {href}")

    def test_articles_and_stations_work_both_ways(self):
        def block(slug, name, rid, **attrs):
            return dict(s=slug, t=name, id=rid, k="block", **attrs)

        site = wiki(block("quern", "Quern", "exile_core:quern"),
                    block("waste-drum", "Waste Drum", "alexscaves:waste_drum"),
                    block("hidden", "Wax", "exile_core:workbench", cut=True),
                    block("ritual-cairn", "Ritual Cairn", "exile_core:heartblood_altar"),
                    guides=[dict(s="guide-cooking", t="Cooking")])
        site.extra["quern"] = [("Other Section", "Existing article")]
        b = FieldGuide(site)
        self.assertEqual(site.extra["quern"][0][1], "Existing article")
        self.assertIn("field-quern.html", site.extra["quern"][-1][1])
        self.assertIn("field-keg.html", site.extra["guide-cooking"][-1][1])
        self.assertIn("field-section-rites.html", site.extra["ritual-cairn"][-1][1])
        self.assertIn("quern", b.wiki["G020"])
        self.assertNotIn("waste-drum", b.wiki["G138"])
        self.assertNotIn("hidden", site.extra)


if __name__ == "__main__":
    unittest.main()
