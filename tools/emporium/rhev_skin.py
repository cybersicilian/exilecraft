#!/usr/bin/env python3
"""Paint Rhev Boul's 64x64 skin to RhevModel's UV layout (mods/exile-legends .../emporium/RhevModel.java).

    python3 tools/emporium/rhev_skin.py

A stand-in drawn in code (sickly green gremlin, brown waistcoat with pockets); a ChatGPT-drawn sheet fitted by the
pack's 3D-model rules can replace it. Writes assets/exile_legends/textures/entity/rhev_boul.png.
"""
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "mods", "exile-legends", "src", "main", "resources",
                   "assets", "exile_legends", "textures", "entity", "rhev_boul.png")
SKIN, SKIN_D, EAR_IN = (122, 150, 70), (92, 118, 52), (196, 120, 110)
VEST, VEST_D, POCKET, BUTTON = (110, 70, 38), (78, 48, 26), (140, 94, 54), (226, 190, 80)
PANTS, EYE, TOOTH = (58, 50, 44), (240, 220, 60), (236, 232, 210)


def box(d, u, v, w, h, dp, col, dark=None):
    """Fill a box's unfolded UV region (vanilla layout) with col; top/bottom lighter/darker."""
    d.rectangle([u + dp, v, u + dp + w - 1, v + dp - 1], fill=col)
    d.rectangle([u + dp + w, v, u + 2 * w + dp - 1, v + dp - 1], fill=dark or col)
    d.rectangle([u, v + dp, u + 2 * dp + 2 * w - 1, v + dp + h - 1], fill=col)


img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
box(d, 0, 0, 8, 8, 8, SKIN, SKIN_D)                 # head
d.rectangle([8 + 1, 8 + 3, 8 + 2, 8 + 4], fill=EYE)  # eyes, front face at (8,8)
d.rectangle([8 + 5, 8 + 3, 8 + 6, 8 + 4], fill=EYE)
d.point([(8 + 2, 8 + 4), (8 + 5, 8 + 4)], fill=(20, 20, 20))
d.rectangle([8 + 2, 8 + 6, 8 + 5, 8 + 6], fill=(60, 30, 30))  # mouth with two crooked teeth
d.point([(8 + 3, 8 + 6), (8 + 5, 8 + 6)], fill=TOOTH)
d.line([(8 + 1, 8 + 2), (8 + 2, 8 + 2)], fill=SKIN_D)         # brows
d.line([(8 + 5, 8 + 2), (8 + 6, 8 + 2)], fill=SKIN_D)
box(d, 32, 0, 2, 5, 3, SKIN, SKIN_D)                # nose
d.rectangle([35, 3, 36, 4], fill=SKIN_D)            # nostrils on the front
for u in (0, 14):                                    # ears, inner pink on the face sides
    box(d, u, 16, 6, 5, 1, SKIN, SKIN_D)
    d.rectangle([u + 2, 17, u + 5, 21], fill=EAR_IN)
box(d, 0, 24, 6, 7, 4, VEST, VEST_D)                # body, waistcoat
box(d, 20, 24, 6, 7, 4, VEST, VEST_D)               # waistcoat's outer layer (same box, inflated)
# pockets on the front, two rows
for (x, y) in ((24, 29), (28, 29), (24, 32), (28, 32)):
    d.rectangle([x, y, x + 1, y + 1], fill=POCKET)
    d.line([(x, y), (x + 1, y)], fill=VEST_D)
d.line([(26, 29), (26, 34)], fill=VEST_D)           # opening
d.point([(25, 30), (25, 32)], fill=BUTTON)
box(d, 40, 24, 2, 7, 2, SKIN, SKIN_D)               # arms
box(d, 48, 24, 2, 7, 2, SKIN, SKIN_D)
d.rectangle([40, 29, 47, 30], fill=VEST)            # rolled sleeves
box(d, 0, 40, 3, 5, 3, PANTS, PANTS)                # legs
box(d, 12, 40, 3, 5, 3, PANTS, PANTS)
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print("wrote", os.path.normpath(OUT))
