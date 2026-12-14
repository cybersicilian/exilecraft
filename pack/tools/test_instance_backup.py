import datetime
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tarfile
import tempfile
import unittest

from instance_backup import install


class BackupTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.game = Path(temp.name) / "test instance"
        for name in ("mods", "config", "moonlight-global-datapacks", "saves"):
            (self.game / name).mkdir(parents=True)
            (self.game / name / "test").write_text("original")
        self.backups = self.game / "backups"
        self.backups.mkdir()

    def run_at(self, day, index, action=lambda stamp, fd: None):
        return install(self.game, action, lambda: datetime.datetime(2026, 12, day, 10, 30, 0, index))

    def test_policy(self):
        legacy = self.backups / "mods-config-2026-12-01-1055.tgz"
        legacy.touch()
        pinned = self.run_at(1, 0)
        Path(str(pinned) + ".keep").touch()
        changed = self.run_at(1, 1)
        changed.write_bytes(b"new")
        for day in range(2, 10):
            for i in range(3):
                newest = self.run_at(day, i)
        self.assertEqual(len(list(self.backups.glob("*.tgz"))), 14 + 3)
        self.assertTrue(all(p.is_file() for p in (legacy, changed, pinned, newest)))
        self.assertFalse(list(self.backups.glob("*-02-*.tgz")))
        with tarfile.open(newest) as archive:
            self.assertEqual({n.split("/")[0] for n in archive.getnames() if not n.startswith('._')},
                             {"mods", "config", "moonlight-global-datapacks"})

    def test_failures_and_lock(self):
        first = self.run_at(1, 1)
        self.run_at(1, 2)
        with self.assertRaises(FileExistsError):
            self.run_at(1, 1)
        with self.assertRaises(BlockingIOError):
            self.run_at(1, 3, lambda *_: self.run_at(1, 4))
        failed, = self.backups.glob("*000003.tgz")
        self.assertTrue(first.is_file())
        self.run_at(1, 5)
        self.assertTrue(failed.is_file())
        self.assertFalse(first.exists())
        (self.game / "config").rename(self.game / "missing")
        with self.assertRaises(subprocess.CalledProcessError):
            self.run_at(2, 0, lambda *_: self.fail("mutation before archive"))
        self.assertFalse(list(self.backups.glob("*.partial")))

    def test_installer(self):
        root = self.game.parent
        tools = root / "pack/tools"
        tools.mkdir(parents=True)
        for name in ("install-instance.sh", "instance_backup.py"):
            shutil.copy(Path(__file__).with_name(name), tools)
        (self.game / "packwiz-installer-bootstrap.jar").touch()
        (tools / "pack-artifacts.py").write_text("import sys\nassert sys.argv[1]=='stage'")
        for name, body in [("java", 'exit "${JAVA_RESULT:-0}"'), ("pgrep", "exit 1"),
                           ("git", "echo fake"), ("packwiz-lock.sh", "exit 0")]:
            script = tools / name
            script.write_text("#!/bin/sh\n" + body + "\n")
            script.chmod(0o755)
        cmd = ["bash", tools / "install-instance.sh", self.game]
        env = dict(PATH=os.pathsep.join([str(tools), str(Path(sys.executable).parent), "/usr/bin", "/bin"]),
                   SKIP_BUILD="1", HOME=str(root))
        for status in ("0", "0", "1", "0"):
            result = subprocess.run(cmd, env=dict(env, JAVA_RESULT=status), capture_output=True, timeout=45)
            self.assertEqual(result.returncode == 0, status == "0", result.stderr)
        self.assertEqual(len(list(self.backups.glob("*.tgz"))), 3)
        self.assertEqual(len(list(self.backups.glob("*.ok"))), 2)
        self.assertIn("fake", (self.game / "VERSION.txt").read_text())
        self.assertEqual((self.game / "saves/test").read_text(), "original")
