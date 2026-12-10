"""Fits the barrier reef's draft (reef_drafts/reef_draft.png, ChatGPT image generation, prompt beside it; not repeatable,
so it is committed) to 16 px by docs/sprite-style.md's rule: a cell is solid when ink covers half of it, its colour is the
median of what it covers, at most 12 colours a sprite.

    python3 tools/textures/reef_fit.py            # rewrite the four textures
    python3 tools/textures/reef_fit.py --sheet o.png  # also a review sheet, 1x and 8x on a dark slot
"""
import pathlib, sys
import numpy as np
from PIL import Image

HERE = pathlib.Path(__file__).resolve().parent
OUT = HERE.parents[1] / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures"
NAMES = ["block/reef/anemone", "block/reef/sea_fan", "block/reef/urchin", "item/urchin_roe"]
SIZE, MOST = 16, 12

a = np.array(Image.open(HERE / "reef_drafts/reef_draft.png").convert("RGB")).astype(float)
ink = (a[..., 1] - np.maximum(a[..., 0], a[..., 2])) < 60  # the green key is out
h, w = ink.shape
icons = []
for n, name in enumerate(NAMES):
    y0, x0 = n // 2 * h // 2, n % 2 * w // 2
    part, rgb = ink[y0:y0 + h // 2, x0:x0 + w // 2], a[y0:y0 + h // 2, x0:x0 + w // 2]
    ys, xs = np.where(part.mean(1) > 0.01)[0], np.where(part.mean(0) > 0.01)[0]
    t, b, l, r = ys[0], ys[-1] + 1, xs[0], xs[-1] + 1
    cell = max(b - t, r - l) / (14 if "item" in name else 16)
    ox, oy = (l + r) / 2 - SIZE / 2 * cell, (b + (0 if "block" in name else cell)) - SIZE * cell  # blocks stand on the ground
    out = np.zeros((SIZE, SIZE, 4), np.uint8)
    for y in range(SIZE):
        for x in range(SIZE):
            ya, yb, xa, xb = (int(max(0, round(v))) for v in (oy + y * cell, oy + (y + 1) * cell, ox + x * cell, ox + (x + 1) * cell))
            m = part[ya:yb, xa:xb]
            if m.size and m.mean() >= 0.5:
                out[y, x] = (*np.median(rgb[ya:yb, xa:xb][m], axis=0).astype(int), 255)
    q = Image.fromarray(out[..., :3]).quantize(MOST + 1, dither=Image.Dither.NONE).convert("RGB")
    out[..., :3] = np.where(out[..., 3:] > 0, np.array(q), 0)
    im = Image.fromarray(out); p = OUT / f"{name}.png"; p.parent.mkdir(parents=True, exist_ok=True); im.save(p); icons.append(im)
if "--sheet" in sys.argv:
    s = Image.new("RGB", (4 * 140, 170), (40, 40, 44))
    for k, im in enumerate(icons):
        big = im.resize((128, 128), Image.NEAREST); s.paste(big, (k * 140 + 6, 6), big); s.paste(im, (k * 140 + 60, 146), im)
    s.save(sys.argv[sys.argv.index("--sheet") + 1])
