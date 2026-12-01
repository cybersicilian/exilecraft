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

    def test_chat_to_a_player_counts_but_an_override_does_not(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.write(root, "Herald", "class Herald { void f() {\n  p.sendSystemMessage(line);\n} }")
            self.write(root, "Mock", "class Mock {\n  public void sendSystemMessage(Component message) {}\n}")
            self.assertEqual([(h[0], h[1]) for h in audit(root, {})[0]], [(JAVA.format("Herald"), 2)])

    def test_calls_through_a_wrapper_count_even_when_the_wrapper_is_allowed(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.write(root, "Bench", "class Bench {\n  public static void say(Player p, Component c) {\n"
                                      "    p.displayClientMessage(c, true);\n  }\n"
                                      "  private void hush(Player p) { p.displayClientMessage(c, true); }\n}")
            self.write(root, "Lathe", "class Lathe extends Bench {\n  @Override\n  void use(Player p) {\n"
                                      "    say(p, c);\n    other.say(p, c);\n  }\n}")
            self.write(root, "Kiln", "class Kiln {\n  void fire(Player p) {\n    Bench.say(p, c);\n  }\n"
                                     "  static void hush(Player p) {}\n}")
            self.write(root, "Shop", "class Shop {\n  void sell(Player p) {\n    Kiln.fire(p);\n    Kiln.hush(p);\n  }\n}")
            bad, stale = audit(root, {JAVA.format("Bench"): "a wrapper under review"})
            self.assertEqual([(h[0], h[1]) for h in bad],
                             [(JAVA.format("Kiln"), 3), (JAVA.format("Lathe"), 4), (JAVA.format("Shop"), 3)])
            self.assertEqual(stale, [])

    def test_tests_and_gametests_are_not_read(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.write(root, "Bench", "class Bench {\n  public static void say(Player p) {\n    p.displayClientMessage(c, true);\n  }\n}")
            self.write(root, "BenchGameTest", "class BenchGameTest {\n  void t(Player p) {\n    Bench.say(p);\n"
                                              "    p.sendSystemMessage(c);\n  }\n}")
            unit = root / "mods/exile-x/src/test/java/a/BenchTest.java"
            unit.parent.mkdir(parents=True)
            unit.write_text("class BenchTest {\n  void t(Player p) {\n    Bench.say(p);\n  }\n}")
            self.assertEqual([(h[0], h[1]) for h in audit(root, {})[0]], [(JAVA.format("Bench"), 3)])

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
