"""The register hook (speak.py): python3 tools/conlang/tests/test_register.py

A spec with no culture says and reads exactly what the plain networks do, with or without a speaker and listener.
Tazhri (authored culture): a beggar to a king, a king to a carter and equals each get their own level; the line
changes with the level, and reads back to the same English with that level named (a level that marks nothing says
the plain line, which reads with no level)."""
from __future__ import annotations

import os
import sys
from pathlib import Path

os.environ.setdefault("CONLANG_QUIET", "1")
HERE = Path(__file__).resolve().parent.parent
sys.path[:0] = [str(HERE), str(HERE / "back")]
import speak  # noqa: E402
from conlang import load  # noqa: E402
from reverse import compile_reverse, english  # noqa: E402
from translator import compile_spec, translate  # noqa: E402

LINES = ["You saw the hall.", "The king built the hall."]


def no_culture() -> None:
    s = load(str(HERE / "examples/osv-test.txt"))
    assert not s.extra.get("culture")
    fwd, rev = compile_spec(s), compile_reverse(s)
    for en in LINES:
        plain = translate(*fwd, en)
        assert speak.say(s, en) == (plain, ""), en
        assert speak.say(s, en, "king", "beggar") == (plain, ""), en  # no culture: the pair changes nothing
        assert speak.read(s, plain) == (english(*rev, plain), ""), en


def tazhri() -> None:
    s = load(str(HERE / "examples/tazhri.txt"))
    assert s.extra.get("culture")
    en = LINES[0]
    plain = speak.say(s, en)[0]
    lines = {}
    for sp, li in (("beggar", "king"), ("king", "carter"), ("builder", "builder")):
        line, level = speak.say(s, en, sp, li)
        assert level, (sp, li)
        back, read_level = speak.read(s, line)
        # a level that marks nothing (equals' "plain") says the plain line, so the reading can't name it
        assert back == en and (read_level == level or (not read_level and line == plain)), (sp, li, line, back)
        lines[level] = line
    assert len(set(lines.values())) == len(lines), lines  # each level says it its own way
    print("tazhri:", "; ".join(f"{k}: {v}" for k, v in lines.items()))


if __name__ == "__main__":
    no_culture()
    tazhri()
    print("register hook: ok")
