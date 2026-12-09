"""Meshes to a block grid: surface sampling at sub-block resolution, inside/outside, and block shapes from sub-cells.

General, no pack names. Each block is split into `SUB`^3 cells (SUB = 2): a block whose eight cells are all filled is
a full block, the bottom four a bottom slab, the bottom four and two top cells on one side a stair facing that side,
a thin upright run of cells a post (a wall block), and so on (`SHAPES`). That is what turns a generated mesh's slopes,
ledges and pillars into stairs, slabs and walls rather than a staircase of cubes.

Needs numpy and scipy.
"""
from __future__ import annotations

from dataclasses import dataclass

import numpy as np
from scipy import ndimage

from mesh_io import Part, colours

SUB = 2
CHUNK = 400_000  # triangles per batch while sampling


@dataclass
class Shape:
    kind: str  # "air", "full", "slab", "stairs", "post"
    half: str = "bottom"  # slab: bottom/top; stairs: bottom/top
    facing: str = ""  # stairs: the side of the high step


def _shape(code: int) -> Shape:
    cells = [(dx, dy, dz) for dx in (0, 1) for dy in (0, 1) for dz in (0, 1) if code >> (dx | dy << 1 | dz << 2) & 1]
    n = len(cells)
    low = [c for c in cells if c[1] == 0]
    high = [c for c in cells if c[1] == 1]
    if n == 0:
        return Shape("air")
    if n == 8:
        return Shape("full")
    for full, part, half in ((low, high, "bottom"), (high, low, "top")):
        if len(full) == 4 and not part:
            return Shape("slab", half)
        if len(full) == 4 and len(part) == 2:
            xs = {c[0] for c in part}
            zs = {c[2] for c in part}
            if len(xs) == 1:
                return Shape("stairs", half, "east" if xs.pop() else "west")
            if len(zs) == 1:
                return Shape("stairs", half, "south" if zs.pop() else "north")
    if n >= 4 and low and high:
        return Shape("full")
    if n >= 5:
        return Shape("full")
    if low and high:
        return Shape("post")
    if n >= 2:
        return Shape("slab", "bottom" if low else "top")
    return Shape("air")


SHAPES = [_shape(code) for code in range(256)]


@dataclass
class Grid:
    """What the mesh fills, in blocks: `codes` (X, Y, Z) uint8 sub-cell masks, `rgb` the surface colour of the blocks
    the mesh's surface passes through (sparse: `surface` linear indices, `rgb` (k, 3)), and `carve` the inside left
    empty by a shell (to be air)."""
    size: tuple[int, int, int]
    codes: np.ndarray
    surface: np.ndarray
    rgb: np.ndarray
    carve: np.ndarray


def _sample(part: Part, xf: tuple[float, np.ndarray], step: float):
    """Points on every triangle no further than `step` apart (in blocks), each nudged a little behind its face (so a
    face lying on a block boundary colours the block it bounds): (k, 3) positions and (k, 3) colours."""
    scale, offset = xf
    tris = part.tris * scale + offset
    normal = np.cross(tris[:, 1] - tris[:, 0], tris[:, 2] - tris[:, 0])
    normal /= np.maximum(np.linalg.norm(normal, axis=1, keepdims=True), 1e-12)
    for start in range(0, len(tris), CHUNK):
        ids = np.arange(start, min(start + CHUNK, len(tris)))
        bary = np.broadcast_to(np.eye(3), (len(ids), 3, 3)).copy()  # each small triangle's corners as weights
        while True:
            world = np.einsum("tij,tjc->tic", bary, tris[ids])
            edge = np.max(np.linalg.norm(world - np.roll(world, 1, axis=1), axis=2), axis=1)
            big = edge > step
            if not big.any():
                break
            b = bary[big]
            m01, m12, m20 = (b[:, 0] + b[:, 1]) / 2, (b[:, 1] + b[:, 2]) / 2, (b[:, 2] + b[:, 0]) / 2
            quads = [np.stack(c, 1) for c in ((b[:, 0], m01, m20), (m01, b[:, 1], m12), (m20, m12, b[:, 2]),
                                               (m01, m12, m20))]
            bary = np.concatenate([bary[~big]] + quads)
            ids = np.concatenate([ids[~big]] + [ids[big]] * 4)
        pts_b = np.concatenate([bary[:, 0], bary[:, 1], bary[:, 2], bary.mean(axis=1),
                                (bary[:, 0] + bary[:, 1]) / 2, (bary[:, 1] + bary[:, 2]) / 2,
                                (bary[:, 2] + bary[:, 0]) / 2])
        pts_t = np.tile(ids, 7)
        pts = np.einsum("kj,kjc->kc", pts_b, tris[pts_t]) - normal[pts_t] * (0.3 / SUB)
        yield pts, colours(part, pts_t, pts_b)


def _winding(tris: np.ndarray, shape: tuple[int, int, int]) -> np.ndarray:
    """Cells whose centre lies inside closed meshes (`tris` in cell units), by the non-zero winding rule: a vertical
    ray from below each cell column adds one for every surface it enters and takes one for every surface it leaves,
    so overlapping solids stay solid and a mesh split into parts by material still counts as one. Either winding
    order works as long as a solid is wound one way. Columns are nudged off the grid so a ray never runs along an
    edge."""
    flips = np.zeros((shape[0], shape[1] + 1, shape[2]), np.int32)
    jx, jz = 0.5 + 1.3e-4, 0.5 + 0.7e-4
    for t in tris:
        (x0, y0, z0), (x1, y1, z1), (x2, y2, z2) = t
        area = (x1 - x0) * (z2 - z0) - (x2 - x0) * (z1 - z0)
        if abs(area) < 1e-12:
            continue  # an upright face: no vertical ray crosses it
        i0, i1 = max(int(np.ceil(min(x0, x1, x2) - jx)), 0), min(int(np.floor(max(x0, x1, x2) - jx)), shape[0] - 1)
        k0, k1 = max(int(np.ceil(min(z0, z1, z2) - jz)), 0), min(int(np.floor(max(z0, z1, z2) - jz)), shape[2] - 1)
        if i1 < i0 or k1 < k0:
            continue
        ii, kk = np.meshgrid(np.arange(i0, i1 + 1), np.arange(k0, k1 + 1), indexing="ij")
        px, pz = ii + jx, kk + jz
        w1 = ((px - x0) * (z2 - z0) - (x2 - x0) * (pz - z0)) / area
        w2 = ((x1 - x0) * (pz - z0) - (px - x0) * (z1 - z0)) / area
        hit = (w1 >= 0) & (w2 >= 0) & (w1 + w2 <= 1)
        if not hit.any():
            continue
        y = (1 - w1 - w2) * y0 + w1 * y1 + w2 * y2
        j = np.clip(np.ceil(y[hit] - 0.5).astype(int), 0, shape[1])
        np.add.at(flips, (ii[hit], j, kk[hit]), 1 if area > 0 else -1)
    return np.cumsum(flips, axis=1)[:, :shape[1]] != 0


def _solid_cells(tris: np.ndarray, shape: tuple[int, int, int]) -> np.ndarray:
    """Cells at least half inside the closed mesh (`tris` in cell units), by a volume vote of the eight fine cells
    each splits into. A 45-degree plane through block corners then leaves its diagonal blocks six cells full, a
    stair, where testing cell centres alone would leave them two, a sliver."""
    fine = _winding(tris * 2, tuple(n * 2 for n in shape))
    votes = fine.reshape(shape[0], 2, shape[1], 2, shape[2], 2).sum(axis=(1, 3, 5))
    return votes >= 4


def voxelize(parts: list[Part], height: float | None, scale: float | None, fill: str, shell: int,
             inside: str = "parity", paint: frozenset[str] = frozenset()) -> Grid:
    """`height` (blocks, top to bottom) or `scale` (blocks per mesh unit) sizes the mesh; `fill` is "solid", "shell"
    (walls `shell` blocks thick, the inside carved) or "surface" (no inside). `inside` is "parity" (the parts together
    closed solids, cells tested against them by winding: exact for built models) or "flood" (the outside flooded round the sampled
    surface: forgiving of the holes generated meshes have). Parts named in `paint` win the colour of any block they
    touch: thin window and door panels laid on a wall colour the wall rather than standing out of it."""
    lo = np.min([p.tris.reshape(-1, 3).min(0) for p in parts], 0)
    hi = np.max([p.tris.reshape(-1, 3).max(0) for p in parts], 0)
    k = scale if scale else float(height) / max(hi[1] - lo[1], 1e-9)
    offset = 1.0 - np.floor(lo * k)  # a block of margin, keeping whole mesh units on block boundaries
    size = tuple(int(np.ceil(hi[i] * k + offset[i])) + 1 for i in range(3))
    shape = tuple(s * SUB for s in size)
    cells = np.zeros(shape, bool)
    found_idx, found_rgb = [], []
    for part in parts:
        weight = 1000.0 if part.name in paint else 1.0
        for pts, rgb in _sample(part, (k, offset), 0.7 / SUB):
            c = np.clip((pts * SUB).astype(int), 0, np.array(shape) - 1)
            if inside == "flood":
                cells[c[:, 0], c[:, 1], c[:, 2]] = True
            b = c // SUB
            lin = np.ravel_multi_index((b[:, 0], b[:, 1], b[:, 2]), size)
            uniq, inv = np.unique(lin, return_inverse=True)
            sums = np.zeros((len(uniq), 4))
            np.add.at(sums, inv, np.c_[rgb.astype(float), np.ones(len(rgb))] * weight)
            found_idx.append(uniq)
            found_rgb.append(sums)
    if inside == "parity":
        solids = [p.tris for p in parts if p.name not in paint]
        cells = _solid_cells((np.concatenate(solids) * k + offset) * SUB, shape)
    lin = np.concatenate(found_idx)
    uniq, inv = np.unique(lin, return_inverse=True)
    sums = np.zeros((len(uniq), 4))
    np.add.at(sums, inv, np.concatenate(found_rgb))
    rgb = (sums[:, :3] / sums[:, 3:]).astype(np.uint8)

    carve = np.zeros(size, bool)
    if fill != "surface" or inside == "parity":
        if inside == "parity":
            solid = cells
        else:
            padded = np.pad(cells, 1)
            barrier = ndimage.binary_dilation(padded)  # closes pinholes so the outside can't leak in
            labels, _ = ndimage.label(~barrier)
            border = np.unique(np.concatenate([labels[[0, -1]].ravel(), labels[:, [0, -1]].ravel(),
                                               labels[:, :, [0, -1]].ravel()]))
            outside = np.isin(labels, border[border > 0])
            solid = ~(ndimage.binary_dilation(outside) & ~padded)[1:-1, 1:-1, 1:-1]
        if fill == "shell":
            wall = ndimage.binary_dilation(~solid, iterations=shell * SUB) & solid
            blocks_inside = solid.reshape(size[0], SUB, size[1], SUB, size[2], SUB).all(axis=(1, 3, 5))
            blocks_wall = wall.reshape(size[0], SUB, size[1], SUB, size[2], SUB).any(axis=(1, 3, 5))
            carve = blocks_inside & ~blocks_wall
            cells = (cells & ~solid) | wall if inside == "flood" else wall
        elif fill == "solid":
            cells = solid
        elif inside == "parity":  # surface: the solid's skin, one cell deep
            cells = solid & ndimage.binary_dilation(~solid)
    bits = cells.reshape(size[0], SUB, size[1], SUB, size[2], SUB)
    codes = np.zeros(size, np.uint8)
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                codes |= bits[:, dx, :, dy, :, dz].astype(np.uint8) << (dx | dy << 1 | dz << 2)
    return Grid(size, codes, uniq, rgb, carve & (codes == 0))
