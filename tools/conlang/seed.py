#!/usr/bin/env python3
"""A seed list in, a `.conlang` out: every grammar switch the seed doesn't state is inferred from what it holds,
then the language is compiled by weight-space programming (every weight written from the grammar, no training)
and packed with its scores and a record of where each switch came from.

  python3 tools/conlang/seed.py SEED.txt                  infer, compile, write SEED.conlang beside it
  python3 tools/conlang/seed.py SEED.txt OUT.conlang      ... to OUT
  python3 tools/conlang/seed.py SEED.txt --dry            infer and report; write nothing
  python3 tools/conlang/seed.py SEED.txt --codify         also write the inferred switches into the seed as lines
  python3 tools/conlang/seed.py SEED.txt --watch          build again each time the seed is saved

The seed is a vocabulary list (tools/conlang/README.md § The vocabulary list). What it needs to say depends on
what it shows: a `# key: value` line states a switch outright; otherwise the word list (`of = @gen`, a word tagged
`(f)`, `the = lo`, `one = un`) and the [examples] (English => the language) are read for it (infer/). The report
lists each switch by source, and the defaults nothing in the seed shows, so a line or an example can be added."""
from __future__ import annotations

import argparse
import re
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
for _p in (HERE, HERE / "back", HERE / "adapters"):
    if str(_p) not in sys.path:
        sys.path.insert(0, str(_p))
from infer import Inference, infer  # noqa: E402


def build(seed: Path, out: Path | None, dry: bool = False, codify: bool = False, sweeps: int = 8) -> int:
    text = seed.read_text(encoding="utf-8")
    if re.search(r"^\s*#\s*dialect_of\s*:", text, re.M):
        print(f"{seed} is a dialect: build it with `conlang.py pack {seed} OUT.conlang` (dialect.py resolves it "
              f"against its base), not from a seed")
        return 2
    inf = infer(text, seed.stem, sweeps)
    print(inf.report())
    if codify:
        n = write_lines(seed, text, inf)
        print(f"\nwrote {n} inferred line(s) into {seed}")
    if dry:
        return 0
    s = inf.spec
    s.extra = {**(getattr(s, "extra", None) or {}),
               "inference": {"provenance": inf.provenance(), "unshown": inf.unshown, "seed": text}}
    from bundle import pack
    out = out or seed.with_suffix(".conlang")
    t0 = time.monotonic()
    m = pack(s, out)
    print(f"\nwrote {out} ({out.stat().st_size:,} bytes, compiled in {time.monotonic() - t0:.0f}s)")
    for kind, sc in (m.get("scores") or {}).items():
        print(f"  {kind}: " + ", ".join(f"{k} {v}" for k, v in sc.items() if not isinstance(v, (dict, list))))
    return 0 if inf.score.exact == len(s.examples) else 1


def write_lines(seed: Path, text: str, inf: Inference) -> int:
    """The inferred switches as `# key: value  (inferred from ...)` lines, before the seed's first [section]."""
    prov = inf.provenance()
    lines = [f"# {k}: {v}  (inferred from the {prov[k]['source']})" for k, v in inf.inferred_lines().items()
             if v.strip() and k != "genders"]
    if not lines:
        return 0
    rows = text.splitlines()
    at = next((i for i, r in enumerate(rows) if re.match(r"\s*\[\w+\]\s*$", r)), len(rows))
    seed.write_text("\n".join(rows[:at] + lines + rows[at:]) + "\n", encoding="utf-8")
    return len(lines)


def watch(seed: Path, out: Path | None, sweeps: int) -> int:
    """Build now and again each time the seed is saved (Ctrl-C stops)."""
    last = 0.0
    try:
        while True:
            now = seed.stat().st_mtime
            if now != last:
                last = now
                print(f"\n== {time.strftime('%H:%M:%S')} {seed} changed: building")
                try:
                    build(seed, out, sweeps=sweeps)
                except (ValueError, KeyError) as e:   # a seed mid-edit: say what is wrong and wait for the next save
                    print(f"cannot build: {e}")
            time.sleep(1)
    except KeyboardInterrupt:
        return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("seed", type=Path)
    ap.add_argument("out", type=Path, nargs="?")
    ap.add_argument("--dry", action="store_true", help="infer and report only")
    ap.add_argument("--codify", action="store_true", help="write the inferred switches into the seed as lines")
    ap.add_argument("--watch", action="store_true", help="build again each time the seed is saved")
    ap.add_argument("--sweeps", type=int, default=8, help="most passes over the open switches (default 8)")
    a = ap.parse_args()
    if a.out and a.out.suffix != ".conlang":
        ap.error("the output is a .conlang file")
    if a.watch:
        return watch(a.seed, a.out, a.sweeps)
    return build(a.seed, a.out, a.dry, a.codify, a.sweeps)


if __name__ == "__main__":
    sys.exit(main())
