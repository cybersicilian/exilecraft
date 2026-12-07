"""Fails on a refusal that gives no reason (docs/diegetic-tells.md, layer 1).

Every `Cue.no(...)` names a `Why` so the knock carries its brass mark. A bare `Cue.no(player, pos)` is deprecated; this
check lists any that come back. A call passes when one of its arguments is a `Why` (`Why.HEAT`, a conditional over
`Why`s, or a variable whose name says so: `why`, `reason`).

    python3 tools/cue/check_bare_refusals.py [root]
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

CALL = re.compile(r"\bCue\.no\(")
REASONED = re.compile(r"\bWhy\.[A-Z_]+\b|\bwhy\b|\breason\b")
SKIP = ("cue/Cue.java",)


def calls(text: str):
    """Each `Cue.no(` call in the source: its line and its argument text, parentheses matched across lines."""
    for m in CALL.finditer(text):
        depth, i = 1, m.end()
        while depth and i < len(text):
            depth += {"(": 1, ")": -1}.get(text[i], 0)
            i += 1
        yield text.count("\n", 0, m.start()) + 1, text[m.end():i - 1]


def main() -> int:
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    bare = []
    for f in sorted((root / "mods").glob("*/src/main/java/**/*.java")):
        if any(str(f).endswith(s) for s in SKIP):
            continue
        for line, args in calls(f.read_text(encoding="utf-8")):
            if not REASONED.search(args):
                bare.append(f"{f.relative_to(root)}:{line}: Cue.no({args.strip()})")
    for b in bare:
        print(b)
    if bare:
        print(f"{len(bare)} refusal(s) without a reason: give each a Why (docs/diegetic-tells.md)")
        return 1
    print("every refusal names its reason")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
