"""Pinned pack configs: settings a fix depends on, checked so a later edit or regeneration can't drop them.

Each pin names a config file under pack/config, a key in it, the value the pack needs, and why. A pin also checks
that pack/index.toml lists the file with its current hash, so packwiz (export.sh's .mrpack, install-instance.sh's
sync) ships what is on disk. After editing a pinned file, run `packwiz refresh` in pack/ (or update its hash line).
Run: python3 -m unittest discover -s pack/tools -p test_pack_configs.py  (no game, no Gradle)
"""
import hashlib
import json
import re
import unittest
from pathlib import Path
from typing import NamedTuple

PACK = Path(__file__).resolve().parents[1]


class Pin(NamedTuple):
    file: str  # path under pack/, as index.toml names it
    key: str
    value: object
    why: str


PINS = [
    Pin("config/seamless_loading_screen.json", "disableCamera", False,
        "Seamless Loading Screen cancels every mouse move while its join fade is unfinished; the creation sheet opens "
        "over 'Loading terrain' before the fade starts, so the mouse froze and clicks missed (2026-12-10, 23b88bc1)."),
]


def index_hashes() -> dict[str, str]:
    text = (PACK / "index.toml").read_text()
    return dict(re.findall(r'\[\[files\]\]\nfile = "([^"]+)"\nhash = "([0-9a-f]{64})"', text))


class PinnedConfigs(unittest.TestCase):
    def test_values_hold(self):
        for pin in PINS:
            with self.subTest(file=pin.file, key=pin.key):
                data = json.loads((PACK / pin.file).read_text())
                self.assertIn(pin.key, data, f"{pin.file} lost {pin.key}: {pin.why}")
                self.assertEqual(data[pin.key], pin.value, f"{pin.file} {pin.key} must be {pin.value!r}: {pin.why}")

    def test_index_ships_current_file(self):
        hashes = index_hashes()
        for pin in PINS:
            with self.subTest(file=pin.file):
                self.assertIn(pin.file, hashes, f"index.toml does not list {pin.file}; packwiz would not ship it")
                actual = hashlib.sha256((PACK / pin.file).read_bytes()).hexdigest()
                self.assertEqual(hashes[pin.file], actual,
                                 f"index.toml has a stale hash for {pin.file}; run `packwiz refresh` in pack/")


if __name__ == "__main__":
    unittest.main()
