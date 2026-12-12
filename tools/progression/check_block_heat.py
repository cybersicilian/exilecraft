#!/usr/bin/env python3
"""One shared materials table for block heat (Ian 2026-12-12, #3227).

    python3 tools/progression/check_block_heat.py

Exile Core owns the block ignite and melt points (data/<ns>/exile/block_heat/*.json, read by
exile_core/heat/BlockHeat.java). This fails when:
- a table row is malformed: a key that is not a block id or #tag, a value with no ignite_c, melt_c or never,
  'never' beside a point, a non-number point, or a sources entry that is not a positive number;
- a key repeats across the tables;
- a 'never' row comes after a broader row that would shadow it (the first match wins): a never row must precede
  every row with a point (this keeps Foundry stone ahead of #minecraft:base_stone_overworld);
- any other data file keeps its own block heat numbers: a legends/heat folder, or an ignite_c or melt_c key
  outside the block_heat tables.
Exits 1 with the list; 0 when the table is sound.
"""
import glob, json, os, re, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
DATA_ROOTS = sorted(glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data"))
                    + glob.glob(os.path.join(ROOT, "datapacks/*/data")))
KEY = re.compile(r"^#?[a-z0-9_.-]+:[a-z0-9_./-]+$")
POINTS = ("ignite_c", "melt_c")


def is_num(v):
    return isinstance(v, (int, float)) and not isinstance(v, bool)


def check_table(path, rel, seen, errors):
    with open(path, encoding="utf-8") as f:
        o = json.load(f)
    for k, v in (o.get("sources") or {}).items():
        if k not in ("fire", "lava", "hearth") or not is_num(v) or v <= 0:
            errors.append(f"{rel}: sources.{k} must be fire, lava or hearth with a positive number")
    pointed = False
    for key, v in (o.get("blocks") or {}).items():
        where = f"{rel}: {key}"
        if not KEY.match(key):
            errors.append(f"{where}: not a block id or #tag")
        if key in seen:
            errors.append(f"{where}: also in {seen[key]}")
        seen[key] = rel
        if not isinstance(v, dict):
            errors.append(f"{where}: value must be an object")
            continue
        unknown = set(v) - {"never", *POINTS}
        if unknown:
            errors.append(f"{where}: unknown keys {sorted(unknown)}")
        never = v.get("never") is True
        has = [p for p in POINTS if p in v]
        if never and has:
            errors.append(f"{where}: never with a point")
        elif not never and not has:
            errors.append(f"{where}: needs ignite_c, melt_c or never")
        for p in has:
            if not is_num(v[p]):
                errors.append(f"{where}: {p} must be a number")
        if never and pointed:
            errors.append(f"{where}: a never row after rows with points can be shadowed; move it first")
        pointed = pointed or bool(has)


def stray_numbers(errors):
    for root in DATA_ROOTS:
        for path in glob.glob(os.path.join(root, "*/legends/heat/**/*.json"), recursive=True):
            errors.append(f"{os.path.relpath(path, ROOT)}: a second heat table; the rows belong in exile/block_heat")
        for path in glob.glob(os.path.join(root, "**/*.json"), recursive=True):
            if "/exile/block_heat/" in path:
                continue
            with open(path, encoding="utf-8", errors="replace") as f:
                text = f.read()
            if '"ignite_c"' in text or '"melt_c"' in text:
                errors.append(f"{os.path.relpath(path, ROOT)}: keeps its own ignite/melt points; use exile/block_heat")


def main():
    errors, seen = [], {}
    tables = []
    for root in DATA_ROOTS:
        tables += sorted(glob.glob(os.path.join(root, "*/exile/block_heat/*.json")))
    if not tables:
        errors.append("no exile/block_heat table found")
    for path in tables:
        check_table(path, os.path.relpath(path, ROOT), seen, errors)
    stray_numbers(errors)
    for e in errors:
        print(e)
    if errors:
        return 1
    print(f"block heat: {len(seen)} rows in {len(tables)} table(s), no stray heat numbers")
    return 0


if __name__ == "__main__":
    sys.exit(main())
