"""Exercise deterministic capture, exact-input export, and locally seeded cache."""
import hashlib
import json
import os
from pathlib import Path
import shutil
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
        log = self.game / "logs/latest.log"
        original = log.read_bytes()
        for failure in (b"Failed to generate palette", b"Failed to get the extraMask texture @ everycomp:example"):
            with self.subTest(failure=failure):
                log.write_bytes(original + b"[Every Compat/]: " + failure + b"\n")
                self.cli("capture", self.game, self.out, "--side", "client", "--inputs", self.game, expected=1)
                self.assertFalse(self.out.exists())

    def test_cold_receipt_keeps_release_bytes_after_config_expansion(self):
        releases = self.work / "release"
        config = "config/everycomp-client.toml"
        datapack = "moonlight-global-datapacks/example/pack.mcmeta"
        for root in (self.game, releases):
            self.write(root / config, b"example = true\n")
            self.write(root / datapack, b'{}')
        shutil.rmtree(self.game / CACHE)
        receipt = self.work / "cold.json"
        options = ("--side", "client", "--inputs", releases)
        self.cli("prepare", self.game, receipt, *options)
        self.write(self.game / config, b"example = true\nextra_default = true\n")
        self.write(self.game / ASSET, b'{"variants": {}}')
        fingerprint = self.game / CACHE / "hash.txt"
        self.write(fingerprint, b"0" * 64)
        log = self.game / "logs/latest.log"
        self.write(log, b"Generated runtime CLIENT_RESOURCES for pack everycomp:dynamic_resources\n")
        command = ("capture", self.game, self.out, *options, "--receipt", receipt)
        self.cli(*command)
        with ZipFile(self.out) as archive:
            manifest = json.loads(archive.read("exile-everycompat-snapshot.json"))
        self.assertEqual(hashlib.sha256(b"example = true\n").hexdigest(), manifest["inputs"][config])
        self.write(self.game / datapack, b'{"changed":true}')
        self.assertIn(datapack, self.cli(*command, expected=1).stderr)
        self.write(self.game / datapack, b'{}')
        self.write(releases / config, b"example = false\n")
        self.assertIn("receipt does not match", self.cli(*command, expected=1).stderr)
        self.write(releases / config, b"example = true\n")
        os.utime(fingerprint, (1, 1))
        self.assertIn("outside the capture run", self.cli(*command, expected=1).stderr)


if __name__ == "__main__":
    unittest.main()
