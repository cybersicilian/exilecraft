"""Exercise the same source and site checks as the pack audit, without an installed game."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import one_resonance
import power_audit
import power_words

CORE = "mods/exile-core/src/main/resources/assets/exile_core"


class PowerCheckTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.write("pack/pack.toml", '[versions]\nminecraft = "1.21.1"\n')
        self.write(f"{CORE}/look_at.json", {"lines": []})

    def write(self, name, data):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(data if isinstance(data, str) else json.dumps(data), encoding="utf-8")
        return path

    def issues(self):
        return list(power_words.owned_issues(self.root))

    def copy_tools(self, *extra):
        repo = Path(__file__).resolve().parents[2]
        for pattern in ("tools/lang/*.py", "tools/lang/power_words_hand.json", "tools/progression/repo_paths.py",
                        "tools/pack-audit/check.py", "tools/pack-audit/action_bar.py", *extra):
            for source in repo.glob(pattern):
                target = self.root / source.relative_to(repo)
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(source, target)
        self.write("HANDOFF.md", "Fixture")

    def command(self, script, *args):
        return subprocess.run([sys.executable, "-B", script, *args], cwd=self.root, capture_output=True, text=True,
                              env={**os.environ, "PACK_RUN": str(self.root / "pack-run")})

    def test_default_pack_command_fails_on_a_new_label(self):
        self.copy_tools()
        self.write("pack/mods/example.pw.toml", "")
        family = {"required": ["part"], "variants": {"x": {"members": {"part": {"item": "x:part"}}}}}
        self.write("families.json", {"version": 1, "families": {"fixture": family}})

        def run(*options):
            return self.command("tools/pack-audit/check.py", "--families", "families.json", *options)

        path = f"{CORE}/lang/en_us.json"
        self.write(path, {"control.redstone": "Redstone Control"})
        result = run()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(f"{path}: control.redstone: Redstone Control", result.stdout)
        self.assertEqual(run("--redundancy").returncode, 0)
        self.write(path, {"control.redstone": "Signal Control"})
        result = run()
        self.assertEqual(result.returncode, 0, result.stderr + result.stdout)

    def test_only_verified_pins_and_both_translation_packs(self):
        self.copy_tools("tools/progression/manufacturing/providers.py", "tools/progression/world.py",
                        "tools/progression/build.py", "tools/progression/recipe_rules.py",
                        "tools/progression/ingredient_rewrite.py")
        self.write("pack-run/client/mods/unlisted.jar", "obsolete file")
        jar = self.root / "fixture.jar"

        def pin(label):
            with zipfile.ZipFile(jar, "w") as archive:
                for ns in one_resonance.RULES:
                    archive.writestr(f"assets/{ns}/lang/en_us.json", json.dumps({"panel": label}))
            digest = hashlib.sha256(jar.read_bytes()).hexdigest()
            self.write("pack/mods/fixture.pw.toml", 'filename = "fixture.jar"\n[download]\n'
                       f'hash-format = "sha256"\nhash = "{digest}"\n')

        def check():
            return self.command("tools/lang/power_words.py", "--check-pack", "--mods", ".")

        pin("Threshold Switch")
        for script in ("one_resonance", "power_words"):
            result = self.command(f"tools/lang/{script}.py", jar.name)
            self.assertEqual(result.returncode, 0, result.stderr)
        result = check()
        self.assertEqual(result.returncode, 0, result.stderr + result.stdout)
        self.assertIn("0 left", result.stdout)
        pin("Comparator")
        result = check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("panel: Comparator", result.stdout)
        jar.write_bytes(b"changed")
        self.assertIn("absent or changed pinned files", check().stderr)

    def test_new_and_shadowed_translations(self):
        key = "block.create.redstone_link"
        path = "mods/a/src/main/resources/assets/create/lang/en_us.json"
        self.write(path, {key: "Redstone Link"})
        self.write("mods/b/common/src/main/resources/assets/create/lang/en_us.json", {key: "Signal Link"})
        self.write("mods/c/src/generated-1.20.1/resources/assets/create/lang/en_us.json", {key: "Redstone Link"})
        self.write("mods/c/src/generated-1.21.1/resources/assets/create/lang/en_us.json", {key: "Signal Link"})
        self.assertEqual(self.issues(), [f"{path}: {key}: Redstone Link"])
        self.write(path, {key: "Signal Link"})
        self.assertEqual(self.issues(), [])

    def test_built_in_pack_without_base_assets(self):
        layer = "mods/new/src/main/resources/resourcepacks/new/assets/new"
        self.write(f"{layer}/lang/en_us.json", {"control.redstone": "Redstone Control"})
        self.write(f"{layer}/manual/en_us/item.json", {"title": "Redstone Lamp", "recipe": "minecraft:redstone"})
        self.write(f"{layer}/manual/fr_fr/item.json", {"title": "Redstone"})
        self.write(f"{layer}/ae2guide/relay.md", "Use a [Signal Link](redstone.md) and a comparator.")
        issues = self.issues()
        self.assertEqual(len(issues), 3, issues)
        for phrase in ("Redstone Control", "Redstone Lamp", "a comparator"):
            self.assertTrue(any(phrase in line for line in issues))
        with patch.object(power_words, "ROOT", str(self.root)):
            self.assertEqual(power_words.owned_langs(), {})

    def test_translated_manual_with_english_fallback(self):
        page = "assets/example/books/pt_br/page.txt"
        text = "Bloco de redstone\nRequires a redstone signal.\n"
        self.assertEqual(list(power_words.book_issues(page, text)), [f"{page}: Requires a redstone signal."])

    def test_book_line_breaks_and_mod_specific_fields(self):
        text = json.dumps({"text": "Turn left.\nRedstone Lamp", "anchor": "redstone",
                           "hint": "Emit a redstone signal."})
        issues = list(power_words.book_issues("assets/example/book/en_us/entry.json", text))
        self.assertEqual(len(issues), 2, issues)
        self.assertIn("Redstone Lamp", issues[0])
        self.assertIn("Emit a redstone signal.", issues[1])

    def test_java_labels_and_fallbacks(self):
        folder = "mods/exile-test/src/main/java/"
        self.write(folder + "TestGameTest.java", 'Component.literal("Redstone");')
        self.write(folder + "Screen.java", '''
            // Component.literal("Redstone")
            /* Component.literal("Redstone") */
            Component.translatable("control.redstone");
            Component.literal("minecraft:redstone");
            Component.literal("Red§4stone Lamp");
            Component.translatableWithFallback("control.redstone",
                "Redstone Mode");
            graphics.drawString(font, "Place a repeater", 0, 0, 0);
        ''')
        issues = self.issues()
        self.assertEqual(len(issues), 3, issues)
        for phrase in ("Red§4stone Lamp", "Redstone Mode", "Place a repeater"):
            self.assertTrue(any(phrase in line for line in issues))

    def test_active_ledger_and_retired_icon(self):
        self.write("docs/progression/ledger/switches.csv",
                   "item,name,act,change,gate\n"
                   "minecraft:comparator,Comparator,-,cut,Redstone\n"
                   "old:hidden,Redstone,1,hide,\nold:alias,Redstone,2,merge,\n"
                   "create:redstone_link,Signal Link,2,keep,Place a repeater\n")
        self.write(f"{CORE}/look_at.json", {"lines": [
            {"line": "toggle", "icon": "item:minecraft:comparator"},
            {"line": "link", "icon": "item:create:redstone_link"}]})
        issues = self.issues()
        self.assertEqual(len(issues), 2, issues)
        self.assertIn("create:redstone_link gate: Place a repeater", issues[0])
        self.assertIn("toggle displays retired item:minecraft:comparator", issues[1])

    def test_vanilla_observers_and_specialized_sensors(self):
        self.write("docs/progression/ledger/vanilla.csv",
                   "item,name,act,change,gate\nminecraft:observer,Observer,-,cut,\n"
                   "create:content_observer,Smart Observer,2,keep,Fit a Smart Observer\n")
        self.write(f"{CORE}/look_at.json", {"lines": [
            {"line": "old", "icon": "item:minecraft:observer"},
            {"line": "sensor", "icon": "item:create:content_observer"}]})
        issues = self.issues()
        self.assertEqual(len(issues), 1)
        self.assertIn("old displays retired item:minecraft:observer", issues[0])
        for text in ("Observer", "Place an **Observer**", "Point the observer at a block", "Vanilla observers",
                     "An ordinary horizontal Observer also works.", "Add an observer and core in line."):
            self.assertTrue(power_audit.stale(text), text)
        for text in ("minecraft:observer", "Install a Smart Observer", "Train Observer", "An observer in the crowd"):
            self.assertFalse(power_audit.stale(text), text)

    def test_nested_guides_and_controls(self):
        self.write(f"{CORE}/exile_instruments/assemblies/panel.json",
                   {"controls": ["redstone", {"ref": "redstone", "label": "Redstone Mode"}],
                    "displays": {"station": ["redstone"]}})
        self.write("tools/wiki/player/machines/timers.md", "[Signal](redstone.md) and Harrier’s Repeater")
        self.write("tools/advancements/tabs/new/workshop.json", {"title": "Lay dust as wire"})
        self.write("tools/wiki/player/machines/relay.md", "Place a Redstone Link")
        issues = self.issues()
        self.assertEqual(len(issues), 3, issues)
        for phrase in ("Redstone Mode", "Lay dust as wire", "Place a Redstone Link"):
            self.assertTrue(any(phrase in line for line in issues))

    def test_stale_generated_map_entry(self):
        self.write("docs/progression/map/ledger.json", [
            ["switch", "minecraft:comparator", "Comparator", "item", None, "Redstone", "cut"],
            ["switch", "create:redstone_link", "Redstone Link", "item", 0, "Signal Wire", "keep"]])
        self.assertEqual(self.issues(), ["docs/progression/map/ledger.json: create:redstone_link name: Redstone Link"])

    def test_site_reports_labels_and_topics_but_not_lookup_ids(self):
        path = self.write("guide/search.json", [
            ["Signal Lamp", "redstone-lamp", "Device", "redstone.png", "minecraft:redstone_lamp"],
            ["Redstone Link", "link", "Device", "", "create:redstone_link"],
            ["Signals", "signals", "Guide", "", "", "Using comparators"]])
        self.assertEqual(list(power_audit.check(path, self.root)),
                         ["guide/search.json: Redstone Link", "guide/search.json: Using comparators"])
        html = self.write("guide/controls.html",
                          '<a href="redstone.html">Signal Link</a><p title="Comparator">Red<b>stone</b></p>')
        self.assertEqual(list(power_audit.check(html, self.root)),
                         ["guide/controls.html: Comparator", "guide/controls.html: Redstone"])


if __name__ == "__main__":
    unittest.main()
