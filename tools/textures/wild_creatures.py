#!/usr/bin/env python3
"""Draws the wild creatures' entity sheets (Exile Wilderness, #1777, #1778, #1779), original, in vanilla's manner.

    python3 tools/textures/wild_creatures.py

Each sheet is a list of boxes in Minecraft's box layout (the boxes are the models': client/WildBirdModel and its
kin). A box is filled face by face from a short ramp, lighter on top and darker beneath, with one-pixel flecks of the
ramp's neighbours; then marks (eyes, bars, spots) are set on named faces. Few colours, hard edges, no gradients.
"""
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[2] / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/entity"


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def shade(h, t):
    return tuple(max(0, min(255, round(c * t))) for c in rgb(h)[:3]) + (255,)


class Sheet:
    def __init__(self, name, w, h):
        self.im, self.rng, self.name = Image.new("RGBA", (w, h), (0, 0, 0, 0)), random.Random(name), name

    @staticmethod
    def faces(u, v, w, h, d):
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
                "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

    def box(self, u, v, w, h, d, top, side=None, belly=None, fleck=0.18):
        """Fills a box: its top, its sides (blending to the belly on the lowest row) and its belly."""
        side, belly = side or top, belly or side or top
        for face, (x0, y0, fw, fh) in self.faces(u, v, w, h, d).items():
            base = {"top": top, "bottom": belly}.get(face, side)
            for y in range(fh):
                for x in range(fw):
                    col = belly if face not in ("top", "bottom") and h > 2 and y == fh - 1 else base
                    light = {"top": 1.06, "bottom": .84, "front": 1.0, "back": .94}.get(face, .97)
                    if self.rng.random() < fleck:
                        light *= self.rng.choice((.88, 1.08))
                    self.im.putpixel((x0 + x, y0 + y), shade(col, light))
        return lambda face, pts, colour: self.marks(self.faces(u, v, w, h, d)[face], pts, colour)

    def marks(self, at, pts, colour):
        x0, y0, fw, fh = at
        for x, y in pts:
            if x < fw and y < fh:
                self.im.putpixel((x0 + x, y0 + y), rgb(colour))

    def save(self):
        path = OUT / f"{self.name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        self.im.save(path)


def both(mark, pts, colour, w):
    """The same marks on a box's two flanks: the right face runs back to front, the left front to back."""
    mark("left", pts, colour)
    mark("right", [(w - 1 - x, y) for x, y in pts], colour)


def small_bird(name, back, breast, belly, crown, face, bill, wing, leg, eye="14110f", tail=None, tail_len=4, bill_len=1):
    s = Sheet(f"bird/{name}", 32, 32)
    body = s.box(0, 0, 3, 3, 5, back, back, belly)
    body("front", [(x, y) for x in range(3) for y in range(3)], breast)
    both(body, [(0, 1), (0, 2), (1, 2), (2, 2)], breast, 5)
    head = s.box(16, 0, 3, 3, 3, crown, face, breast)
    both(head, [(1, 1)], eye, 3)
    s.box(0, 8, 1, 1, bill_len, bill, fleck=0)
    s.box(8, 8, 2, 1, tail_len, tail or back, tail or back, belly)
    w = s.box(0, 13, 1, 3, 4, wing)
    s.box(20, 8, 1, 2, 1, leg, fleck=0)
    return s, body, head, w


def wader(name, back, neck, belly, crown, bill, wing, leg, eye="14110f"):
    s = Sheet(f"bird/{name}", 64, 32)
    body = s.box(0, 0, 5, 5, 8, back, back, belly)
    head = s.box(26, 0, 3, 3, 4, crown, neck, neck)
    both(head, [(1, 1)], eye, 4)
    throat = s.box(40, 0, 2, 7, 2, neck, neck, neck)
    s.box(48, 0, 1, 1, 5, bill, fleck=0)
    s.box(30, 9, 3, 2, 3, wing, wing, belly)
    w = s.box(0, 13, 1, 4, 8, wing)
    s.box(26, 8, 1, 8, 1, leg, fleck=0)
    return s, body, head, throat, w


def birds():
    s, body, head, w = small_bird("thrush", "7a5c3c", "e9dcb8", "f1e9d2", "7a5c3c", "8a6a47", "4b3a2a", "6f5236", "c79b86")
    body("front", [(0, 0), (2, 1), (1, 2)], "4a3420")
    body("bottom", [(0, 1), (2, 2), (1, 4)], "5d4630")
    both(body, [(1, 2), (3, 2)], "5d4630", 5)
    s.save()
    s, body, head, w = small_bird("wren", "7b4a28", "a67c54", "b8966c", "70421f", "8a5a34", "5a4632", "6a3f20", "a5765a")
    both(head, [(0, 0), (1, 0)], "d9c29a", 3)
    for face in ("left", "right"):
        w(face, [(0, 1), (2, 1), (1, 2), (3, 2)], "45270f")
    s.save()
    s, body, head, w = small_bird("finch", "8c5a3c", "c9826a", "d9a48c", "6f8296", "c9826a", "8a94a0", "3a3230", "8a6a5a")
    for face in ("left", "right"):
        w(face, [(0, 0), (1, 0), (0, 1)], "f2ede2")
        w(face, [(3, 2), (2, 2)], "5d6b3a")
    s.save()
    s, body, head, w = small_bird("woodpecker", "1f1c1e", "e8dcc4", "d94a3a", "1f1c1e", "efe6d2", "2c2a2c", "1f1c1e", "5a5a5a",
                                  bill_len=3)
    head("back", [(0, 0), (1, 0), (2, 0)], "c8302a")
    both(head, [(0, 2), (2, 1)], "1f1c1e", 3)
    for face in ("left", "right"):
        w(face, [(0, 0), (1, 0), (0, 1), (2, 2), (3, 1)], "f0ead8")
    s.save()
    s, body, head, w = small_bird("kingfisher", "1f9bc0", "d9772f", "e08a3e", "176f9a", "1c86ae", "1c1a1a", "14708f", "c8452f",
                                  bill_len=3)
    body("top", [(1, y) for y in range(5)], "5fd4e8")
    head("top", [(0, 0), (2, 1), (1, 2)], "4fb8dc")
    both(head, [(0, 1)], "d9772f", 3)
    both(head, [(2, 1), (2, 2)], "f0ebe0", 3)
    s.save()
    s, body, head, w = small_bird("quail", "8a6b48", "b98d5e", "d8c29a", "5f452c", "8f6c48", "6a5844", "7a5b3c", "c9a27a",
                                  tail_len=1)
    both(head, [(0, 0), (1, 0), (2, 0)], "e6d6ac", 3)
    body("top", [(0, 1), (2, 2), (0, 4), (2, 0)], "e0cb9a")
    for face in ("left", "right"):
        w(face, [(0, 0), (2, 1), (1, 2)], "dcc694")
    s.save()
    s, body, head, throat, w = wader("heron", "8b97a3", "e4e4de", "d6d8d6", "eceae2", "d9a23c", "7d8996", "8a7a4c")
    both(head, [(1, 0), (2, 0), (3, 0)], "23252b", 4)
    throat("front", [(0, 1), (1, 3), (0, 5)], "3a3d44")
    for face in ("left", "right"):
        w(face, [(x, 3) for x in range(3, 8)], "3c424c")
    s.save()
    s, body, head, throat, w = wader("crane", "a3a8ac", "2a2b2f", "989da2", "b8342c", "8c8a6a", "969ca1", "33312f", eye="c8402c")
    both(head, [(2, 1), (3, 1), (3, 2)], "eceae4", 4)
    throat("back", [(0, 0), (1, 0), (0, 1), (1, 1), (0, 2), (1, 2)], "eceae4")
    for face in ("left", "right"):
        w(face, [(x, y) for x in range(5, 8) for y in (2, 3)], "3a3b3f")
    s.save()


def insects():
    for name, back, side, belly, leg in (("cricket", "2e241c", "3d2e20", "5a4530", "4a3622"),
                                         ("grasshopper", "7fa03c", "6b8a34", "b5b46a", "9a8a3e")):
        s = Sheet(f"insect/{name}", 32, 32)
        body = s.box(0, 0, 2, 2, 5, back, side, belly)
        head = s.box(0, 7, 2, 2, 2, back, side, belly)
        both(head, [(0, 0)], "0e0c0a" if name == "grasshopper" else "8a6a3a", 2)
        both(body, [(2, 0), (4, 0)], leg, 5)
        for u, v, w, h, d in ((14, 0, 1, 4, 1), (18, 0, 1, 1, 3)):
            s.box(u, v, w, h, d, leg)
        feet = s.box(8, 7, 2, 1, 2, leg)
        feet("front", [(0, 0)], back)
        s.box(16, 7, 2, 2, 2, leg, fleck=0)
        for face in ("top", "bottom", "right", "left", "back", "front"):  # the feelers: two threads, the rest clear
            x0, y0, w, h = Sheet.faces(16, 7, 2, 2, 2)[face]
            for x in range(w):
                for y in range(h):
                    if face != "top" or x != (0 if y else 1):
                        s.im.putpixel((x0 + x, y0 + y), (0, 0, 0, 0))
        s.save()
    s = Sheet("insect/cicada", 32, 32)
    s.box(0, 0, 3, 2, 4, "35402c", "4a5636", "8a8a5c")
    wing = s.box(0, 6, 4, 1, 6, "c9d4c0", fleck=.05)
    wing("top", [(0, y) for y in range(6)] + [(3, y) for y in range(6)] + [(1, 2), (2, 3), (1, 4), (2, 5)], "5d6a48")
    head = s.box(14, 0, 4, 2, 1, "35402c", "4a5636")
    head("front", [(0, 0), (3, 0)], "b4382c")
    s.box(20, 6, 3, 1, 3, "2e3526")
    s.save()
    s = Sheet("insect/mantis", 32, 32)
    body = s.box(0, 0, 2, 2, 6, "8fb04a", "7a9a3e", "c0c878")
    body("top", [(0, 1), (1, 3), (0, 5)], "a9c662")
    head = s.box(10, 0, 3, 2, 2, "8fb04a", "86a545")
    head("front", [(0, 0), (2, 0)], "3a2a1c")
    s.box(0, 8, 2, 1, 4, "6b8a34")
    s.box(12, 8, 1, 6, 1, "86a545")
    s.box(16, 8, 1, 1, 3, "7a9a3e")
    blade = s.box(16, 12, 1, 3, 1, "a9c662")
    blade("front", [(0, 1)], "5a7028")
    s.save()


def salamanders():
    s = Sheet("salamander/fire_salamander", 32, 32)
    body = s.box(0, 0, 3, 2, 7, "1c1a1c", "1c1a1c", "2a282a")
    body("top", [(0, 0), (0, 1), (2, 2), (2, 3), (0, 4), (1, 5), (2, 6)], "e8b52a")
    both(body, [(1, 0), (4, 1), (6, 0)], "e8b52a", 7)
    head = s.box(0, 9, 4, 2, 4, "1c1a1c", "1c1a1c", "2a282a")
    head("top", [(0, 1), (0, 2), (3, 1), (3, 2)], "e8b52a")
    both(head, [(1, 0)], "f2f0e8", 4)
    tail = s.box(13, 0, 2, 2, 4, "1c1a1c", "1c1a1c", "2a282a")
    tail("top", [(0, 1), (1, 3)], "e8b52a")
    s.box(16, 9, 1, 1, 4, "1c1a1c")
    s.box(0, 15, 2, 2, 1, "1c1a1c")
    s.save()
    s = Sheet("salamander/newt", 32, 32)
    body = s.box(0, 0, 3, 2, 7, "4a4232", "574c38", "d9792c")
    body("top", [(1, y) for y in range(0, 7, 2)], "2f2a20")
    body("bottom", [(0, 1), (2, 3), (0, 5)], "2a241a")
    both(body, [(2, 0), (5, 0)], "2f2a20", 7)
    head = s.box(0, 9, 4, 2, 4, "4a4232", "574c38", "d9792c")
    both(head, [(1, 0)], "e0b84a", 4)
    s.box(13, 0, 2, 2, 4, "4a4232", "574c38", "d9792c")
    s.box(16, 9, 1, 1, 4, "4a4232")
    s.box(0, 15, 2, 2, 1, "574c38")
    s.save()


def tree_frogs():
    """Vanilla's frog model (FrogModel's boxes), so its sheet's layout: 48 by 48."""
    for name, back, side, belly, eye, foot in (("green_tree_frog", "6fae3a", "5d9a34", "e6e2b4", "d8a832", "a9c46a"),
                                               ("grey_tree_frog", "8b8a7a", "77766a", "d8d4c2", "b88a3a", "a8a696"),
                                               ("red_eyed_tree_frog", "4fb52f", "3f76c4", "f2ead2", "d1281e", "f08a2a")):
        s = Sheet(f"frog/{name}", 48, 48)
        body = s.box(3, 1, 7, 3, 9, back, side, belly)
        s.box(0, 13, 7, 3, 9, back, side, belly)
        if name == "grey_tree_frog":
            body("top", [(2, 2), (3, 3), (4, 3), (2, 5), (5, 6), (3, 7)], "5f5e54")
        if name == "green_tree_frog":
            both(body, [(x, 1) for x in range(9)], "e8e0a0", 9)
        if name == "red_eyed_tree_frog":
            both(body, [(2, 1), (4, 1), (6, 1)], "f0d24a", 9)
        for v in (0, 5):
            ball = s.box(0, v, 3, 2, 3, back, eye)
            for face in ("front", "left", "right"):
                ball(face, [(1, 0), (1, 1)], "14110f")
        s.box(26, 5, 7, 2, 3, belly, belly, belly)
        for u, v in ((23, 13), (23, 22)):  # the mouth's lining: flat boxes
            for x in range(9, 16):
                for y in range(9):
                    for k in (0, 7):
                        s.im.putpixel((min(47, u + x + k), v + y), rgb("c98a7a"))
        for u, v in ((0, 32), (0, 38)):
            s.box(u, v, 2, 3, 3, back, side, belly)
        for u, v in ((14, 25), (0, 25)):
            s.box(u, v, 3, 3, 4, back, side, belly)
        for u, v in ((18, 40), (2, 40), (2, 32), (18, 32)):  # the feet: toes with round pads, on the top face only
            for toe in ((2, 1), (4, 0), (6, 1)):
                for x, y in ((toe[0], toe[1]), (toe[0], toe[1] + 1), (4 + (toe[0] - 4) // 2, toe[1] + 2)):
                    s.im.putpixel((u + 8 + x, v + y), rgb(foot))
            s.im.putpixel((u + 12, v + 4), rgb(foot))
        s.save()


ITEMS = {  # 16 by 16, a letter a shade; '.' clear
    "salamander_milk": ({"k": "2e2a26", "g": "8fa6a0", "l": "c9d8d2", "w": "f4efe0", "y": "e3d9b4", "c": "7a5a34", "d": "5a4024"}, [
        "......kkkk......", "......kcdk......", "......kcdk......", ".....kkkkkk.....", "......kglk......", "......kglk......",
        ".....kglllk.....", "....kgl..lgk....", "...kgl....lgk...", "...kgwwwwwygk...", "...klwwwwwygk...", "...kgwwwwyygk...",
        "...kgwwwyyygk...", "....kgyyyygk....", ".....kkkkkk.....", "................"]),
    "eye_of_newt": ({"k": "2a1e14", "o": "c8702a", "y": "eab64a", "l": "f6dc8c", "b": "14100c", "w": "fdf6e0", "r": "8f4a1e"}, [
        "................", "................", "................", ".....kkkkk......", "....kooooyk.....", "...koyyyyylk....",
        "...koyybbylk....", "...koybbwylk....", "...koybbbyyk....", "...koyybbyok....", "....koyyyok.....", ".....kkkork.....",
        "........krk.....", ".........kk.....", "................", "................"]),
    "tree_frog_slime": ({"k": "2c4a1c", "g": "6fae3a", "l": "9fd060", "w": "dcf2b0", "d": "4d8428"}, [
        "................", "................", "................", "......kkk.......", ".....kgglk......", "....kggllwk.....",
        "....kgglllk.kk..", "...kdggllgkkglk.", "...kdgggggggglk.", "...kddgggggggdk.", "....kddggggddk..", ".....kkddddkk...",
        ".......kkkk.....", "................", "................", "................"]),
}


def items():
    for name, (key, rows) in ITEMS.items():
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                if c != ".":
                    im.putpixel((x, y), rgb(key[c]))
        im.save(OUT.parent / f"item/{name}.png")


if __name__ == "__main__":
    birds()
    insects()
    salamanders()
    tree_frogs()
    items()
