#!/usr/bin/env python3
"""Storage-form pairs and compressed blocks: report, write or check (docs/compression.md, README.md here).

    python3 tools/compression/compress.py --index DIR [--report FILE]   # read-only summary (and a TSV)
    python3 tools/compression/compress.py --index DIR --write           # regenerate every output
    python3 tools/compression/compress.py --index DIR --check           # exit 1 if stale or any pair fails

DIR is the content index (tools/progression/index_pack.sh). Outputs:
  datapacks/exile-progression/data/exile_core/recipe/compression/    the missing halves of storage pairs (regenerated)
  mods/exile-core/src/main/resources/...                             compressed blocks' models, loot, recipes, tags, names
  docs/progression/ledger/storage.csv                                the compressed blocks' rows (and the pairs' mechanic)
--check fails on a stale output, a pair with a mismatched ratio, an ambiguous pair, a grid conflict the table does not
know, or a generated recipe a recipe rule would remove.
"""
from __future__ import annotations

import argparse
import csv
import glob
import io
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
sys.path.insert(0, HERE)

import bulk  # noqa: E402
import compression as c  # noqa: E402

TABLE = os.path.join(HERE, "compression.json")
RES = os.path.join(ROOT, "mods/exile-core/src/main/resources")
BULK = os.path.join(RES, "exile_core/compressed_blocks.json")
OUT_DIR = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core/recipe/compression")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/storage.csv")
LANG = os.path.join(RES, "assets/exile_core/lang/en_us.json")
AU = os.path.join(ROOT, "pack/config/almostunified")
HIDDEN = {"cut", "merge", "hide"}


def dumps(obj) -> bytes:
    return (json.dumps(obj, indent=2, ensure_ascii=False) + "\n").encode("utf-8")


def read_json(path: str) -> dict:
    with open(path, encoding="utf-8") as f:
        return json.load(f)


# ---------------------------------------------------------------- the world

def extra_tags(world) -> None:
    """world.py lays only exile-progression's tags over the jars; the other data packs (exile-tags) count too."""
    for p in sorted(glob.glob(os.path.join(ROOT, "datapacks/*/data/*/tags/item/**/*.json"), recursive=True)):
        rel = os.path.relpath(p, os.path.join(ROOT, "datapacks")).split(os.sep)
        if rel[0] == "exile-progression":
            continue
        key = f"{rel[2]}:item/" + "/".join(rel[5:])[:-5]
        j = read_json(p)
        vals = {v if isinstance(v, str) else v.get("id", "") for v in j.get("values", [])}
        world.tags[key] = vals if j.get("replace") else world.tags[key] | vals


def almost_unified() -> tuple[dict, dict]:
    au = {}
    for p in sorted(glob.glob(os.path.join(AU, "unification", "*.json"))):
        au.update(read_json(p))
    au["tag_substitutions"] = read_json(os.path.join(AU, "tags.json")).get("tag_substitutions", {})
    return au, read_json(os.path.join(AU, "placeholders.json"))


def load_pack(index: str, plan: bulk.Plan):
    import world as W
    w = W.load(index)
    extra_tags(w)
    resolve = lambda tag: w.resolve(W.tag_key(tag))  # noqa: E731
    names = {k.replace(":item/", ":", 1) for k in w.tags if ":item/" in k}
    names = {t for t in names if resolve(t)}
    au, ph = almost_unified()
    chosen = c.unifier(au, ph, resolve)
    hidden = {i for i, r in w.last.items() if r["change"] in HIDDEN}
    recipes = dict(w.recipes) | plan.recipes
    return c.Pack(resolve=resolve, tag_names=names, recipes=recipes, hidden=hidden,
                  unify=lambda i: chosen.get(i, i), possible=w.possible)


# ---------------------------------------------------------------- outputs

def pair_outputs(findings) -> dict:
    out = {}
    for f in findings:
        for rel, j in f.write.items():
            path = os.path.join(OUT_DIR, rel + ".json")
            assert path not in out, f"two pairs write {rel}"
            out[path] = dumps(j)
    for old in glob.glob(os.path.join(OUT_DIR, "**/*.json"), recursive=True):
        out.setdefault(old, None)   # stale: delete
    return out


def merged_tag(path: str, values: list) -> bytes:
    old = read_json(path) if os.path.exists(path) else {"replace": False, "values": []}
    have = old.get("values", [])
    return dumps({**old, "values": have + [v for v in values if v not in have]})


def merged_lang(names: dict) -> bytes:
    lang = read_json(LANG)
    lang.update(names)
    return dumps(lang)


def ledger_text(rows: list) -> bytes:
    """Drop the rows this tool owns and append them fresh; every other line keeps its bytes."""
    raw = open(LEDGER, newline="", encoding="utf-8").read()
    eol = "\r\n" if "\r\n" in raw else "\n"
    lines = raw.split(eol)
    header = next(csv.reader([lines[0]]))
    owned = {r["item"] for r in rows}
    keep = [ln for ln in lines if ln and next(csv.reader([ln]))[1:2] and next(csv.reader([ln]))[1] not in owned]
    buf = io.StringIO()
    csv.DictWriter(buf, header, lineterminator=eol).writerows(rows)
    return (eol.join(keep) + eol + buf.getvalue()).encode("utf-8")


def bulk_outputs(plan: bulk.Plan) -> dict:
    out = {os.path.join(RES, rel): dumps(j) for rel, j in plan.files.items()}
    for tool, ids in plan.mineable.items():
        path = os.path.join(RES, f"data/minecraft/tags/block/mineable/{tool}.json")
        out[path] = merged_tag(path, ids)
    out[LANG] = merged_lang(plan.names)
    out[LEDGER] = ledger_text(plan.rows)
    return out


def stale(outputs: dict) -> list:
    bad = []
    for path, data in sorted(outputs.items()):
        have = open(path, "rb").read() if os.path.exists(path) else None
        if have != data:
            bad.append(path)
    return bad


def write(outputs: dict, paths: list) -> None:
    for path in paths:
        data = outputs[path]
        if data is None:
            os.remove(path)
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(data)


def ruled_out(findings, plan: bulk.Plan) -> list:
    """Generated recipes a recipe rule would remove (a cut the table should know about)."""
    import recipe_rules
    ours = {f"exile_core:compression/{rel}": j for f in findings for rel, j in f.write.items()} | plan.recipes
    return sorted(recipe_rules.load().drop(dict(ours)))


def report(findings, unresolved, path: str) -> None:
    with open(path, "w", newline="", encoding="utf-8") as fh:
        wr = csv.writer(fh, delimiter="\t")
        wr.writerow(["status", "origin", "small", "big", "ratio", "packs", "unpacks", "detail"])
        for f in sorted(findings, key=lambda f: (f.status, f.pair.big)):
            p = f.pair
            wr.writerow([f.status, p.origin, p.small, p.big, p.ratio, " ".join(f.packs), " ".join(f.unpacks), f.detail])
        for big, smalls in unresolved:
            wr.writerow(["unresolved", "inferred", " ".join(smalls), "#" + big, "", "", "", "no single small form"])


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--index", required=True)
    ap.add_argument("--write", action="store_true")
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--report")
    ap.add_argument("--verbose", "-v", action="store_true")
    a = ap.parse_args(argv)
    plan = bulk.plan(read_json(BULK))
    pack = load_pack(a.index, plan)
    findings, unresolved = c.audit(read_json(TABLE), pack, plan.pairs)
    outputs = pair_outputs(findings) | bulk_outputs(plan)
    bad = stale(outputs)
    failing = [f for f in findings if f.status in c.FAIL]
    ruled = ruled_out(findings, plan)
    if a.report:
        report(findings, unresolved, a.report)
    counts = c.summary(findings)
    written = sum(len(f.write) for f in findings)
    print(f"{len(findings)} pairs: " + ", ".join(f"{k} {v}" for k, v in sorted(counts.items()))
          + f"; {written} recipes fill missing halves; {len(unresolved)} storage blocks unresolved")
    for f in failing if not a.verbose else [f for f in findings if f.status not in ("ok",)]:
        print(f"  {f.status:9} {f.pair.small} -> {f.pair.big} ({f.pair.ratio}:1): {f.detail}")
    for r in ruled:
        print(f"  ruled-out {r}: a recipe rule removes this generated recipe")
    if a.write:
        write(outputs, bad)
        print(f"wrote {len(bad)} files")
    elif bad:
        for p in bad:
            print("STALE", os.path.relpath(p, ROOT))
    if a.check and (failing or ruled or (bad and not a.write)):
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
