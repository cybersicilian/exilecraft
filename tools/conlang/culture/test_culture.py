"""Culture lane checks (#2176): python3 tools/conlang/culture/test_culture.py

Tazhri (authored) and Varr (generated): every saying round-trips with its literal and meaning, a register changes the
line by speaker and listener and reads back to the same English with its level named, generation is the same every
run, and the parsed culture writes back to the same source."""
from __future__ import annotations

import os
import subprocess
import sys
from pathlib import Path

os.environ.setdefault("CONLANG_QUIET", "1")
HERE = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(HERE))
from culture import Tongue, lint, parse  # noqa: E402

EX = HERE / "examples"


def roundtrips(t: Tongue) -> None:
    c = t.culture
    assert c.sayings, f"{t.spec.name}: no sayings"
    for s in c.sayings:
        assert t.say(s.english[0] if s.english else s.literal)[0] == s.native, s
        r = t.read(s.native)
        assert (r["literal"], r["meaning"]) == (s.literal, s.meaning), (s, r)
    kinds = {s.kind for s in c.sayings}
    assert {"idiom", "aphorism"} <= kinds, kinds


def registers(t: Tongue, english: str, low: str, high: str) -> None:
    plain, _ = t.say(english)
    up, lv_up = t.say(english, low, high)
    down, lv_down = t.say(english, high, low)
    assert len({plain, up, down}) == 3, (plain, up, down)
    for line, lv in ((up, lv_up), (down, lv_down)):
        r = t.read(line)
        assert r["level"] == lv and r["english"] == english, (line, lv, r)


def main() -> int:
    taz, varr = Tongue.load(EX / "tazhri.txt"), Tongue.load(EX / "varr.txt")
    assert not [s for s in taz.culture.sayings if s.generated], "Tazhri is authored: generate = no"
    assert all(s.generated for s in varr.culture.sayings), "Varr is generated from its seeds"
    for t in (taz, varr):
        assert not lint(t.culture), lint(t.culture)
        roundtrips(t)
    registers(taz, "You saw the hall.", "carter", "king")
    registers(varr, "The king saw you.", "outcast", "ruler")
    assert taz.say("kill two birds with one stone")[0] != varr.say("kill two birds with one stone")[0]
    c = taz.authored
    assert parse(c.source).to_json() == c.to_json(), "the source reparses to the same culture"
    # generation is the same on every run (and so every machine): a fresh interpreter, another hash seed
    code = ("import sys; sys.path.insert(0, %r); from culture import Tongue; "
            "print(Tongue.load(%r).culture.to_json())" % (str(HERE), str(EX / "varr.txt")))
    runs = {subprocess.run([sys.executable, "-c", code], capture_output=True, text=True,
                           env={**os.environ, "PYTHONHASHSEED": str(h)}).stdout for h in (1, 2)}
    assert len(runs) == 1 and str(varr.culture.to_json()) + "\n" in runs, "generation differs between runs"
    print(f"culture: Tazhri {len(taz.culture.sayings)} sayings, Varr {len(varr.culture.sayings)}; all ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
