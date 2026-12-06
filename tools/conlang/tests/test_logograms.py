"""Logographic and partly pictographic scripts (font/logograms.py): pictures for words, compounds, rebus, phonetic
complements, determinatives, cartouches and acrophonic letters, all read back exactly.

  python3 tools/conlang/tests/test_logograms.py      (or pytest)"""
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(HERE / "font"), str(HERE), str(HERE / "adapters"), str(HERE / "embed")]
from check import check  # noqa: E402
from glyphs import STYLES, distance, fused  # noqa: E402
from logograms import compound, picture  # noqa: E402
from pictograms import BY_NAME, CATALOGUE  # noqa: E402
from script import load, options  # noqa: E402
from structures import build  # noqa: E402

TAZHRI = str(HERE / "examples/tazhri.txt")


def script(kind: str, **extra):
    spec = load(TAZHRI)
    return build(spec, {**options(spec, []), "kind": kind, **extra})


def unit(s, key):
    return next(u for u in s.units if u.key == key)


def test_catalogue_draws_clean():
    """Every pictogram, bare and as either half of any compound, in every style: unfused, and every two small
    pictures (determinatives) apart."""
    bad = []
    for st in STYLES:
        for p in CATALOGUE:
            if fused(picture(p.name, st), 1):
                bad.append(f"{st} {p.name} bare")
            bad += [f"{st} {p.name}+{q.name}" for q in CATALOGUE
                    if q is not p and fused(compound(p.name, q.name, st), 1)]
    assert not bad, bad


def test_pictures_and_compounds():
    s = script("logographic")
    assert unit(s, "=rhun").label.endswith(": crown"), "king is the bare crown"
    assert unit(s, "=dovar").label.endswith(": house"), "hall is the bare house"
    assert "child + person" in unit(s, "=kivan").label, "brother is child with person"
    assert "(sounds like mak)" in unit(s, "=ma").label, "we (ma) takes build (mak) for its sound: a rebus"
    assert s.spell("rhun") == unit(s, "=rhun").char
    assert not check(s)[0]


def test_endings_and_cartouche():
    s = script("logographic")
    t = s.table()
    assert s.spell("rhunen").startswith(t["=rhun"] + s.affixes["-en"]), "a plural is the logogram and its sign"
    keli = s.spell("keli")
    assert keli.startswith(t["=kel"]) and len(keli) == 2, "a one-letter ending is spelled after the logogram"
    odd = s.spell("zuzzo")
    assert odd[0] == s.logo.marks["open"] and odd[-1] == s.logo.marks["close"], "a word with no logogram stands in a cartouche"
    for w in ("rhunen", "keli", "zuzzo", "ta mak rhun ath dovar mor keli."):
        assert s.read(s.spell(w)) == w


def test_logosyllabic_determinatives():
    s = script("logosyllabic", logograms="2")
    dets = [u for u in s.units if u.group == "determinatives"]
    assert dets, "content words spelled by sound carry determinatives"
    w = "tirr"   # oak: not among the first two content words, so spelled, then the tree determinative
    out = s.spell(w)
    assert out.endswith(unit(s, "^tree").char)
    assert s.read(out) == w
    assert not check(s)[0]


def test_acrophonic_letters_are_pictures():
    s = script("alphabet", design="acrophonic")
    r = unit(s, "r")
    want = build(load(TAZHRI), {"kind": "alphabet"}).grid.draw(BY_NAME["crown"].strokes)
    assert distance(r.px, frozenset(want)) <= 2, "r (rhun, king) is drawn as the crown"
    assert not check(s)[0]


if __name__ == "__main__":
    fails = 0
    for name, fn in list(globals().items()):
        if name.startswith("test_"):
            try:
                fn()
                print(f"ok   {name}")
            except AssertionError as e:
                fails += 1
                print(f"FAIL {name}: {e}")
    sys.exit(1 if fails else 0)
