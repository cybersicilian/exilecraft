"""The geode by the Wake Road (Exile Frontier, Ian 2026-12-02): depleted Resonance crystal, merged into the design
table by build_families.py; and the lit crystal that lights the Foundry's deep (#2833).

Resonance is the pack's one blue-white glow; this crystal has given all of it up. It is drawn on the
`spent_resonance` ramp, the Resonance hue drained to slate, and nothing in it glows:

- the block: broken facets as vanilla's amethyst block has, each lit by its own angle, joined by dark seams, lit
  along their top-left edges, with two hairline cracks where the crystal went dead;
- the cluster (cross model): three pointed spires from a common foot, each with a lit left face, a mid face and a
  shadowed right face, the tallest upright in the middle and rimmed on its shadow side, the others leaning out.
"""
from __future__ import annotations

import numpy as np

from pixel_style import Canvas, bevel, cells, clumps, crack, rng, stamp

RAMP = "spent_resonance"
LIT = "resonance"  # the pack's one blue-white glow, the depleted crystal's hue before it was spent

CLUSTER = [  # 'k' rim (shadow side), 'd' shadowed face, 'c' mid face, 'h' lit face, 'g' a last dull glint
    "................",
    ".......h........",
    "......hck.......",
    "......hcdk......",
    "......hcdk......",
    "......gcdk......",
    "h.....gcdk......",
    "gc....hcdk......",
    "hcd...hcdk.....h",
    ".hcd..hcdk....hc",
    "..hcd.hcdk...hcd",
    "...hcdhcdk..hcd.",
    "....hchcdk.hcd..",
    ".....hhcdkhcd...",
    "......hcdkhc....",
    "......hcdkh.....",
]


def depleted_resonance_crystal(seed=211):
    c = Canvas(RAMP, 3)
    label, seams = cells(seed, 9)
    r = rng(seed)
    for u in np.unique(label[label > 0]):
        facet = label == u
        c.set(facet, int(r.choice([2, 3, 3, 4, 4, 5])))
    noise = clumps(seed + 1, [-1, 0, 1], [1, 4, 1])
    c.idx = np.where(label > 0, np.clip(c.idx + noise, 2, 5), c.idx)
    c.set(seams, 1)
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=1, hi=6)
    crack(c, [(3, 2), (5, 5), (5, 8), (7, 10)], groove=0)
    crack(c, [(12, 9), (11, 12), (13, 14)], groove=0)
    return c, None


def lit_resonance_crystal(seed=211):
    """The same crystal with its Resonance still in it (the Foundry's deep vents and the Descent chamber, #2833): the
    depleted block's facets on the `resonance` ramp, whole (no dead cracks), every facet glowing and the seams dark."""
    c = Canvas(LIT, 3)
    label, seams = cells(seed, 9)
    r = rng(seed)
    for u in np.unique(label[label > 0]):
        c.set(label == u, int(r.choice([3, 4, 4, 5, 5])))
    noise = clumps(seed + 1, [-1, 0, 1], [1, 4, 1])
    c.idx = np.where(label > 0, np.clip(c.idx + noise, 3, 5), c.idx)
    c.set(seams, 1)
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=2, hi=6)
    return c, label > 0


def depleted_resonance_cluster():
    c = Canvas(RAMP, 0)
    m = stamp(CLUSTER)
    c.clear(~(m["k"] | m["d"] | m["c"] | m["h"] | m["g"]))
    c.set(m["k"], 1)
    c.set(m["d"], 2)
    c.set(m["c"], 3)
    c.set(m["h"], 5)
    c.set(m["g"], 6)
    foot = np.zeros_like(m["k"])
    foot[15, :] = True
    c.shift(foot & (m["d"] | m["c"] | m["h"]), -1, 1)  # where the spires meet the rock, in their own shadow
    return c, None


DESIGNS = {
    "depleted_resonance_crystal": depleted_resonance_crystal,
    "depleted_resonance_cluster": depleted_resonance_cluster,
    "lit_resonance_crystal": lit_resonance_crystal,
}
