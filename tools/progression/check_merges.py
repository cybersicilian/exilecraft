#!/usr/bin/env python3
"""Check merge rows: no cycles, no chains (A -> B where B itself merges or is cut), every replaced_by id exists.

    python3 tools/progression/check_merges.py [--index DIR] [--check]

A target in a mod built from source here (mods/*/src/main/resources/assets/<ns>) is checked against that mod's
item and block names and models, since the jar index may not cover it. A target whose namespace the index has no ids
for at all is an index gap (a jar added after the index was built), not a typo: it prints as `unindexed` and is not
a problem; rebuild the index (index_pack.sh) to check it.
"""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import glob, json, os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build


def source_ids():
    """Item and block ids of the mods built from source, from their lang keys and item/block models."""
    ids = set()
    for assets in glob.glob(os.path.join(build.ROOT, "mods", "*", "src", "main", "resources", "assets", "*")):
        ns = os.path.basename(assets)
        lang = os.path.join(assets, "lang", "en_us.json")
        if os.path.exists(lang):
            for k in json.load(open(lang, encoding="utf-8")):
                m = re.fullmatch(rf"(?:item|block)\.{re.escape(ns)}\.([a-z0-9_./-]+)", k)
                if m:
                    ids.add(f"{ns}:{m.group(1)}")
        for kind in ("item", "block"):
            for f in glob.glob(os.path.join(assets, "models", kind, "**", "*.json"), recursive=True):
                ids.add(f"{ns}:" + os.path.relpath(f, os.path.join(assets, "models", kind))[:-5].replace(os.sep, "/"))
    return ids


def main(argv):
    idx = build.load_index(argv[argv.index("--index") + 1] if "--index" in argv else _IDX)
    rows, _ = build.read_rows()
    last = {}
    for r in rows:
        for i in build.expand(r["item"], idx):
            last[i] = r
    indexed = set().union(*idx["ids"].values()) | idx.get("fluids", set())
    known_ns = {i.split(":")[0] for i in indexed}
    allids = indexed | source_ids()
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
        if t not in allids and t.split(":")[0] not in known_ns | {a.split(":")[0] for a in allids}:
            print(f"unindexed {i} -> {t} ({r['_family']}): no {t.split(':')[0]} ids in the index")
            continue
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
