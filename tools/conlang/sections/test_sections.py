"""The .conlang v2 contract: python3 -m unittest tools/conlang/sections/test_sections.py (a minute or so).

Packs a small language, reopens it and saves it back (source sections the same bytes, derived ones rebuilt to the
same hash), carries an unknown section through, refuses a bundle missing a required one, reads a section added as
its own module (with its own [heads] and # keys in a list) without touching bundle.py, and opens a v1 bundle."""
from __future__ import annotations

import hashlib
import io
import json
import sys
import tempfile
import types
import unittest
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(HERE))
import bundle  # noqa: E402
import sections  # noqa: E402
from spec import Spec  # noqa: E402

LIST = """# name: Testish
# order: SVOX
# plural: -en
# past: ta+
[nouns]
king = rhun
hall = dovar
[verbs]
build = mak
[examples]
The king built the hall. => Rhun ta mak dovar.
"""


def _toy_module() -> types.ModuleType:
    """A section written as its own module: [proverbs] blocks and # proverb.* keys in a list."""
    m = types.ModuleType("toy_proverbs")
    m.KIND, m.VERSION, m.HEADS, m.KEYS = "proverbs", 1, ("proverbs",), ("proverb",)

    def parse(text: str) -> dict:
        lines = [x.strip() for x in text.splitlines() if x.strip() and not x.strip().startswith("[")]
        return {"lines": [x for x in lines if not x.startswith("#")],
                "keys": dict(x[1:].split(":", 1) for x in lines if x.startswith("#"))}

    m.parse = parse
    m.pack = lambda lang: {"proverbs.json": json.dumps(lang.spec.extra["proverbs"]).encode()} \
        if lang.spec.extra.get("proverbs") else {}
    m.load = lambda files: json.loads(files["proverbs.json"])
    m.check = lambda obj: [] if obj.get("lines") else ["no proverbs"]
    return m


class Contract(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = Path(tempfile.mkdtemp())
        sections.register(_toy_module())
        cls.spec = Spec.from_list(LIST + "[proverbs]\nThe hall outlives the king.\n# proverb.style: terse\n",
                                  "testish")
        cls.out = cls.tmp / "testish.conlang"
        cls.manifest = bundle.pack(cls.spec, cls.out)

    def test_hook_hands_claimed_lines_to_the_section(self):
        self.assertEqual(self.spec.extra["proverbs"]["lines"], ["The hall outlives the king."])
        self.assertEqual(self.spec.extra["proverbs"]["keys"], {" proverb.style": " terse"})
        self.assertNotIn("proverb", self.spec.grammar)

    def test_manifest_v2(self):
        m = self.manifest
        self.assertEqual((m["format"], m["version"], m["id"]), ("conlang", 2, "testish"))
        for k in ("lexicon", "grammar", "corpus", "translator", "proverbs"):
            self.assertIn(k, m["sections"])
        self.assertTrue(m["sections"]["translator"]["derived"])
        self.assertEqual(m["sections"]["translator"]["requires"], ["lexicon", "grammar"])
        self.assertEqual(m["scores"]["translator"]["forward_exact"], 1)

    def test_reopen_and_save_back_identical(self):
        b = bundle.Bundle.open(self.out)
        self.assertEqual(b.spec.to_json(), self.spec.to_json())
        self.assertEqual(b.part("proverbs"), self.spec.extra["proverbs"])
        again = self.tmp / "again.conlang"
        bundle.save(b.lang, again)
        z1, z2 = zipfile.ZipFile(self.out), zipfile.ZipFile(again)
        self.assertEqual(z1.namelist(), z2.namelist())
        for n in z1.namelist():
            if n not in ("manifest.json", "README.md"):
                self.assertEqual(z1.read(n), z2.read(n), n)
        self.assertEqual(b.problems(), [])

    def test_translate_from_stored_weights(self):
        from translator import translate
        model, V = bundle.Bundle.open(self.out).forward()
        self.assertEqual(translate(model, V, "The king built the hall."), "Rhun ta mak dovar.")

    def _rewrite(self, name: str, edit) -> Path:
        src = zipfile.ZipFile(self.out)
        m = json.loads(src.read("manifest.json"))
        files = {n: src.read(n) for n in src.namelist() if n != "manifest.json"}
        edit(m, files)
        p = self.tmp / name
        with zipfile.ZipFile(p, "w") as z:
            z.writestr("manifest.json", json.dumps(m))
            for n, b in files.items():
                z.writestr(n, b)
        return p

    def test_unknown_section_carried(self):
        def add(m, files):
            files["mystery/a.bin"] = b"\x00\x01"
            m["sections"]["mystery"] = {"version": 7, "files": {"a.bin": hashlib.sha256(b"\x00\x01").hexdigest()},
                                        "requires": [], "derived": False}
        b = bundle.Bundle.open(self._rewrite("mystery.conlang", add))
        self.assertIn("mystery", b.lang.carried)
        out = self.tmp / "mystery2.conlang"
        bundle.save(b.lang, out, check=False)
        z = zipfile.ZipFile(out)
        self.assertEqual(z.read("mystery/a.bin"), b"\x00\x01")
        self.assertEqual(json.loads(z.read("manifest.json"))["sections"]["mystery"]["version"], 7)

    def test_hash_mismatch_and_missing_requirement_refused(self):
        def tamper(m, files):
            files["lexicon/words.json"] = b"{}\n"
        with self.assertRaisesRegex(ValueError, "sha256"):
            bundle.Bundle.open(self._rewrite("tampered.conlang", tamper))

        def drop(m, files):
            del m["sections"]["grammar"]
            del files["grammar/switches.json"]
        with self.assertRaisesRegex(ValueError, "needs"):
            bundle.Bundle.open(self._rewrite("nogrammar.conlang", drop))

    def test_v1_bundle_opens(self):
        sp = self.spec.to_json()
        man = {"format": "conlang", "version": 1, "name": "Testish", "created": "then", "compiler": {"commit": "x"},
               "translators": {}, "checks": None, "provenance": {"base": {"name": "Old"}}}
        p = self.tmp / "v1.conlang"
        with zipfile.ZipFile(p, "w") as z:
            z.writestr("manifest.json", json.dumps(man))
            z.writestr("spec.json", json.dumps(sp))
            z.writestr("provenance.json", json.dumps(man["provenance"]))
            z.writestr("font/script.json", "{}")
        b = bundle.Bundle.open(p)
        self.assertEqual(b.spec.lexicon, self.spec.lexicon)
        self.assertEqual(b.part("dialect"), {"base": {"name": "Old"}})
        self.assertTrue("script" in b.lang.carried or b.part("script") is not None)


    def test_running_does_not_change_the_source(self):
        b = bundle.Bundle.open(self.out)
        before = dict(b.spec.coined)
        self.assertEqual(b.verify(), b.verify())
        self.assertEqual(b.spec.coined, before)


class Lists(unittest.TestCase):
    def test_to_list_reads_back_the_same(self):
        for p in sorted((HERE / "examples").glob("*.txt")):
            s = bundle.load_spec(str(p))
            s.extra.pop("dialect", None)
            self.assertEqual(Spec.from_list(s.to_list(), "x").to_json(), s.to_json(), p.name)

    def test_edit_keeps_comments_and_places_words(self):
        import edit
        text = "# name: T\n# order: SVOX  (a note)\n[nouns]\nking = rhun  \n\n[examples]\nA => b\n"
        out = edit.edit_text(text, edit.parse_changes(["hall = dovar", "# order: SOVX", "build = mak (verb)",
                                                         "The king. => Rhun."], ["king"]))
        self.assertEqual(out, "# name: T\n# order: SOVX\n[nouns]\nhall = dovar\n\n[verbs]\nbuild = mak (verb)\n"
                              "[examples]\nA => b\nThe king. => Rhun.\n")
        s = edit.edit_spec(Spec.from_list(LIST, "t"), edit.parse_changes(["oak = dru (noun)", "# order: SOVX"], ["hall"]))
        self.assertEqual((s.lex("nouns").get("oak"), s.g["order"], "hall" in s.lex("nouns")), ("dru", "SOVX", False))


if __name__ == "__main__":
    unittest.main()
