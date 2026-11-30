#!/usr/bin/env python3
"""Check merge rows: no cycles, no chains (A -> B where B itself merges or is cut), every replaced_by id exists.

    python3 tools/progression/check_merges.py [--index DIR]
"""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build


def main(argv):
    idx = build.load_index(argv[argv.index("--index") + 1] if "--index" in argv else _IDX)
    rows, _ = build.read_rows()
    last = {}
    for r in rows:
        for i in build.expand(r["item"], idx):
            last[i] = r
    allids = set().union(*idx["ids"].values()) | idx.get("fluids", set())
    bad = 0
    for i, r in sorted(last.items()):
        if r["change"] != "merge":
            continue
        tgt = re.match(r"#?[a-z0-9_.-]+:[a-z0-9_/.-]+", r.get("replaced_by", "").strip())
        if not tgt:
            continue
        t = tgt.group(0)
        if t.startswith("#"):
            continue
        if t not in allids and t.split(":")[0].startswith("exile_"):
            continue  # the pack's own mods aren't in the jar index
        if t not in allids:
            print(f"missing  {i} -> {t} ({r['_family']})"); bad += 1
            continue
        tr = last.get(t)
        if tr and tr["change"] in ("merge", "cut", "hide"):
            t2 = tr.get("replaced_by", "")
            kind = "cycle" if t2.split()[0:1] == [i] else "chain"
            print(f"{kind:8} {i} -> {t} ({r['_family']}) but {t} is {tr['change']} -> {t2[:60]} ({tr['_family']})"); bad += 1
    print(f"{bad} problems")
    sys.exit(1 if bad and "--check" in argv else 0)


if __name__ == "__main__":
    main(sys.argv[1:])
