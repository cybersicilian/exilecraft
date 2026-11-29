#!/usr/bin/env python3
"""Campfire burn-stage textures, derived from vanilla's campfire art (Ian, 2026-11-29: "campfires should have visual
cues of burn state").

Reads vanilla 1.21.1 `campfire_log.png`, `campfire_log_lit.png` and `campfire_fire.png` from a folder (they are
Mojang's and are not committed; copy them out of the client jar, `assets/minecraft/textures/block/`) and writes the
stage textures into Exile Core's assets:

    python3 tools/textures/campfire_stages.py <folder with the vanilla pngs>

Each lit-log and fire texture keeps vanilla's frame layout (lit log: 4 frames of 16x16, interpolated, frametime 20;
fire: 8 frames, frametime 2), so the .mcmeta files written next to them match vanilla's.

Layout of campfire_log(_lit).png, as the template_campfire model reads it: rows 0-3 bark (log sides), rows 4-7 the
cut end (4x4 in the corner), rows 8-15 the bed under the logs (grey stones cold, glowing coals lit).
"""
import json
import os
import random
import sys

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "mods", "exile-core", "src", "main", "resources",
                   "assets", "exile_core", "textures", "block")

ASH = [(0x8a, 0x86, 0x80), (0x9e, 0x9a, 0x93), (0x74, 0x70, 0x6b), (0xb3, 0xae, 0xa6), (0x5e, 0x5b, 0x57)]
CHAR = [(0x1c, 0x18, 0x15), (0x26, 0x20, 0x1b), (0x33, 0x2a, 0x22), (0x14, 0x12, 0x11)]
WET_ASH = [(0x3c, 0x3e, 0x42), (0x4a, 0x4c, 0x50), (0x30, 0x32, 0x36), (0x56, 0x5a, 0x5f)]
EMBER_DIM = [(0x7a, 0x1e, 0x0c), (0x96, 0x2c, 0x0e), (0xb0, 0x3c, 0x10)]


def lum(p):
    return (p[0] * 299 + p[1] * 587 + p[2] * 114) / 1000


def is_ember(p):
    """A glowing pixel in the lit log: warm and bright (orange, yellow, the hot near-white)."""
    r, g, b = p[:3]
    return r > 0x90 and r > b + 0x40


def mix(a, b, t):
    return tuple(int(round(a[i] * (1 - t) + b[i] * t)) for i in range(3))


def darken(p, f):
    return tuple(int(p[i] * f) for i in range(3))


def desat(p, t):
    l = lum(p)
    return mix(p[:3], (l, l, l), t)


def put(im, x, y, rgb, a=255):
    im.putpixel((x, y), (int(rgb[0]), int(rgb[1]), int(rgb[2]), a))


def region(y):
    return "bark" if y < 4 else ("end" if y < 8 else "bed")


def charred_log(log, rng):
    """Out: blackened bark with grey ash flecks, a charred core in the cut end, a bed of pale ash."""
    im = log.copy()
    for y in range(16):
        for x in range(16):
            p = log.getpixel((x, y))
            if p[3] == 0:
                continue
            r = region(y)
            if r == "bark":
                c = mix(darken(p, 0.35), CHAR[(x * 7 + y * 3) % len(CHAR)], 0.55)
                if rng.random() < 0.16:
                    c = ASH[rng.randrange(len(ASH))]
                put(im, x, y, c)
            elif r == "end":
                ring = x in (0, 3) or y in (4, 7)
                put(im, x, y, mix(darken(p, 0.4), (0x4a, 0x46, 0x42), 0.5) if ring else CHAR[(x + y) % len(CHAR)])
            else:
                c = ASH[rng.randrange(len(ASH))]
                if rng.random() < 0.12:
                    c = CHAR[rng.randrange(len(CHAR))]
                put(im, x, y, c)
    return im


def wet_log(log, rng):
    """Doused: dark, cold, soaked bark with a few wet highlights; the bed a sludge of wet ash."""
    im = log.copy()
    for y in range(16):
        for x in range(16):
            p = log.getpixel((x, y))
            if p[3] == 0:
                continue
            r = region(y)
            if r == "bark":
                c = mix(desat(darken(p, 0.45), 0.45), (0x20, 0x26, 0x2e), 0.25)
                if rng.random() < 0.06:
                    c = (0x7e, 0x8a, 0x96)
                put(im, x, y, c)
            elif r == "end":
                put(im, x, y, mix(desat(darken(p, 0.4), 0.5), (0x18, 0x18, 0x1a), 0.4))
            else:
                c = WET_ASH[rng.randrange(len(WET_ASH))]
                if rng.random() < 0.08:
                    c = (0x8c, 0x98, 0xa4)
                put(im, x, y, c)
    return im


def scorched_log(log):
    """Bark that has burned a while (the low and dying fires' outer logs)."""
    im = log.copy()
    for y in range(16):
        for x in range(16):
            p = log.getpixel((x, y))
            if p[3] == 0:
                continue
            if region(y) == "bark":
                put(im, x, y, mix(darken(p, 0.55), CHAR[(x * 5 + y) % len(CHAR)], 0.35))
            elif region(y) == "end":
                put(im, x, y, darken(p, 0.6))
    return im


def lit_log_variant(lit, kind, rng):
    """kind: roaring (hotter embers), low (charring bark, red embers), dying (charred, a few deep-red embers in ash)."""
    w, h = lit.size
    im = lit.copy()
    for f in range(h // 16):
        pulse = 0.5 + 0.5 * ((f % 2) == 0)
        for y in range(16):
            for x in range(16):
                yy = f * 16 + y
                p = lit.getpixel((x, yy))
                if p[3] == 0:
                    continue
                r = region(y)
                ember = is_ember(p)
                if kind == "roaring":
                    if ember:
                        put(im, x, yy, mix(p, (0xff, 0xf2, 0xb8), 0.35))
                    continue
                if kind == "low":
                    if ember:
                        c = mix(p, (0xc0, 0x3a, 0x08), 0.45)
                        if lum(p) > 0xd0:
                            c = (0xe8, 0x8a, 0x1c)
                        put(im, x, yy, c)
                    elif r == "bark":
                        put(im, x, yy, mix(darken(p, 0.55), CHAR[(x * 5 + y) % len(CHAR)], 0.35))
                    elif r == "bed":
                        put(im, x, yy, mix(p, ASH[(x + y) % len(ASH)], 0.25))
                    continue
                # dying
                keep = ember and ((x * 31 + y * 17) % 5 == 0 or (r == "bed" and (x * 13 + y * 7) % 4 == 0))
                if keep:
                    put(im, x, yy, mix(EMBER_DIM[(x + y + f) % len(EMBER_DIM)], (0xd0, 0x50, 0x12), 0.35 * pulse))
                elif r == "bark":
                    c = mix(darken(p, 0.3), CHAR[(x * 7 + y * 3) % len(CHAR)], 0.6)
                    if (x * 11 + y * 5) % 9 == 0:
                        c = ASH[(x + y) % len(ASH)]
                    put(im, x, yy, c)
                elif r == "end":
                    put(im, x, yy, CHAR[(x + y) % len(CHAR)] if ember else darken(p, 0.45))
                else:
                    put(im, x, yy, ASH[(x * 3 + y * 5 + f) % len(ASH)] if (x + y) % 3 else darken(ASH[x % len(ASH)], 0.7))
    return im


def fire_variant(fire, kind):
    """roaring: hotter colours; low: flames cut to the lower half, redder; dying: a few low licks of red."""
    w, h = fire.size
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for f in range(h // 16):
        for y in range(16):
            for x in range(16):
                p = fire.getpixel((x, f * 16 + y))
                if p[3] == 0:
                    continue
                if kind == "roaring":
                    put(im, x, f * 16 + y, mix(p, (0xff, 0xf6, 0xd0), 0.3))
                elif kind == "low":
                    # drop the flame by 7 rows (the top falls away) and redden it
                    ny = y + 7
                    if ny < 16:
                        put(im, x, f * 16 + ny, mix(p, (0xb8, 0x34, 0x02), 0.35))
                else:
                    ny = y + 11
                    if ny < 16 and 3 <= x <= 12:
                        put(im, x, f * 16 + ny, mix(p, (0x9a, 0x22, 0x04), 0.5))
    return im


def mcmeta(path, data):
    with open(path + ".mcmeta", "w") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    src = sys.argv[1]
    log = Image.open(os.path.join(src, "campfire_log.png")).convert("RGBA")
    lit = Image.open(os.path.join(src, "campfire_log_lit.png")).convert("RGBA")
    fire = Image.open(os.path.join(src, "campfire_fire.png")).convert("RGBA")
    os.makedirs(OUT, exist_ok=True)
    rng = random.Random(27)
    log_meta = {"animation": {"interpolate": True, "frametime": 20}}
    fire_meta = {"animation": {"frametime": 2}}

    outputs = {
        "campfire_log_charred": charred_log(log, rng),
        "campfire_log_wet": wet_log(log, rng),
        "campfire_log_scorched": scorched_log(log),
    }
    for name, im in outputs.items():
        im.save(os.path.join(OUT, name + ".png"))
    for kind in ("roaring", "low", "dying"):
        p = os.path.join(OUT, f"campfire_log_lit_{kind}.png")
        lit_log_variant(lit, kind, rng).save(p)
        mcmeta(p, log_meta)
    for kind in ("roaring", "low", "dying"):
        p = os.path.join(OUT, f"campfire_fire_{kind}.png")
        fire_variant(fire, kind).save(p)
        mcmeta(p, fire_meta)
    print("wrote campfire stage textures to", os.path.normpath(OUT))


if __name__ == "__main__":
    main()
