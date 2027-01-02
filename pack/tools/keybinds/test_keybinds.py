"""Read-only key checks run against disposable pack and player fixtures."""
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

HERE = Path(__file__).resolve().parent
RULES = Path("mods/exile-core/src/main/resources/assets/exile_core/exile_keys")
OUT = Path("pack/config/defaultoptions/keybindings.txt")


class KeyChecks(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.script = self.root / "pack/tools/keybinds/keybinds.py"
        self.script.parent.mkdir(parents=True)
        for name in ("keybinds.py", "defaults.txt", "contexts.tsv", "disjoint.json"):
            shutil.copyfile(HERE / name, self.script.parent / name)
        root = HERE.parents[2]
        shutil.copytree(root / RULES, self.root / RULES)
        moves = RULES.parents[2] / "exile_core/key_moves.json"
        (self.root / moves).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(root / moves, self.root / moves)
        self.out = self.root / OUT
        self.out.parent.mkdir(parents=True)
        shutil.copyfile(root / OUT, self.out)
        self.report = self.root / "exile-keys.tsv"

    def test_single_stack_discard_by_default(self):
        binds = self.out.read_text().splitlines()
        self.assertIn("key_key.trashslot.delete:key.keyboard.delete:NONE", binds)
        self.assertIn("key_key.trashslot.delete_all:key.keyboard.unknown:NONE", binds)

    def verify(self, *args, error=None):
        def snapshot():
            return {p: p.read_bytes() for p in self.root.rglob("*") if p.is_file()}
        before = snapshot()
        run = subprocess.run([sys.executable, "-B", self.script, *args], text=True, capture_output=True)
        self.assertEqual(snapshot(), before)
        output = run.stdout + run.stderr
        self.assertEqual(run.returncode == 0, error is None, output)
        if error:
            self.assertIn(error, output)
        return output

    def test_reserved_only_migrates_plain_keys_once(self):
        options = self.root / "options.txt"
        owners = "key_key.exile_core.ledger:key.keyboard.j\nkey_key.exile_core.how_to:key.keyboard.h\n"
        other = "key_key.trashslot.delete_all:key.keyboard.delete:SHIFT\n"
        options.write_text(owners + other + "key_key.goety.witch.brewCircle:key.keyboard.j\n"
                           + "key_key.punchy_moves.emote.hello:key.keyboard.h\n")
        for _ in range(2):
            subprocess.run([sys.executable, "-B", self.script, "--apply", self.root, "--reserved-only"],
                           check=True, capture_output=True)
            self.assertEqual(options.read_text(), owners + other
                             + "key_key.goety.witch.brewCircle:key.keyboard.right.bracket:SHIFT\n"
                             + "key_key.punchy_moves.emote.hello:key.keyboard.9:ALT\n")

    def test_plan(self):
        self.verify("--check")
        self.out.write_text(self.out.read_text() + "key_extra:key.keyboard.w:NONE\n")
        self.verify("--check", error="Stale")
        self.verify("--chek", error="unrecognized arguments")
        self.verify("--check", "--report", self.report, error="not allowed")

    def test_live_uses_the_players_actual_keys(self):
        def entry(name, key, mod="NONE", context="IN_GAME"):
            return "\t".join([name, "example", key, mod, "key.keyboard.o", "NONE", context, "0", ""]) + "\n"
        current = entry("iris.keybind.shaderPackSelection", "key.keyboard.g")
        for modifier, context in (("CONTROL", "IN_GAME"), ("NONE", "GUI")):
            self.report.write_text(current + entry("new.action", "key.keyboard.g", modifier, context))
            self.assertIn("NEW new.action", self.verify("--check-live", self.report))
        self.report.write_text(current + entry("new.action", "key.keyboard.g"))
        self.verify("--check-live", self.report, error="CLASH")
        self.report.write_text(current * 2)
        self.verify("--check-live", self.report, error="Duplicate")
        self.report.write_text("# header\n")
        self.verify("--check-live", self.report, error="Empty")
        self.report.write_text("broken")
        self.verify("--check-live", self.report, error="nine-column")


if __name__ == "__main__":
    unittest.main()
