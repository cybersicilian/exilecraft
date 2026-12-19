"""How a sea creature's skin is painted (tools/textures/sea_creatures.py), over sea_kit's texels.

A ``Skin`` holds a ramp a material (back, flank, belly: a swimmer is dark above and pale beneath), how its fins are
drawn, its eyes and one ``marks`` function for what is its own (a whale shark's stars, a lionfish's bands). Marks are
placed by where a texel sits on the creature, so they run unbroken across boxes and match on a fin's two faces.
``Masks`` are the outlines cut out of planes: a shark's dorsal, a whale's fluke, a leaf, a row of spines.
"""
from __future__ import annotations

import math
from collections.abc import Callable
from dataclasses import dataclass, field

from PIL import Image

from sea_kit import Mask, Part, Texel, texels

RGB = tuple[int, int, int]
RGBA = tuple[int, int, int, int]


def rgb(h: str) -> RGB:
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)


def lit(c: RGB, k: float) -> RGB:
    """A shade of a colour: darker runs cool, lighter runs warm, as vanilla's ramps do."""
    r, g, b = c
    if k < 1:
        return max(0, round(r * k * 0.98)), max(0, round(g * k)), max(0, min(255, round(b * (k + (1 - k) * 0.18))))
    return min(255, round(r * k + (k - 1) * 14)), min(255, round(g * k + (k - 1) * 8)), min(255, round(b * k))


def mix(a: RGB, b: RGB, t: float) -> RGB:
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))  # type: ignore[return-value]


def noise(*v: float) -> float:
    """0..1 from whole numbers, the same on every run."""
    h = 0x9E3779B9
    for x in v:
        h ^= (int(math.floor(x)) * 0x85EBCA6B) & 0xFFFFFFFF
        h = ((h << 13) | (h >> 19)) & 0xFFFFFFFF
        h = (h * 5 + 0xE6546B64) & 0xFFFFFFFF
    h ^= h >> 16
    h = (h * 0x85EBCA6B) & 0xFFFFFFFF
    h ^= h >> 13
    return (h & 0xFFFF) / 0x10000


def surface(t: Texel) -> tuple[float, float, int]:
    """A texel's place on the creature's hide: two coordinates along the face it is on, and which way that faces."""
    ax = max(range(3), key=lambda k: abs(t.n[k]))
    x, y, z = t.P
    return ((z, y, 0) if ax == 0 else (x, z, 1) if ax == 1 else (x, y, 2))


def blotch(t: Texel, cell: float, radius: float, seed: int = 0, chance: float = 1.0) -> float:
    """How deep a texel is inside the nearest blotch (0 at its rim, 1 at its heart), or -1 outside all of them.
    Blotches are scattered one to a cell of the hide; mirrored left and right, as an animal's markings are."""
    su, sv, ax = surface(t)
    if ax != 0:
        su = abs(su)
    gu, gv = math.floor(su / cell), math.floor(sv / cell)
    best = -1.0
    for du in (-1, 0, 1):
        for dv in (-1, 0, 1):
            cu, cv = gu + du, gv + dv
            if noise(cu, cv, ax, seed, 7) > chance:
                continue
            pu = (cu + 0.2 + 0.6 * noise(cu, cv, ax, seed, 1)) * cell
            pv = (cv + 0.2 + 0.6 * noise(cu, cv, ax, seed, 2)) * cell
            r = radius * (0.7 + 0.6 * noise(cu, cv, ax, seed, 3))
            d = math.hypot(su - pu, sv - pv)
            if d < r:
                best = max(best, 1 - d / r)
    return best


# ---- Outlines cut out of planes: (a, b) -> inside. An upright fin: a runs head to tail, b top to bottom. A flat
# ---- fin: a runs across the creature, b head to tail. A fin facing forward: a across, b top to bottom.

class Masks:
    @staticmethod
    def dorsal(a: float, b: float) -> bool:
        """A shark's fin: swept back to a point, the trailing edge hollow."""
        t = 1 - b
        return 0.62 * t <= a <= 1 - 0.2 * t - 0.14 * math.sin(math.pi * t)

    @staticmethod
    def hump(a: float, b: float) -> bool:
        """A whale's low fin."""
        return b >= 1 - math.sin(math.pi * min(1.0, a * 1.15)) ** 0.8 * (0.55 + 0.45 * a)

    @staticmethod
    def shark_tail(a: float, b: float) -> bool:
        """A long upper lobe and a short lower one."""
        root = 0.6
        if b <= root:
            t = (root - b) / root
            return 0.72 * t <= a <= 0.42 + 0.58 * t ** 0.8
        t = (b - root) / (1 - root)
        return 0.45 * t <= a <= 0.42 + 0.22 * t

    @staticmethod
    def fork(a: float, b: float) -> bool:
        t = abs(2 * b - 1)
        return (t - 0.3) * 0.9 <= a <= 0.55 + 0.45 * t

    @staticmethod
    def fan(a: float, b: float) -> bool:
        t = abs(2 * b - 1)
        return t <= 0.4 + 0.6 * min(1.0, a * 2.2) and a <= 0.5 + 0.5 * math.sqrt(max(0.0, 1 - t * t))

    @staticmethod
    def fluke(a: float, b: float) -> bool:
        """A whale's tail from above: two swept lobes and a notch between."""
        s = abs(2 * a - 1)
        lead = 0.72 * s ** 1.25
        trail = 0.58 + 0.42 * min(1.0, s / 0.85) ** 0.7
        return lead <= b <= trail

    @staticmethod
    def flipper(a: float, b: float) -> bool:
        """A paddle from its root (a 0) to a rounded tip, swept back."""
        half = 0.42 * (1 - 0.45 * a) * (math.sqrt(max(0.0, 1 - ((a - 0.8) / 0.2) ** 2)) if a > 0.8 else 1)
        return abs(b - (0.4 + 0.22 * a)) <= half

    @staticmethod
    def knobbed(a: float, b: float) -> bool:
        """A humpback's long flipper: the leading edge knuckled."""
        half = 0.4 * (1 - 0.5 * a) * (math.sqrt(max(0.0, 1 - ((a - 0.85) / 0.15) ** 2)) if a > 0.85 else 1)
        mid = 0.45 + 0.1 * a
        return mid - half - 0.08 * (math.sin(a * 22) > 0.2) <= b <= mid + half

    @staticmethod
    def oval(a: float, b: float) -> bool:
        return (2 * a - 1) ** 2 + (2 * b - 1) ** 2 <= 1.0

    @staticmethod
    def leaf(a: float, b: float) -> bool:
        """A ragged frond on a stalk, growing along b from the body."""
        if b < 0.25:
            return abs(a - 0.5) < 0.17
        t = (b - 0.25) / 0.75
        return abs(a - 0.5) <= 0.5 * min(1.0, 2.4 * t, 1.6 * (1 - t) + 0.12)

    @staticmethod
    def star(n: int) -> Mask:
        """n arms round a middle: a ring of feeding tentacles seen end on."""
        def mask(a: float, b: float) -> bool:
            x, y = 2 * a - 1, 2 * b - 1
            r = math.hypot(x, y)
            return r < 0.3 or (r <= 1 and (math.atan2(y, x) / (2 * math.pi) * n) % 1 < 0.45)
        return mask

    @staticmethod
    def ridge(a: float, b: float) -> bool:
        """A low crest the length of a back, its edge scalloped."""
        return b >= 0.12 + 0.22 * (0.5 + 0.5 * math.sin(a * 2 * math.pi))

    @staticmethod
    def wave(a: float, b: float) -> bool:
        """A skirt fin that ripples: full at the body (a 0), its free edge waved along b."""
        return a <= 0.6 + 0.4 * math.sin(b * 14)

    @staticmethod
    def rounded(a: float, b: float) -> bool:
        return abs(2 * a - 1) ** 3 + abs(2 * b - 1) ** 3 <= 1.0

    @staticmethod
    def spines(n: int, web: float = 0.45) -> Mask:
        """n rays standing along a, webbed below ``web`` of their height (b 0 is the tips)."""
        def mask(a: float, b: float) -> bool:
            k = a * n
            ray = (k % 1) < (0.5 if n > 3 else 0.34)
            tall = 0.25 + 0.75 * math.sin(math.pi * min(1.0, (math.floor(k) + 0.5) / n * 1.1)) ** 0.5
            return b >= 1 - tall and (ray or b >= 1 - tall * web)
        return mask

    @staticmethod
    def rays(n: int, web: float = 0.5) -> Mask:
        """n rays fanning from a root at a 0 (a lionfish's breast fin), webbed near the root."""
        def mask(a: float, b: float) -> bool:
            k = b * n
            reach = 0.55 + 0.45 * math.sin(math.pi * (math.floor(k) + 0.5) / n)
            return a <= reach and ((k % 1) < 0.5 or a <= reach * web)
        return mask

    @staticmethod
    def threads(n: int, seed: int = 0) -> Mask:
        """n beaded threads hanging down b, each its own length, swaying a little."""
        def mask(a: float, b: float) -> bool:
            k = math.floor(a * n)
            if b > 0.35 + 0.65 * noise(k, seed, 11):
                return False
            centre = (k + 0.5 + 0.3 * math.sin(b * 9 + k * 2.1)) / n
            return abs(a - centre) < 0.5 / n * (0.55 if int(b * 40 + k) % 5 else 1.0)
        return mask

    @staticmethod
    def bristles(n: int, seed: int = 0) -> Mask:
        """A fringe of hairs standing off a limb, uneven."""
        def mask(a: float, b: float) -> bool:
            k = math.floor(a * n)
            return b >= 1 - (0.45 + 0.55 * noise(k, seed, 5)) and (k % 2 == 0 or b > 0.7)
        return mask

    @staticmethod
    def flip(m: Mask) -> Mask:
        return lambda a, b: m(1 - a, b)

    @staticmethod
    def turn(m: Mask) -> Mask:
        """The same outline with its two directions exchanged."""
        return lambda a, b: m(b, a)

    @staticmethod
    def upside(m: Mask) -> Mask:
        return lambda a, b: m(a, 1 - b)


@dataclass
class Eye:
    """An eye on each flank, where the creature's own coordinates say (z along, y down), ``size`` texels square."""
    z: float
    y: float
    size: int = 1
    colour: str = "0e0e14"
    ring: str = ""
    keys: tuple[str, ...] = ("body", "head")


Marks = Callable[[Texel, RGB], "RGB | RGBA | None"]


@dataclass
class Skin:
    ramps: dict[str, tuple[str, ...]]
    marks: Marks | None = None
    eyes: tuple[Eye, ...] = ()
    line: tuple[float, float] = (0.3, 0.72)     # where back gives way to flank, and flank to belly, down a side
    rays: dict[str, str] = field(default_factory=dict)   # a fin material's rays: "a" or "b", the way they run
    alpha: dict[str, int] = field(default_factory=dict)  # a material drawn see-through
    grain: float = 1.0                           # how much the hide's flecking shows

    def base(self, t: Texel) -> RGB:
        ramp = [rgb(h) for h in (self.ramps.get(t.box.key) or self.ramps["body"])]
        back, flank, belly = ramp[0], ramp[min(1, len(ramp) - 1)], ramp[min(2, len(ramp) - 1)]
        if t.box.plane:
            return back
        if t.face == "top":
            return back
        if t.face == "bottom":
            return belly
        frac = (t.j + 0.5) / t.fh + (noise(t.P[2] / 2, t.P[0] > 0, 3) - 0.5) * 0.12
        lo, hi = self.line
        return back if frac < lo else belly if frac > hi and t.fh > 2 else flank

    def shade(self, t: Texel, c: RGB) -> RGB:
        k = {"top": 1.05, "bottom": 0.86, "north": 0.98, "south": 0.93}.get(t.face, 1.0)
        if not t.box.plane and t.face not in ("top", "bottom") and t.fh >= 4:
            k *= 1.05 if t.j == 0 else 0.92 if t.j == t.fh - 1 else 1.0
        n = noise(t.P[0], t.P[1], t.P[2], 17)
        if n < 0.14 * self.grain:
            k *= 0.93
        elif n > 1 - 0.12 * self.grain:
            k *= 1.06
        return lit(c, k)

    def fin(self, t: Texel, c: RGB) -> RGB | None:
        """A plane's texel: nothing outside its outline, a dark rim, rays."""
        b, m = t.box, t.box.mask
        na, nb = {"x": (b.d, b.h), "y": (b.w, b.d), "z": (b.w, b.h)}[b.plane]
        if m:
            if not m(t.a, t.b):
                return None
            rim = any(not (0 <= t.a + da < 1 and 0 <= t.b + db < 1 and m(t.a + da, t.b + db))
                      for da, db in ((1 / na, 0), (-1 / na, 0), (0, 1 / nb), (0, -1 / nb)))
            if rim and min(na, nb) >= 3:
                return lit(c, 0.74)
        way = self.rays.get(b.key)
        if way and int((t.a * na) if way == "b" else (t.b * nb)) % 2 == 1:
            return lit(c, 0.86)
        return c

    def texel(self, t: Texel) -> RGBA | None:
        c = self.base(t)
        if t.box.plane:
            c = self.fin(t, c)  # type: ignore[assignment]
            if c is None:
                return None
        else:
            c = self.shade(t, c)
        alpha = self.alpha.get(t.box.key, 255)
        if self.marks:
            m = self.marks(t, c)
            if m is not None:
                if len(m) == 4:
                    c, alpha = m[:3], m[3]  # type: ignore[misc]
                else:
                    c = m  # type: ignore[assignment]
        for e in self.eyes:
            if t.box.key in e.keys and not t.box.plane and abs(t.n[0]) > 0.7:
                dz, dy = t.P[2] - e.z, t.P[1] - e.y
                if 0 <= dz < e.size and 0 <= dy < e.size:
                    glint = e.size >= 2 and dy < 1 and dz < 1
                    return (*((238, 240, 244) if glint else rgb(e.colour)), 255)
                if e.ring and -1 <= dz < e.size + 1 and -1 <= dy < e.size + 1:
                    return (*rgb(e.ring), 255)
        return (*c, alpha)


def paint(root: Part, size: int, skin: Skin) -> Image.Image:
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = im.load()
    for t in texels(root):
        c = skin.texel(t)
        if c is not None:
            px[t.px, t.py] = c
    return im
