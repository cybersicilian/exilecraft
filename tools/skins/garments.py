"""Garments, hair and bodies for townsfolk skins, built on skin_kit. General pieces with no pack names; the pack's
outfits are compositions of these in folk_designs.py.

Band columns run right, front, left, back around a box (see skin_kit.Box). On a face, column 0 is the viewer's left
when looking at that face.
"""
from __future__ import annotations

import numpy as np

from skin_kit import clumps  # re-exported from pixel_style
from skin_kit import BODY, HAT, HEAD, JACKET, L_LEG, LEGS, PANTS, R_LEG, Box, Layer, arms, sleeves

# ---------------------------------------------------------------- palette (darkest first, six shades)

RAMPS: dict[str, list[str]] = {
    "eyew": ["b4b4b0", "f0f0ea"],
    "hair": ["4c4c4c", "6e6e6e", "949494", "b8b8b8", "d8d8d8", "f4f4f4"],
    "linen": ["6e6352", "8c806a", "a89c84", "c0b49a", "d4c9ae", "e4dbc4"],
    "oat": ["5e5546", "7a7060", "968b78", "ada28c", "c2b8a2", "d6ceb8"],
    "cream": ["8a7e66", "a49a80", "bcb298", "d0c8ae", "e0d8c0", "ece6d2"],
    "brown": ["3a2a1e", "4e3828", "62482f", "74573a", "866846", "987a54"],
    "leather": ["3c2516", "553520", "6e4429", "86552f", "9c6838", "b07c46"],
    "dark_leather": ["221610", "30201a", "3e2a20", "4c3428", "5a3e30", "684a38"],
    "green": ["24331f", "30442a", "3d5634", "4b683f", "5a7a4b", "6a8c58"],
    "moss": ["2e3a22", "3c4a2c", "4b5c36", "5a6e42", "6a804e", "7a925c"],
    "blue": ["1f2a3c", "2a384f", "354762", "415674", "4f6686", "5e7698"],
    "slate": ["2a2e34", "363b43", "434953", "505763", "5e6573", "6c7483"],
    "navy": ["161c2c", "1e263a", "283248", "323e58", "3e4c68", "4a5a78"],
    "red": ["3e1814", "58221a", "722c20", "8a3828", "a04632", "b45640"],
    "madder": ["4a1e1a", "642822", "7e3428", "964234", "aa5240", "bc6450"],
    "ochre": ["5a3e12", "76521a", "926824", "aa7c2e", "c0903a", "d2a448"],
    "oilskin": ["5c4a10", "7a6418", "987e22", "b0942e", "c6a83c", "d8bc4e"],
    "white": ["8e8e88", "aaaaa2", "c2c2ba", "d6d6ce", "e6e6de", "f4f4ee"],
    "straw": ["6e5a2a", "8a7234", "a68c42", "bea250", "d2b660", "e2c872"],
    "wool": ["4a4a46", "5e5e58", "72726a", "86867c", "9a9a8e", "aeaea0"],
    "plum": ["2c1c2c", "3a2438", "4a2e48", "5a3a58", "6a4868", "7a5878"],
    "teal": ["17333a", "1f444c", "29565e", "336870", "3e7a82", "4a8c94"],
    "iron": ["2e3034", "44474c", "5c6066", "767a80", "90949a", "aeb2b8"],
    "brass": ["4e3410", "6e4c18", "8e6622", "b08432", "cca448", "e4c264"],
    "copper": ["4a2214", "6a3420", "8a4a2c", "a8603a", "c27a4c", "d89466"],
    "glass": ["2a4a5a", "3a6478", "5a8aa0", "8ab4c8", "b8d8e6", "e0f2f8"],
    "lamp": ["8a6a10", "b08a18", "d8ae2a", "f0cc44", "fae27a", "fff4b8"],
    "rope": ["5a4a2e", "74603c", "8e784c", "a6905c", "baa46e", "cab880"],
    "soot": ["1a1a1a", "262626", "323232", "3e3e3e", "4a4a4a", "565656"],
}

SKIN_TONES: dict[str, list[str]] = {
    "fair": ["8a5a48", "b07a62", "d29a7e", "e8b496", "f4c8aa", "fbdcc0"],
    "light": ["7a4a36", "a0664c", "c48464", "da9e7c", "e8b694", "f2c8a8"],
    "tan": ["6a3e2a", "8e573c", "b07450", "c68c64", "d6a07a", "e2b48e"],
    "olive": ["56321e", "74462c", "92603e", "a8744e", "ba8862", "ca9a74"],
    "brown": ["3e2316", "56321f", "6e442c", "82543a", "94664a", "a6785a"],
    "deep": ["2a1810", "3a2218", "4c2e20", "5c3a2a", "6c4836", "7c5642"],
}

IRISES: dict[str, list[str]] = {
    "brown": ["2e1c10", "4a3020"], "blue": ["2a4a78", "3c6aa0"], "green": ["2f5a36", "467a4a"],
}

# Mid tone each hair colour should land on; the tint is mid over the grey ramp's mid (0x94).
HAIR_COLOURS: dict[str, tuple[str, int]] = {
    "black": ("2a201c", 5), "dark_brown": ("43302a", 6), "brown": ("644430", 6), "chestnut": ("7e4a2c", 4),
    "auburn": ("8e3e24", 2), "ginger": ("b4602a", 2), "sandy": ("9e7c4c", 3), "blond": ("c8aa6a", 3),
    "grey": ("8a8a86", 2), "white": ("cacac4", 1),
}


def hair_tint(name: str) -> str:
    mid = HAIR_COLOURS[name][0]
    return "".join(f"{min(255, round(int(mid[i:i + 2], 16) / 0x94 * 255)):02x}" for i in (0, 2, 4))


# ---------------------------------------------------------------- bodies

def body(seed: int, female: bool = False) -> Layer:
    """Bare skin on every base box with a face, ears and hands. Materials 'skin', 'lip' and 'iris' are ramped per
    variant. Female faces have a softer jaw, a lighter nose and coloured lips; draw them with the slim build."""
    L = Layer()
    for i, box in enumerate((HEAD, BODY, *arms(), R_LEG, L_LEG)):
        L.wrap(box, "skin", seed + i * 31, shades=(2, 3, 4), weights=(1, 8, 2), hem=False)
    fx, fy, _, _ = HEAD.face("front")
    for x in (range(1, 7) if female else range(8)):
        L.put(fx + x, fy + 7, "skin", 2)  # jaw shadow
    for x, mat, s in ((1, "eyew", 1), (2, "iris", 0), (5, "iris", 0), (6, "eyew", 1)):
        L.put(fx + x, fy + 4, mat, s)
    for x in (3, 4):
        L.put(fx + x, fy + 4, "skin", 4)  # bridge
        L.put(fx + x, fy + 5, "skin", 2 if female else 1)  # under the nose
        L.put(fx + x, fy + 6, "lip" if female else "skin", 1 if female else 0)  # mouth
    if female:
        L.put(fx + 1, fy + 3, "skin", 1)  # lashes at the outer corners
        L.put(fx + 6, fy + 3, "skin", 1)
    else:
        L.put(fx + 2, fy + 6, "skin", 2)
        L.put(fx + 5, fy + 6, "skin", 2)
    for side, col in (("right", 4), ("left", 3)):  # ears, a little behind the middle
        sx, sy, _, _ = HEAD.face(side)
        L.put(sx + col, sy + 4, "skin", 1)
        L.put(sx + col, sy + 5, "skin", 2)
    L.fill(HEAD.bottom(), "skin", seed + 3, shades=(1, 1, 2), weights=(1, 3, 1))
    for arm in arms():  # knuckles and the shadowed palm side
        x0, y0, _, _ = arm.face("front")
        for x in range(4):
            L.put(x0 + x, y0 + 11, "skin", 2)
    return L


# ---------------------------------------------------------------- hair

def _from_front(box: Box, side: str, f: int) -> int:
    """Band column on a side face for a distance f from the front edge (0..d-1)."""
    x0, _, _, _ = box.face(side)
    bx = box.band()[0]
    return x0 - bx + (box.d - 1 - f if side == "right" else f)


# Rows covered from the top: front (per column), sides (by distance from the front), back (per column).
HAIR_STYLES: dict[str, dict] = {
    "cropped": {"front": [3, 2, 2, 1, 2, 2, 1, 3], "side": [3, 3, 3, 4, 4, 5, 5, 5], "back": [5, 5, 6, 5, 5, 6, 5, 5]},
    "parted": {"front": [2, 2, 2, 1, 1, 2, 3, 3], "side": [3, 3, 4, 4, 5, 5, 6, 6], "back": [6] * 8, "part": 5},
    "bob": {"front": [7, 3, 2, 1, 1, 2, 3, 7], "side": [7] * 8, "back": [7] * 8, "thin_brows": True},
    "long": {"front": [8, 3, 2, 2, 2, 2, 3, 8], "side": [8] * 8, "back": [8] * 8, "down_back": 5, "shoulders": 2},
    "tied": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 3, 3, 4, 5, 6, 7], "back": [7] * 8, "tail": 6},
    "curly": {"front": [4, 3, 3, 2, 3, 2, 3, 4], "side": [6, 6, 7, 6, 7, 6, 7, 7], "back": [7] * 8, "grain": 0},
    "balding": {"front": [0] * 8, "side": [0, 0, 1, 3, 4, 5, 5, 5], "back": [5, 5, 6, 6, 6, 6, 5, 5], "crown": True,
                "beard": True},
    "braid": {"front": [4, 2, 2, 1, 1, 2, 2, 4], "side": [3, 3, 4, 4, 5, 6, 7, 7], "back": [7] * 8, "tail": 9,
              "plaits": True, "thin_brows": True},
    "bun": {"front": [3, 2, 1, 1, 1, 1, 2, 3], "side": [2, 2, 3, 3, 4, 5, 6, 6], "back": [6] * 8, "bun": True,
            "thin_brows": True},
    "cropped_beard": {"front": [2, 2, 1, 1, 1, 2, 2, 2], "side": [3, 3, 3, 4, 4, 4, 5, 5], "back": [5] * 8,
                      "beard": True},
}


def hair(style: str, seed: int) -> Layer:
    """Grey hair (tinted in game) on the base head; long styles fall down the back of the body."""
    spec = HAIR_STYLES[style]
    L = Layer()
    grain = spec.get("grain", 1)
    x0, y0, W, H = HEAD.band()
    n = clumps(seed, [1, 2, 3], [2, 5, 2], grain, shape=(H, W))

    def paint(col: int, depth: int):
        for y in range(min(depth, H)):
            shade = int(n[y, col]) + (1 if y == 0 else 0) - (1 if y == depth - 1 else 0)
            L.put(x0 + col, y0 + y, "hair", shade)

    fx = HEAD.face("front")[0] - x0
    bxx = HEAD.face("back")[0] - x0
    for i in range(8):
        paint(fx + i, spec["front"][i])
        paint(bxx + i, spec["back"][i])
        paint(_from_front(HEAD, "right", i), spec["side"][i])
        paint(_from_front(HEAD, "left", i), spec["side"][i])
    L.fill(HEAD.top(), "hair", seed + 5, shades=(2, 3, 4), weights=(2, 5, 2))
    tx, ty, tw, th = HEAD.top()
    if spec.get("crown"):
        for y in range(1, th - 2):
            for x in range(1, tw - 1):
                L.erase(tx + x, ty + y)
    if "part" in spec:
        for y in range(4):
            L.put(tx + spec["part"], ty + th - 1 - y, "hair", 0)
    # brows sit just above the eyes wherever the fringe leaves the row bare
    hx, hy, _, _ = HEAD.face("front")
    for x in ((2, 5) if spec.get("thin_brows") else (1, 2, 5, 6)):
        if spec["front"][x] <= 3:
            L.put(hx + x, hy + 3, "hair", 0)
    if spec.get("beard"):
        for x in range(8):
            L.put(hx + x, hy + 7, "hair", 1 + (x % 3 == 0))
        for x in (0, 1, 2, 5, 6, 7):
            L.put(hx + x, hy + 6, "hair", 2)
        for x in (0, 7):
            L.put(hx + x, hy + 5, "hair", 2)
        for side in ("right", "left"):
            for f in range(3):
                col = _from_front(HEAD, side, f)
                for y in range(4 + f, 8):
                    L.put(x0 + col, y0 + y, "hair", 2)
        bx, by, bw, bh = HEAD.bottom()
        for x in range(bw):
            L.put(bx + x, by + bh - 1, "hair", 1)  # under the chin, front edge
    if spec.get("down_back"):
        for y in range(spec["down_back"]):
            for x in range(1, 7):
                L.back(BODY, x, y, "hair", 2 + ((x + y) % 3 == 0) - (y == spec["down_back"] - 1))
    if spec.get("shoulders"):
        for y in range(spec["shoulders"]):
            L.front(BODY, 0, y, "hair", 2)
            L.front(BODY, 7, y, "hair", 2)
    if spec.get("tail"):
        for y in range(spec["tail"]):
            for x in (3, 4):
                plait = bool(spec.get("plaits")) and (x + y) % 2 == 0
                L.back(BODY, x, y, "hair", 2 + (x == 3) - (y == spec["tail"] - 1) - plait)
        L.back(HEAD, 3, 7, "hair", 0)
        if spec.get("plaits"):
            L.back(BODY, 3, spec["tail"] - 2, "rope", 3)
            L.back(BODY, 4, spec["tail"] - 2, "rope", 2)
    if spec.get("bun"):
        for y in range(1, 5):
            for x in range(2, 6):
                edge = y in (1, 4) or x in (2, 5)
                L.back(HEAD, x, y, "hair", 2 if edge else 4)
        L.back(HEAD, 3, 2, "hair", 5)
    return L


# ---------------------------------------------------------------- garments

def shirt(L: Layer, mat: str, seed: int, sleeves: str = "long", collar: str = "round", buttons: str | None = None,
          sleeve_mat: str | None = None):
    L.wrap(BODY, mat, seed, hem=False)
    if collar in ("v", "open"):
        for y, cols in ((0, (2, 3, 4, 5)), (1, (3, 4)), (2, (3, 4) if collar == "open" else ())):
            for x in cols:
                L.erase(BODY.face("front")[0] + x, BODY.face("front")[1] + y)
    elif collar == "round":
        for x in range(2, 6):
            L.front(BODY, x, 0, mat, 0)
    if buttons:
        for y in (2, 4, 6):
            L.front(BODY, 4, y, buttons, 1)
    sm = sleeve_mat or mat
    last = {"long": 9, "rolled": 5, "short": 2, "none": -1}[sleeves]
    for i, arm in enumerate(arms()):
        if last < 0:
            continue
        L.wrap(arm, sm, seed + 40 + i, rows=range(last + 1), hem=False)
        L.row(arm, last, sm, 1 if sleeves != "rolled" else 4)
        if sleeves == "rolled":
            L.row(arm, last - 1, sm, 3)


def trousers(L: Layer, mat: str, seed: int, to: int = 11, knees: bool = False):
    for i, leg in enumerate(LEGS):
        L.wrap(leg, mat, seed + i, rows=range(to + 1))
        if knees:
            L.front(leg, 1, 6, mat, 0)
            L.front(leg, 2, 6, mat, 1)


def boots(L: Layer, mat: str, seed: int, height: int = 3, cuff: str | None = None):
    for i, leg in enumerate(LEGS):
        L.wrap(leg, mat, seed + 10 + i, rows=range(12 - height, 12), top=False, shades=(1, 2, 2), weights=(2, 4, 1))
        L.row(leg, 12 - height, cuff or mat, 3)
        L.row(leg, 11, mat, 0)


def belt(L: Layer, mat: str, row: int = 8, buckle: str | None = "brass", pouches: str | None = None):
    L.row(BODY, row, mat, 1)
    if buckle:
        L.front(BODY, 3, row, buckle, 4)
        L.front(BODY, 4, row, buckle, 3)
    if pouches:
        for x in (0, 1, 6, 7):
            for y in (row + 1, row + 2):
                L.front(BODY, x, y, pouches, 2 if y == row + 1 else 1)
        L.front(BODY, 1, row + 1, "brass", 4)
        L.front(BODY, 6, row + 1, "brass", 4)


def skirt(L: Layer, mat: str, seed: int, rows: int, trim: str | None = None):
    """A tunic's or robe's skirt over the top of the legs (base layer)."""
    for i, leg in enumerate(LEGS):
        L.wrap(leg, mat, seed + 60 + i, rows=range(rows), top=True, hem=True)
        if trim:
            L.row(leg, rows - 1, trim, 3)


def apron(L: Layer, mat: str, seed: int, top: int = 2, to: int = 6, bib: bool = True, pocket: bool = True):
    """Over the front (jacket and pants overlays), tied at the back."""
    fx, fy, _, _ = JACKET.face("front")
    first = top if bib else 7
    n = clumps(seed, [1, 2, 3], [2, 5, 2], 1, shape=(12, 8))
    for y in range(first, 12):
        for x in range(1, 7):
            L.put(fx + x, fy + y, mat, int(n[y, x]))
    if bib:
        for y in range(first):
            L.put(fx + 1, fy + y, mat, 2)
            L.put(fx + 6, fy + y, mat, 2)
    for x in range(8):
        L.back(JACKET, x, 7, mat, 1)
    if pocket:
        for x in range(2, 6):
            L.put(fx + x, fy + 9, mat, 0 if x in (2, 5) else 1)
    for leg_i, pants in enumerate(PANTS):
        px, py, _, _ = pants.face("front")
        cols = (1, 2, 3) if leg_i == 0 else (0, 1, 2)
        for y in range(to + 1):
            for x in cols:
                L.put(px + x, py + y, mat, int(n[(y + 3) % 12, x]) - (y == to))


def dungarees(L: Layer, mat: str, seed: int):
    """Bib and braces over a shirt; the legs are the trousers."""
    trousers(L, mat, seed, to=11, knees=True)
    fx, fy, _, _ = BODY.face("front")
    n = clumps(seed + 5, [1, 2, 3], [2, 5, 2], 1, shape=(12, 8))
    for y in range(3, 12):
        for x in range(1, 7):
            L.put(fx + x, fy + y, mat, int(n[y, x]))
    for y in range(3):
        L.front(BODY, 1, y, mat, 2)
        L.front(BODY, 6, y, mat, 2)
    for y in range(8, 12):
        for side in ("right", "left", "back"):
            sx, sy, w, _ = BODY.face(side)
            for x in range(w):
                L.put(sx + x, sy + y, mat, int(n[y, x % 8]))
    for y in range(8):
        L.back(BODY, 1 + y * 6 // 8, y, mat, 2)
        L.back(BODY, 6 - y * 6 // 8, y, mat, 2)
    L.front(BODY, 1, 3, "iron", 4)
    L.front(BODY, 6, 3, "iron", 4)
    for x in range(2, 6):
        L.front(BODY, x, 5, mat, 0 if x in (2, 5) else 1)


def vest(L: Layer, mat: str, seed: int, to: int = 8, closed: bool = False):
    W = JACKET.around
    cols = [c for c in range(W) if closed or JACKET.side_of(c) != "front" or c - JACKET.d not in (3, 4)]
    L.wrap(JACKET, mat, seed, rows=range(to + 1), cols=cols, bottom=False)
    if closed:
        for y in (2, 4, 6):
            L.front(JACKET, 4, y, "brass", 3)


def coat(L: Layer, mat: str, seed: int, skirts: int = 6, with_sleeves: bool = True, trim: str | None = None,
         open_front: bool = True):
    W = JACKET.around
    cols = [c for c in range(W) if not open_front or JACKET.side_of(c) != "front" or c - JACKET.d not in (3, 4)]
    L.wrap(JACKET, mat, seed, cols=cols, hem=False)
    if trim:
        for y in range(12):
            if open_front:
                L.front(JACKET, 2, y, trim, 3)
                L.front(JACKET, 5, y, trim, 3)
    if with_sleeves:
        for i, s in enumerate(sleeves()):
            L.wrap(s, mat, seed + 20 + i, rows=range(10), hem=False)
            L.row(s, 9, trim or mat, 1 if not trim else 3)
    for i, p in enumerate(PANTS):
        inner = (p.d + p.w - 1) if i == 0 else p.d  # the front column at the opening
        cols = [c for c in range(p.around) if not open_front or c != inner]
        L.wrap(p, mat, seed + 30 + i, rows=range(skirts), cols=cols, bottom=False)
        if trim:
            L.row(p, skirts - 1, trim, 3, cols=cols)


def cloak(L: Layer, mat: str, seed: int, hood: bool = True, skirts: int = 8):
    W = JACKET.around
    cols = [c for c in range(W) if JACKET.side_of(c) != "front" or c - JACKET.d in (0, 1, 6, 7)]
    L.wrap(JACKET, mat, seed, cols=cols, hem=False)
    for i, s in enumerate(sleeves()):
        L.wrap(s, mat, seed + 20 + i, rows=range(9))
    for i, p in enumerate(PANTS):
        cols = [c for c in range(p.around) if p.side_of(c) != "front"]
        L.wrap(p, mat, seed + 30 + i, rows=range(skirts), cols=cols, bottom=False)
    if hood:
        hat(L, "hood", mat, seed + 50)


def hat(L: Layer, kind: str, mat: str, seed: int, band: str | None = None):
    """Headwear on the hat overlay. Kinds: cap, brimmed, kerchief, toque, helmet, kettle, skullcap, hood."""
    rows = {"cap": 3, "brimmed": 4, "kerchief": 2, "toque": 4, "helmet": 3, "kettle": 3, "skullcap": 2, "hood": 8}[kind]
    x0, y0, W, H = HAT.band()
    if kind == "hood":
        fcols = HAT.d, HAT.d + 7
        cols = [c for c in range(W) if HAT.side_of(c) != "front" or c in fcols]
        L.wrap(HAT, mat, seed, cols=cols, bottom=False)
        for x in range(8):
            for y in (0, 1):
                L.front(HAT, x, y, mat, 1 if y == 1 else 2)
        for y in range(2, 8):
            L.front(HAT, 0, y, mat, 1)
            L.front(HAT, 7, y, mat, 1)
        return
    shades = (3, 4, 4) if kind == "toque" else (1, 2, 3)
    L.wrap(HAT, mat, seed, rows=range(rows), bottom=False, shades=shades)
    if kind == "toque":
        for c in range(0, W, 2):
            for y in range(rows - 1):
                L.shift(x0 + c, y0 + y, -1)
    if kind == "brimmed":
        L.row(HAT, rows - 1, mat, 0)
        if band:
            L.row(HAT, rows - 2, band, 2)
    elif band:
        L.row(HAT, rows - 1, band, 2)
    if kind == "cap":
        for x in range(8):
            L.front(HAT, x, rows, mat, 0)  # the peak's shadow
    if kind == "kettle":  # a soldier's iron hat: a bright crown and a dark rolled brim
        L.row(HAT, rows - 1, mat, 1)
        L.row(HAT, 0, mat, 4)
        for x in range(8):
            L.front(HAT, x, rows, mat, 0)
    if kind == "helmet":
        L.row(HAT, rows - 1, mat, 0)
        for x, s in ((3, 4), (4, 5)):
            L.front(HAT, x, 1, "lamp", s)
        L.front(HAT, 2, 1, "brass", 2)
        L.front(HAT, 5, 1, "brass", 2)
    if kind == "kerchief":
        for y in range(2, 4):
            for x in (3, 4):
                L.back(HAT, x, y, mat, 2)


def goggles(L: Layer, row: int = 2):
    L.row(HAT, row, "dark_leather", 2)
    for x, mat, s in ((0, "brass", 2), (1, "glass", 3), (2, "brass", 3), (5, "brass", 2), (6, "glass", 3),
                      (7, "brass", 3), (3, "brass", 1), (4, "brass", 1)):
        L.front(HAT, x, row, mat, s)


def spectacles(L: Layer):
    for x, s in ((0, 2), (3, 3), (4, 3), (7, 2)):
        L.front(HAT, x, 4, "brass", s)


def gloves(L: Layer, mat: str, seed: int, rows: int = 3):
    for i, arm in enumerate(arms()):
        L.wrap(arm, mat, seed + i, rows=range(12 - rows, 12), top=False)
        L.row(arm, 12 - rows, mat, 3)


def strap(L: Layer, mat: str, bag: str | None = None):
    """A strap from the right shoulder to the left hip, front and back, and a bag on that hip."""
    for y in range(12):
        x = min(7, y * 8 // 12)
        L.front(JACKET, x, y, mat, 2)
        L.back(JACKET, 7 - x, y, mat, 1)
    if bag:
        sx, sy, _, _ = JACKET.face("left")
        for y in range(7, 12):
            for x in range(4):
                L.put(sx + x, sy + y, bag, 3 if y == 7 else (1 if y == 11 else 2))
        L.put(sx + 1, sy + 8, "brass", 4)


def scarf(L: Layer, mat: str, seed: int, tail: int = 4):
    L.wrap(JACKET, mat, seed, rows=range(2), top=True, bottom=False)
    for y in range(2, 2 + tail):
        L.front(JACKET, 2, y, mat, 2 - (y == 1 + tail))


def quilt(L: Layer, box: Box, every: int = 3):
    """Stitched padding: a darker seam every few rows on whatever is already drawn on the box."""
    x0, y0, W, H = box.band()
    for y in range(1, H, every):
        for x in range(W):
            L.shift(x0 + x, y0 + y, -1)


def stripes(L: Layer, box: Box, mat: str, shade: int, every: int = 2, rows=None):
    x0, y0, W, H = box.band()
    for y in (range(H) if rows is None else rows):
        if y % every == 0:
            for x in range(W):
                if L.alpha[y0 + y, x0 + x]:
                    L.put(x0 + x, y0 + y, mat, shade)


def checks(L: Layer, box: Box, mat: str, shade: int):
    x0, y0, W, H = box.band()
    for y in range(H):
        for x in range(W):
            if (x // 2 + y // 2) % 2 == 0 and L.alpha[y0 + y, x0 + x]:
                L.put(x0 + x, y0 + y, mat, shade)


def grime(L: Layer, seed: int, boxes=None, amount: int = 6):
    r = np.random.default_rng(seed)
    for box in boxes or (R_LEG, L_LEG, *arms()):
        x0, y0, W, H = box.band()
        for _ in range(amount):
            x, y = int(r.integers(W)), int(r.integers(H // 2, H))
            L.shift(x0 + x, y0 + y, -1)
