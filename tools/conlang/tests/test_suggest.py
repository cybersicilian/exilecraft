"""Structure suggestions (#2198): python3 tools/conlang/tests/test_suggest.py

The decision list (suggest.py) tags a mock typed in plain words from the English line alone, no compiling: "did
not rule" is a verb, past and negated, even though Kesh lacks "rule"; "did", "not" and unsaid articles drop; a tag
the language has no ending for is named. The ranking puts the switch a mock points at first."""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(HERE), str(HERE / "adapters")]
from conlang import load  # noqa: E402
import structure  # noqa: E402
import suggest  # noqa: E402


def main() -> int:
    kesh, hesk = load(str(HERE / "examples/kesh.txt")), load(str(HERE / "examples/hesk.txt"))
    cases = [
        (kesh, "The king did not rule well.", "king <rule> <well>.", "Rule well did not the king",
         "rule-NEG PAST well king", []),
        (hesk, "The king did not rule well.", "king <rule> <well>.", "Rule well did not the king",
         "rule-PAST well king", ["NEG"]),
        (hesk, "The kings did not see the river.", "king-PL river-ACC see-PAST-3PL.", "river the kings see did not",
         "river-ACC king-PL see-PAST-3PL", ["NEG"]),
        (kesh, "The king did not rule well.", "king <rule> <well>.", "", "king rule-NEG PAST well", []),
    ]
    bad = 0
    for s, en, gloss, mock, want, unmarked in cases:
        got = suggest.suggest(s, en, gloss, mock)
        ok = got["mock"] == want and got["unmarked"] == unmarked
        bad += not ok
        print(f"{'ok ' if ok else 'BAD'} {s.name}: {mock or '(gloss)'} -> {got['mock']} {got['unmarked'] or ''}")
    mocks = [structure.Mock(x["en"], x["mock"]) for x in kesh.structure]
    first = suggest.rank(kesh, mocks[:1], [([label], patch) for label, patch in structure.moves(kesh, mocks[:1])])
    order = first[0][1].get("order", "")
    ok = order.index("S") < order.index("O") < order.index("V")
    bad += not ok
    print(f"{'ok ' if ok else 'BAD'} rank: '{mocks[0].mock}' tries {first[0][0][0]} first")
    print(f"{len(cases) + 1 - bad}/{len(cases) + 1} suggestions")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
