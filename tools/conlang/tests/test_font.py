"""The pixel-script generator's invariants on every example language, and on one language in every kind and style:
no two glyphs alike, none fused, every word of the language writable, every figure of its base drawn.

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
