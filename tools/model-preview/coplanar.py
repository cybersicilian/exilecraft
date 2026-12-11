"""Coplanar-face geometry for Minecraft block and item models: find faces that z-fight, and separate them.

General over any list of model elements (the `elements` of a model JSON); no pack, mod or file knowledge here. Used by
`tools/pack-audit/zfight.py` (the audit and its `--fix`) and by the model generators (`works_kit.model`), so a
regenerated model comes out already separated.

Three kinds of hit:
- `coplanar`: two faces of one model on one plane, facing one way, overlapping by at least MIN_AREA px2, and not
  painting the same texel at every point (same texture, tint and position-fixed UV: a fight nobody can see).
- `boundary` (blocks only): a face on a block boundary facing into the block, so it shares the plane of the
  neighbour's outward face: an `up` face at y=0 lies on the floor's top.
- `spill` (blocks only): a flat element overhanging its block sideways (x or z); two of the block side by side put
  their overhangs on one plane. Not separable inside one model: answered by the blockstate (several heights picked by
  position) or by shrinking the element.

`separate` moves faces by DELTA px (1/320 of a block): invisible, and enough depth for the depth buffer at play range.
"""
from __future__ import annotations

EPS = 1e-4
MIN_AREA = 0.1  # px2; slivers smaller than this cannot be seen
DELTA = 0.05  # px a separated face moves
DIRS = {'down': (1, -1), 'up': (1, 1), 'north': (2, -1), 'south': (2, 1), 'west': (0, -1), 'east': (0, 1)}


def _box(el: dict) -> tuple[list[float], list[float]] | None:
    try:
        a, b = [float(v) for v in el['from']], [float(v) for v in el['to']]
    except (KeyError, TypeError, ValueError):
        return None
    return [min(x, y) for x, y in zip(a, b)], [max(x, y) for x, y in zip(a, b)]


def faces(elements: list):
    """(element index, direction, plane, rect in the plane, face, lo, hi) for each face of an unrotated element."""
    for i, el in enumerate(elements):
        if not isinstance(el, dict):
            continue
        rot = el.get('rotation')
        if isinstance(rot, dict) and abs(float(rot.get('angle', 0) or 0)) > EPS:
            continue
        box = _box(el)
        if box is None:
            continue
        lo, hi = box
        for d, face in (el.get('faces') or {}).items():
            if d not in DIRS or not isinstance(face, dict):
                continue
            axis, sign = DIRS[d]
            u, v = [a for a in range(3) if a != axis]
            yield i, d, hi[axis] if sign > 0 else lo[axis], (lo[u], hi[u], lo[v], hi[v]), face, lo, hi


def overlap(a, b) -> float:
    w = min(a[1], b[1]) - max(a[0], b[0])
    h = min(a[3], b[3]) - max(a[2], b[2])
    return w * h if w > EPS and h > EPS else 0.0


def _area(r) -> float:
    return (r[1] - r[0]) * (r[3] - r[2])


def auto_uv(d: str, lo: list, hi: list) -> tuple:
    """The UV the game derives from a face's position when the model gives none."""
    return {
        'down': (lo[0], 16 - hi[2], hi[0], 16 - lo[2]), 'up': (lo[0], lo[2], hi[0], hi[2]),
        'north': (16 - hi[0], 16 - hi[1], 16 - lo[0], 16 - lo[1]), 'south': (lo[0], 16 - hi[1], hi[0], 16 - lo[1]),
        'west': (lo[2], 16 - hi[1], hi[2], 16 - lo[1]), 'east': (16 - hi[2], 16 - hi[1], 16 - lo[2], 16 - lo[1]),
    }[d]


def _projected(face: dict, d: str, lo: list, hi: list) -> bool:
    if face.get('rotation'):
        return False
    uv = face.get('uv')
    return uv is None or (isinstance(uv, list) and len(uv) == 4 and
                          all(abs(float(x) - y) < EPS for x, y in zip(uv, auto_uv(d, lo, hi))))


def _invisible(f1, f2, d, lo1, hi1, lo2, hi2) -> bool:
    return (f1.get('texture') == f2.get('texture') and f1.get('tintindex') == f2.get('tintindex') and
            _projected(f1, d, lo1, hi1) and _projected(f2, d, lo2, hi2))


def _on_boundary(d: str, p: float) -> bool:
    sign = DIRS[d][1]
    return abs(p / 16 - round(p / 16)) < EPS / 16 and ((sign > 0 and p <= EPS) or (sign < 0 and p >= 16 - EPS))


def conflicts(elements: list) -> list[tuple]:
    """Each fighting pair: (i, j, direction, plane, area, the face to move: (element, direction, rect area))."""
    out, fs = [], list(faces(elements))
    for n, (i, d, p, r, f, lo, hi) in enumerate(fs):
        for j, d2, p2, r2, f2, lo2, hi2 in fs[n + 1:]:
            if j == i or d2 != d or abs(p - p2) > EPS or all(abs(x - y) < EPS for x, y in zip(r, r2)):
                continue
            area = overlap(r, r2)
            if area >= MIN_AREA and not _invisible(f, f2, d, lo, hi, lo2, hi2):
                out.append((i, j, d, p, area, j if _area(r2) <= _area(r) else i))
    return out


def check(elements: list, block: bool) -> list[str]:
    """Every z-fighting hit in one model's elements, as short readable lines."""
    hits = [f'coplanar: elements {i} and {j} share the {d} plane at {p:g} ({a:g} px2 overlap)'
            for i, j, d, p, a, _m in conflicts(elements)]
    if not block:
        return hits
    fs = list(faces(elements))
    hits += [f"boundary: element {i} {d} face lies on the block boundary at {p:g}, on the neighbour's face"
             for i, d, p, *_ in fs if _on_boundary(d, p)]
    hits += spills(fs)
    return hits


def spills(fs: list) -> list[str]:
    """Faces that meet the same face of a copy of the block next door (one block over along x and/or z): a flat
    element overhanging its block lands on the copy's plane. A staggered model (its overhang at heights that differ
    by side) passes."""
    hits = []
    for i, d, p, r, _f, lo, hi in fs:
        axis = DIRS[d][0]
        if abs(lo[axis] - hi[axis]) > EPS or all(-EPS <= lo[a] and hi[a] <= 16 + EPS for a in (0, 2)):
            continue
        u, v = [a for a in range(3) if a != axis]
        for dx in (-16, 0, 16):
            for dz in (-16, 0, 16):
                if axis != 1 and (dx if axis == 0 else dz):
                    continue  # a shift across the plane moves it off it
                if not (dx or dz):
                    continue
                shift = {0: dx, 1: 0, 2: dz}
                for j, d2, p2, r2, *_ in fs:
                    moved = (r2[0] + shift[u], r2[1] + shift[u], r2[2] + shift[v], r2[3] + shift[v])
                    if d2 == d and abs(p2 + shift[axis] - p) < EPS and overlap(r, moved) >= MIN_AREA:
                        hits.append(f'spill: element {i} ({d} plane at {p:g}) meets element {j} of the copy at '
                                    f'({dx}, {dz})')
                        break
                else:
                    continue
                break
            else:
                continue
            break
    return hits


def _move(el: dict, d: str, by: float) -> None:
    """Move the element's `d` face by `by` px along its outward normal (a flat element moves whole)."""
    axis, sign = DIRS[d]
    a, b = float(el['from'][axis]), float(el['to'][axis])
    flat = abs(a - b) < EPS
    for key in ('from', 'to'):
        c = list(el[key])
        mine = float(c[axis])
        if flat or (sign > 0 and mine == max(a, b)) or (sign < 0 and mine == min(a, b)):
            c[axis] = round(mine + sign * by, 4)
        el[key] = c


def separate(elements: list, block: bool = True, rounds: int = 8) -> list[str]:
    """Separate fighting faces in place: a boundary face moves DELTA into its block, and of two coplanar faces the
    smaller (the detail laid on the larger) moves DELTA outward, repeated until none fight. Returns what moved."""
    moved = []
    if block:
        for i, d, p, *_ in list(faces(elements)):
            if _on_boundary(d, p):
                _move(elements[i], d, DELTA)  # its normal points into the block: move along it
                moved.append(f'element {i} {d} face off the boundary at {p:g}')
    for _ in range(rounds):
        found = conflicts(elements)
        if not found:
            break
        done = set()
        for _i, _j, d, p, _a, m in found:
            axis = DIRS[d][0]
            box = _box(elements[m])
            key = (m, axis) if box and abs(box[0][axis] - box[1][axis]) < EPS else (m, d)  # a flat one moves once
            if key not in done:
                _move(elements[m], d, DELTA)
                done.add(key)
                moved.append(f'element {m} {d} face lifted off the plane at {p:g}')
    return moved
