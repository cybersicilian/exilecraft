#!/usr/bin/env python3
"""Painted HD skins for box models: each model pixel gets K x K texels (2 by default, a 32x look), shaded by
material and light, and every texel one of the palette's shades.

Used by ``geo_paint.py``. Ian, 2026-12-03: bosses "higher fidelity in terms of skin quality", then "these still have to
feel Minecraftesque": so the skin is what a Faithful-style 32x pack does to vanilla, not a smooth paint job. Shades come
only from the material's ramp, in crisp clusters, with vanilla's lit top-left and shaded bottom-right. Box UVs stay in model
pixels, so the model declares its texture size in model pixels and the PNG is K times larger; GeckoLib divides UVs by
the declared size, so every face simply gets K x K texels a pixel.

A face's colour is a shade of its material's palette ramp (``palette.json``): a "tone" (0 darkest to 1 lightest),
rounded to the nearest of the ramp's shades. The tone is built
up from: the material's base shade; the face's side (tops lit, undersides dark); light falling from the top left; a
bevel (lit top and left edges, shaded bottom and right) so boxes read rounded; occlusion at the foot of upright faces;
a soft sheen across metals; and painted detail from the material's swatch (``swatches/<name>.png``, cut from a
ChatGPT-painted sheet by ``swatches.py``; its light and dark shape the clusters, its colours are not used), or soft
noise where there is none. Weathering and finishes paint over that.

Finishes: rust, soot, verdigris, chipped / primer (enamel flaked to engine bronze or grey primer) (weathering); rivets, seams; filigree (engraved scrollwork, a texel wide); ticks
(degree marks down a fine hoop); cracks (molten, glowing); lightning (Resonance forks,
glowing); grille (molten bars on the front); stitching (a tar seam inside the edge); frost (glass sparkle, glowing);
stripe (a checked enamel band, glowing); casing / dark_casing (Create's casings: a frame a model pixel wide in the
body's metal round a panel of light or dark planks, on the sides and underside); glow (the whole box glows); hot (the ramp's top shades: white heat on ember);
clear (see-through glass: draw with a translucent render type); gel / dense (see-through slime and its darker,
near-opaque rind, likewise translucent; with layered, one calm shade a face, for a body of stepped layers); worn (bright
worn edges, on by default for metals).
And heat: the metal's own glow as it heats, painted on a heat sheet of its own (``heat_image``, ``<model>_heat.png``)
that the game draws over the intact skin and fades in (the Foundry Keeper's iron: client/HeatSheet,
FoundryKeeperGeoModel). Never on the glowmask: GeckoLib cuts every glowmask texel out of the skin.
"""
from __future__ import annotations

import os

import numpy as np
from PIL import Image

from entity_sheet import ramps, regions, seed

HERE = os.path.dirname(os.path.abspath(__file__))
SWATCH_DIR = os.path.join(HERE, "swatches")
Box = tuple[int, int, int, int, int]
GLOWING = {"ember", "resonance"}
METALS = {"brass", "gold", "bellbronze", "copper", "iron", "steel", "blackened_iron", "cast_iron", "cobalt",
          "silver", "electrum", "cinderite", "chrome", "engine_bronze"}
# Where each material's body sits on its ramp (0..1); the rest sit at the middle.
BASE = {"brass": 0.55, "gold": 0.55, "bellbronze": 0.5, "copper": 0.42, "blackened_iron": 0.42, "cast_iron": 0.45,
        "iron": 0.45, "slag": 0.5, "cobalt": 0.55, "linen": 0.62, "glass": 0.6, "resonance": 0.6, "ember": 0.6,
        "verdigris": 0.5, "storm_cloud": 0.45, "ink": 0.4, "raw_clay": 0.72,
        "enamel": 0.72, "chrome": 0.55, "void_violet": 0.42, "engine_bronze": 0.45}
# Polished and glossy surfaces mottle less: their detail is scaled down (chrome also carries a brighter highlight band).
CALM = {"chrome": 0.3, "enamel": 0.55}
# Vohr Ym Terat (docs/bosses/24): her blazing white sits high on its ramp; her shadow mass on the middle of its own.
BASE.update({"wraith_white": 0.82, "umbra": 0.5})
# The swatch each material paints its detail from, when the sheet has one.
SWATCH = {"brass": "gilt_brass", "gold": "gilt_brass", "bellbronze": "bell_bronze", "copper": "hammered_copper",
          "blackened_iron": "blackened_iron", "iron": "riveted_iron", "cast_iron": "cast_iron", "slag": "slag_crust",
          "cobalt": "cobalt_enamel", "linen": "canvas", "glass": "storm_glass", "storm_cloud": "thundercloud",
          "ember": "ember", "resonance": "star_light", "verdigris": "verdigris"}
# Kaplan's cloth, rags, leather, earth, skin, claws, mask and hood (the second swatch sheet, #2067).
SWATCH.update({"soot_cloth": "soot_wool", "soot_rag": "frayed_rag", "collier_leather": "worn_leather",
               "peat": "packed_earth", "char_hide": "charred_skin", "horn": "claw_horn", "fired_clay": "fired_clay",
               "deepslate": "felted_wool"})
# The Selenarch (plan 26): pitted anorthosite fleece, slate hide, glossy impact glass, mare basalt hooves.
BASE.update({'anorthosite': 0.62, 'hide': 0.45, 'impact_glass': 0.38, 'mare_basalt': 0.42})
CALM.update({'impact_glass': 0.35})
SWATCH.update({'anorthosite': 'hewn_stone', 'hide': 'felted_wool', 'mare_basalt': 'slag_crust'})
LIFT = {"top": 0.10, "bottom": -0.24, "north": 0.0, "east": -0.03, "west": -0.07, "south": -0.10}
UPRIGHT = ("north", "east", "west", "south")


# A look with "cells": N is built of blocks, as the world is (Ian, 2026-12-04, of Kaplan: "the textures don't look very
# minecraft"): every face is cut into N x N model-pixel squares on the model's own grid, so the squares line up from
# box to box, and each square takes its own shade of the ramp, like a wall of blocks; the swatch's pattern goes calm
# inside them. N = 8 is one block on screen for a model drawn at scale 2.
BLOCK_SHADES = np.array([-0.14, -0.07, 0.0, 0.0, 0.07, 0.14])
BLOCK_CALM = 0.35


def blocks(side: str, origin, size, cell: float, hm: int, wm: int) -> np.ndarray:
    """Each model pixel's block shade on one face of a cube at ``origin`` of ``size`` (model pixels): the face's
    columns and rows mapped to the model's axes the way box UV lays them out, cut into ``cell`` squares, each square's
    shade picked by a hash of where it is (and which plane it lies in), so a block keeps its shade on every box."""
    (ox, oy, oz), (sx, sy, sz) = origin, size
    i, j = np.arange(wm) + 0.5, np.arange(hm) + 0.5
    a, b, n = {"north": (ox + i, oy + sy - j, oz), "south": (-(ox + sx) + i, oy + sy - j, oz + sz),
               "east": (-(oz + sz) + i, oy + sy - j, ox), "west": (oz + i, oy + sy - j, ox + sx),
               "top": (ox + i, oz + j, oy + sy), "bottom": (ox + i, oz + j, oy)}[side]
    ca = np.floor(a / cell).astype(np.int64)[None, :]
    cb = np.floor(b / cell).astype(np.int64)[:, None]
    cn = int(np.floor(n / cell)) + {"north": 1, "south": 2, "east": 3, "west": 4, "top": 5, "bottom": 6}[side] * 7919
    hsh = (ca * 73856093) ^ (cb * 19349663) ^ (cn * 83492791)
    hsh = (hsh ^ (hsh >> 13)) * 1274126177
    return BLOCK_SHADES[(hsh ^ (hsh >> 16)) % len(BLOCK_SHADES)]


def smoothstep(a: float, b: float, x: np.ndarray) -> np.ndarray:
    t = np.clip((x - a) / (b - a), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def value_noise(rng: np.random.Generator, h: int, w: int, cell: float) -> np.ndarray:
    """Smooth noise in 0..1 with features about ``cell`` texels wide."""
    gh, gw = int(h / cell) + 3, int(w / cell) + 3
    grid = rng.random((gh, gw))
    y = np.arange(h) / cell
    x = np.arange(w) / cell
    y0, x0 = y.astype(int), x.astype(int)
    fy, fx = (y - y0)[:, None], (x - x0)[None, :]
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    a, b = grid[y0][:, x0], grid[y0][:, x0 + 1]
    c, d = grid[y0 + 1][:, x0], grid[y0 + 1][:, x0 + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


class Skin:
    """A texture and its glow mask at K texels a model pixel; ``cube`` paints one box from its spec."""

    def __init__(self, width: int, height: int, k: int = 2) -> None:
        self.k = k
        self.base = np.zeros((height * k, width * k, 4), dtype=np.float64)
        self.glow = np.zeros((height * k, width * k, 4), dtype=np.float64)
        # The heat sheet (``<model>_heat.png``), drawn over the intact skin; never the glowmask, whose texels GeckoLib
        # cuts out of the skin and draws from the skin's own colour (its AutoGlowingTexture).
        self.heat = np.zeros((height * k, width * k, 4), dtype=np.float64)
        self.ramps = {name: np.array([c[:3] for c in r], dtype=np.float64) for name, r in ramps().items()}
        self.swatches: dict[str, np.ndarray | None] = {}

    # -- colour ------------------------------------------------------------------------------------------------
    def colour(self, material: str, tone: np.ndarray) -> np.ndarray:
        """The ramp's shade nearest the tone: only palette colours, never a blend."""
        r = self.ramps[material]
        return r[np.clip(np.rint(np.asarray(tone) * (len(r) - 1)).astype(int), 0, len(r) - 1)]

    def swatch(self, material: str) -> np.ndarray | None:
        name = SWATCH.get(material, material)
        if name not in self.swatches:
            path = os.path.join(SWATCH_DIR, name + ".png")
            if os.path.exists(path):
                tile = np.asarray(Image.open(path).convert("RGB"), dtype=np.float64)
                tile = np.concatenate([tile, tile[:, ::-1]], axis=1)
                self.swatches[name] = np.concatenate([tile, tile[::-1]], axis=0)  # mirrored, so it tiles
            else:
                self.swatches[name] = None
        return self.swatches[name]

    def detail(self, material: str, h: int, w: int, rng: np.random.Generator) -> np.ndarray:
        """Zero-mean tone detail for an h x w face in model pixels: the material's swatch (mirrored to tile) averaged
        over each pixel's K x K texels, or soft noise, so light and dark come in pixel-sized clusters, never specks."""
        k = self.k
        sw = self.swatch(material)
        if sw is None:
            n = 0.7 * value_noise(rng, h, w, 2.5) + 0.3 * value_noise(rng, h, w, 1.2)
            return (n - n.mean()) / max(n.std(), 1e-6) * 0.09
        sh, sw_w = sw.shape[:2]
        oy, ox = int(rng.integers(0, sh)), int(rng.integers(0, sw_w))
        patch = sw[(np.arange(h * k)[:, None] + oy) % sh, (np.arange(w * k)[None, :] + ox) % sw_w]
        lum = (patch @ np.array([0.299, 0.587, 0.114])).reshape(h, k, w, k).mean(axis=(1, 3))
        return (lum - lum.mean()) / max(lum.std(), 1e-6) * 0.09

    # -- painting ----------------------------------------------------------------------------------------------
    def put(self, ys, xs, rgb, alpha: float = 255.0, glow: bool = False) -> None:
        self.base[ys, xs, :3] = rgb
        self.base[ys, xs, 3] = alpha
        if glow:
            self.glow[ys, xs, :3] = rgb
            self.glow[ys, xs, 3] = 255.0

    def cube(self, key: str, box: Box, spec: dict) -> None:
        """Paints one box; ``box`` is its box-UV (u, v, w, h, d) in texels."""
        material, finish = spec["material"], set(spec.get("finish", []))
        if material in METALS and "matte" not in finish:
            finish.add("worn")
        glows = material in GLOWING or "glow" in finish
        cell = spec.get("cells")
        for side, (x, y, w, h) in regions(box).items():
            if w <= 0 or h <= 0:
                continue
            rng = np.random.default_rng(seed(key + side))
            grid = blocks(side, spec["origin"], spec["size"], cell, -(-h // self.k), -(-w // self.k)) if cell else None
            self.face(side, x, y, w, h, material, finish, glows, rng, grid)

    def face(self, side: str, x: int, y: int, w: int, h: int, material: str, finish: set[str], glows: bool,
             rng: np.random.Generator, grid: np.ndarray | None = None) -> None:
        """One face, w x h texels at (x, y). Its body is shaded a model pixel at a time (K x K texels share a shade),
        so a face reads as a few calm clusters; only its rims, rivets, cracks and seams use single texels."""
        k = self.k
        hm, wm = -(-h // k), -(-w // k)  # a face a fraction of a pixel across still has one pixel's shade
        mj, mi = np.mgrid[0:hm, 0:wm]
        u, v = (mi + 0.5) / wm, (mj + 0.5) / hm
        upright = side in UPRIGHT
        tone = np.full((hm, wm), BASE.get(material, 0.5) + LIFT[side] + (0.32 if "hot" in finish else 0.0))
        tone += (0.12 if upright else 0.04) * (0.5 - v) + 0.04 * (0.5 - u)
        tone += self.detail(material, hm, wm, rng) * CALM.get(material, 1.0) * (1.0 if grid is None else BLOCK_CALM)
        if grid is not None:
            tone += grid
        if "dense" in finish:
            tone -= 0.15  # gel's rind: a deeper shade of the same slime
        if upright:
            tone -= 0.12 * smoothstep(0.7, 1.0, v)
        if material in METALS:
            band = u * 0.7 - v * 0.55 + 0.1
            shine = 0.2 if material == "chrome" else 0.08
            tone += shine * np.exp(-((band - 0.25) / 0.15) ** 2) * (1.0 if upright else 0.5)
        noise = (value_noise(rng, hm, wm, 1.5), value_noise(rng, hm, wm, 0.7), value_noise(rng, hm, wm, 3.5))
        rgb = self.colour(material, tone).astype(np.float64)
        rgb = self.weather(rgb, tone, side, u, v, noise, finish, upright)
        up = lambda a: np.repeat(np.repeat(a, k, axis=0), k, axis=1)
        rgb, tone_t = up(rgb)[:h, :w], up(tone)[:h, :w]
        jj, ii = np.mgrid[0:h, 0:w]
        # The rim, one texel wide: lit along the top and left, shaded along the bottom and right, as vanilla's
        # 32x packs draw a box's edge. Worn metal catches a brighter texel here and there along its lit rim.
        top, left, bottom, right = jj == 0, ii == 0, jj == h - 1, ii == w - 1
        for edge, lift in ((top, 0.2), (left, 0.12), (bottom, -0.2), (right, -0.12)):
            rgb[edge] = self.colour(material, tone_t[edge] + lift)
        if "worn" in finish:
            worn = (top | left) & (up(noise[1])[:h, :w] > 0.55)
            rgb[worn] = self.colour(material, np.full(worn.sum(), 0.97))
        alpha = 255.0
        if "clear" in finish:
            # Faint inside, a firmer rim: the game sorts translucent quads back to front, so where a glass is built
            # of overlapping boxes three panes can lie before what it holds. The pane takes the ramp's deep shades so
            # it tints what lies behind instead of clouding it; a face tall enough to read one carries a streak.
            rim = left | right | ((top | bottom) if h >= 6 * k else False)
            inside = ~rim
            rgb[inside] = self.colour(material, tone_t[inside] * 0.55)
            alpha = np.where(rim, 170.0, 50.0)
            if h >= 6 * k:
                uu, vv = (ii + 0.5) / w, (jj + 0.5) / h
                streak = np.abs((uu - vv * 0.8) - 0.18) < 0.035
                rgb[streak] = self.colour(material, np.full(streak.sum(), 0.98))
                alpha = np.where(streak, 235.0, alpha)
        if "gel" in finish and "layered" in finish:
            # Gel built of stepped layers (the Ooze Regent's drop): a face has no frame and no light band of its own
            # (either would draw every layer as a box), only one calm shade, its side's light, so the ledges (top
            # faces) catch the light; a wide ledge takes the glint, and a few bubbles float in it. Light passes
            # through gel, so an underside is only a little darker than a side.
            dense = "dense" in finish
            calm = np.full((h, w), BASE.get(material, 0.5) + max(LIFT[side], -0.1) - (0.08 if dense else 0.0))
            rgb = np.asarray(self.colour(material, calm), dtype=np.float64)
            alpha = np.full((h, w), 155.0 if dense else 120.0)
            if side == "top" and w >= 6 * k and h >= 6 * k:
                glint = ((ii >= k) & (ii < 3 * k) & (jj >= k) & (jj < 2 * k)) | ((ii >= k) & (ii < 2 * k) & (jj >= 2 * k)
                                                                              & (jj < 3 * k))
                rgb[glint] = self.colour(material, np.full(glint.sum(), 0.97))
                alpha = np.where(glint, 235.0, alpha)
            bubbles = rng.random((h, w)) < (0.004 if dense else 0.01)
            rgb[bubbles] = self.colour(material, np.full(bubbles.sum(), 0.88))
            alpha = np.where(bubbles, 205.0, alpha)
        elif "gel" in finish:
            # Slime gel: see-through, but thick enough to read as a body, so whatever it swallowed shows through it.
            # No glassy frame: a face's sides and foot melt into its body, only an upright face's top edge catches the
            # light (a meniscus), with a glint at the top left as vanilla's slime has and a few bubbles. "dense" is a
            # rind, a deeper, firmer skin. Drawn with a translucent render type, as glass is.
            dense = "dense" in finish
            # A calm body: light falls down the face in bands; clouds (the body's faint, the rind none) would break
            # into blotches once the shades snap to the ramp.
            calm = (BASE.get(material, 0.5) + LIFT[side] + (0.2 if upright else 0.06) * (0.5 - (jj + 0.5) / h)
                    + (0.0 if dense else 0.03) * (up(noise[2])[:h, :w] - 0.5) - (0.15 if dense else 0.0))
            rgb = np.asarray(self.colour(material, calm), dtype=np.float64)
            alpha = np.where(left | right | bottom, 185.0 if dense else 150.0, 165.0 if dense else 118.0)
            if upright:
                rgb[top] = self.colour(material, calm[top] + 0.18)
                alpha = np.where(top, 185.0, alpha)
            if w >= 5 * k and h >= 4 * k:
                glint = ((ii >= k) & (ii < 3 * k) & (jj >= k) & (jj < 2 * k)) | ((ii >= k) & (ii < 2 * k) & (jj >= 2 * k)
                                                                              & (jj < 3 * k))
                rgb[glint] = self.colour(material, np.full(glint.sum(), 0.97))
                alpha = np.where(glint, 235.0, alpha)
            bubbles = (rng.random((h, w)) < (0.004 if dense else 0.01)) & ~top
            rgb[bubbles] = self.colour(material, np.full(bubbles.sum(), 0.88))
            alpha = np.where(bubbles, 205.0, alpha)
        self.put(jj + y, ii + x, np.clip(rgb, 0, 255), alpha, glows)
        self.finish(side, x, y, w, h, material, finish, rng)

    def weather(self, rgb, tone, side, u, v, noise, finish, upright):
        coarse, fine, broad = noise
        if "verdigris" in finish:
            # Patina pools: a few broad patches, a little in the seams, and drips at the foot of upright faces. Its
            # shades stay low and middling, so it reads as green in the recesses, never as pale specks.
            groove = np.minimum(np.minimum(u, 1 - u), np.minimum(v, 1 - v)) < 0.1
            m = ((broad > 0.8) & (fine > 0.35)) | (groove & (broad > 0.62) & (fine > 0.62))
            if upright:
                m |= (v > 0.88 - 0.14 * broad) & (fine > 0.5)
            rgb[m] = self.colour("verdigris", np.clip(tone[m] * 0.5 + 0.12, 0.0, 0.62))
        if "rust" in finish:
            m = (coarse > 0.7) & (fine > 0.42)
            rgb[m] = self.colour("copper", tone[m] * 0.3 + 0.1)
        if finish & {"chipped", "primer"}:
            # Enamel flaked off the metal under it (Acts 8-9): chips crowd the box's edges and corners, where enamel
            # takes knocks, with a few scattered across the face. "chipped" shows dark engine bronze, "primer" grey.
            under = "engine_bronze" if "chipped" in finish else "steel"
            edge = np.minimum(np.minimum(u, 1 - u), np.minimum(v, 1 - v))
            m = ((edge < 0.05 + 0.04 * broad) & (coarse > 0.6)) | ((coarse > 0.86) & (broad > 0.6))
            rgb[m] = self.colour(under, np.clip(tone[m] * 0.55 + 0.05, 0.0, 0.7))
        if "soot" in finish and upright:
            m = v < (0.12 + 0.18 * coarse)
            rgb[m] = self.colour("blackened_iron", tone[m] * 0.6)
        return rgb

    # -- finishes ----------------------------------------------------------------------------------------------
    def finish(self, side, x, y, w, h, material, finish, rng):
        k = self.k
        if "rivets" in finish and side in UPRIGHT and w >= 4 * k and h >= 3 * k:
            rows = [k] + ([h - 2 * k] if h >= 6 * k else [])
            for cy in rows:
                for cx in range(k + k // 2, w - k, 4 * k):
                    self.dome(x + cx, y + cy + k // 2, max(1.2, 0.42 * k), "iron")
        if "seams" in finish and side in ("east", "west", "south") and w >= 5 * k and h >= 3 * k:
            c = x + w // 2
            self.put(np.arange(y + k, y + h - k), np.full(h - 2 * k, c), self.colour(material, np.array(0.05)))
            self.put(np.arange(y + k, y + h - k), np.full(h - 2 * k, c + 1), self.colour(material, np.array(0.8)))
        if "cracks" in finish:
            self.forks(x, y, w, h, rng, "ember", 4 if side in UPRIGHT else 2)
        if "lightning" in finish:
            self.forks(x, y, w, h, rng, "resonance", 2 if side in UPRIGHT else 1)
        if "grille" in finish and side == "north":
            jj, ii = np.mgrid[0:h, 0:w]
            frame = (ii < k) | (ii >= w - k) | (jj < k) | (jj >= h - k)
            bars = ((ii // k) % 3 == 0) & ~frame
            hot = ~frame & ~bars
            glow_t = 0.95 - 0.35 * np.abs((jj + 0.5) / h - 0.55)
            self.put(jj[hot] + y, ii[hot] + x, self.colour("ember", glow_t[hot]), glow=True)
            self.put(jj[bars] + y, ii[bars] + x, self.colour("iron", 0.25 + 0.3 * ((ii[bars] % k) == 0)))
        if "stitching" in finish and w >= 6 * k and h >= 6 * k:
            ink = self.colour("ink", np.array(0.6))
            for i in range(k, w - k):
                if (i // k) % 2 == 0:
                    self.put(np.array([y + k, y + h - k - 1]), np.array([x + i, x + i]), ink)
            for j in range(k, h - k):
                if (j // k) % 2 == 0:
                    self.put(np.array([y + j, y + j]), np.array([x + k, x + w - k - 1]), ink)
        if finish & {"casing", "dark_casing"} and side not in ("top",) and w >= 5 * k and h >= 4 * k:
            self.casing(x, y, w, h, "dark_casing" in finish, side in UPRIGHT, rng)
        if "frost" in finish:
            m = rng.random((h, w)) < 0.035
            jj, ii = np.nonzero(m)
            self.put(jj + y, ii + x, self.colour(material, np.full(len(jj), 0.98)), 235.0, glow=True)
        if "stripe" in finish and side in UPRIGHT:
            band = np.arange(y + h // 2 - k // 2, y + h // 2 - k // 2 + k)
            for i in range(w):
                bright = 0.95 if (i // k) % 2 == 0 else 0.62
                self.put(band, np.full(len(band), x + i), self.colour("resonance", np.full(len(band), bright)),
                         glow=True)

        if "heat" in finish:
            # The iron's own glow as it heats, on the heat sheet (the base stays cold iron): molten shades over the
            # whole face, a pixel at a time, brightest at its rim and on thin faces, where iron heats first. The game
            # draws it over the skin, faded in with the boss's heat (client/HeatSheet), so cold it does not show at
            # all. Never on the glowmask: GeckoLib would cut every one of these texels out of the skin (#2082).
            jj, ii = np.mgrid[0:h, 0:w]
            rim = np.minimum(np.minimum(ii, w - 1 - ii), np.minimum(jj, h - 1 - jj)) // k
            thin = max(0.0, 1.0 - min(w, h) / (8.0 * k))
            t = 0.45 + 0.4 * np.exp(-rim / 1.5) + 0.15 * thin
            self.heat[jj + y, ii + x, :3] = self.colour("ember", np.clip(t, 0.0, 1.0))
            self.heat[jj + y, ii + x, 3] = 255.0
        if "filigree" in finish and w >= 4 * k and h >= 3 * k:
            self.filigree(x, y, w, h, material)
        if "ticks" in finish:
            # Degree marks along a fine hoop: a dark notch every two pixels down the middle of its long side.
            long = max(w, h)
            for t in range(k, long - k, 2 * k):
                yy, xx = (y + h // 2, x + t) if w >= h else (y + t, x + w // 2)
                self.put(yy, xx, self.colour(material, np.array(0.15)))
        if "harlequin" in finish and side in UPRIGHT and w >= 3 * k and h >= 4 * k:
            self.harlequin(x, y, w, h, material, material in GLOWING or "glow" in finish)
        if "gilt" in finish and side in UPRIGHT and w >= 3 * k and h >= 3 * k:
            self.gilt(x, y, w, h, material in GLOWING or "glow" in finish)

    def gilt(self, x: int, y: int, w: int, h: int, glows: bool) -> None:
        """A gilt edge (Vohr Ym Terat's coat, plates and cuffs): a gold line a texel wide one texel in from the face's
        border, bright along its top and left and darker along its bottom and right, so it reads as a raised rim."""
        jj, ii = np.mgrid[0:h, 0:w]
        ring = np.minimum(np.minimum(ii, w - 1 - ii), np.minimum(jj, h - 1 - jj)) == 1
        lit = ring & ((jj == 1) | (ii == 1))
        for mask, tone in ((lit, 0.86), (ring & ~lit, 0.5)):
            ys, xs = jj[mask] + y, ii[mask] + x
            self.put(ys, xs, self.colour("gold", np.full(len(ys), tone)), glow=glows)

    def harlequin(self, x: int, y: int, w: int, h: int, material: str, glows: bool) -> None:
        """Harlequin lozenges (Vohr Ym Terat's motley): diamonds four model pixels wide and six tall, every other one a
        shade down its own ramp and their edges a shade further, so the white still blazes and the face's light and
        bevel read through; a gold pip where four diamonds meet."""
        k = self.k
        jj, ii = np.mgrid[0:h, 0:w]
        a = (ii + 0.5) / (4 * k) + (jj + 0.5) / (6 * k)
        b = (ii + 0.5) / (4 * k) - (jj + 0.5) / (6 * k)
        da, db = np.abs(a - np.round(a)), np.abs(b - np.round(b))
        seam = (da < 0.5 / (4 * k)) | (db < 0.5 / (4 * k))
        pip = (da < 0.9 / (4 * k)) & (db < 0.9 / (4 * k))
        dark = ((np.floor(a) + np.floor(b)) % 2 == 1) & ~seam
        ramp = self.ramps[material]
        for mask, step in ((dark, 1), (seam & ~pip, 2)):
            ys, xs = jj[mask] + y, ii[mask] + x
            here = self.base[ys, xs, :3]
            idx = np.argmin(((here[:, None, :] - ramp[None, :, :]) ** 2).sum(-1), axis=1)
            self.put(ys, xs, ramp[np.maximum(idx - step, 0)], glow=glows)
        ys, xs = jj[pip] + y, ii[pip] + x
        self.put(ys, xs, self.colour("gold", np.full(len(ys), 0.7)), glow=glows)

    def casing(self, x: int, y: int, w: int, h: int, dark: bool, upright: bool, rng: np.random.Generator) -> None:
        """Create's casing panel inside a one-pixel frame: planks two model pixels wide (across an upright face, along
        an underside), each its own shade with a little grain, a dark texel round the panel's edge."""
        k = self.k
        jj, ii = np.mgrid[k:h - k, k:w - k]
        across = jj if upright else ii
        plank = (across - k) // (2 * k)
        shade = (0.3 if dark else 0.6) + 0.07 * rng.standard_normal(int(plank.max()) + 1)[plank]
        tone = shade + 0.05 * rng.standard_normal(jj.shape).clip(-1.5, 1.5) * ((ii if upright else jj) % 3 == 0)
        tone = np.where((across - k) % (2 * k) == 2 * k - 1, shade - 0.18, tone)  # the gap between planks
        rim = (jj == k) | (jj == h - k - 1) | (ii == k) | (ii == w - k - 1)
        tone = np.where(rim, 0.06 if dark else 0.15, tone)
        self.put(jj + y, ii + x, self.colour("wood", tone))

    def filigree(self, x: int, y: int, w: int, h: int, material: str) -> None:
        """Engraved scrollwork one texel wide: a wave down the face's long side with a curl at every crest, cut dark
        with its lower lip catching the light, inside a fine border."""
        k = self.k
        horizontal = w >= h
        length, span = (w, h) if horizontal else (h, w)
        mid, amp = (span - 1) / 2.0, max(1.0, span / 2.0 - 1.5 * k)
        period = max(8 * k, 2 * span)
        dark, lit = self.colour(material, np.array(0.12)), self.colour(material, np.array(0.95))

        def mark(t: int, o: int, rgb) -> None:
            if k <= t < length - k and k <= o < span - k:
                self.put(*((y + o, x + t) if horizontal else (y + t, x + o)), rgb)

        for t in range(k, length - k):
            o = int(round(mid + amp * 0.55 * np.sin(2 * np.pi * t / period)))
            mark(t, o, dark)
            mark(t, o + 1, lit)
        for n in range(int(length / (period / 2)) + 1):
            tc = int(round(period / 4 + n * period / 2))
            up = 1 if n % 2 == 0 else -1
            oc = mid + up * (amp * 0.55 - 1.5 * k)
            r = 1.2 * k
            for a in np.linspace(0, 1.6 * np.pi, 10 * k):
                mark(int(round(tc + r * np.cos(a))), int(round(oc + up * r * np.sin(a))), dark)
        for t in range(k, length - k, 2):  # a dotted border, a texel in from the rim
            mark(t, k, dark)
            mark(t, span - k - 1, dark)

    def dome(self, cx: int, cy: int, r: float, material: str) -> None:
        span = int(np.ceil(r)) + 1
        for dy in range(-span, span + 1):
            for dx in range(-span, span + 1):
                d = np.hypot(dx, dy)
                if d <= r and 0 <= cy + dy < self.base.shape[0] and 0 <= cx + dx < self.base.shape[1]:
                    t = 0.55 - 0.38 * (dx + dy) / (r * 1.5) - (0.25 if d > r - 1 else 0)
                    self.put(cy + dy, cx + dx, self.colour(material, np.array(t)))

    def forks(self, x, y, w, h, rng, material, count) -> None:
        """Jagged glowing lines across a face: a bright core with a dimmer halo beside it."""
        k = self.k
        if w < 3 * k or h < 3 * k:
            return
        for _ in range(count):
            i, j = int(rng.integers(k, w - k)), int(rng.integers(k, h - k))
            down = rng.random() < 0.5
            length = int(rng.integers(3 * k, max(4 * k, (w + h) // 3)))
            for step in range(length):
                if not (1 <= i < w - 1 and 1 <= j < h - 1):
                    break
                core = 0.95 if length // 5 < step < 4 * length // 5 else 0.75
                self.put(y + j, x + i, self.colour(material, np.array(core)), glow=True)
                hi, hj = (i + 1, j) if down else (i, j + 1)
                if 1 <= hi < w - 1 and 1 <= hj < h - 1:
                    self.put(y + hj, x + hi, self.colour(material, np.array(core - 0.35)), glow=True)
                if down:
                    j, i = j + 1, i + int(rng.choice([-1, 0, 0, 0, 1]))
                else:
                    i, j = i + 1, j + int(rng.choice([-1, 0, 0, 0, 1]))

    def images(self) -> tuple[np.ndarray, np.ndarray]:
        return (np.clip(np.round(self.base), 0, 255).astype(np.uint8),
                np.clip(np.round(self.glow), 0, 255).astype(np.uint8))

    def heat_image(self) -> np.ndarray:
        """The heat sheet: the ``heat`` finish's molten shades, transparent wherever nothing heats."""
        return np.clip(np.round(self.heat), 0, 255).astype(np.uint8)
