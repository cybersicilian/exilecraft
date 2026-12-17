#!/usr/bin/env python3
"""Paint a box model as one body instead of a stack of boxes (Ian, 2026-12-16: "all the models need better skins").

``skin.py`` shades each box alone: its own speckle, its own light, its own bevelled frame, so a body of forty boxes
reads as forty crates. ``Form`` looks at the whole model standing at rest and gives every face what a painter would
see there:

- **where it is**, so a material's pattern runs on from box to box (``pattern``) and wear, soot and rust lie in
  patches across the body, not per box;
- **how hidden it is** (``shade``): creases, undersides and the gaps between parts fall dark, and proud parts catch light;
- **what each edge is** (``edges``): a real corner is lit or worn, an edge that runs on into the next box has no line
  at all, and one that meets another part has a crease.

``FormSkin`` paints with that. A material's swatch gives its light and dark and its turns of hue (the roots in packed
earth, the thread in leather) on the material's own ramp. Glass and gel keep ``skin.py``'s painters. ``geo_paint.paint``
uses it unless told ``form=False``.
"""
from __future__ import annotations

import numpy as np

from geo_preview import affine, faces, rot, transforms
from skin import BASE, CALM, GLOWING, METALS, SWATCH, Box, Skin, smoothstep

SIDES = ("north", "south", "east", "west", "top", "bottom")  # the order geo_preview.faces gives a box-UV cube's
LIGHT = np.array([-0.36, 0.80, -0.48])  # from above, ahead and to one side, as an item sheet is lit
FLUSH, PROUD, CREASE = 0, 1, 2
# Swatches for materials skin.py painted with plain noise.
MORE = {"wood": "oak_grain", "rope": "rope", "bone": "claw_horn", "stone": "hewn_stone", "leather": "worn_leather",
        "steel": "blackened_iron", "gunmetal": "blackened_iron", "rusted_iron": "riveted_iron", "foliage": "turf",
        "parchment": "canvas", "dread_stone": "hewn_stone", "mummy_hide": "charred_skin", "tar_linen": "frayed_rag",
        "funeral_linen": "frayed_rag", "beaten_gold": "gilt_brass", "rumble_hide": "coarse_fur",
        "engine_bronze": "bell_bronze", "horn": "claw_horn", "ash": "packed_earth", "andesite": "hewn_stone",
        "violet_chitin": "scales", "spoil": "packed_earth", "moonhorn": "claw_horn"}
# Cloth: long folds that fall, where no swatch is woven for it.
CLOTH = {"wraith_white", "court_crimson", "court_green", "court_ochre", "court_violet", "void_cloth"}
BRIGHT = {"wraith_white": 0.64}  # painted a step down, so its folds and shadows show against the lit cloth
FRAMED = {"cast_iron", "riveted_iron", "hewn_stone", "furnace_brick"}  # drawn patterns: less contrast, the lines carry it


def noise3(p: np.ndarray, salt: int = 0) -> np.ndarray:
    """Smooth noise in 0..1 at points ``p`` (..., 3), one feature a unit."""
    q = np.floor(p).astype(np.int64)
    f = p - q
    f = f * f * (3 - 2 * f)
    out = np.zeros(p.shape[:-1])
    for c in np.ndindex(2, 2, 2):
        h = ((q[..., 0] + c[0]) * 73856093) ^ ((q[..., 1] + c[1]) * 19349663) ^ ((q[..., 2] + c[2]) * 83492791) \
            ^ (salt * 2654435761)
        h = ((h ^ (h >> 13)) * 1274126177) & 0x7FFFFFFF
        w = np.prod([f[..., a] if c[a] else 1 - f[..., a] for a in range(3)], axis=0)
        out += w * ((h ^ (h >> 16)) % 1024) / 1023.0
    return out


class Form:
    """Every cube of a model at rest, as oriented boxes, for asking what lies round a point."""

    def __init__(self, geo: dict, skip: set[str]) -> None:
        mats = transforms(geo, {})
        self.place: dict[int, np.ndarray] = {}
        centre, axes, half, low, high = [], [], [], [], []
        for bone in geo["bones"]:
            for cube in bone.get("cubes", []):
                m = mats[bone["name"]]
                if "rotation" in cube:
                    m = m @ affine(cube.get("pivot", [0, 0, 0]), rot(*cube["rotation"]))
                self.place[id(cube)] = m
                size = np.array(cube["size"], float)
                if bone["name"] in skip or min(size) < 0.01 and sorted(size)[1] < 2:
                    continue
                c = m @ np.array([*(np.array(cube["origin"], float) + size / 2), 1.0])
                r = np.abs(m[:3, :3]) @ (size / 2)
                centre.append(c[:3])
                axes.append(m[:3, :3].T)
                half.append(size / 2)
                low.append(c[:3] - r)
                high.append(c[:3] + r)
        self.centre, self.axes, self.half = np.array(centre), np.array(axes), np.array(half)
        self.low, self.high = np.array(low), np.array(high)
        self.foot, self.top = float(self.low[:, 1].min()), float(self.high[:, 1].max())
        self.tall = float((self.high.max(0) - self.low.min(0)).max())

    def inside(self, p: np.ndarray) -> np.ndarray:
        """Whether each point (..., 3) lies inside any cube."""
        flat = p.reshape(-1, 3)
        lo, hi = flat.min(0), flat.max(0)
        near = np.nonzero(np.all((self.high > lo) & (self.low < hi), axis=1))[0]
        hit = np.zeros(len(flat), dtype=bool)
        for i in near:
            local = (flat - self.centre[i]) @ self.axes[i].T
            hit |= np.all(np.abs(local) < self.half[i] - 1e-3, axis=1)
        return hit.reshape(p.shape[:-1])

    def sides(self, cube: dict) -> dict[str, dict]:
        """Each face of a cube, a model pixel at a time: where it is, its normal, how open it is and what its edges
        are. ``cube["uv"]`` must be set."""
        m, out = self.place[id(cube)], {}
        r, move = m[:3, :3], m[:3, 3]
        reach = np.clip(self.tall / 40, 1.5, 7.0)
        for side, ((_, _, w, h), o, s, t) in zip(SIDES, faces(cube)):
            if w <= 0 or h <= 0:
                continue
            wm, hm = int(np.ceil(w - 1e-6)), int(np.ceil(h - 1e-6))
            o, s, t = r @ o + move, r @ s, r @ t
            n = np.cross(s, t)
            n /= np.linalg.norm(n)
            su, tu = s / np.linalg.norm(s), t / np.linalg.norm(t)
            i, j = np.meshgrid((np.arange(wm) + 0.5) / wm, (np.arange(hm) + 0.5) / hm)
            p = o + s * i[..., None] + t * j[..., None]
            rays = [(n, 1.0)] + [((n + 1.1 * v) / 1.487, 0.8) for v in (su, -su, tu, -tu)]
            shut, total = np.zeros((hm, wm)), 0.0
            for way, weight in rays:
                blocked = np.zeros((hm, wm), dtype=bool)
                for far, part in ((0.35, 0.40), (1.0, 0.35), (2.2, 0.25)):
                    blocked |= self.inside(p + 0.05 * n + way * reach * far)
                    shut += blocked * part * weight
                total += weight
            edge = {}
            for name, line, way in (("top", p[0], -tu), ("bottom", p[-1], tu), ("left", p[:, 0], -su),
                                    ("right", p[:, -1], su)):
                past = line + way * 1.0
                over, under = self.inside(past + 0.5 * n), self.inside(past - 0.4 * n)
                edge[name] = np.where(over, CREASE, np.where(under, FLUSH, PROUD))
            out[side] = {"p": p, "n": n, "shut": shut / total, "edges": edge}
        return out


class FormSkin(Skin):
    """``Skin`` that shades a face by where it lies on the body. ``form`` is the model; ``fine`` whether a texel is
    the unit of detail (a sheet that will be halved to fit 1024 is painted a model pixel at a time)."""

    def __init__(self, width: int, height: int, k: int, form: Form) -> None:
        super().__init__(width, height, k)
        self.form, self.fine = form, max(width, height) * k <= 1024
        self.here: dict[str, dict] = {}
        self.tiles: dict[str, tuple[np.ndarray, np.ndarray] | None] = {}
        self.span = float(np.clip(form.tall * 0.32, 22, 72))  # model pixels one swatch covers

    def cube_on(self, key: str, box: Box, spec: dict, cube: dict) -> None:
        self.here = self.form.sides(cube)
        self.spec = spec
        self.cube(key, box, spec)

    # -- patterns ----------------------------------------------------------------------------------------------
    def tile(self, material: str) -> tuple[np.ndarray, np.ndarray] | None:
        """A swatch at the body's scale: its light (mean 0, spread 1) and its turn of hue, both tiling."""
        name = SWATCH.get(material) or MORE.get(material) or material
        if name not in self.tiles:
            full = None
            SWATCH.setdefault(material, name)
            if (sw := self.swatch(material)) is not None:
                n = sw.shape[0] // 2
                unit = self.k if self.fine else 1
                side = max(12, int(round(self.span * unit)))
                at = (np.arange(side) * n / side).astype(int)
                to = np.maximum(at + 1, ((np.arange(side) + 1) * n / side).astype(int))
                one = sw[:n, :n]
                small = np.array([[one[a:b, c:d].mean((0, 1)) for c, d in zip(at, to)] for a, b in zip(at, to)])
                small = np.concatenate([small, small[:, ::-1]], 1)
                small = np.concatenate([small, small[::-1]], 0)
                lum = small @ np.array([0.299, 0.587, 0.114])
                hue = small / np.maximum(lum, 8.0)[..., None]
                full = (np.clip((lum - lum.mean()) / max(lum.std(), 1e-6), -2.2, 2.2), hue - hue.mean((0, 1)))
            self.tiles[name] = full
        return self.tiles[name]

    def pattern(self, material: str, p: np.ndarray, n: np.ndarray) -> tuple[np.ndarray, np.ndarray | None]:
        """Light and hue of the material at points on the body, laid from the side the face looks out of."""
        got = self.tile(material) if material not in CLOTH else None
        if got is None:
            if material in CLOTH:
                fold = noise3(p / np.array([2.6, 26.0, 2.6]), 5)
                return (2.4 * (fold - 0.5) + 1.2 * (noise3(p / np.array([1.3, 12.0, 1.3]), 6) - 0.5)) * 1.5, None
            return 2.2 * (noise3(p / 5.0, 1) - 0.5) + 1.4 * (noise3(p / 2.0, 2) - 0.5), None
        lum, hue = got
        unit = self.k if self.fine else 1
        a = int(np.argmax(np.abs(n)))
        across, down = {0: (p[..., 2], -p[..., 1]), 1: (p[..., 0], p[..., 2]), 2: (p[..., 0], -p[..., 1])}[a]
        y, x = np.floor(down * unit).astype(int) % lum.shape[0], np.floor(across * unit + 17 * a).astype(int) % lum.shape[1]
        return lum[y, x], hue[y, x]

    def shades(self, material: str, tone: np.ndarray) -> np.ndarray:
        """The ramp at half steps: twice the shades, still in flat clusters."""
        r = self.ramps[material]
        at = np.clip(np.rint(np.clip(tone, 0, 1) * (len(r) - 1) * 2) / 2, 0, len(r) - 1)
        lo = np.floor(at).astype(int)
        hi = np.minimum(lo + 1, len(r) - 1)
        return r[lo] + (r[hi] - r[lo]) * (at - lo)[..., None]

    # -- painting ----------------------------------------------------------------------------------------------
    def face(self, side, x, y, w, h, material, finish, glows, rng, grid=None) -> None:
        f = self.here.get(side)
        if f is None or finish & {"gel", "clear"}:
            return super().face(side, x, y, w, h, material, finish, glows, rng, grid)
        k, p0, n = self.k, f["p"], f["n"]
        hm, wm = p0.shape[:2]
        up = lambda a: np.repeat(np.repeat(a, k, axis=0), k, axis=1)[:h, :w]
        # Points at the unit of detail: each texel's own, or its model pixel's.
        if self.fine and wm > 0 and hm > 0:
            su = (p0[0, -1] - p0[0, 0]) / max(wm - 1, 1)
            tu = (p0[-1, 0] - p0[0, 0]) / max(hm - 1, 1)
            jj, ii = np.mgrid[0:h, 0:w]
            p = p0[0, 0] + su * ((ii + 0.5) / k - 0.5)[..., None] + tu * ((jj + 0.5) / k - 0.5)[..., None]
        else:
            p = up(p0)
        body = np.clip((p[..., 1] - self.form.foot) / max(self.form.top - self.form.foot, 1), 0, 1)
        lit = float(n @ LIGHT) / float(np.linalg.norm(LIGHT))
        calm = CALM.get(material, 1.0)
        lamp = glows and material in GLOWING  # a light source has no shadows; a part only drawn full bright does
        light, hue = self.pattern(material, p, n)
        name = SWATCH.get(material) or MORE.get(material) or material
        deep = 0.075 if lamp or name in FRAMED else 0.115
        shut = up(f["shut"])
        tone = BRIGHT.get(material, BASE.get(material, 0.5)) + 0.13 * lit + (0.32 if "hot" in finish else 0.0) + 0.12 * (body - 0.55)
        tone = tone + deep * calm * light - (0.12 if lamp else 0.42) * np.clip(shut - 0.08, 0, 1)
        tone = tone + 0.10 * (noise3(p / (self.span * 0.45), 9) - 0.5)
        tone = tone + self.spec.get("tone", 0.0)
        if "soaked" in finish:  # a hem dragged through the wet: darker toward the foot, its edge uneven
            tone = tone - 0.30 * np.clip((0.20 + 0.08 * noise3(p / 3.0, 41) - body) / 0.2, 0, 1)
        if "wrapped" in finish:
            tone = tone + self.wraps(p)
        if grid is not None:
            tone = tone + 0.45 * up(grid)
        if material in METALS:  # a broad soft highlight that crosses the whole body, not each box
            run = (p @ np.array([0.5, -0.62, 0.35])) / (self.span * 0.8)
            tone = tone + (0.2 if material == "chrome" else 0.10) * np.exp(-((run - np.round(run)) / 0.13) ** 2)
        tone = self.edging(tone, f["edges"], w, h, p, material, lamp)
        rgb = self.shades(material, tone)
        if hue is not None and not glows:  # a glow's hue is its ramp's alone
            rgb = rgb * (1 + (0.35 if material in METALS else 0.75) * np.clip(hue, -0.6, 0.9))
        rgb = self.wear(rgb, tone, shut, p, n, finish, side)
        jj, ii = np.mgrid[0:h, 0:w]
        if "harlequin" in finish and abs(n[1]) < 0.6:
            rgb = self.motley(rgb, tone, p, n)
        if finish & {"gilt", "hem"}:
            rgb = self.gilded(rgb, tone, f["edges"], w, h, n, "hem" in finish)
        self.put(jj + y, ii + x, np.clip(rgb, 0, 255), 255.0, glows)
        self.finish(side, x, y, w, h, material, finish - {"harlequin", "gilt"}, rng)

    def wraps(self, p) -> np.ndarray:
        """Linen wound round and round: slanted bands three and a half pixels deep, each its own shade, its upper edge
        lit and the one above lying over it in shadow."""
        run = p[..., 1] + 0.35 * p[..., 0] + 0.25 * p[..., 2] + 0.8 * noise3(p / 7.0, 43)
        band, at = np.floor(run / 3.5), (run / 3.5) % 1.0
        shade = noise3(np.stack([band * 1.7, band * 0.3, band * 0.9], -1), 44) - 0.5
        return 0.22 * shade + np.where(at > 0.84, -0.22, np.where(at > 0.66, 0.06, 0.0))

    def motley(self, rgb, tone, p, n) -> np.ndarray:
        """Harlequin lozenges that run on round the whole body: white and midnight by turns, gold where four meet."""
        across = p[..., 2] if abs(n[0]) > abs(n[2]) else p[..., 0]
        u, v = across / 4.0, p[..., 1] / 7.0
        a, b = u + v, u - v
        dark = (np.floor(a) + np.floor(b)) % 2 == 1
        rgb[dark] = self.shades("void_violet", np.clip(tone[dark] * 0.75 - 0.12, 0, 0.62))
        pip = (np.abs(a - np.round(a)) < 0.16) & (np.abs(b - np.round(b)) < 0.16)
        rgb[pip] = self.shades("gold", np.clip(tone[pip] + 0.05, 0, 0.95))
        return rgb

    def gilded(self, rgb, tone, edges, w, h, n, hem: bool) -> np.ndarray:
        """A line of gold braid along the cloth's own outline (``hem``: its foot only), never where panels join."""
        if abs(n[1]) > 0.8:
            return rgb
        k, jj, ii = self.k, *np.mgrid[0:h, 0:w]
        far = {"top": jj, "bottom": h - 1 - jj, "left": ii, "right": w - 1 - ii}
        mask = np.zeros((h, w), dtype=bool)
        for name in ("bottom",) if hem else tuple(far):
            if min(w, h) < 3 * k:
                continue
            line = np.repeat(edges[name], k)[:(w if name in ("top", "bottom") else h)] == PROUD
            mask |= (far[name] == 1) & (line[None, :] if name in ("top", "bottom") else line[:, None])
        rgb[mask] = self.shades(self.spec.get("trim", "gold"), np.clip(tone[mask] * 0.9, 0.3, 0.95))
        return rgb

    def edging(self, tone, edges, w, h, p, material, lamp) -> np.ndarray:
        """Lit corners, dark creases, and nothing where one box runs on into the next."""
        k, size = self.k, 1 if self.fine else self.k
        tone = tone.copy()
        chip = noise3(p / 1.7, 21)
        for name, kinds in edges.items():
            line = np.repeat(kinds, k)[:(w if name in ("top", "bottom") else h)]
            for d in range(min(size, h if name in ("top", "bottom") else w)):
                at = {"top": (d, slice(None)), "bottom": (h - 1 - d, slice(None)), "left": (slice(None), d),
                      "right": (slice(None), w - 1 - d)}[name]
                proud = {"top": 0.17, "left": 0.10, "bottom": -0.10, "right": -0.02}[name]
                worn = np.where(chip[at] > 0.52, 0.30, 0.0) if material in METALS and name != "bottom" else 0.0
                tone[at] = tone[at] + np.where(line == PROUD, proud + worn,
                                               np.where(line == CREASE, 0.0 if lamp else -0.16, 0.0))
        return tone

    def wear(self, rgb, tone, shut, p, n, finish, side) -> np.ndarray:
        """Weather in patches over the whole body, heaviest where it is sheltered or where it would run down."""
        big, mid = noise3(p / (self.span * 0.3), 31), noise3(p / 2.4, 32)
        runs = noise3(p / np.array([2.0, 14.0, 2.0]), 33)
        sheltered = np.clip(shut * 1.6, 0, 1)
        if "verdigris" in finish:
            m = big * 0.55 + mid * 0.25 + sheltered * 0.35 + (0.15 if n[1] < -0.5 else 0.0) > 0.70
            rgb[m] = self.shades("verdigris", np.clip(tone[m] * 0.6 + 0.12, 0, 0.72))
        if "rust" in finish:
            m = big * 0.45 + runs * 0.4 + sheltered * 0.25 > 0.66
            rgb[m] = self.shades("copper", tone[m] * 0.38 + 0.06)
        if finish & {"chipped", "primer"}:
            under = "engine_bronze" if "chipped" in finish else "steel"
            m = big * 0.5 + mid * 0.5 > 0.72
            rgb[m] = self.shades(under, np.clip(tone[m] * 0.55 + 0.05, 0, 0.7))
        if "soot" in finish:
            m = big * 0.5 + runs * 0.25 + sheltered * 0.5 + (0.1 if side == "top" else 0.0) - 0.62
            part = smoothstep(0.0, 0.3, m)
            part = np.rint(part * 3) / 3 * 0.42
            rgb = rgb * (1 - part[..., None]) + self.shades("blackened_iron", tone * 0.45) * part[..., None]
        return rgb
