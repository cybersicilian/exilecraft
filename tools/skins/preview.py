"""Draws the player model in three dimensions as the game does, for review: a skin, the pixel-thick overlays, worn
shells and boxes. The mesh is WornMesh.java's: keep the two alike."""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from shapes import OVER, SHELL
from skin_kit import BODY, HAT, HEAD, JACKET, L_LEG, L_PANTS, R_LEG, R_PANTS, Box, arms, build, sleeves

# Each shell stands clear of the layers under it: a skin's overlays (3D Skin Layers' 0.72 on the head, 0.3 below it), and
# the shells of the places it is worn over.
INFLATE = {"legs": 0.36, "feet": 0.44, "chest": 0.5, "head": 0.78, "hands": 0.62, "neck": 0.64, "waist": 0.66,
           "face": 0.92}
SKIN_THICK = {"head": 0.6}
PIVOTS = {"head": (0, 0, 0), "body": (0, 0, 0), "right_arm": (-5, 2, 0), "left_arm": (5, 2, 0), "right_leg": (-1.9, 12, 0),
          "left_leg": (1.9, 12, 0)}


def built(b: dict):
    """A build's bones: where each hangs and how it is scaled (Build.java and SpeciesBody.java: keep them alike)."""
    head, body, arms, legs = b["head"], b["body"], b["arms"], b["legs"]
    hips = 24 - 12 * legs[1]
    neck = hips - 12 * body[1]
    span, hip, shoulder = 4 * body[0] + arms[0], 1.9 * (body[0] + legs[0]) / 2, neck + 2 * arms[1]
    return ({"head": (0, neck, 0), "body": (0, neck, 0), "right_arm": (-span, shoulder, 0), "left_arm": (span, shoulder, 0),
             "right_leg": (-hip, hips, 0), "left_leg": (hip, hips, 0)},
            {"head": head, "body": body, "right_arm": arms, "left_arm": arms, "right_leg": legs, "left_leg": legs})


def bones(slim: bool) -> dict[str, tuple[Box, Box, tuple[float, float, float]]]:
    """bone -> its base box, its overlay box, and the box's least corner in bone space."""
    with build("slim" if slim else "wide"):
        (ra, la), (rs, ls) = arms(), sleeves()
    return {"head": (HEAD, HAT, (-4, -8, -4)), "body": (BODY, JACKET, (-4, 0, -2)),
            "right_arm": (ra, rs, (-2 if slim else -3, -2, -2)), "left_arm": (la, ls, (-1, -2, -2)),
            "right_leg": (R_LEG, R_PANTS, (-2, 0, -2)), "left_leg": (L_LEG, L_PANTS, (-2, 0, -2))}


def faces(box: Box):
    """Each face of a box: its texture rectangle, and the corners of its texels in box units (u along, v down)."""
    w, h, d = box.w, box.h, box.d
    x, y, _, _ = box.band()
    tx, ty, _, _ = box.top()
    bx, by, _, _ = box.bottom()
    yield (x, y, d, h), lambda i, j: (0, j, d - i), (-1, 0, 0)
    yield (x + d, y, w, h), lambda i, j: (i, j, 0), (0, 0, -1)
    yield (x + d + w, y, d, h), lambda i, j: (w, j, i), (1, 0, 0)
    yield (x + 2 * d + w, y, w, h), lambda i, j: (w - i, j, d), (0, 0, 1)
    yield (tx, ty, w, d), lambda i, j: (i, 0, d - j), (0, -1, 0)
    yield (bx, by, w, d), lambda i, j: (i, h, d - j), (0, 1, 0)


def grown(p, box: Box, g):
    return tuple(c + (2 * c / s - 1) * gg if s else c for c, s, gg in zip(p, (box.w, box.h, box.d), g))


def box_quads(box: Box, at, g=(0, 0, 0)):
    for (u, v, fw, fh), corner, normal in faces(box):
        pts = [tuple(a + b for a, b in zip(at, grown(corner(i, j), box, g))) for i, j in ((0, 0), (fw, 0), (fw, fh), (0, fh))]
        yield pts, [(u, v), (u + fw, v), (u + fw, v + fh), (u, v + fh)], normal


def thick_quads(tex: np.ndarray, box: Box, at, inner: float, outer: float):
    """Every opaque texel of a box as a tile standing off it, with walls where its neighbour is empty."""
    edges: dict = {}
    for (u, v, fw, fh), corner, normal in faces(box):
        for j in range(fh):
            for i in range(fw):
                if tex[v + j, u + i, 3] < 26:
                    continue
                cells = [corner(i, j), corner(i + 1, j), corner(i + 1, j + 1), corner(i, j + 1)]
                yield ([tuple(a + b for a, b in zip(at, grown(c, box, (outer,) * 3))) for c in cells],
                       [(u + i, v + j), (u + i + 1, v + j), (u + i + 1, v + j + 1), (u + i, v + j + 1)], normal)
                mid = tuple(sum(c[k] for c in cells) / 4 for k in range(3))
                for a, b in zip(cells, cells[1:] + cells[:1]):
                    edges.setdefault(tuple(sorted((a, b))), []).append((a, b, u + i + 0.5, v + j + 0.5, mid))
    for uses in edges.values():
        if len(uses) > 1:
            continue
        a, b, uu, vv, mid = uses[0]
        pts = [tuple(p + q for p, q in zip(at, grown(c, box, (g,) * 3))) for c, g in ((a, outer), (b, outer), (b, inner), (a, inner))]
        n = tuple((x + y) / 2 - m for x, y, m in zip(a, b, mid))
        size = math.sqrt(sum(c * c for c in n)) or 1
        yield pts, [(uu, vv)] * 4, tuple(c / size for c in n)


def _turned(p, pivot, turn):
    x, y, z = (c - q for c, q in zip(p, pivot))
    ax, ay, az = (math.radians(t) for t in turn)
    y, z = y * math.cos(ax) - z * math.sin(ax), y * math.sin(ax) + z * math.cos(ax)
    x, z = x * math.cos(ay) + z * math.sin(ay), -x * math.sin(ay) + z * math.cos(ay)
    x, y = x * math.cos(az) - y * math.sin(az), x * math.sin(az) + y * math.cos(az)
    return x + pivot[0], y + pivot[1], z + pivot[2]


class Scene:
    def __init__(self, width=96, height=150, scale=4.2, yaw=28, pitch=12, build=None):
        self.pivots, self.scales = PIVOTS, {}
        if build:
            self.pivots, self.scales = built(build)
        self.w, self.h, self.scale = width, height, scale
        self.yaw, self.pitch = math.radians(yaw), -math.radians(pitch)  # a pitch above nought looks down
        self.img = np.zeros((height, width, 4), np.uint8)
        self.z = np.full((height, width), 1e9)
        self.cx, self.top = width / 2, 13 * scale

    def _view(self, p):
        x, y, z = p
        x, z = x * math.cos(self.yaw) - z * math.sin(self.yaw), x * math.sin(self.yaw) + z * math.cos(self.yaw)
        y, z = y * math.cos(self.pitch) + z * math.sin(self.pitch), -y * math.sin(self.pitch) + z * math.cos(self.pitch)
        return np.array([self.cx + x * self.scale, self.top + y * self.scale, z])

    def quad(self, pts, uvs, normal, tex):
        n = self._view(normal) - self._view((0, 0, 0))
        n = n / (np.linalg.norm(n / self.scale * [1, 1, self.scale]) or 1)
        light = max(0.55, min(1.0, 0.72 + 0.28 * (-normal[1]) + 0.12 * (-normal[2])))
        P = [self._view(p) for p in pts]
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = (P[i] for i in tri)
            ta, tb, tc = (uvs[i] for i in tri)
            area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1])
            if abs(area) < 1e-6:
                continue
            x0, x1 = int(max(0, min(a[0], b[0], c[0]))), int(min(self.w - 1, max(a[0], b[0], c[0]) + 1))
            y0, y1 = int(max(0, min(a[1], b[1], c[1]))), int(min(self.h - 1, max(a[1], b[1], c[1]) + 1))
            if x1 < x0 or y1 < y0:
                continue
            X, Y = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            wb = ((X - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (Y - a[1])) / area
            wc = ((b[0] - a[0]) * (Y - a[1]) - (X - a[0]) * (b[1] - a[1])) / area
            wa = 1 - wb - wc
            inside = (wa >= -1e-6) & (wb >= -1e-6) & (wc >= -1e-6)
            Z = wa * a[2] + wb * b[2] + wc * c[2]
            U = np.clip((wa * ta[0] + wb * tb[0] + wc * tc[0]).astype(int), 0, 63)
            V = np.clip((wa * ta[1] + wb * tb[1] + wc * tc[1]).astype(int), 0, 63)
            T = tex[V, U]
            win = self.z[y0:y1 + 1, x0:x1 + 1]
            keep = inside & (T[..., 3] >= 26) & (Z < win)
            win[keep] = Z[keep]
            shaded = (T[..., :3] * light).clip(0, 255).astype(np.uint8)
            self.img[y0:y1 + 1, x0:x1 + 1][keep] = np.dstack([shaded, np.full(shaded.shape[:2], 255, np.uint8)])[keep]

    def skin(self, skin: Image.Image, slim=False, thick=True):
        tex = np.array(skin.convert("RGBA"))
        for bone, (base, over, at) in bones(slim).items():
            for q in box_quads(base, at):
                self._bone(bone, q, tex)
            for q in thick_quads(tex, over, at, 0.0, SKIN_THICK.get(bone, 0.28)) if thick else box_quads(over, at, (0.25,) * 3):
                self._bone(bone, q, tex)

    def worn(self, worn: Image.Image, cubes: list[dict], slim=False, place=None):
        """A worn piece: for a garment its shell and thick overlays, and for anything its boxes."""
        tex = np.array(worn.convert("RGBA"))
        if place:
            for bone, (base, over, at) in bones(slim).items():
                inflate = INFLATE[place] + (0.01 if bone == "left_leg" else 0)  # the legs overlap: not in one plane
                if bone in SHELL[place]:
                    for q in box_quads(base, at, (inflate,) * 3):
                        self._bone(bone, q, tex)
                if bone in OVER[place]:
                    for q in thick_quads(tex, over, at, inflate, inflate + 0.55):
                        self._bone(bone, q, tex)
        for c in cubes:
            box = Box(*c["uv"], *c["size"])
            for pts, uvs, n in box_quads(box, c["at"], c.get("grow", (0, 0, 0))):
                pivot, turn = c.get("pivot", (0, 0, 0)), c.get("turn", (0, 0, 0))
                self._bone(c["bone"], ([_turned(p, pivot, turn) for p in pts], uvs, _turned(n, (0, 0, 0), turn)), tex)

    def _bone(self, bone, quad, tex):
        pts, uvs, n = quad
        o, k = self.pivots[bone], self.scales.get(bone, (1, 1, 1))
        self.quad([tuple(a * s + b for a, b, s in zip(p, o, k)) for p in pts], uvs, n, tex)

    def image(self) -> Image.Image:
        return Image.fromarray(self.img, "RGBA")
