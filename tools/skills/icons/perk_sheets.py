#!/usr/bin/env python3
"""Every skill's perks drawn whole by ChatGPT (Ian, 2026-12-04: "Yes, start them"), resumable sheet by sheet.

objects.json holds one object a perk ({skill: {perk: "a brass oil can with a red spout cap"}}); `pack` puts whole skills
on 6x5 sheets (a skill never splits, so its perks are drawn side by side and kept apart by outline) and writes each
sheet's prompt; `draw` asks ChatGPT (codex exec, image_gen) for every sheet that has no draft yet; `status` lists them.
A sheet once packed keeps its cells, so a redraw or a new skill never reshuffles drafted sheets. Then fit and ship:

    python3 tools/skills/icons/perk_sheets.py pack
    python3 tools/skills/icons/perk_sheets.py draw [-j 3] [sheet ...]     # missing drafts only, unless sheets are named
    python3 tools/skills/icons/perk_sheets.py status
    python3 tools/textures/whole_icons.py tools/skills/icons/whole_drafts/perks tools/skills/icons/whole
    python3 tools/skills/skill_icons.py && python3 tools/skills/skill_icons.py --check

A redraw: delete perks_NN_raw.png (or name the sheet to `draw`) and run `draw` again; edit objects.json and `pack` first
to change what a cell asks for (its prompt is rewritten, its cells stay).
"""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
DRAFTS = HERE / "whole_drafts" / "perks"
OBJECTS = DRAFTS / "objects.json"
SHEETS = DRAFTS / "sheets.json"
STYLE = ROOT / "docs" / "art" / "sprite-style-draft.png"
COLS, ROWS = 6, 5
MODEL = "gpt-6.1-sol"

HEAD = """Use your built-in image generation tool (image_gen) once to make ONE square 1024x1024 PNG, then copy the generated file to ./{raw} in the current directory and stop. Do not write code to draw it.

The attached image is the style guide: follow its drawing style. Draw Minecraft-style pixel-art item icons, as if each were a 16x16 item drawn by Mojang and enlarged with hard square pixels. Each icon is ONE whole object by itself, face on (a long thin thing lies on the diagonal), with a bold silhouette that fills about 85% of its cell and is told apart from every other icon by its outline alone; a one-pixel near-black outline; light from the top left; 4 to 6 clear shades per material in clean clusters; openings and insides a flat dark; a quiet body with one or two bright accents that are real parts of the object. No hands, bodies, faces, backgrounds, labels, text, letters, numbers or drop shadows. No gradients, dithering, noise or blur. Details few and at least two sprite pixels wide, so each still reads when reduced to 16x16.
Flat pure magenta #FF00FF background everywhere, no grid lines. {cols} columns by {rows} rows ({n} icons{empty}), every icon centred in its own equal cell, none touching a neighbour, in exactly the order listed.
These are perks, skills a character has learned by practice: draw them in warm, clean, honest colours.
Icons, left to right, top to bottom: {items}.
"""


def load(path: Path, default):
    return json.loads(path.read_text(encoding="utf-8")) if path.exists() else default


def save(path: Path, data) -> None:
    path.write_text(json.dumps(data, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")


def prompt(sheet: str, cells: list, objects: dict) -> str:
    items = []
    for i, cell in enumerate(c for c in cells if c):
        _, skill, perk = cell.split("/")
        items.append(f"{i + 1} {objects[skill][perk].rstrip('.')}")
    n, free = len(items), COLS * ROWS - len(items)
    empty = f"; the last {free} cells empty magenta" if free > 1 else "; the last cell empty magenta" if free else ""
    return HEAD.format(raw=f"{sheet}_raw.png", cols=COLS, rows=ROWS, n=n, empty=empty, items="; ".join(items))


def pack() -> int:
    objects = load(OBJECTS, {})
    sheets = load(SHEETS, {"_doc": "Perk sheets for tools/textures/whole_icons.py; packed by tools/skills/icons/perk_sheets.py."})
    placed = {c.split("/")[1] for k, s in sheets.items() if not k.startswith("_") for c in s["cells"] if c}
    todo = sorted((s for s in objects if s not in placed), key=lambda s: (-len(objects[s]), s))
    bins: list[list[str]] = []
    for skill in todo:   # first fit, largest skills first
        n = len(objects[skill])
        if n > COLS * ROWS:
            raise SystemExit(f"{skill}: {n} perks do not fit one sheet")
        for b in bins:
            if sum(len(objects[s]) for s in b) + n <= COLS * ROWS:
                b.append(skill)
                break
        else:
            bins.append([skill])
    nxt = 1 + max((int(k.split("_")[1]) for k in sheets if k.startswith("perks_")), default=0)
    for i, b in enumerate(bins):
        cells = [f"perk/{s}/{p}" for s in b for p in objects[s]]
        sheets[f"perks_{nxt + i:02d}"] = {"grid": [COLS, ROWS], "cells": cells + [None] * (COLS * ROWS - len(cells))}
    for name, spec in sheets.items():
        if not name.startswith("_"):
            missing = [c for c in spec["cells"] if c and c.split("/")[2] not in objects.get(c.split("/")[1], {})]
            if missing:
                raise SystemExit(f"{name}: no object written for {missing}")
            (DRAFTS / f"{name}_prompt.txt").write_text(prompt(name, spec["cells"], objects), encoding="utf-8")
    save(SHEETS, sheets)
    print(f"{len(bins)} new sheets; {sum(1 for k in sheets if not k.startswith('_'))} in all")
    return 0


def sheet_names() -> list[str]:
    return [k for k in load(SHEETS, {}) if not k.startswith("_")]


def draw_one(sheet: str) -> str:
    raw = DRAFTS / f"{sheet}_raw.png"
    log = DRAFTS / f".{sheet}.log"
    with (DRAFTS / f"{sheet}_prompt.txt").open() as stdin, log.open("w") as out:
        subprocess.run(["codex", "exec", "-m", MODEL, f"--image={STYLE}"], stdin=stdin, stdout=out, stderr=subprocess.STDOUT, cwd=DRAFTS)
    if raw.exists():
        log.unlink(missing_ok=True)
        return f"{sheet}: drawn"
    return f"{sheet}: no draft (see {log.relative_to(ROOT)})"


def draw(names: list[str], jobs: int) -> int:
    todo = names or [s for s in sheet_names() if not (DRAFTS / f"{s}_raw.png").exists()]
    with ThreadPoolExecutor(max_workers=jobs) as pool:
        for line in pool.map(draw_one, todo):
            print(line, flush=True)
    return 0


def status() -> int:
    names = sheet_names()
    done = [s for s in names if (DRAFTS / f"{s}_raw.png").exists()]
    print(f"{len(done)}/{len(names)} sheets drafted")
    for s in names:
        if s not in done:
            print("  waiting:", s)
    return 0


def main() -> int:
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    sub.add_parser("pack")
    d = sub.add_parser("draw")
    d.add_argument("-j", type=int, default=3)
    d.add_argument("sheets", nargs="*")
    sub.add_parser("status")
    a = ap.parse_args()
    DRAFTS.mkdir(parents=True, exist_ok=True)
    return pack() if a.cmd == "pack" else draw(a.sheets, a.j) if a.cmd == "draw" else status()


if __name__ == "__main__":
    sys.exit(main())
