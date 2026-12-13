#!/usr/bin/env python3
"""Check the chemistry weave: every Chemist's Chart compound has a source and consumers in two systems (#975).

    python3 tools/progression/check_chemistry_weave.py            (check, then write docs/progression/chemistry-weave.md)
    python3 tools/progression/check_chemistry_weave.py --check    (check only; CI. The report's counts move with every
                                                                   recipe that names a compound, so it isn't held stale)

The Chart's compounds are COMPOUNDS in tools/progression/generators/materials/gen.py (the one list the ledger's ChemLib
rows come from). A compound is carried by its ChemLib forms (`chemlib:<c>`, `_dust`, `_bucket`), the item each of
those merges into (gen.py's CHEM_MERGE and the ledger's replaced_by), the items whose makeup formula is the compound's
(tools/wiki/makeup.json `formulas`), the ore blocks of its mineral (makeup `minerals`), every item tag holding one of those, and the extra carriers and names
docs/progression/chemistry-weave.json declares (pollution names compounds as keys: `sulphur_dioxide`; the food table
names nutrients: `protein`).

Every JSON file under the repo's data roots (mods/*/src/main/resources/data, datapacks/*/data) is read, and its
system is the first rule in chemistry-weave.json `systems` whose path it falls under (a recipe folder no rule names
takes its namespace's system from `recipe_namespaces`, else `crafting`). A carrier named under a result, output or byproduct key, or in a loot
table, is a source, as is a bare compound name in a file of a rule with "role": "source"; named anywhere else in a system's data (an ingredient, an alchemy entry, a soil amendment), it is
a consumer of that system. A carrier the ledger keeps obtainable (not cut, hidden or merged) is a source too. Tags, the ledger's generated tables, recipe removals and station lists are not uses.
Declared sources and consumers (in-world flows: rain, the sea, smoke the soil reads) each cite a file and a string
that must be in it, so a declaration that no longer holds fails.

A compound passes with a source and consumers in at least two systems. A compound named in `one_system` (with the
design call that says why: the body's nutrients, a feedstock with one product) passes with a source and one consumer
system; it fails with none, and once it has two its `one_system` row must go. One that fails is listed with its issue
(`known_gaps`); a failing compound with no issue, or a known gap that now passes, fails the check. Jar recipes are not
read (CI has no index), so a compound a jar's own recipe uses needs a declaration.
"""
from __future__ import annotations

import ast
import csv
import glob
import json
import os
import sys
from collections import defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SPEC = os.path.join(ROOT, "docs/progression/chemistry-weave.json")
REPORT = os.path.join(ROOT, "docs/progression/chemistry-weave.md")
GEN = os.path.join(ROOT, "tools/progression/generators/materials/gen.py")
MAKEUP = os.path.join(ROOT, "tools/wiki/makeup.json")
LEDGER = os.path.join(ROOT, "docs/progression/ledger")
DATA_ROOTS = ["mods/*/src/main/resources/data", "datapacks/*/data"]
OUT_KEYS = {"result", "results", "output", "outputs", "byproducts", "byproduct", "product", "products", "yield",
            "transitional_item", "id_out"}
SUBSCRIPT = str.maketrans("₀₁₂₃₄₅₆₇₈₉", "0123456789")
FORMS = ("", "_dust", "_bucket")


def gen_tables() -> tuple[dict[str, tuple[int, str]], dict[str, str]]:
    """COMPOUNDS and CHEM_MERGE from the materials generator, read without running it."""
    tree = ast.parse(open(GEN, encoding="utf-8").read())
    found: dict[str, object] = {}
    for node in tree.body:
        if isinstance(node, ast.Assign) and len(node.targets) == 1 and isinstance(node.targets[0], ast.Name):
            name = node.targets[0].id
            if name == "COMPOUNDS":
                found[name] = dict(ast.literal_eval(node.value.args[0]))
            elif name == "CHEM_MERGE":
                found[name] = ast.literal_eval(node.value)
    return found["COMPOUNDS"], found["CHEM_MERGE"]  # type: ignore[return-value]


def ledger_rows() -> dict[str, dict[str, str]]:
    rows: dict[str, dict[str, str]] = {}
    for path in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        with open(path, encoding="utf-8", newline="") as f:
            for r in csv.DictReader(f):
                rows.setdefault(r["item"], r)
    return rows


def data_files() -> list[str]:
    out = []
    for pattern in DATA_ROOTS:
        for root in glob.glob(os.path.join(ROOT, pattern)):
            for dirpath, _, names in os.walk(root):
                out += [os.path.join(dirpath, n) for n in names if n.endswith(".json")]
    return sorted(out)


def rel(path: str) -> str:
    return os.path.relpath(path, ROOT).replace(os.sep, "/")


def tag_table(files: list[str]) -> dict[str, set[str]]:
    """Item tag id -> its values (ids and '#tags'), merged across every data root."""
    tags: dict[str, set[str]] = defaultdict(set)
    for path in files:
        parts = rel(path).split("/")
        if "tags" not in parts:
            continue
        i = parts.index("tags")
        if i + 1 >= len(parts) or parts[i + 1] not in ("item", "items") or parts[i - 1] == "data":
            continue
        ns, name = parts[i - 1], "/".join(parts[i + 2:])[:-5]
        try:
            j = json.load(open(path, encoding="utf-8"))
        except (OSError, ValueError):
            continue
        for v in j.get("values", []) if isinstance(j, dict) else []:
            tags[f"{ns}:{name}"].add(v["id"] if isinstance(v, dict) else v)
    return tags


def tags_holding(ids: set[str], tags: dict[str, set[str]]) -> set[str]:
    held: set[str] = set()
    changed = True
    while changed:
        changed = False
        for t, vals in tags.items():
            if t not in held and (vals & ids or any(v.startswith("#") and v[1:] in held for v in vals)):
                held.add(t)
                changed = True
    return held


def system_of(path: str, rules: list[dict], namespaces: dict[str, list[str]]) -> tuple[str | None, bool]:
    """The system a data file belongs to (None when it is no use: tags, generated tables, removals), and whether
    everything it names is made there (a rule's "role": "source": the food table, what smoke is made of)."""
    r = rel(path)
    for rule in rules:
        if any(r.startswith(p) or f"/{p}" in r for p in rule["paths"]):
            return rule.get("system"), rule.get("role") == "source"
    parts = r.split("/")
    if "recipe" in parts:
        ns = parts[parts.index("recipe") - 1]
        for system, prefixes in namespaces.items():
            if any(ns == p or (p.endswith("*") and ns.startswith(p[:-1])) for p in prefixes):
                return system, False
        return "crafting", False
    return None, False


def walk(node, out: bool, hit) -> None:
    """Calls hit(value, is_output, key) for every string and key in a JSON tree."""
    if isinstance(node, dict):
        for k, v in node.items():
            if k.startswith("_"):
                continue
            hit(k, out, None)
            walk(v, out or k in OUT_KEYS, lambda s, o, kk, k=k: hit(s, o, kk if kk is not None else k))
    elif isinstance(node, list):
        for v in node:
            walk(v, out, hit)
    elif isinstance(node, str):
        hit(node, out, None)


def cited(c: dict) -> bool:
    path = os.path.join(ROOT, c["file"])
    return os.path.exists(path) and c["needle"] in open(path, encoding="utf-8").read()


def check(spec: dict) -> tuple[list[str], int]:
    compounds, merge = gen_tables()
    rows = ledger_rows()
    makeup = json.load(open(MAKEUP, encoding="utf-8"))
    formulas, minerals = makeup.get("formulas", {}), makeup.get("minerals", {})
    files = data_files()
    tags = tag_table(files)
    decl = spec.get("compounds", {})

    carriers: dict[str, set[str]] = {}
    names: dict[str, set[str]] = {}
    for c, (_, note) in compounds.items():
        d = decl.get(c, {})
        ids = {f"chemlib:{c}{f}" for f in FORMS}
        for i in list(ids):
            if i in merge:
                ids.add(merge[i])
            repl = rows.get(i, {}).get("replaced_by", "")
            if ":" in repl and " " not in repl:
                ids.add(repl)
        f = d.get("formula")
        if f:
            ids |= {i for i, v in formulas.items() if v.translate(SUBSCRIPT) == f}
        ids |= {i for i, v in minerals.items() if v.split()[0].rstrip(",") in d.get("minerals", [])}
        ids |= set(d.get("carriers", []))
        carriers[c] = ids
        names[c] = {c, *d.get("names", [])}

    rules = spec["systems"]
    sources: dict[str, set[str]] = defaultdict(set)
    uses: dict[str, dict[str, set[str]]] = defaultdict(lambda: defaultdict(set))
    lookup: dict[str, set[str]] = defaultdict(set)   # id, '#tag' or bare tag -> compounds
    keyed: dict[str, set[str]] = defaultdict(set)    # bare names, matched as JSON keys and exact strings
    for c, ids in carriers.items():
        for i in ids:
            lookup[i].add(c)
            if i.startswith("#"):   # a declared tag carrier (one a jar defines, so tag_table can't see it)
                lookup["tag=" + i[1:]].add(c)
        for t in tags_holding(ids, tags):
            lookup["#" + t].add(c)
            lookup["tag=" + t].add(c)
        for n in names[c]:
            keyed[n].add(c)
    for path in files:
        system, makes = system_of(path, rules, spec.get("recipe_namespaces", {}))
        if system is None:
            continue
        loot = "/loot_table/" in rel(path)
        try:
            j = json.load(open(path, encoding="utf-8"))
        except (OSError, ValueError):
            continue
        where = rel(path)

        def hit(s: str, out: bool, key: str | None) -> None:
            items = lookup.get(s, set()) | (lookup.get("tag=" + s, set()) if key == "tag" else set())
            named = keyed.get(s, set())
            for c in items | named:
                # a source file's bare names are what it makes (smoke's compounds, a food's nutrients); items it names
                # are what it takes (the fuel burnt, the food eaten)
                if out or loot or (makes and c in named and c not in items):
                    sources[c].add(f"`{where}`")
                else:
                    uses[c][system].add(where)

        walk(j, False, hit)

    for c, ids in carriers.items():   # a carrier the ledger keeps obtainable is a source (ore, sea, a jar's own recipe)
        for i in sorted(ids):
            r = rows.get(i)
            if r and r["change"] not in ("cut", "hide", "merge") and r["act"].strip().isdigit():
                sources[c].add(f"`{i}` (ledger, Act {r['act'].strip()})")

    lines = ["# The chemistry weave", "",
             "Generated by `tools/progression/check_chemistry_weave.py` from the Chart's compounds (materials `gen.py`), the",
             "pack's data and `chemistry-weave.json` (#975). Do not edit. A compound passes with a source and consumers in",
             "two systems (ONE: one system is enough for it, by the design call `chemistry-weave.json` `one_system` names); one",
             "that fails is cut from the Chart or given a use, and is listed here with its issue.", "",
             "| | Compound | Act | Source | Consumers (systems) |", "| --- | --- | --- | --- | --- |"]
    known = spec.get("known_gaps", {})
    one = spec.get("one_system", {})
    failed = 0
    problems: list[str] = []
    for c, (act, note) in compounds.items():
        d = decl.get(c, {})
        src = sorted(sources[c])
        for s in d.get("sources", []):
            if not cited(s):
                problems.append(f"{c}: declared source cites `{s['needle']}` in {s['file']}, which is not there")
            src.append(s["what"])
        systems = {k: len(v) for k, v in uses[c].items()}
        for u in d.get("consumers", []):
            if not cited(u):
                problems.append(f"{c}: declared consumer cites `{u['needle']}` in {u['file']}, which is not there")
            systems.setdefault(u["system"], 0)
            systems[u["system"]] += 1
        ok = bool(src) and len(systems) >= (1 if c in one else 2)
        if c in one and len(systems) >= 2:
            problems.append(f"{c}: has consumers in two systems now; drop it from one_system")
        if ok:
            status = "ONE" if c in one else "OK"
            if c in known:
                problems.append(f"{c}: passes now; drop it from known_gaps ({known[c]})")
        elif c in known:
            status = f"GAP {known[c]}"
        else:
            status = "FAIL"
            failed += 1
            problems.append(f"{c}: " + ("no source" if not src else f"consumers in {len(systems)} system(s)")
                            + ": give it a use, cut it from the Chart, or file an issue in known_gaps")
        shown_src = ", ".join(src[:2]) + (f" (+{len(src) - 2})" if len(src) > 2 else "") if src else "none"
        shown_use = ", ".join(f"{k} {v}" for k, v in sorted(systems.items(), key=lambda kv: (-kv[1], kv[0]))) or "none"
        lines.append(f"| {status} | {c.replace('_', ' ')} ({note.split(',')[0]}) | {act} | {shown_src} | {shown_use} |")
    for c in list(one) + list(known):
        if c not in compounds:
            problems.append(f"{c}: named in one_system or known_gaps but not on the Chart (COMPOUNDS)")
    lines += ["", f"{len(compounds)} compounds; {sum(1 for c in compounds if c in one)} with one system by design; "
              f"{sum(1 for c in compounds if c in known)} known gaps; {failed} failing.", ""]
    if problems:
        lines += ["## Problems", ""] + [f"- {p}" for p in problems] + [""]
    return lines, len(problems)


def main(argv: list[str]) -> int:
    spec = json.load(open(SPEC, encoding="utf-8"))
    lines, problems = check(spec)
    text = "\n".join(lines)
    for line in lines:
        if line.startswith("- "):
            print(line[2:])
    if "--check" not in argv:   # the report counts every recipe that names a compound, so it is not held to staleness
        with open(REPORT, "w", encoding="utf-8") as f:
            f.write(text)
    print(f"chemistry weave: {problems} problem(s)")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
