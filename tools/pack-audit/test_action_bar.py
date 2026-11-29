import io
import tempfile
import unittest
import zipfile
from pathlib import Path

from action_bar import audit, third_party

JAVA = "mods/exile-x/src/main/java/a/{}.java"


class ActionBarTests(unittest.TestCase):
    def write(self, root, name, body):
        path = root / JAVA.format(name)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(body)

    def test_call_fails_unless_allowed_and_comments_do_not_count(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / ".claude" / "worktrees" / "w"   # an agent worktree's path must not hide anything
            self.write(root, "Talks", 'class Talks { void f() {\n  p.displayClientMessage(c, true);\n} }')
            self.write(root, "Quiet", 'class Quiet {\n  // no displayClientMessage here\n  /** nor setOverlayMessage */\n}')
            bad, stale = audit(root, {})
            self.assertEqual([(h[0], h[1]) for h in bad], [(JAVA.format("Talks"), 2)])
            self.assertEqual(stale, [])
            bad, stale = audit(root, {JAVA.format("T*"): "reason"})
            self.assertEqual((bad, stale), ([], []))

    def test_stale_allow_entry_fails(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.write(root, "Quiet", "class Quiet {}")
            self.assertEqual(audit(root, {"mods/gone/*.java": "reason"}), ([], ["mods/gone/*.java"]))

    def test_title_packets_count(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.write(root, "Title", "class Title { Object t = new ClientboundSetTitleTextPacket(c); }")
            self.assertEqual(len(audit(root, {})[0]), 1)

    def test_third_party_scan_finds_senders_by_packwiz_ids(self):
        with tempfile.TemporaryDirectory() as tmp:
            root, cache = Path(tmp) / "repo", Path(tmp) / "cache"
            (root / "pack/mods").mkdir(parents=True)
            (root / "pack/mods/loud.pw.toml").write_text('[update.modrinth]\nmod-id = "AbC"\nversion = "v1"\n')
            (root / "pack/mods/gone.pw.toml").write_text('[update.curseforge]\nfile-id = 7\nproject-id = 9\n')
            jar = cache / "maven.modrinth/AbC/v1/0123/AbC-v1.jar"
            jar.parent.mkdir(parents=True)
            inner = io.BytesIO()
            with zipfile.ZipFile(inner, "w") as z:
                z.writestr("lib/Says.class", b"..displayClientMessage..")
            with zipfile.ZipFile(jar, "w") as z:
                z.writestr("a/Quiet.class", b"nothing")
                z.writestr("META-INF/jarjar/lib.jar", inner.getvalue())
            self.assertEqual(third_party(root, cache), {"gone": None, "loud": ["lib.Says"]})


if __name__ == "__main__":
    unittest.main()
