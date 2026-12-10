#!/usr/bin/env python3
"""Scenery blocks above their place's act, swapped in the templates that place them (#3115).

    python3 tools/structures/act_leaks.py [--run PACK_RUN] [--check]

Exile Core's structure rewrites swap blocks the ledger cuts, but nothing holds a kept block to the act of the place it
stands in, so an Act 0 desert ruin could hand out an Act 2 gold block and Create LTAB's cave rig five Act 1 drills.
Each entry below names templates and the block they should place instead, chosen to keep the look: honeycomb blocks
for the gold trim (same yellow, Act 0), andesite casing for the rig's drills (the rig stripped of its heads). The
templates are read from the pack's jars and written, changed only there, as data-pack overrides
(datapacks/exile-progression/data/NS/structure/...) through nbt_patch, which keeps every other tag as it was.
--check exits 1 when an override is missing or differs from what a run would write.
"""
from __future__ import annotations

import os
import sys
import zipfile
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from nbt_patch import Template  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
DP = ROOT / "datapacks" / "exile-progression" / "data"

# (jar prefix, template paths in the jar, block placed, block that replaces it)
LEAKS = [
    ("AdditionalStructures-", ["data/additionalstructures/structure/" + n + ".nbt" for n in
                               ("sphinx", "pyramid_2", "desert_pillars_2", "villager_statue_1", "villager_statue_4",
                                "villager_statue_5")], "minecraft:gold_block", "minecraft:honeycomb_block"),
    ("trek-", ["data/trek/structure/overworld/common/small_desert_ruins.nbt"],
     "minecraft:gold_block", "minecraft:honeycomb_block"),
    ("create_ltab-", ["data/create_ltab/structure/cave_ruins/cave_ruin3.nbt",
                      "data/create_ltab/structures/cave_ruins/cave_ruin3.nbt"],
     "create:mechanical_drill", "create:andesite_casing"),
]


def jar(run: Path, prefix: str) -> Path:
    for side in ("server", "client"):
        for f in sorted((run / side / "mods").glob(prefix + "*.jar")):
            return f
    raise SystemExit(f"no {prefix}*.jar in {run}")


def patched(raw: bytes, old: str, new: str) -> tuple[bytes, int]:
    t = Template(raw)
    n = 0
    for i in t.find_states(old):
        t.set_state(i, new, None)
        n += 1
    return t.pack(), n


def main(argv: list[str]) -> int:
    run = Path(argv[argv.index("--run") + 1]) if "--run" in argv else ROOT / "pack-run"
    check = "--check" in argv
    bad = 0
    for prefix, paths, old, new in LEAKS:
        z = zipfile.ZipFile(jar(run, prefix))
        for p in paths:
            out_bytes, n = patched(z.read(p), old, new)
            out = DP / p[len("data/"):]
            if check:
                if not out.exists() or out.read_bytes() != out_bytes:
                    print(f"stale: {out.relative_to(ROOT)}")
                    bad = 1
                continue
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(out_bytes)
            print(f"{out.relative_to(ROOT)}: {old} -> {new} ({n} palette state(s))")
    return bad


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
