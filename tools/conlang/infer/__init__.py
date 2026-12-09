"""Seed inference: a language's grammar from its seed list, stated or inferred, never neither.

Ian, 2026-12-04: "All the specific linguistic features we're adding should ideally be inferred from the seed file
that provides the initial vocabulary, etc. - either it is explicitly codified, or it is inferred from what is put
there. Either way, it should kick off a WSP process to train a .conlang file."

So every switch in `spec.DEFAULT_GRAMMAR` has one of three sources, recorded per switch:

  stated     a `# key: value` line in the seed (never overridden)
  word list  implied by the seed's words: `of = @gen` names a case, `queen = reine (f)` a gender, `the = lo` the
             article, `one = un` ... the digits (infer/lexical.py)
  examples   found by searching values the [examples] (and [structure] mock-ups) vote for, each kept only when the
             compiled network says the examples better with it (infer/align.py, infer/routes.py, infer/search.py)

and what none of them shows keeps its plain default and is listed, so a line or an example can be added for it.
`tools/conlang/seed.py` runs this and then compiles the result into a `.conlang` (the WSP build: every weight
written from the grammar, nothing trained). A new switch joins by adding a Route (infer/routes.py)."""
from __future__ import annotations

import os
import time
from dataclasses import dataclass, field

from spec import Spec, needs

from infer.lexical import SOFT, Found, read
from infer.search import Change, Score, search
from infer.switches import get

SOURCES = ("stated", "word list", "examples", "default")


@dataclass
class Inference:
    spec: Spec
    stated: dict[str, str]
    found: Found                    # from the word list: key -> (value, why)
    changes: list[Change]           # from the examples
    score: Score
    seconds: float
    unshown: list[str] = field(default_factory=list)   # defaults nothing in the seed shows, that a text may need
    nets: tuple[int, int] = (0, 0)   # networks compiled, and grammars re-spelled on a held one

    def provenance(self) -> dict[str, dict[str, str]]:
        """Every switch the seed settled: key -> {value, source, why}. What is left out kept its default."""
        out = {k: {"value": get(self.spec.g, k), "source": "stated", "why": "a line in the seed"} for k in self.stated}
        out |= {k: {"value": v, "source": "word list", "why": why} for k, (v, why) in self.found.items()}
        out |= {c.key: {"value": c.value, "source": "examples", "why": f"sweep {c.sweep}: {c.gain}"}
                for c in self.changes}
        return out

    def inferred_lines(self) -> dict[str, str]:
        """The inferred switches as the header lines that would state them."""
        return {k: get(self.spec.g, k) for k, p in self.provenance().items() if p["source"] != "stated"}

    def report(self) -> str:
        prov = self.provenance()
        out = [f"{self.spec.name}: {self.score} after inference ({self.seconds:.0f}s; {self.nets[0]} networks "
               f"compiled, {self.nets[1]} grammars re-spelled)"]
        for src in SOURCES[:3]:
            rows = [(k, p) for k, p in prov.items() if p["source"] == src]
            if not rows:
                continue
            out.append(f"\n{src} ({len(rows)}):")
            out += [f"  # {k}: {_show(p['value'])}" + ("" if src == "stated" else f"    <- {p['why']}")
                    for k, p in rows]
        if self.unshown:
            out.append("\nnot shown by the seed (left at the default; add a line or an example that shows them):")
            out.append("  " + ", ".join(self.unshown))
        return "\n".join(out)


def _show(v: str) -> str:
    return v if v.strip() else "(none)"


def infer(text: str, name: str, sweeps: int = 8) -> Inference:
    """A seed list's text to an Inference: the spec with every switch the seed settles, and where each came from."""
    t0, quiet = time.monotonic(), os.environ.get("CONLANG_QUIET")
    s, stated, found = read(text, name)
    if s.examples or s.structure:
        best, changes, score, judge = search(s, set(stated) | {k for k, (v, _) in found.items() if v and k not in SOFT},
                                            sweeps)
        nets = (judge.compiled, judge.spelled)
    else:
        best, changes, score, nets = s, [], Score(0, 0, 0, 0, 0), (0, 0)
    if quiet is None:   # the search silences the compiler's own bars; give them back
        os.environ.pop("CONLANG_QUIET", None)
    else:
        os.environ["CONLANG_QUIET"] = quiet
    settled = set(stated) | set(found) | {c.key for c in changes}
    gram = next((ws for grp, ws in needs(best, "", core=False) if grp == "grammar"), [])
    unshown = [k for k in gram if k not in settled]
    return Inference(best, stated, found, changes, score, time.monotonic() - t0, unshown, nets)
