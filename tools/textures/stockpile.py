#!/usr/bin/env python3
"""Roped stockpiles (Exile Core, #271): the stick post, its rope, the tally board and the trodden floor.

Act 0 and hand-made, drawn by pixel_style's block rules from palette.json's ramps (no outlines, mid shades dominant,
lit from the top-left):
- stick_post (block): a cut stick with its bark on, a pale knot scar, and a rope groove worn round it at the rope's
  height (the model's side UV is x 7-8, v 3-16; the rope sits at v 4). stick_post_top: the cut end, pith and a ring.
- stockpile_rope (entity): twisted twine, the strands running across the rope (u) as it runs along (v).
- tally_slate: a dark slate face with the ghosts of rubbed-out chalk; tally_chalk: soft chalk for the marks;
  tally_frame: the board's split-wood frame. The renderer samples these at about a texel per four slate units.
- stockpile_floor: trodden earth with straw, partly clear so the ground shows through (drawn at alpha 150).

    python3 tools/textures/stockpile.py [--check]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops

sys.path.insert(0, str(Path(__file__).resolve().parent))
from pixel_style import N, Canvas, clumps, rings, rng, streaks  # noqa: E402

HERE = Path(__file__).resolve().parent
TEX = HERE.parents[1] / "mods/exile-core/src/main/resources/assets/exile_core/textures"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
X, Y = np.mgrid[0:N, 0:N][::-1]


def stick_post() -> Canvas:
    c = Canvas("wood", 3)
    c.set(np.ones((N, N), bool), streaks(7601, 0, [1, 2, 3, 4], [2, 3, 3, 1], run=(2, 4)))  # bark, furrowed lengthwise
    c.set(X == 7, np.minimum(c.idx + 1, 4))                                           # the lit side of the stick
    c.set((X == 8) & (c.idx > 1), c.idx - 1)
    c.set((Y == 9) & (X == 7), 5)                                                     # a knot scar
    c.set((Y == 10) & (X == 7), 4)
    c.set((Y == 10) & (X == 8), 2)
    c.set(Y == 4, 1)                                                                  # the rope groove
    c.set((Y == 3) & (X == 7), 4)
    c.set((Y == 5) & (X == 8), 2)
    return c


def stick_post_top() -> Canvas:
    """Sawn end: pale pith in the middle (the post shows x 7-8), growth rings out to a bark rim (the stake shows more)."""
    c = Canvas("wood", 4)
    r = rings(7.5, 7.5, p=2)
    c.set(np.floor(r) % 2 == 1, 3)
    c.set(r < 1.0, np.where(X + Y < 15, 5, 4))
    c.set(r > 6.6, 1)
    c.set((r > 6.6) & (X + Y < 12), 2)
    return c


def rope() -> Canvas:
    c = Canvas("rope", 3)
    phase = (X + Y) % 4  # strands spiral across the rope as it runs along v
    c.idx[:] = np.choose(phase, [5, 4, 3, 1])
    c.set((phase == 2) & (rng(7701).random((N, N)) < 0.25), 2)
    return c


def slate() -> Canvas:
    c = Canvas("steel", 1)
    c.set(np.ones((N, N), bool), clumps(7801, [0, 1, 2], [2, 6, 2], grain=1.5))
    smudge = clumps(7802, [0, 1], [8, 2], grain=2.5) == 1  # chalk rubbed out, a ghost of old tallies
    c.set(smudge & (c.idx >= 1), 2)
    c.set(smudge & (c.idx == 2) & (rng(7803).random((N, N)) < 0.3), 3)
    return c


def chalk() -> Canvas:
    c = Canvas("salt", 3)
    c.set(np.ones((N, N), bool), clumps(7901, [2, 3, 4], [2, 5, 3], grain=0.5))
    return c


def frame() -> Canvas:
    c = Canvas("wood", 3)
    c.set(np.ones((N, N), bool), streaks(8001, 1, [2, 3, 4], [2, 5, 3], run=(3, 8)))  # split boards, grain along
    c.set(Y % 8 == 7, 1)
    return c


def floor() -> Canvas:
    c = Canvas("raw_clay", 1)
    c.set(np.ones((N, N), bool), clumps(8101, [0, 1, 2], [3, 4, 3], grain=1.0))
    straw = (rng(8102).random((N, N)) < 0.07)
    straw = straw | np.roll(straw, 1, 1)
    c.set(straw, 4, "rope")
    c.clear(clumps(8103, [0, 1], [4, 6], grain=1.5) == 0)  # bare patches let the ground show
    return c


TEXTURES = {"block/stick_post": stick_post, "block/stick_post_top": stick_post_top,
            "entity/stockpile_rope": rope, "entity/tally_slate": slate, "entity/tally_chalk": chalk,
            "entity/tally_frame": frame, "entity/stockpile_floor": floor}


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for name, fn in TEXTURES.items():
        img, path = fn().render(RAMPS), TEX / f"{name}.png"
        if not check:
            img.save(path)
        elif not path.exists() or ImageChops.difference(Image.open(path).convert("RGBA"), img).getbbox():
            stale.append(name)
    if stale:
        print("stale:", ", ".join(stale))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
