#!/usr/bin/env python3
"""Paint Rhev Boul's 64x64 skin to RhevModel's UV layout (mods/exile-legends .../emporium/RhevModel.java).

    python3 tools/emporium/rhev_skin.py

Dusty sage skin, mulberry lining, tarnished brass and bone. Keep the strongest contrast at the eyes.
"""
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "mods", "exile-legends", "src", "main", "resources",
                   "assets", "exile_legends", "textures", "entity", "rhev_boul.png")
SKIN, SKIN_D, EAR_IN = (144, 152, 123), (95, 104, 87), (166, 126, 116)
VEST, VEST_D, POCKET, BUTTON = (91, 63, 66), (54, 42, 48), (130, 93, 77), (211, 176, 107)
PANTS, EYE, TOOTH = (66, 63, 61), (232, 214, 159), (210, 197, 169)
BROW, SHADOW, LIGHT = (66, 66, 54), (117, 125, 102), (171, 177, 145)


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
# Broken brow, eye bags, freckles, a bent smile, a light-catching bridge and a brass ear cuff.
d.line((8, 8, 15, 8), fill=SHADOW)
d.line((9, 9, 13, 9), fill=LIGHT)
d.point([(10, 9), (8, 12), (15, 13), (9, 15), (14, 15)], fill=SHADOW)
d.point([(9, 10), (10, 10), (13, 10), (14, 9)], fill=BROW)
d.point([(9, 13), (10, 13), (13, 13), (14, 13)], fill=SKIN_D)
d.point([(9, 14), (14, 13)], fill=(57, 43, 42))
d.line((35, 3, 36, 3), fill=LIGHT)
d.line((35, 4, 36, 4), fill=SKIN)
d.line((35, 6, 36, 6), fill=SHADOW)
d.line((35, 7, 36, 7), fill=(93, 81, 71))
for u in (0, 14):
    d.line((u + 1, 17, u + 6, 17), fill=LIGHT)
    d.line((u + 1, 21, u + 6, 21), fill=SKIN_D)
    d.line((u + 2, 18, u + 5, 18), fill=(129, 94, 89))
    d.point([(u + 3, 19), (u + 4, 19)], fill=(185, 146, 131))
d.line((5, 20, 5, 21), fill=BUTTON)
d.point((5, 20), fill=TOOTH)
for u in (40, 48):
    d.rectangle((u, 26, u + 7, 28), fill=VEST)
    d.line((u, 29, u + 7, 29), fill=TOOTH)
    d.line((u, 32, u + 7, 32), fill=SHADOW)
for u in (0, 12):
    d.line((u, 44, u + 11, 44), fill=(84, 78, 71))
    d.rectangle((u, 46, u + 11, 47), fill=(46, 37, 34))
d.point([(25, 28), (28, 28), (26, 29), (27, 29)], fill=TOOTH)
d.point([(26, 28), (27, 28), (27, 30)], fill=(62, 101, 99))
d.point([(27, 31), (27, 33), (29, 32)], fill=BUTTON)
d.line((24, 34, 29, 34), fill=VEST_D)
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print("wrote", os.path.normpath(OUT))
