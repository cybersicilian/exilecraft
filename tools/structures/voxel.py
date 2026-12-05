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
    """Points on every triangle no further than `step` apart (in blocks): (k, 3) positions and (k, 3) colours."""
    scale, offset = xf
    tris = part.tris * scale + offset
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
        yield np.einsum("kj,kjc->kc", pts_b, tris[pts_t]), colours(part, pts_t, pts_b)


def voxelize(parts: list[Part], height: float | None, scale: float | None, fill: str, shell: int) -> Grid:
    """`height` (blocks, top to bottom) or `scale` (blocks per mesh unit) sizes the mesh; `fill` is "solid", "shell"
    (walls `shell` blocks thick, the inside carved) or "surface" (no inside)."""
    lo = np.min([p.tris.reshape(-1, 3).min(0) for p in parts], 0)
    hi = np.max([p.tris.reshape(-1, 3).max(0) for p in parts], 0)
    k = scale if scale else float(height) / max(hi[1] - lo[1], 1e-9)
    offset = -lo * k + 0.5 / SUB  # half a cell of margin so the lowest surface lands inside the grid
    size = tuple(int(np.ceil((hi[i] - lo[i]) * k + 1 / SUB)) + 1 for i in range(3))
    cells = np.zeros(tuple(s * SUB for s in size), bool)
    found_idx, found_rgb = [], []
    step = 0.7 / SUB
    for part in parts:
        for pts, rgb in _sample(part, (k, offset), step):
            c = np.clip((pts * SUB).astype(int), 0, np.array(cells.shape) - 1)
            cells[c[:, 0], c[:, 1], c[:, 2]] = True
            b = c // SUB
            lin = np.ravel_multi_index((b[:, 0], b[:, 1], b[:, 2]), size)
            uniq, inv = np.unique(lin, return_inverse=True)
            sums = np.zeros((len(uniq), 4))
            np.add.at(sums, inv, np.c_[rgb.astype(float), np.ones(len(rgb))])
            found_idx.append(uniq)
            found_rgb.append(sums)
    lin = np.concatenate(found_idx)
    uniq, inv = np.unique(lin, return_inverse=True)
    sums = np.zeros((len(uniq), 4))
    np.add.at(sums, inv, np.concatenate(found_rgb))
    rgb = (sums[:, :3] / sums[:, 3:]).astype(np.uint8)

    carve = np.zeros(size, bool)
    if fill != "surface":
        padded = np.pad(cells, 1)
        barrier = ndimage.binary_dilation(padded)  # closes pinholes so the outside can't leak in
        labels, _ = ndimage.label(~barrier)
        border = np.unique(np.concatenate([labels[[0, -1]].ravel(), labels[:, [0, -1]].ravel(),
                                           labels[:, :, [0, -1]].ravel()]))
        outside = np.isin(labels, border[border > 0])
        outside = (ndimage.binary_dilation(outside) & ~padded)[1:-1, 1:-1, 1:-1]
        inside = ~outside
        if fill == "shell":
            wall = ndimage.binary_dilation(outside, iterations=shell * SUB) & inside
            blocks_inside = inside.reshape(size[0], SUB, size[1], SUB, size[2], SUB).all(axis=(1, 3, 5))
            blocks_wall = wall.reshape(size[0], SUB, size[1], SUB, size[2], SUB).any(axis=(1, 3, 5))
            carve = blocks_inside & ~blocks_wall
            cells = cells | wall
        else:
            cells = inside
    bits = cells.reshape(size[0], SUB, size[1], SUB, size[2], SUB)
    codes = np.zeros(size, np.uint8)
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                codes |= bits[:, dx, :, dy, :, dz].astype(np.uint8) << (dx | dy << 1 | dz << 2)
    return Grid(size, codes, uniq, rgb, carve & (codes == 0))
