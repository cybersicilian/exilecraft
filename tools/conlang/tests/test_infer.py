"""Seed inference (tools/conlang/infer/): the rule that every switch is stated or inferred, the premise the search's
speed rests on, and recovery of the example languages' grammar from their word lists and [examples] alone.

  python3 tools/conlang/tests/test_infer.py            the rule, the premise, and Ostrak recovered (about a minute)
  python3 tools/conlang/tests/test_infer.py --full     every example language recovered (many minutes)

Recovery: a language's `# key:` grammar lines are struck out (its name and number lines stay: they are words),
the seed is inferred again, and its own [examples] must come out exactly as written. Switches the examples can't
tell apart may differ from the original lines (two noun-phrase orders that say every example the same); that is
fine, the examples are the judge."""
from __future__ import annotations

import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parents[1]
for _p in (HERE, HERE / "back", HERE / "adapters"):
    sys.path.insert(0, str(_p))
import os  # noqa: E402

os.environ.setdefault("CONLANG_QUIET", "1")
from infer import infer  # noqa: E402
from infer.routes import ending_keys, uncovered  # noqa: E402
from infer.switches import get, is_ending, stated, with_switches  # noqa: E402
from spec import Spec  # noqa: E402
from translator import compile_spec, weights_hash  # noqa: E402

EXAMPLES = HERE / "examples"
WORDS = {"name", "base", "digits", "places", "zero", "join"}   # header lines that are vocabulary, kept when striking
QUICK = ["ostrak"]
FULL = ["ostrak", "tazhri", "vessan", "varr", "lirenna", "sarn", "osv-test"]


def strike(text: str) -> str:
    """The seed with its grammar lines struck out."""
    return "\n".join(r for r in text.splitlines() if not ((m := re.match(r"\s*#\s*([\w.]+)\s*:", r))
                                                          and m.group(1).lower() not in WORDS)) + "\n"


def rule() -> list[str]:
    return [f"no route infers {k}: add one in infer/routes.py" for k in uncovered()]


def premise(names: list[str]) -> list[str]:
    """The network never reads an ending's sound or form: change both everywhere, the weights stay the same."""
    bad = []
    for n in names:
        s = Spec.load(EXAMPLES / f"{n}.txt")
        vals = {k: "+zq" + get(s.g, k).strip("+-") for k in ending_keys(s) if is_ending(get(s.g, k))}
        if weights_hash(compile_spec(s)[0]) != weights_hash(compile_spec(with_switches(s, vals))[0]):
            bad.append(f"{n}: an ending's sound or form changed the network; infer/search.network_of must keep it")
    return bad


def recovery(names: list[str]) -> list[str]:
    bad = []
    for n in names:
        text = (EXAMPLES / f"{n}.txt").read_text(encoding="utf-8")
        inf = infer(strike(text), n)
        truth = stated(text)
        same = sum(get(inf.spec.g, k) == v for k, v in truth.items() if k not in WORDS)
        print(f"{n}: {inf.score} from the struck seed; {same}/{len(set(truth) - WORDS)} original lines found as "
              f"written ({inf.seconds:.0f}s, {inf.nets[0]} networks)")
        if inf.score.exact < len(inf.spec.examples):
            bad.append(f"{n}: {inf.score.exact}/{len(inf.spec.examples)} examples exact after inference")
    return bad


def main() -> int:
    full = "--full" in sys.argv
    bad = rule() + premise(FULL) + recovery(FULL if full else QUICK)
    print("\n".join(bad) or "ok")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
