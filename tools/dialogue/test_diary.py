"""Check the packaged conversations and Diary keys against their actual data and routes."""
import json
from pathlib import Path
import re
import unittest

MODS = Path(__file__).resolve().parents[2] / "mods"
CORE = MODS / "exile-core/src/main"
LEGENDS = MODS / "exile-legends/src/main"


def read(path):
    def unique(pairs):
        if len(dict(pairs)) != len(pairs):
            raise ValueError(f"Repeated key in {path}")
        return dict(pairs)
    return json.loads(path.read_text(), object_pairs_hook=unique)


class Diary(unittest.TestCase):
    def test_chat(self):
        species = read(CORE / "resources/data/exile_core/exile/characters/species.json")["species"]
        cultures = {s["culture"] for s in species}
        code = (LEGENDS / "java/com/cybersicilian/exile_legends/talk/SmallTalk.java").read_text()
        self.assertEqual(cultures, set(re.findall(r'"([a-z]+)"', code.split("Set.of(")[1].split(")")[0])))
        lang = read(LEGENDS / "resources/assets/exile_favours/lang/en_us.json")
        chat = {k.removeprefix("exile_legends.favours.chat."): v for k, v in lang.items()
                if k.startswith("exile_legends.favours.chat.")}
        scenes = {"day", "quiet", "storm", "rain", "night", "friend", "helped"}
        for culture in cultures:
            scenes.update({culture + ".supper", culture + ".visit"})
        self.assertEqual(set(chat), {"ask", "supper", "visit"} |
                         {f"{s}.{k}" for s in scenes for k in ("line", "ask_a", "a", "ask_b", "b")})
        self.assertEqual(len(chat), len(set(chat.values())))
        for key, line in chat.items():
            self.assertTrue(line.strip())
            self.assertLessEqual(len(line), 48 if ".ask_" in key else 155, key)

    def test_diary(self):
        lang = read(CORE / "resources/assets/exile_diary/lang/en_us.json")
        keys = {k.removeprefix("exile_core.ledger.diary.") for k in lang}
        self.assertIn("diary.search", {k.removeprefix("exile_core.ledger.") for k in lang})
        self.assertFalse(set(lang) & set(read(CORE / "resources/assets/exile_core/lang/en_us.json")))
        kinds = (MODS.parent / "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/ask/Ask.java").read_text()
        for kind in re.search(r'enum Kind \{([^}]+)', kinds).group(1).split(","):
            self.assertIn(kind.strip().lower(), keys)
        for tab in ("people", "quests", "history", "hints"):
            self.assertIn(tab, keys)
            self.assertIn("empty." + tab, keys)


if __name__ == "__main__":
    unittest.main()
