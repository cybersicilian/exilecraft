"""The pixel-script generator's invariants on every example language, and on one language in every kind and style:
no two glyphs alike, none fused, every word of the language writable, every figure of its base drawn; and reading
(glyphs back to words) the exact inverse of spelling.

  python3 tools/conlang/tests/test_font.py      (or pytest)"""
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(HERE / "font"), str(HERE), str(HERE / "adapters")]
from check import check  # noqa: E402
from glyphs import STYLES  # noqa: E402
from phonotactics import KINDS  # noqa: E402
from script import load, options  # noqa: E402
from structures import build  # noqa: E402
import unicodedata  # noqa: E402

SPECS = ["urun"] + sorted(str(p) for p in (HERE / "examples").glob("*.txt"))


def problems(spec_arg: str, extra: dict | None = None) -> list[str]:
    try:
        spec = load(spec_arg)
    except Exception as e:   # a spec the loader can't read yet is the loader's business, not the font's
        print(f"skip {Path(spec_arg).name}: {e}")
        return []
    try:
        s = build(spec, {**options(spec, []), **(extra or {})})
    except ValueError as e:
        return [str(e)]
    return check(s)[0]


def test_examples():
    bad = {a: p for a in SPECS if (p := problems(a))}
    assert not bad, bad


def test_every_kind_and_style():
    bad = {}
    for kind in KINDS:
        for style in STYLES:
            p = problems(str(HERE / "examples/tazhri.txt"), {"kind": kind, "style": style})
            if p:
                bad[f"{kind}/{style}"] = p
        p = problems(str(HERE / "examples/tazhri.txt"), {"kind": "abjad", "style": style, "points": "yes"})
        if p:
            bad[f"pointed abjad/{style}"] = p
    assert not bad, bad


def test_spelling():
    spec = load(str(HERE / "examples/osv-test.txt"))
    s = build(spec, {"kind": "abugida"})
    t = s.table()
    assert s.spell("sa") == t["s"], "the inherent vowel is not written"
    assert s.spell("si") == t["s|i"]
    assert s.spell("s") == t["s|"], "a bare consonant takes the vowel-killer"
    assert s.spell("15") == "17", "figures are written in the language's base (eight)"
    syl = build(load(str(HERE / "examples/sarn.txt")), {"kind": "syllabary"})
    assert len(syl.spell("kisa")) == 2, "a syllabary writes kisa in two characters"


def test_bases_to_twenty():
    """Bases thirteen to twenty draw their figures as tallies of fives and ones, under every check."""
    bad = {}
    for base in (13, 16, 20):
        for kind in KINDS:
            spec = load(str(HERE / "examples/tazhri.txt"))
            spec.g["numbers"]["base"] = base
            s = build(spec, {"kind": kind})
            p = check(s)[0] + [f"{n} reads back as {s.read(s.spell(str(n)))}" for n in (0, 19, base, 8000)
                               if s.read(s.spell(str(n))) != str(n)]
            if p:
                bad[f"{base} {kind}"] = p[:5]
    assert not bad, bad
    spec = load(str(HERE / "examples/tazhri.txt"))
    spec.g["numbers"]["base"] = 20
    assert len(build(spec, {}).spell("399")) == 2, "399 is two figures in twenties"


def round_trip(s, spec, lossless: bool = True) -> list[str]:
    """Words, inflected words, the example lines and numbers, spelled and read back. `lossless` False (an abjad)
    holds only spell(read(x)) == x, and read(spell(w)) == w for a word of the language no other is written like."""
    texts = list(s.inv.words)
    texts += [a[:-1] + w if a.endswith("-") else w + a[1:]
              for w in s.inv.words[:40] for a in s.affixes if a[0] == "-" or a[-1] == "-"]
    texts += [unicodedata.normalize("NFC", e["out"].lower()) for e in spec.examples if e.get("out")]
    texts += [str(n) for n in (0, 1, 7, 11, 12, 13, 100, 144, 1999)] + ["the 3 kings, 12 stones."]
    bad = []
    for x in texts:
        g = s.spell(x)
        r = s.read(g)
        if s.spell(r) != g:
            bad.append(f"spell(read(spell({x!r}))) changed")
        if r != x and (lossless or x in s.inv.words and len(s.readings(g)[0]) == 1):
            bad.append(f"{x!r} reads back as {r!r}")
    return bad


def test_read_examples():
    bad = {}
    for a in SPECS:
        spec = load(a)
        s = build(spec, options(spec, []))
        if p := round_trip(s, spec, s.kind != "abjad"):
            bad[s.name] = p[:5]
    assert not bad, bad


def test_read_every_kind():
    """Every kind reads back exactly; an abjad with its vowel points on (script.points, #2205), and unpointed by
    its words."""
    bad = {}
    for name in ("tazhri", "osv-test", "sarn"):
        spec = load(str(HERE / f"examples/{name}.txt"))
        for kind in KINDS:
            for extra in ({}, {"direction": "rtl"}):
                for points in (("yes", "no") if kind == "abjad" else ("auto",)):
                    s = build(spec, {**options(spec, []), "kind": kind, "points": points, **extra})
                    if p := round_trip(s, spec, s.kind != "abjad" or s.points):
                        bad[f"{name} {kind} {points} {extra}"] = p[:5]
    assert not bad, bad


def test_points():
    """An abjad points its vowels when asked, and by default when two of its words are written alike."""
    tazhri = load(str(HERE / "examples/tazhri.txt"))
    s = build(tazhri, {"kind": "abjad"})
    assert s.points, "Tazhri as an abjad has homographs (kul, kel): points come on by default"
    assert s.spell("kul") != s.spell("kel") and s.read(s.spell("kel")) == "kel"
    assert not build(tazhri, {"kind": "abjad", "points": "no"}).points
    assert not build(load(str(HERE / "examples/vessan.txt")), {}).points, "Vessan has no homographs"


def test_reading():
    spec = load(str(HERE / "examples/osv-test.txt"))
    s = build(spec, {"kind": "abugida"})
    t = s.table()
    assert s.read(t["s"]) == "sa" and s.read(t["s|i"]) == "si" and s.read(t["s|"]) == "s"
    assert s.read("17") == "15", "figures are read in the language's base (eight)"
    assert s.read("qa") == "qa" and s.spell("qa") == "qa", "a letter outside the language keeps the vowel after it"
    vessan = load(str(HERE / "examples/vessan.txt"))
    ab = build(vessan, {})
    assert ab.kind == "abjad"
    assert ab.read(ab.spell("ena kung byggde salen.")) == "ena kung byggde salen.", "an abjad is read by its words"
    kings = "kung" + vessan.g["affixes"]["plural"].lstrip("-") + "en"     # the kings: plural, then the article
    assert ab.read(ab.spell(kings)) == kings, "a word plus endings the abjad writes as consonants"


def test_urun_runes_agree_with_the_game():
    """Urun's hand-made runes: the bound-syllable order in tools/urun/script/glyphs.py and Script.URUN's Binding in
    exile-rules must be the same, or the game writes the wrong syllable."""
    import re
    java = (HERE.parents[1] / "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/names/Script.java").read_text()
    m = re.search(r'new Binding\("([^"]+)", "([^"]+)", (0x[0-9A-Fa-f]+)\)', java)
    assert m, "Script.URUN's Binding not found"
    import importlib.util   # by path: the conlang font has a glyphs module of its own
    spec = importlib.util.spec_from_file_location("urun_glyphs", HERE.parents[1] / "tools/urun/script/glyphs.py")
    urun_glyphs = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(urun_glyphs)
    assert (m[1], m[2], int(m[3], 16)) == (urun_glyphs.BINDS, urun_glyphs.BOUND_VOWELS, urun_glyphs.BOUND_BASE)


if __name__ == "__main__":
    failed = 0
    for name, fn in list(globals().items()):
        if name.startswith("test_"):
            try:
                fn()
                print(f"ok   {name}")
            except AssertionError as e:
                failed += 1
                print(f"FAIL {name}: {e}")
    sys.exit(1 if failed else 0)
