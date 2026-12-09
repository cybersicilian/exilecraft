#!/usr/bin/env python3
"""Keep lang files flat: every value a string, or Minecraft skips the whole file.

Minecraft's lang loader rejects a file outright when one value is not a string ("Skipped language file:
exile_core:lang/en_us.json"), and then every key in that namespace shows raw. On 2026-12-09 Exile Core's
en_us.json carried two kinds of stray nesting, and the whole Ledger read as keys:

  - a value wrapped as {"status": "changed", "value": "..."} (a diff tool's output pasted back in);
  - a block of lines nested under a file name ("exile_core/en_us.json": {"key": "..."}).

    tools/lang/flat_lang.py FILE...            unwrap both in place, keeping key order and the file's layout
    tools/lang/flat_lang.py --check [FILE...]  exit 1 naming each non-string value; no FILE checks every
                                               tracked lang file of our own mods

An unwrapped nested line does not overwrite a top-level key of the same name. Anything else that is not a
string (a number, a list, another shape of object) is reported, not guessed at.
"""
from __future__ import annotations

import json
import subprocess
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
# Upstream mods we vendor keep their own lang files; only ours are checked by default.
OURS = ("mods/exile-", "datapacks/", "pack/resourcepacks/")

Lang = dict[str, object]


def flatten(lang: Lang) -> tuple[dict[str, str], list[str]]:
    """The lang with wrappers unwrapped and nests lifted in place, and the keys left that are not strings."""
    out: dict[str, str] = {}
    odd: list[str] = []
    for key, value in lang.items():
        if isinstance(value, str):
            out[key] = value
        elif isinstance(value, dict) and set(value) == {"status", "value"} and isinstance(value["value"], str):
            out[key] = value["value"]
        elif isinstance(value, dict) and value and all(isinstance(v, str) for v in value.values()):
            for k, v in value.items():
                if k not in lang:
                    out[k] = v  # type: ignore[assignment]
        else:
            odd.append(key)
    return out, odd


def tracked() -> list[Path]:
    names = subprocess.run(["git", "ls-files", "*/lang/*.json"], cwd=REPO, capture_output=True, text=True,
                           check=True).stdout.split()
    return [REPO / n for n in names if n.startswith(OURS)]


def main(argv: list[str]) -> int:
    check = "--check" in argv
    files = [Path(a) for a in argv if a != "--check"] or (tracked() if check else [])
    if not files:
        print(__doc__)
        return 2
    bad = 0
    for path in files:
        lang = json.loads(path.read_text(encoding="utf-8"))
        if check:
            for key, value in lang.items():
                if not isinstance(value, str):
                    print(f"{path}: {key!r} is a {type(value).__name__}, not a string")
                    bad += 1
            continue
        flat, odd = flatten(lang)
        for key in odd:
            print(f"{path}: {key!r} left as is: not a string, and not a shape this knows how to unwrap")
            bad += 1
        if flat != lang:
            path.write_text(json.dumps(flat, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
            print(f"{path}: {sum(not isinstance(v, str) for v in lang.values()) - len(odd)} values unwrapped")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
