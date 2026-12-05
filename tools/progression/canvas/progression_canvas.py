#!/usr/bin/env python3
"""The progression canvas: the acts as columns and the pillars as rows, on a whiteboard Ian can sketch on.

    python3 tools/progression/canvas/progression_canvas.py layout [--check]
    python3 tools/progression/canvas/progression_canvas.py diff ITEMS.json

layout  Builds the grid from the progression data and writes docs/progression/canvas/layout.json and README.md, the
        same grid as a page to read: one section per act, its pillars as a table (--check: exit 1 when either is
        stale). Columns: a label column, Acts 0-10, and an Ideas column. Rows: four act rows (name, boss, opens
        with, materials and tiers), then two per pillar: the ladder's verb for that act (with its status mark) and the
        matrix subsystems that first open there.
diff    Reads a board's items (as composite_bridge.py pull writes them) against layout.json and the published board's
        bindings (docs/progression/canvas/board.json), and writes docs/progression/canvas/proposals.md and .json: every
        note added, moved, reworded or removed, every connector and stroke, each with the act and pillar it sits at.
        An agent carries the proposals out (HOWTO.md § Carrying out a sketch).

Sources: docs/progression/map/map-data.json (acts and bosses; progression_map.py keeps it current), ladder/*.json,
matrix/*.json. The grid logic is general and lives in grid_board.py.
"""
from __future__ import annotations

import glob
import json
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from grid_board import Grid, diff  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
PROG = os.path.join(ROOT, "docs", "progression")
OUT = os.path.join(PROG, "canvas")
PILLARS = ["survive", "settle", "build", "make", "power", "store", "move", "magic", "fight", "explore"]
ACTS = list(range(11))
MARK = {"built": "✓", "wired": "◐", "designed": "○", "hole": "✗"}


def _load(path: str):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def subsystems() -> dict[tuple[str, int], list[str]]:
    """(pillar, act) -> the matrix subsystems that first open there, as 'Mod: Subsystem'."""
    out: dict[tuple[str, int], list[str]] = {}
    for path in sorted(glob.glob(os.path.join(PROG, "matrix", "*.json"))):
        fam = _load(path)
        for mod_id, mod in (fam.get("mods") or {}).items():
            for sub_id, sub in (mod.get("subsystems") or {}).items():
                pillar, act = sub.get("pillar"), sub.get("act")
                if pillar in PILLARS and isinstance(act, int):
                    out.setdefault((pillar, act), []).append(sub.get("name") or f"{mod.get('name', mod_id)} {sub_id}")
    return out


def build() -> Grid:
    data = _load(os.path.join(PROG, "map", "map-data.json"))
    acts = {a["act"]: a for a in data["acts"]}
    bosses: dict[int, list[dict]] = {}
    for b in data["bosses"]:
        bosses.setdefault(b["act"], []).append(b)
    columns = ["Rows"] + [f"Act {n}" for n in ACTS] + ["Ideas"]
    rows = ["Act", "Boss", "Opens with", "Materials and tiers"]
    for p in PILLARS:
        rows += [f"{p.capitalize()}: verb", f"{p.capitalize()}: parts"]
    g = Grid(columns, rows)
    for r, name in enumerate(rows):
        g.put(f"label:{r}", 0, r, name.upper(), "text")
    g.put("ideas:head", len(columns) - 1, 0, "IDEAS: drop a note anywhere; its column is its act, its row its pillar", "text")
    for n in ACTS:
        a, c = acts[n], n + 1
        g.put(f"act:{n}", c, 0, f"ACT {n} · {a['name']} · {a['age']} · skill {a.get('band', a['skill'])}")
        main = [b for b in bosses.get(n, []) if not b.get("side")]
        side = [b for b in bosses.get(n, []) if b.get("side")]
        boss = "; ".join(f"{b['boss']} ({b['status']}): {b['verb']}" for b in main) or "no boss"
        if side:
            boss += " · side: " + ", ".join(b["boss"] for b in side)
        g.put(f"boss:{n}", c, 1, boss)
        g.put(f"opens:{n}", c, 2, f"Opens with: {a['opens']}")
        g.put(f"tiers:{n}", c, 3, f"{a['materials']} · power {a['power']} · heat {a['heat']} · store {a['storage']}")
    subs = subsystems()
    for i, p in enumerate(PILLARS):
        ladder = _load(os.path.join(PROG, "ladder", f"{p}.json"))["acts"]
        for n in ACTS:
            cell = ladder.get(str(n)) or {}
            mark = MARK.get(cell.get("status", ""), "?")
            issue = f" {cell['issue']}" if cell.get("issue") else ""
            g.put(f"verb:{p}:{n}", n + 1, 4 + 2 * i, f"{mark}{issue} {cell.get('verb', '(empty)')}")
            parts = subs.get((p, n), [])
            g.put(f"parts:{p}:{n}", n + 1, 5 + 2 * i, f"{len(parts)} new: " + ", ".join(parts) if parts else "no new parts")
    return g


def layout_json(g: Grid) -> str:
    cells = [{"key": c.key, "column": c.column, "row": c.row, "kind": c.kind, "text": c.text} for c in g.filled()]
    return json.dumps({"columns": g.columns, "rows": g.rows, "cells": cells}, indent=1, ensure_ascii=False) + "\n"


def readme(g: Grid) -> str:
    """The grid as a page: an overview table, then each act with its boss, opening, materials and pillar rows."""
    text = {(c.column, c.row): c.text for c in g.filled() if not c.key.startswith("blank:")}
    pillars = [r.split(":")[0] for r in g.rows[4::2]]
    L = ["# Progression canvas", "",
         "The progression map: Acts 0-10, each with its boss, what opens it, its materials and tiers, and for each of the "
         "ten pillars the ladder's verb and the matrix subsystems that first open there. The same grid is a Composite "
         "Office board to sketch on, **Exilecraft: progression canvas** (Exilecraft/Design; "
         "[open](http://127.0.0.1:8765/open?route=office%2Fo-d20d36a4bfc6)). How to sketch and have a sketch carried "
         "out: [HOWTO.md](HOWTO.md). Part of the [master list](../../master-list/README.md).", "",
         "Generated by `python3 tools/progression/canvas/progression_canvas.py layout` from the ladder, the matrix and "
         "`map/map-data.json`; edit those, not this page. Marks: ✓ built, ◐ wired, ○ designed, ✗ hole.", "",
         "## Overview", "", "| Act | Boss | " + " | ".join(pillars) + " |", "|---|---|" + "---|" * len(pillars)]
    acts = range(1, len(g.columns) - 1)
    for c in acts:
        marks = [text.get((c, 4 + 2 * i), "?")[:1] for i in range(len(pillars))]
        boss = text.get((c, 1), "").split(" (")[0]
        L.append(f"| [{g.columns[c]}](#{g.columns[c].lower().replace(' ', '-')}) | {_md(boss)} | " + " | ".join(marks) + " |")
    for c in acts:
        head = text.get((c, 0), g.columns[c]).split(" · ", 1)
        L += ["", f"## {g.columns[c]}", "", f"**{_md(head[-1])}**", "",
              f"- **Boss:** {_md(text.get((c, 1), ''))}", f"- **Opens with:** {_md(text.get((c, 2), '').removeprefix('Opens with: '))}",
              f"- **Materials and tiers:** {_md(text.get((c, 3), ''))}", "",
              "| Pillar | Verb | New parts |", "|---|---|---|"]
        for i, p in enumerate(pillars):
            L.append(f"| {p} | {_md(text.get((c, 4 + 2 * i), ''))} | {_md(text.get((c, 5 + 2 * i), ''))} |")
    return "\n".join(L) + "\n"


def _md(s: str) -> str:
    return " ".join(s.split()).replace("|", "\\|")


def grid_from_layout(path: str) -> Grid:
    d = _load(path)
    g = Grid(d["columns"], d["rows"])
    for c in d["cells"]:
        if not c["key"].startswith("blank:"):
            g.put(c["key"], c["column"], c["row"], c["text"], c.get("kind", "sticky"))
    return g


def write_proposals(proposals: list[dict]) -> None:
    with open(os.path.join(OUT, "proposals.json"), "w", encoding="utf-8") as f:
        json.dump(proposals, f, indent=1, ensure_ascii=False)
        f.write("\n")
    lines = ["# Proposals from the progression canvas", "",
             "Written by `progression_canvas.py diff`; an agent carries each out (HOWTO.md § Carrying out a sketch).", ""]
    if not proposals:
        lines.append("Nothing changed on the board since it was published.")
    lines += ["| Change | Where (act, row) | Text | Was |", "| --- | --- | --- | --- |"] if proposals else []
    for p in proposals:
        where = f"{p.get('column', '')}, {p.get('row', '')}"
        if p["change"] == "move":
            where = f"{p['was_column']}, {p['was_row']} → {where}"
        text = p.get("text") or (f"{p.get('from_text')} → {p.get('to_text')}" if p["change"] == "link" else "")
        cell = lambda s: " ".join(str(s).split()).replace("|", "\\|")  # noqa: E731
        lines.append(f"| {p['change']} | {cell(where)} | {cell(text)} | {cell(p.get('was_text', ''))} |")
    with open(os.path.join(OUT, "proposals.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")


def main(argv: list[str]) -> int:
    cmd = argv[0] if argv else "layout"
    path = os.path.join(OUT, "layout.json")
    if cmd == "layout":
        g = build()
        outs = {path: layout_json(g), os.path.join(OUT, "README.md"): readme(g)}
        if "--check" in argv:
            stale = [p for p, t in outs.items() if not os.path.exists(p) or open(p, encoding="utf-8").read() != t]
            for p in stale:
                print(f"{os.path.relpath(p, ROOT)} is stale: run progression_canvas.py layout")
            print("layout.json and README.md are current" if not stale else "")
            return 1 if stale else 0
        os.makedirs(OUT, exist_ok=True)
        for p, t in outs.items():
            with open(p, "w", encoding="utf-8") as f:
                f.write(t)
            print(f"wrote {os.path.relpath(p, ROOT)}")
        return 0
    if cmd == "diff" and len(argv) > 1:
        board = _load(os.path.join(OUT, "board.json"))
        proposals = diff(grid_from_layout(path), board["bound"], _load(argv[1]))
        write_proposals(proposals)  # type: ignore[arg-type]
        print(f"{len(proposals)} proposal(s): docs/progression/canvas/proposals.md")
        return 0
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
