"""Offline regressions for the player site, publisher and packaged history."""
import json
from pathlib import Path
import unittest
from unittest.mock import patch

import build_tags
from pack_version import NIGHTLY_9
from publish import release_items
from release_notes import check_notes, offline_history


class ReleaseNotes(unittest.TestCase):
    def test_authored_history(self):
        history = json.loads((Path(__file__).resolve().parents[1] / "changes.json").read_text())
        offline = offline_history(history)
        self.assertTrue(all(entry["date"] for entry in offline["entries"]))
        entry = next(e for e in history["entries"] if e.get("versionId") == NIGHTLY_9)
        self.assertEqual(entry["items"], release_items(history, NIGHTLY_9, entry.get("manifest", "c"*64)))
        self.assertEqual(entry in offline["entries"], bool(entry.get("date")))
        self.assertTrue(all(" — " in item for item in entry["items"]))

    def test_date_controls_packaging(self):
        draft = dict(name="Modpack 2.0.0", versionId="2.0.0", items=["Find the pier."])
        launcher = dict(name="Launcher 2.0.0", items=["Open the map."], date="1 JAN 2027")
        history = dict(entries=[draft, launcher], build=107, version="2.0.0")
        self.assertEqual(offline_history(history), history | {"entries": [launcher]})
        draft["date"] = "2 JAN 2027"
        self.assertEqual(offline_history(history), history)

    def test_house_style(self):
        check_notes(["Open the map."])
        check_notes(["Before you play — Back up your world.", "Gear — Fit the cap.",
                     "Gear — Choose a color.", "Town — Visit the market."])
        for lines in [[], ["Plain."]*21, [f"Find item {n}." for n in range(5)],
                      ["Town — Visit the market.", "Before you play — Back up your world."],
                      ["Gear — Fit the cap.", "Town — Trade.", "Gear — Choose a color."],
                      ["Before you play: Back up your world."], ["Before you play – Back up your world."],
                      ["Gear — Fit the cap.", "A plain note."], ["Updated 23 mods."],
                      ["This release contains 12,345 pack files."], ["Visit town.\nTrade."],
                      ["Ledger — Search (#3793)."], ["Search.", "Search."], ["Gear — "],
                      ["x"*41+" — Read."], ["Gear — Missing punctuation"], ["🪵"*500+"."]]:
            with self.subTest(lines=lines), self.assertRaises(ValueError):
                check_notes(lines)

    def test_pack_and_launcher_reject_bad_copy_before_tagging(self):
        with patch.object(build_tags, "git") as git:
            for options in [dict(manifest="b"*64), dict(build=107)]:
                with self.assertRaisesRegex(ValueError, "Changelog item"):
                    build_tags.ensure_tag("1.2.0", "a"*64, ["Added 32 mods."], **options)
            git.assert_not_called()


if __name__ == "__main__":
    unittest.main()
