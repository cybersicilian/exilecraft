"""Masked words: hide part of one word in each golden line and check the unmasked English is still among the
partial readings, and that it is one the forward network says back (marked "="). Each mask keeps the word's first
two letters and hides the rest with `*`, then hides one inner letter with `_`. A blank (`___`, `___-ed`) in a
partial line stands for any one word: "The king ___-ed the hall" keeps "The king built the hall". Where endings
go is learned from every example line but the one masked (leave one out); --plain ranks endings fewest first."""
import os
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(HERE), str(HERE / "back"), str(HERE / "adapters")]
os.environ.setdefault("CONLANG_QUIET", "1")
from conlang import load  # noqa: E402
from reverse import compile_reverse, english  # noqa: E402
from translator import compile_spec, translate  # noqa: E402
import mask  # noqa: E402

PLAIN = "--plain" in sys.argv  # no context: endings by fewest first, to compare
SPECS = ["examples/osv-test.txt", "examples/tazhri.txt", "examples/lirenna.txt", "examples/vessan.txt", "examples/varr.txt"]


def masks(word: str) -> list[str]:
    out = [word[:2] + "*"] if len(word) > 3 else []
    if len(word) > 3:
        out.append(word[:2] + "_" + word[3:])
    return out


def fits(partial: str, full: str) -> bool:
    rx = re.escape(partial).replace(re.escape(mask.UNKNOWN) + r"\-", r"\w+").replace(re.escape(mask.UNKNOWN), r"\w+")
    rx = re.sub(r"(\\w\+)\w+", r"\1", rx)  # "___-ed" stands for the whole word, its English ending included
    return re.fullmatch(rx, full) is not None


def main() -> int:
    found = said = total = 0
    misses = []
    for path in SPECS:
        s = mask.with_placeholder(load(str(HERE / path)))
        fwd, FV = compile_spec(s)
        rev, RV = compile_reverse(s)
        for n, ex in enumerate(s.examples):
            use = mask.Usage(RV.reader, {n})  # learns where endings go from every line but this one
            if PLAIN:
                use.WEIGHTS = {k: 0.0 for k in use.WEIGHTS}
            line = translate(fwd, FV, ex["en"])
            want = english(rev, RV, line)
            toks = line.split()
            for i, tok in enumerate(toks):
                w = re.sub(r"[.,;:!?]+$", "", tok)
                for m in masks(w):
                    hidden = " ".join(toks[:i] + [tok.replace(w, m)] + toks[i + 1:])
                    p = mask.partial(english, rev, RV, hidden, lambda e: translate(fwd, FV, e), usage=use)
                    got = {en[2:]: en.startswith("=") for en, _ in p.lines}
                    hit = [en for en in got if fits(en, want)]
                    total += 1
                    found += bool(hit)
                    said += any(got[en] for en in hit)
                    if not hit:
                        misses.append(f"{s.name}: {hidden!r} lacks {want!r}; has {list(got)[:3]}")
    print(f"{found}/{total} masked lines keep the true reading among their English; {said}/{total} marked '='")
    for m in misses[:15]:
        print("  " + m)
    return 0


if __name__ == "__main__":
    sys.exit(main())
