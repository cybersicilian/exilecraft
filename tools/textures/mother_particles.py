#!/usr/bin/env python3
"""The Mother's own particles (#3161, #2061: no vanilla stand-ins; docs/bosses/31-mother.md § The fight).

Her layer is Exile Core's (compat/vampirism/MotherFight), so her two particles are Exile Core's too, not a boss set of
Exile Frontier's (boss_particles.py):

- exile_core:mother/pulse  red sap motes climbing the roots to the remains that draws: a bead that swells and thins;
- exile_core:mother/lash   soil and root splinters where a lash will strike: a chip that tumbles and breaks up.

The sprites are pixeled here by hand from palette.json ramps (blood for the sap, wood for the root), 8 px a frame as
vanilla's are. Writes textures/particle/mother/<name>_<i>.png and particles/mother/<name>.json under Exile Core's
assets. Run with --check to compare the files on disk without writing.
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
RAMPS = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]

# A letter is a ramp and a step into it; '.' is clear.
LEGEND = {"a": ("blood", 1), "b": ("blood", 3), "c": ("blood", 5), "d": ("blood", 6),
          "w": ("wood", 0), "x": ("wood", 2), "y": ("wood", 4), "r": ("blood", 2)}

FRAMES = {
    "pulse": [
        ["........",
         "........",
         "...bb...",
         "..bccb..",
         "..bccb..",
         "...bb...",
         "........",
         "........"],
        ["........",
         "...bb...",
         "..bccb..",
         ".bcddcb.",
         ".bcddcb.",
         "..bccb..",
         "...ab...",
         "........"],
        ["........",
         "...b....",
         "..bcb...",
         "..bdcb..",
         "...bcb..",
         "...ab...",
         "....a...",
         "........"],
        ["........",
         "........",
         "...b....",
         "...cb...",
         "....b...",
         "....a...",
         "........",
         "........"],
    ],
    "lash": [
        ["........",
         "..x.....",
         "..xy....",
         ".wxyy...",
         "..wxyr..",
         "...wxr..",
         "....w...",
         "........"],
        ["........",
         ".....r..",
         "..xy....",
         "..wxy...",
         "...wx.r.",
         ".r..w...",
         "........",
         "........"],
        ["........",
         "......r.",
         "..x.....",
         "...xy...",
         "....w...",
         "r.......",
         "...r....",
         "........"],
    ],
}


def frame(rows: list[str]) -> bytes:
    assert len(rows) == 8 and all(len(r) == 8 for r in rows), rows
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            ramp, step = LEGEND[ch]
            h = RAMPS[ramp][step]
            img.putpixel((x, y), (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255))
    out = io.BytesIO()
    img.save(out, format="PNG")
    return out.getvalue()


def files() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}
    for name, frames in FRAMES.items():
        for i, rows in enumerate(frames):
            out[ASSETS / f"textures/particle/mother/{name}_{i}.png"] = frame(rows)
        desc = {"textures": [f"exile_core:mother/{name}_{i}" for i in range(len(frames))]}
        out[ASSETS / f"particles/mother/{name}.json"] = (json.dumps(desc, indent=2) + "\n").encode()
    return out


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="compare with the files on disk, write nothing")
    args = parser.parse_args()
    stale = 0
    for path, data in files().items():
        if args.check:
            if not path.exists() or path.read_bytes() != data:
                print(f"{path.relative_to(ROOT)}: out of date")
                stale += 1
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        print(f"wrote {path.relative_to(ROOT)}")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
