#!/usr/bin/env python3
"""Chipped groups for the stones Chipped has no group for (#2506, decor.csv mechanic:chipped_our_stones).

    python3 tools/progression/generators/decor/gen_chipped_stones.py           # write
    python3 tools/progression/generators/decor/gen_chipped_stones.py --check   # fail if stale or a member is unknown

The vanilla work blocks are cut, so the stonecutter no longer turns a palette stone into its cut, brick and pillar
looks; a Chipped table does (any bench, like the looks groups). Each stone below gets one item tag
`chipped:exile/stone/<stone>` holding its full-block looks (raw, cut, polished, bricks, small bricks, layered, pillar,
Bits 'n' Bobs tiles), and one bench recipe (data/chipped/recipe/exile/stones.json) lists every group. Slabs, stairs
and walls stay crafted from their block. Our own stones (Foundry, forge, petrified wood, chalk) keep their groups in
their mods (exile_frontier, exile_wilderness: data/<mod>/tags/item/chipped/); the vanilla stones keep Chipped's own.

Members come from the naming rules below. With the content index (pack-run/content-index, or EXILE_INDEX) a member
the pack does not have is dropped, and one in c:hidden_from_recipe_viewers is never written; without the index the
rules are written as they are, each entry `required: false` so a missing block never breaks the tag.

The hod (Curios `curios:hod`, Exile Core) takes every group: a group with no line there gets one, after the last
stone line, in the tag's own one-entry-per-line form (#2819). Lines are only added, never removed, so a group the
content index drops keeps its harmless `required: false` line.
"""
from __future__ import annotations

import glob
import json
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
DP = ROOT / "datapacks/exile-progression/data"
TAGS = DP / "chipped/tags/item/exile/stone"
RECIPE = DP / "chipped/recipe/exile/stones.json"
HIDDEN = DP / "c/tags/item/hidden_from_recipe_viewers.json"
INDEX = Path(os.environ.get("EXILE_INDEX", ROOT / "pack-run/content-index"))
COND = [{"type": "neoforge:mod_loaded", "modid": "chipped"}]
HOD = ROOT / "mods/exile-core/src/main/resources/data/curios/tags/item/hod.json"
STONE_TAG = "#chipped:exile/stone/"

# Create's palette (create:<s>, cut, polished cut, cut bricks, small bricks, layered, pillar) and Bits 'n' Bobs' tiles.
PALETTE = ["{ns}:{s}", "{ns}:cut_{s}", "{ns}:polished_cut_{s}", "{ns}:cut_{s}_bricks", "{ns}:small_{s}_bricks",
           "{ns}:layered_{s}", "{ns}:{s}_pillar"]
STONES = {
    "asurine": ("create", True), "crimsite": ("create", True), "limestone": ("create", True),
    "ochrum": ("create", True), "scorchia": ("create", True), "scoria": ("create", True),
    "veridium": ("create", True),
    "gabbro": ("dndecor", False), "dolomite": ("dndecor", False),   # Design n' Decor's palette stones
    "breccia": ("dndesires", False),                                # Create: Dreams & Desires'
}
# Stones whose mods name their looks their own way (#581): the clean full-block looks only. Cobbled, cracked and
# mossy forms stay out (smelting, weathering and moss make them). Meadow's limestone joins Create's group: one stone.
EXTRA = {
    "cragstone": ["bloomingnature:cragstone", "bloomingnature:polished_cragstone", "bloomingnature:cragstone_bricks",
                  "bloomingnature:chiseled_cragstone"],
    "laterit": ["bloomingnature:laterit", "bloomingnature:laterit_bricks", "bloomingnature:chiseled_laterit"],
    "marlstone": ["bloomingnature:marlstone", "bloomingnature:marlstone_bricks", "bloomingnature:chiseled_marlstone"],
    "slate": ["bloomingnature:slate", "bloomingnature:slate_bricks", "bloomingnature:chiseled_slate"],
    "travertin": ["bloomingnature:travertin", "bloomingnature:travertin_bricks", "bloomingnature:chiseled_travertin"],
    "alpine_gneiss": ["alpinewhispers:alpine_gneiss", "alpinewhispers:alpine_gneiss_bricks",
                      "alpinewhispers:layered_alpine_gneiss_bricks"],
    "limestone": ["meadow:limestone", "meadow:polished_limestone", "meadow:limestone_bricks",
                  "meadow:chiseled_limestone"],
}


# Our own looks of Create's stones (#2932, exile-wilderness block/PaletteStones): the shingles and chiseled blocks join
# the stone's group. Cobbled, cracked and mossy stay out, as above. Read from the Java, so only what is registered.
OURS = ["exile_wilderness:{s}_shingles", "exile_wilderness:chiseled_{s}"]
OURS_JAVA = ROOT / "mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/block/PaletteStones.java"


def ours(stone: str) -> list[str]:
    java = OURS_JAVA.read_text(encoding="utf-8") if OURS_JAVA.exists() else ""
    ids = [p.format(s=stone) for p in OURS]
    return [i for i in ids if f'"{i.split(":", 1)[1]}"' in java]


def known_items() -> set[str] | None:
    files = glob.glob(str(INDEX / "*.json"))
    if not files:
        return None
    out: set[str] = set()
    for f in files:
        try:
            items = json.load(open(f, encoding="utf-8")).get("items") or []
        except (OSError, ValueError):
            continue
        out.update(i if isinstance(i, str) else i.get("id", "") for i in items)
    return out


def hidden() -> set[str]:
    values = json.load(open(HIDDEN, encoding="utf-8"))["values"]
    return {v if isinstance(v, str) else v["id"] for v in values}


def groups() -> dict[str, list[str]]:
    have, gone = known_items(), hidden()
    out = {}
    for stone in {**STONES, **EXTRA}:
        ids = []
        if stone in STONES:
            ns, tiles = STONES[stone]
            ids = [p.format(ns=ns, s=stone) for p in PALETTE] + ([f"bits_n_bobs:{stone}_tiles"] if tiles else [])
        ids += EXTRA.get(stone, [])
        out[stone] = [i for i in ids if i not in gone and (have is None or i in have)] + ours(stone)
    return out


def files() -> dict[Path, dict]:
    out: dict[Path, dict] = {}
    for stone, ids in groups().items():
        if len(ids) < 2:
            continue   # one look is no group
        out[TAGS / f"{stone}.json"] = {"values": [{"id": i, "required": False} for i in ids]}
    out[RECIPE] = {"neoforge:conditions": COND, "type": "chipped:workbench",
                   "ingredients": [{"tag": f"chipped:exile/stone/{p.stem}"} for p in sorted(out) if p != RECIPE]}
    return out


def hod_text(written: dict[Path, dict]) -> str:
    """The hod tag's text with a line for every stone group in `written`, the rest of the file as it is."""
    text = HOD.read_text(encoding="utf-8")
    have = {v if isinstance(v, str) else v["id"] for v in json.loads(text)["values"]}
    missing = [f"{STONE_TAG}{p.stem}" for p in sorted(written) if p.parent == TAGS]
    missing = [t for t in missing if t not in have]
    if not missing:
        return text
    lines = text.split("\n")
    at = max((i for i, line in enumerate(lines) if f'"{STONE_TAG}' in line), default=None)
    if at is None:   # no stone line yet: after the list's last entry, the line before its closing bracket
        at = max(i for i, line in enumerate(lines) if line.strip() == "]") - 1
    indent = lines[at][: len(lines[at]) - len(lines[at].lstrip())]
    last = not lines[at].rstrip().endswith(",")
    if last:
        lines[at] = lines[at].rstrip() + ","
    new = [f'{indent}{{"id": "{t}", "required": false}},' for t in missing]
    if last:
        new[-1] = new[-1][:-1]
    return "\n".join(lines[: at + 1] + new + lines[at + 1:])


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for path, doc in files().items():
        text = json.dumps(doc, indent=2) + "\n"
        if check:
            if not path.exists() or path.read_text(encoding="utf-8") != text:
                stale.append(str(path.relative_to(ROOT)))
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")
    hod = hod_text(files())
    if hod != HOD.read_text(encoding="utf-8"):
        if check:
            stale.append(str(HOD.relative_to(ROOT)))
        else:
            HOD.write_text(hod, encoding="utf-8")
    n = sum(len(v) for v in groups().values())
    print(f"{len(groups())} stones, {n} looks; {len(stale)} stale")
    for s in stale:
        print("  stale:", s)
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
