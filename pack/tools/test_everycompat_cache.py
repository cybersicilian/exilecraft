"""Exercise deterministic capture, exact-input export, and locally seeded cache."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

TOOL = Path(__file__).with_name("everycompat-cache.py")
CACHE = "dynamic-resource-pack-cache"
PROVIDER = "everycomp-dynamic_resources"
ASSET = f"{CACHE}/{PROVIDER}/assets/everycomp/blockstates/bench.json"


class EveryCompatCacheTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.work = Path(tmp.name)
        self.game = self.work / "instance"
        self.jar = "mods/everycomp-pinned.jar"
        self.write(self.game / self.jar, b"pinned jar")
        self.write(self.game / "config/everycomp-client.toml", b"example = true\n")
        self.write(self.game / ASSET, b'{"variants": {}}')
        self.write(self.game / CACHE / "hash.txt", b"0" * 64)
        self.write(self.game / "logs/latest.log",
                   b"Generated runtime CLIENT_RESOURCES for pack everycomp:dynamic_resources\n")
        self.out = self.work / "cache.zip"

    def write(self, path, payload):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(payload)

    def cli(self, *args, expected=0):
        result = subprocess.run([sys.executable, TOOL, *args], text=True, capture_output=True)
        self.assertEqual(expected, result.returncode, result.stderr)
        return result

    def capture(self):
        self.cli("capture", self.game, self.out, "--side", "client", "--inputs", self.game)

    def test_deterministic_and_install(self):
        self.capture()
        original = self.out.read_bytes()
        self.capture()
        self.assertEqual(original, self.out.read_bytes())
        target = self.work / "target"
        self.write(target / self.jar, b"pinned jar")
        self.write(target / "config/everycomp-client.toml", b"example = true\n")
        self.cli("seed", self.out, target, "--side", "client")
        self.assertEqual((self.game / ASSET).read_bytes(), (target / ASSET).read_bytes())
        self.cli("seed", self.out, target, "--side", "client")
        self.assertEqual((self.game / ASSET).read_bytes(), (target / ASSET).read_bytes())

    def test_stage_checks_jar_hash_and_side(self):
        self.capture()
        target = self.work / "client-overrides"
        common = self.work / "overrides"
        common.mkdir()
        mrpack = self.work / "pack.mrpack"
        with ZipFile(mrpack, "w") as release:
            release.writestr("modrinth.index.json", json.dumps({"files": [{
                "path": self.jar, "env": {"server": "unsupported"},
                "hashes": {"sha512": hashlib.sha512(b"pinned jar").hexdigest()},
            }]}))
        args = ("seed", self.out, target, "--mrpack", mrpack, "--overrides", common, "--inputs", self.game)
        self.cli(*args, "--side", "server", expected=1)
        self.assertFalse(target.exists())
        self.cli(*args, "--side", "client")
        self.assertTrue((target / ASSET).is_file())
        self.write(common / self.jar, b"different jar")
        self.cli(*args, "--side", "client", expected=1)

    def test_capture_refuses_failure(self):
        with (self.game / "logs/latest.log").open("ab") as log:
            log.write(b"[Every Compat/]: Failed to generate palette\n")
        self.cli("capture", self.game, self.out, "--side", "client", "--inputs", self.game, expected=1)
        self.assertFalse(self.out.exists())


if __name__ == "__main__":
    unittest.main()
