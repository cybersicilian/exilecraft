"""The periodic table: where each element sits in the standard 18-column layout, and which page shows it.
Row 8 is free for invented elements (`fantasy`), so a game can extend the real table without moving it.

Independent of the wiki: give `table` element records (ChemLib's data/chemlib/elements.json shape: atomic_number,
abbreviation, name, matter_state, metal_type, color) and a function that finds a page for an element name.
Positions come from the atomic number alone, so a source that files the f-block under group 3 still lays out right.
"""
from __future__ import annotations

from typing import Callable, TypedDict

F_BLOCK = ((57, 71, 6), (89, 103, 7))  # lanthanides, actinides: (first, last, period); drawn on rows 10 and 11
FANTASY_ROW, FANTASY_COL = 8, 4         # invented elements: row 8, from column 4 (columns 1-3 hold its label)

# Families for charts grouped by role rather than by period (the star chart's sectors). Atomic numbers;
# whatever no family names is a working metal, and invented elements (z 0) are their own family.
FAMILIES = {
    "life": {1, 6, 7, 8, 15, 16},
    "earth": {2, 3, 4, 5, 9, 10, 11, 12, 13, 14, 17, 18, 19, 20, 32, 33, 34, 35, 36, 37, 38, 51, 52, 53, 54, 55, 56, 85, 86, 87, 88},
    "precious": {44, 45, 46, 47, 76, 77, 78, 79, 80} | set(range(57, 72)) | set(range(89, 104)),
}


class Element(TypedDict, total=False):
    z: int        # atomic number
    y: str        # symbol
    n: str        # name
    st: str       # matter state: solid, liquid, gas
    mt: str       # metal, metalloid, nonmetal
    col: str      # display colour, hex without '#'
    r: int        # grid row (1-7 periods, 8 invented elements, 10-11 f-block)
    c: int        # grid column (1-18)
    s: str        # slug of the page that shows it ('' when none)
    a: int | None  # act it can first be isolated in (or, when no ledger row isolates it, first appears in)
    fam: str      # family (life, earth, metal, precious, starfall)
    iso: bool     # False when no ledger row isolates it yet
    ex: list      # [slug, title] of up to 8 items it is in, simplest first
    # 'in' (how many item pages hold it) is set too; it is a keyword, so not declared here
    fan: bool     # invented (no atomic number)
    src: str      # where it comes from
    job: str      # what it does
    makes: str    # materials it makes


def family(z: int) -> str:
    """'life', 'earth', 'metal', 'precious' or, for an invented element (z 0), 'starfall'."""
    if z <= 0:
        return "starfall"
    return next((f for f, zs in FAMILIES.items() if z in zs), "metal")


def position(z: int) -> tuple[int, int]:
    """(row, column), 1-based, of element z in the 18-column table; rows 8-9 sit between it and the f-block."""
    for lo, hi, period in F_BLOCK:
        if lo <= z <= hi:
            return period + 4, z - lo + 3
    if z == 1:
        return 1, 1
    if z == 2:
        return 1, 18
    for period, start, end in ((2, 3, 10), (3, 11, 18)):
        if start <= z <= end:
            off = z - start
            return period, off + 1 if off < 2 else off + 11
    for period, start in ((4, 19), (5, 37)):
        if start <= z < start + 18:
            return period, z - start + 1
    for period, start in ((6, 55), (7, 87)):
        off = z - start
        if 0 <= off < 2:
            return period, off + 1
        if 17 <= off <= 31:
            return period, off - 13
    raise ValueError(f"no place for element {z}")


def table(records: list[dict], find: Callable[[str], tuple[str, int | None]]) -> list[Element]:
    """Elements in atomic-number order with grid positions and pages. `find(name)` returns (slug, act) or ('', None)."""
    out: list[Element] = []
    for e in sorted(records, key=lambda e: int(e.get("atomic_number", 0))):
        z = int(e.get("atomic_number", 0))
        if not 1 <= z <= 118:
            continue
        name = str(e.get("name", "")).replace("_", " ").title()
        r, c = position(z)
        slug, act = find(name)
        out.append({"z": z, "y": str(e.get("abbreviation", "")), "n": name, "st": str(e.get("matter_state", "")),
                    "mt": str(e.get("metal_type", "")), "col": str(e.get("color", "888888"))[-6:], "r": r, "c": c,
                    "s": slug, "a": act})
    return out


def fantasy(rows: list[list[str]], jobs: dict[str, list[str]], find: Callable[..., tuple[str, int | None]]) -> list[Element]:
    """Invented elements on row 8, in the order given. `rows`: [name and symbol ("Resonium Rs"), act, source,
    materials it makes, ...]; `jobs`: name -> [name, symbol, where from, what it does]. `find(*names)` -> (slug, act)."""
    out: list[Element] = []
    for i, r in enumerate(rows):
        if len(r) < 4:
            continue
        name, _, sym = r[0].strip().rpartition(" ")
        name, sym = (name, sym) if name else (r[0].strip(), r[0].strip()[:2])
        job = jobs.get(name, [])
        slug, _ = find(r[0].strip(), name)
        out.append({"z": 0, "y": sym, "n": name, "st": "", "mt": "fantasy", "col": "8a6cff", "r": FANTASY_ROW,
                    "c": FANTASY_COL + i, "s": slug, "a": int(r[1]) if r[1].strip().isdigit() else None, "fan": True,
                    "src": (job[2] if len(job) > 2 else r[2]).strip(), "job": job[3].strip() if len(job) > 3 else "",
                    "makes": r[3].strip()})
    return out


if __name__ == "__main__":  # self-check: every element gets a distinct cell inside the grid
    cells = {position(z) for z in range(1, 119)}
    assert len(cells) == 118 and all(1 <= r <= 11 and r not in (8, 9) and 1 <= c <= 18 for r, c in cells), "layout broken"
    assert position(26) == (4, 8) and position(79) == (6, 11) and position(118) == (7, 18) and position(57) == (10, 3)
    assert family(26) == "metal" and family(79) == "precious" and family(6) == "life" and family(14) == "earth" and family(0) == "starfall"
    print("ok: 118 elements, 118 cells")
