"""The font's invariants: every glyph legible at its cell, no two alike, every word of the language writable."""
from __future__ import annotations

from itertools import combinations

from glyphs import distance, fused
from structures import FIGURE_CHARS, Script
from write import bounds, glyphs


def check(s: Script) -> tuple[list[str], dict]:
    bad: list[str] = []
    table = glyphs(s)
    units = s.units
    top, base, cw, ch = bounds(s)
    if s.grid.cell > 16:
        bad.append(f"cell {s.grid.cell} px is over 16")
    for u in units:
        if not u.px:
            bad.append(f"{u.label!r} is empty")
        elif fused(u.px, s.grid.weight):
            bad.append(f"{u.label!r} has strokes run together")
        if any(y > base for _, y in u.px):
            bad.append(f"{u.label!r} drops below the baseline")
    closest = (99, "", "")
    for a, b in combinations(units, 2):
        dd = distance(a.px, b.px)
        if dd < closest[0]:
            closest = (dd, a.label, b.label)
        if dd < 2:
            bad.append(f"{a.label!r} and {b.label!r} differ by {dd} pixel(s)")
    if len({u.char for u in units}) != len(units):
        bad.append("two units share a character")
    missing: dict[str, str] = {}
    for w in s.inv.words:
        for c in s.spell(w):
            if c not in table and c != " ":
                missing.setdefault(c, w)
    for c, w in missing.items():
        bad.append(f"{c!r} (U+{ord(c):04X}) in {w!r} has no glyph")
    for n in range(s.inv.base):
        if FIGURE_CHARS[n] not in table:
            bad.append(f"no figure for {n}")
    stats = {"glyphs": len(units), "characters": len(table), "words": len(s.inv.words),
             "closest": f"{closest[1]!r}/{closest[2]!r}: {closest[0]} px", "cell": f"{cw}x{ch}"}
    return bad, stats
