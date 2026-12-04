"""A softer part is cut round a firmer one worn with it, so nothing passes through anything (docs/characters.md, Boxes).

Each slot of the look kit has a firmness (`FIRM` in sleepers.py): hair, then beards, worn clothes (`CLOTHES`), tails,
backs, faces, ears and horns. A firmer part is never buried in a softer one on the same bone (or on the head and body,
which share the neck as their pivot): the softer box is split round the firmer box's bounds and on out to its own
surface, away from the middle of its own bone, so an ear stands in a parting of the hair or a brim instead of vanishing
into an afro, a horn rises out of a gap, and long hair stops at a collar. The pieces keep their texels where they were, and the walls the cut leaves
take the texels of the box's face that looks the same way.
WornMesh.java carves the same: keep the two alike.
"""
from __future__ import annotations

import math

MIN_CUT = 0.1  # a box that passes less than this far into another is left whole
CLOTHES = 3  # a worn garment's firmness: over hair and beards, under tails, backs, faces, ears and horns (LookKit.CLOTHES_FIRM)
OUT = 64  # how far a parting runs out: past any box
# each bone's middle and half size, in its own pixels (the vanilla model's)
BONES = {"head": ((0, -4, 0), (4, 4, 4)), "body": ((0, 6, 0), (4, 6, 2)), "right_arm": ((-1, 4, 0), (2, 6, 2)),
         "left_arm": ((1, 4, 0), (2, 6, 2)), "right_leg": ((0, 6, 0), (2, 6, 2)), "left_leg": ((0, 6, 0), (2, 6, 2))}


def turned(p, pivot, turn, back=False):
    """A point turned about a pivot by degrees about x, then y, then z (or, `back`, undone)."""
    x, y, z = (c - q for c, q in zip(p, pivot))
    ax, ay, az = (math.radians(-t if back else t) for t in turn)

    def rx(x, y, z): return x, y * math.cos(ax) - z * math.sin(ax), y * math.sin(ax) + z * math.cos(ax)
    def ry(x, y, z): return x * math.cos(ay) + z * math.sin(ay), y, -x * math.sin(ay) + z * math.cos(ay)
    def rz(x, y, z): return x * math.cos(az) - y * math.sin(az), x * math.sin(az) + y * math.cos(az), z

    for r in ((rz, ry, rx) if back else (rx, ry, rz)):
        x, y, z = r(x, y, z)
    return x + pivot[0], y + pivot[1], z + pivot[2]


def _cube(c: dict):
    size = c["size"]
    g = c.get("grow", (0, 0, 0))
    return size, g, c["at"], c.get("pivot", (0, 0, 0)), c.get("turn", (0, 0, 0))


def faces(w: int, h: int, d: int, u: int, v: int):
    """A box's faces as WornMesh.Box.faces has them: texture corner and size, origin, steps along u and v, normal."""
    y = v + d
    return (((u, y, d, h), (0, 0, d), (0, 0, -1), (0, 1, 0), (-1, 0, 0)),
            ((u + d, y, w, h), (0, 0, 0), (1, 0, 0), (0, 1, 0), (0, 0, -1)),
            ((u + d + w, y, d, h), (w, 0, 0), (0, 0, 1), (0, 1, 0), (1, 0, 0)),
            ((u + 2 * d + w, y, w, h), (w, 0, d), (-1, 0, 0), (0, 1, 0), (0, 0, 1)),
            ((u + d, v, w, d), (0, 0, d), (1, 0, 0), (0, 0, -1), (0, -1, 0)),
            ((u + d + w, v, w, d), (0, h, d), (1, 0, 0), (0, 0, -1), (0, 1, 0)))


def meets(b: str, o: str) -> bool:
    """Whether boxes on bones `b` and `o` are cut round each other: the same bone, or the head and body (WornMesh.Bone.meets)."""
    return b == o or {b, o} <= {"head", "body"}


def parting(a: dict, bone: str):
    """Firmer box `a`'s bounds, run out away from the middle of `bone` (the softer box's) along the side it stands from."""
    asize, ag, aat, apivot, aturn = _cube(a)
    pts = [turned((x + aat[0], y + aat[1], z + aat[2]), apivot, aturn)
           for x in (-ag[0], asize[0] + ag[0]) for y in (-ag[1], asize[1] + ag[1]) for z in (-ag[2], asize[2] + ag[2])]
    lo = [min(p[k] for p in pts) for k in range(3)]
    hi = [max(p[k] for p in pts) for k in range(3)]
    mid, half = BONES[bone]
    off = [((lo[k] + hi[k]) / 2 - mid[k]) / half[k] for k in range(3)]
    k = max(range(3), key=lambda i: abs(off[i]))
    if off[k] > 0:
        hi[k] = OUT
    else:
        lo[k] = -OUT
    return lo, hi


def hole(c: dict, a: dict):
    """Where firmer box `a`'s parting lies in box `c`'s own frame (grown, before its turn), as [lo, hi], or None."""
    size, g, at, pivot, turn = _cube(c)
    plo, phi = parting(a, c["bone"])
    pts = []
    for x in (plo[0], phi[0]):
        for y in (plo[1], phi[1]):
            for z in (plo[2], phi[2]):
                p = turned((x, y, z), pivot, turn, back=True)
                pts.append(tuple(p[k] - at[k] for k in range(3)))
    lo = [max(min(p[k] for p in pts), -g[k]) for k in range(3)]
    hi = [min(max(p[k] for p in pts), size[k] + g[k]) for k in range(3)]
    return (lo, hi) if all(hi[k] - lo[k] >= MIN_CUT for k in range(3)) else None


def cut(piece, h):
    """A box less a hole: up to six boxes, slabs along x, then y, then z."""
    lo, hi = piece
    ilo = [max(lo[k], h[0][k]) for k in range(3)]
    ihi = [min(hi[k], h[1][k]) for k in range(3)]
    if any(ihi[k] - ilo[k] < MIN_CUT for k in range(3)):
        return [piece]
    out, rlo, rhi = [], list(lo), list(hi)
    for k in range(3):
        if ilo[k] > rlo[k]:
            out.append((list(rlo), [*rhi[:k], ilo[k], *rhi[k + 1:]]))
            rlo[k] = ilo[k]
        if ihi[k] < rhi[k]:
            out.append(([*rlo[:k], ihi[k], *rlo[k + 1:]], list(rhi)))
            rhi[k] = ihi[k]
    return out


def pieces(c: dict, around: list[dict]):
    """Box `c` cut round every firmer box its bone meets; None when nothing touches it."""
    holes = [h for a in around if meets(c["bone"], a["bone"]) and (h := hole(c, a))]
    if not holes:
        return None
    size, g, *_ = _cube(c)
    out = [([-g[0], -g[1], -g[2]], [size[k] + g[k] for k in range(3)])]
    for h in holes:
        out = [p for piece in out for p in cut(piece, h)]
    return out


def quads(c: dict, around: list[dict]):
    """The faces of box `c` on its bone, cut round `around`: (corners, texel corners, normal) each."""
    size, g, at, pivot, turn = _cube(c)
    w, h, d = size
    boxes = pieces(c, around)
    if boxes is None:
        boxes = [([-g[0], -g[1], -g[2]], [size[k] + g[k] for k in range(3)])]
    for lo, hi in boxes:
        for (u, v, fw, fh), origin, du, dv, normal in faces(w, h, d, *c["uv"]):
            pts, uvs = [], []
            for a, b in ((0, 0), (1, 0), (1, 1), (0, 1)):
                q = []
                for k in range(3):
                    if normal[k]:
                        q.append(hi[k] if normal[k] > 0 else lo[k])
                    elif du[k]:
                        q.append((lo[k] if du[k] > 0 else hi[k]) + du[k] * a * (hi[k] - lo[k]))
                    else:
                        q.append((lo[k] if dv[k] > 0 else hi[k]) + dv[k] * b * (hi[k] - lo[k]))
                # back from grown to the box's own pixels, then onto the face's texels
                p = [(q[k] + g[k]) / (1 + 2 * g[k] / size[k]) if size[k] else q[k] for k in range(3)]
                rel = [p[k] - origin[k] for k in range(3)]
                uvs.append((u + sum(rel[k] * du[k] for k in range(3)), v + sum(rel[k] * dv[k] for k in range(3))))
                pts.append(turned(tuple(q[k] + at[k] for k in range(3)), pivot, turn))
            yield pts, uvs, turned(normal, (0, 0, 0), turn)
