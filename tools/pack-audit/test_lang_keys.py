import tempfile
import unittest
from pathlib import Path

from lang_keys import duplicates, scan


class LangKeyTests(unittest.TestCase):
    def test_a_repeated_key_is_found_even_though_json_parses(self):
        self.assertEqual(duplicates('{"a.b": "x", "c": "y", "a.b": "z"}'), ["a.b"])
        self.assertEqual(duplicates('{"a.b": "x", "c": "y"}'), [])

    def test_scan_names_file_line_and_key(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            lang = root / "mods/m/src/main/resources/assets/m/lang"
            lang.mkdir(parents=True)
            (lang / "en_us.json").write_text('{\n  "m.salt.how": "one",\n  "m.other": "x",\n  "m.salt.how": "two"\n}\n')
            built = root / "mods/m/build/resources/main/assets/m/lang"
            built.mkdir(parents=True)
            (built / "en_us.json").write_text('{"k": 1, "k": 2}')  # build output is not ours to check
            self.assertEqual(scan(root), ["mods/m/src/main/resources/assets/m/lang/en_us.json:4: duplicate key m.salt.how"])


if __name__ == "__main__":
    unittest.main()
