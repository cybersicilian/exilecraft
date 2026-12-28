"""Pinned pack configs: settings a fix depends on, checked so a later edit or regeneration can't drop them.

Each pin names a config file under pack/config, a key in it, the value the pack needs, and why. A pin also checks
that pack/index.toml lists the file with its current hash, so packwiz (export.sh's .mrpack, install-instance.sh's
sync) ships what is on disk. After editing a pinned file, run `packwiz refresh` in pack/ (or update its hash line).
Run: python3 -m unittest discover -s pack/tools -p test_pack_configs.py  (no game, no Gradle)
"""
import hashlib
import json
import re
import tomllib
import unittest
from pathlib import Path
from typing import NamedTuple

PACK = Path(__file__).resolve().parents[1]


class Pin(NamedTuple):
    file: str  # path under pack/, as index.toml names it
    key: str   # top-level key for JSON, or dotted table path for TOML
    value: object
    why: str


PINS = [
    Pin("config/fml.toml", "versionCheck", False, "The launcher owns mod updates, including NeoForge badges."),
    Pin("config/DistantHorizons.toml", "client.advanced.autoUpdater.enableSilentUpdates", False,
        "An individual mod must never replace its own JAR."),
    Pin("config/CSC/config.toml", "online.UpdateInfo", False, "CSC reminders belong with pack maintenance."),
    Pin("config/codxlib.json", "updateNotifications", False, "No player-join update messages."),
    Pin("config/aether-startup.toml", "Gui.Enables random trivia", False,
        "Keep third-party pro tips off Exilecraft loading screens."),
    Pin("config/create_submarine-client.toml", "client.disableStartupScreens", True, "No Deep Seas update UI."),
    Pin("config/serilum/collective.json", "enableUpdateChecker.value", False, "Skip Serilum update checks."),
    Pin("config/particular-common.toml", "general.enabledEffects.updateNotice", False, "No mod changelog in chat."),
    Pin("config/presencefootsteps/updater.json", "enabled", False, "No Presence Footsteps update prompt."),
    Pin("config/additionalstructures-client.toml", "general.update-checker", False, "No spawn update chat."),
    Pin("config/defaultoptions/extra/config/iris.properties", "disableUpdateMessage", "true",
        "Iris must skip both beta and stable update checks."),
    Pin("config/seamless_loading_screen.json", "disableCamera", False,
        "Seamless Loading Screen cancels every mouse move while its join fade is unfinished; the creation sheet opens "
        "over 'Loading terrain' before the fade starts, so the mouse froze and clicks missed (2026-12-10, 23b88bc1)."),
    Pin("config/DistantHorizons.toml", "common.worldGenerator.generatorPlan", "CHUNKS_ONLY",
        "Use the real chunk generator where surface approximation is unsupported."),
    Pin("config/DistantHorizons.toml", "common.worldGenerator.chunkGeneratorMode", "FEATURES",
        "Include the trees and structures on previously unexplored land."),
    Pin("config/DistantHorizons.toml", "common.multiThreading.numberOfThreads", 2,
        "Leave CPU time for rendering and gameplay."),
    Pin("config/DistantHorizons.toml", "common.multiThreading.threadRunTimeRatio", "0.5",
        "Limit the two terrain workers to half duty."),
    Pin("config/DistantHorizons.toml", "client.advanced.autoUpdater.enableAutoUpdater", False,
        "The Exilecraft launcher supplies the matching DH version."),
    Pin("config/DistantHorizons.toml", "client.advanced.graphics.quality.lodChunkRenderDistanceRadius", 128,
        "Budget distant terrain on machines with limited memory."),
    Pin("config/DistantHorizons.toml", "client.advanced.graphics.quality.horizontalQuality", "LOW",
        "Keep the shipped terrain quality budget."),
    Pin("config/DistantHorizons.toml", "client.advanced.graphics.genericRendering.enableGenericRendering", False,
        "DH 3.4.1 builds no generic shader program on macOS and NPEs binding null on frame 1 (2026-12-11, 791271e65)."),
]


def index_hashes() -> dict[str, str]:
    text = (PACK / "index.toml").read_text()
    return dict(re.findall(r'\[\[files\]\]\nfile = "([^"]+)"\nhash = "([0-9a-f]{64})"', text))


def load_config(path: Path) -> dict:
    if path.suffix == ".toml":
        return tomllib.loads(path.read_text())
    if path.suffix == ".properties":
        return dict(line.split("=", 1) for line in path.read_text().splitlines()
                    if "=" in line and not line.startswith(("#", "!")))
    return json.loads(path.read_text())


class PinnedConfigs(unittest.TestCase):
    def test_values_hold(self):
        for pin in PINS:
            with self.subTest(file=pin.file, key=pin.key):
                cur = load_config(PACK / pin.file)
                for part in pin.key.split("."):
                    self.assertIsInstance(cur, dict, f"{pin.file} missing table before {part} in {pin.key}: {pin.why}")
                    self.assertIn(part, cur, f"{pin.file} lost {pin.key}: {pin.why}")
                    cur = cur[part]
                self.assertEqual(cur, pin.value, f"{pin.file} {pin.key} must be {pin.value!r}: {pin.why}")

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
