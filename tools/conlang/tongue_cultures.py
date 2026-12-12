#!/usr/bin/env python3
"""Export resolved conlang culture registers for the game (docs/conlang-culture.md, #3418).

Reads every tongue grammar under tools/conlang/tongues/<id>.txt that defines a [culture] section, resolves its
classes, register levels, address terms and sayings with tools/conlang/culture (the exact same format written to
culture/culture.json inside .conlang bundles), and writes:

    mods/exile-core/src/main/resources/data/exile_core/exile/tongue_cultures/<id>.json

Usage:
    python3 tools/conlang/tongue_cultures.py          # write files
    python3 tools/conlang/tongue_cultures.py --check  # verify up to date
"""
from __future__ import annotations

import json
import os
import sys
from pathlib import Path

os.environ.setdefault("CONLANG_QUIET", "1")
HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
for p in (HERE, HERE / "back", HERE / "adapters"):
    if str(p) not in sys.path:
        sys.path.insert(0, str(p))

from culture import Tongue, lint, parse  # noqa: E402

TONGUES_DIR = HERE / "tongues"
OUT_DIR = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/tongue_cultures"


def render_all() -> dict[Path, str]:
    out: dict[Path, str] = {}
    for src in sorted(TONGUES_DIR.glob("*.txt")):
        text = src.read_text(encoding="utf-8")
        c = parse(text)
        if c.empty:
            continue
        tongue = Tongue.load(src)
        problems = lint(tongue.culture)
        if problems:
            raise SystemExit(f"{src.name}: culture lint failed: {problems}")
        payload = json.dumps(tongue.culture.to_json(), indent=2, ensure_ascii=False) + "\n"
        out[OUT_DIR / f"{src.stem}.json"] = payload
    return out


def main() -> int:
    check = "--check" in sys.argv
    files = render_all()
    if not files:
        print("No tongues with [culture] sections found.")
        return 1
    stale: list[Path] = []
    for path, content in sorted(files.items()):
        if check:
            if not path.exists() or path.read_text(encoding="utf-8") != content:
                stale.append(path)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content, encoding="utf-8")
    if check:
        if stale:
            print(f"OUT OF DATE ({len(stale)} files): {[p.name for p in stale]}")
            return 1
        print(f"OK: {len(files)} tongue culture files up to date.")
        return 0
    print(f"Wrote {len(files)} tongue culture files to {OUT_DIR.relative_to(ROOT)}.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
