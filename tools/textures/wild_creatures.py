#!/usr/bin/env python3
"""Draws the wild creatures' entity sheets (Exile Wilderness, #1777, #1778, #1779, #1514), original, in vanilla's manner.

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


# Folded primaries, shoulder and covert bars. Read front to back, including the mirrored wing.
# A dot keeps the original feather grain. Each row is one pixel high.
WINGS = {
    "thrush": ("442e29", "a57c4c", "ebcb8b", ".11. 2120 .100"),
    "wren": ("3e261f", "9b5a32", "d6a167", "1.10 .020 1010"),
    "finch": ("252231", "85813d", "fff2d8", ".200 2201 0020"),
    "woodpecker": ("171620", "403338", "fff5db", ".201 2002 0020"),
    "kingfisher": ("183d60", "197fb4", "65e8e5", "2221 1.10 .100"),
    "quail": ("503328", "b57b40", "eed194", "212. 1012 .210"),
    "driftlark": ("675035", "b6935a", "fffbea", "1.10 2222 .100"),
    "gale_swift": ("1b1d29", "475068", "929cb4", "211. ..10 0000"),
    "heron": ("303445", "6a7894", "c3cbd4", ".2221.10 .1.12100 1.210001 ..100000"),
    "crane": ("242434", "6d7383", "ebe5df", "22.222.. .21.2100 .1.11000 1.100000"),
}


def feathers(mark, name):
    dark, mid, light, bars = WINGS[name]
    rows = bars.split()
    for code, colour in enumerate((dark, mid, light)):
        both(mark, [(x, y) for y, row in enumerate(rows) for x, p in enumerate(row) if p == str(code)],
             colour, len(rows[0]))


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
    feathers(w, name)
    return s, body, head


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
    feathers(w, name)
    return s, body, head, throat


def birds():
    s, body, head = small_bird("thrush", "7a5c3c", "e9dcb8", "f1e9d2", "7a5c3c", "8a6a47", "4b3a2a", "6f5236", "c79b86")
    both(head, [(0, 0), (1, 0), (2, 2)], "e7c99c", 3)
    body("front", [(0, 0), (2, 1), (1, 2)], "4a3420")
    body("bottom", [(0, 1), (2, 2), (1, 4)], "5d4630")
    both(body, [(1, 2), (3, 2)], "5d4630", 5)
    s.save()
    s, body, head = small_bird("wren", "7b4a28", "a67c54", "b8966c", "70421f", "8a5a34", "5a4632", "6a3f20", "a5765a")
    both(head, [(0, 0), (1, 0)], "d9c29a", 3)
    s.save()
    s, body, head = small_bird("finch", "8c5a3c", "c9826a", "d9a48c", "6f8296", "c9826a", "8a94a0", "3a3230", "8a6a5a")
    both(head, [(0, 0), (1, 0), (2, 0)], "687b90", 3)
    head("front", [(0, 0), (1, 0), (2, 0)], "413436")
    s.save()
    s, body, head = small_bird("woodpecker", "1f1c1e", "e8dcc4", "d94a3a", "1f1c1e", "efe6d2", "2c2a2c", "1f1c1e", "5a5a5a",
                                  bill_len=3)
    head("top", [(1, 1), (1, 2)], "dd4336")
    both(head, [(0, 0), (1, 0), (2, 0)], "201c23", 3)
    head("back", [(0, 0), (1, 0), (2, 0)], "c8302a")
    both(head, [(0, 2), (2, 1)], "1f1c1e", 3)
    s.save()
    s, body, head = small_bird("kingfisher", "1f9bc0", "d9772f", "e08a3e", "176f9a", "1c86ae", "1c1a1a", "14708f", "c8452f",
                                  bill_len=3)
    body("top", [(1, y) for y in range(5)], "5fd4e8")
    head("top", [(0, 0), (2, 1), (1, 2)], "4fb8dc")
    both(head, [(0, 1)], "d9772f", 3)
    both(head, [(2, 1), (2, 2)], "f0ebe0", 3)
    s.save()
    s, body, head = small_bird("quail", "8a6b48", "b98d5e", "d8c29a", "5f452c", "8f6c48", "6a5844", "7a5b3c", "c9a27a",
                                  tail_len=1)
    both(head, [(0, 0), (1, 0), (2, 0)], "e6d6ac", 3)
    both(head, [(0, 1), (2, 1), (1, 2)], "422c26", 3)
    body("front", [(0, 1), (1, 2), (2, 1)], "784630")
    body("top", [(0, 1), (2, 2), (0, 4), (2, 0)], "e0cb9a")
    s.save()
    # The Welkin's two (docs/sky-life.md): the driftlark, sand-streaked with a cloud-white wing bar and outer tail; the
    # gale swift, soot-slate with a white throat and rump.
    s, body, head = small_bird("driftlark", "b79c6c", "efe4c4", "f6efdc", "9a7f52", "cdb78a", "6a5a44", "8f7650", "c9a27a",
                                  tail="f4f2ea")
    body("top", [(0, 0), (2, 1), (1, 2), (0, 3), (2, 4)], "8a6f46")
    head("top", [(1, 0), (1, 1), (0, 2), (2, 2)], "7a6038")
    both(head, [(0, 0), (2, 0)], "f1e8cf", 3)
    s.save()
    s, body, head = small_bird("gale_swift", "3c4150", "e8ecf0", "4a5062", "2f3340", "3c4150", "1c1c20", "2a2e3a", "4a4a52",
                                  tail="2a2e3a")
    body("front", [(0, 2), (1, 2), (2, 2)], "4a5062")
    body("top", [(0, 4), (1, 4), (2, 4)], "e8ecf0")
    both(body, [(0, 1), (0, 2), (1, 2), (2, 2)], "4a5062", 5)
    head("front", [(0, 2), (1, 2), (2, 2)], "e8ecf0")
    s.save()
    s, body, head, throat = wader("heron", "8b97a3", "e4e4de", "d6d8d6", "eceae2", "d9a23c", "7d8996", "8a7a4c")
    both(head, [(1, 0), (2, 0), (3, 0)], "23252b", 4)
    both(head, [(0, 1), (2, 1)], "d19932", 4)
    both(throat, [(1, y) for y in range(2, 7)], "96a5b5", 2)
    throat("front", [(0, 1), (1, 3), (0, 5)], "3a3d44")
    s.save()
    s, body, head, throat = wader("crane", "a3a8ac", "2a2b2f", "989da2", "b8342c", "8c8a6a", "969ca1", "33312f", eye="c8402c")
    both(head, [(2, 1), (3, 1), (3, 2)], "eceae4", 4)
    both(head, [(0, 0), (1, 0)], "d24a35", 4)
    both(throat, [(1, y) for y in range(4)], "ede5ce", 2)
    throat("back", [(0, 0), (1, 0), (0, 1), (1, 1), (0, 2), (1, 2)], "eceae4")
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


def drawn(im, u, v, key, rows, alpha=255):
    """Rows of letters, a colour a letter, at (u, v); '.' stays as it is."""
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".":
                im.putpixel((u + x, v + y), rgb(key[c])[:3] + (alpha,))


def sky():
    """The sky critters and the cave's glowworm (SkyCritterRenderer, GlowwormRenderer)."""
    # The sky moth: furred and cream, its wings dusk-brown at the root, banded, each with a lilac eyespot.
    s = Sheet("sky/sky_moth", 32, 32)
    body = s.box(0, 0, 2, 2, 4, "e9dcc0", "d6c4a0", "b89f78")
    body("top", [(0, 1), (1, 1), (0, 0), (1, 0)], "8a6c4c")
    body("top", [(0, 3), (1, 3)], "f7efdc")
    both(body, [(1, 0), (3, 0)], "8a6c4c", 4)
    body("front", [(0, 0), (1, 0)], "2a1e2c")
    drawn(s.im, 16, 0, {"a": "a98a5e", "b": "6d5238"}, ["aa", "bb"])
    key = {"b": "6d5238", "d": "9a7a54", "c": "e0cda4", "l": "f5ecd4", "o": "3a2a4c", "v": "a98fd8"}
    wing = ["bdclb", "dcovd", "dclcb", "bdcb."]  # root to tip; the back edge first
    for u, rows in ((4, wing), (9, wing)):
        drawn(s.im, u, 8, key, rows)
        drawn(s.im, u, 12, key, [r[::-1] for r in rows])
    s.save()

    # The petal skimmer (the moth's boxes): a leaf-green body under two wings that are cherry petals, rose at the root
    # and nearly white at the notched tip, one dark vein down each.
    s = Sheet("sky/petal_skimmer", 32, 32)
    body = s.box(0, 0, 2, 2, 4, "bfd9a0", "a6c487", "8fae72")
    body("top", [(0, 0), (1, 0)], "7d9a60")
    body("front", [(0, 0), (1, 0)], "2c3a22")
    drawn(s.im, 16, 0, {"a": "7d9a60", "b": "5c7446"}, ["aa", "bb"])
    key = {"r": "b88791", "d": "d6a5af", "p": "e8b8c2", "l": "f4c6cf", "w": "fadde3", "v": "a8687a"}
    wing = ["rdplw", "vvvpl", "dpllw", "rdpl."]
    for u, rows in ((4, wing), (9, wing)):
        drawn(s.im, u, 8, key, rows)
        drawn(s.im, u, 12, key, [r[::-1] for r in rows])
    s.save()

    # The mere skater (the moth's boxes): a slim pond-dark body with a silver flank, and for wings two flat pairs of
    # hair-thin legs, each ending in the pale dimple it presses into the water.
    s = Sheet("sky/mere_skater", 32, 32)
    body = s.box(0, 0, 2, 2, 4, "3a4a52", "56686f", "9fb4bc", fleck=.1)
    body("top", [(0, 1), (1, 2)], "2a363c")
    body("front", [(0, 0), (1, 0)], "111618")
    drawn(s.im, 16, 0, {"a": "2a363c", "b": "1c2428"}, ["aa", "bb"])
    key = {"k": "2a363c", "f": "cfe6ee"}
    legs = ["kkkkf", ".....", ".....", "kkkkf"]
    for u in (4, 9):
        drawn(s.im, u, 8, key, legs)
        drawn(s.im, u, 12, key, [r[::-1] for r in legs])
    s.save()

    # The skyjelly: a clear bell, rose at the crown, violet at the hem, over a bright heart; threads that fade out.
    s = Sheet("sky/skyjelly", 32, 32)
    key = {"p": "f3c9e6", "w": "fdf0fb", "l": "c9b4ee", "m": "a695e0", "d": "7f78cc", "h": "fbe3a8"}
    drawn(s.im, 6, 0, key, ["lppppl", "pwpplp", "ppwlpp", "pplwpp", "plppwp", "lppppl"], 190)
    drawn(s.im, 12, 0, key, ["dmmmmd", "ml..lm", "m....m", "m....m", "ml..lm", "dmmmmd"], 150)
    for u in (0, 6, 12, 18):
        drawn(s.im, u, 6, key, ["pwpppl", "lpllpl", "mlmlml", "d.dd.d"], 175)
    drawn(s.im, 4, 10, key, ["phhp", "hwhh", "hhwh", "phhp"], 230)
    drawn(s.im, 8, 10, key, ["mppm", "phhp", "phhp", "mppm"], 230)
    for u in range(0, 16, 4):
        drawn(s.im, u, 14, key, ["phhp"], 230)
    for i in range(4):
        for k in (0, 1):
            for y, (c, a) in enumerate((("l", 210), ("p", 190), ("m", 160), ("w", 170), ("d", 90))):
                drawn(s.im, i * 2 + k, 16 + (y if i % 2 == 0 or y > 2 else (y + 1) % 3), key, [c], a)
    s.save()

    # The glowworm: a ringed larva with a lit tail, and beaded threads, each bead a drop of light.
    s = Sheet("glowworm", 16, 16)
    body = s.box(0, 0, 1, 1, 4, "4fb6a4", "3d978c", "2f7a78", fleck=0)
    for face in ("top", "bottom"):
        body(face, [(0, 0)], "eafff2")
        body(face, [(0, 2)], "2f7a78")
    both(body, [(3, 0)], "c8ffe6", 4)
    both(body, [(1, 0)], "2f7a78", 4)
    body("back", [(0, 0)], "eafff2")
    body("front", [(0, 0)], "8a5a3c")
    for i, long in enumerate((9, 7, 8)):
        for k in (0, 1):
            for y in range(long):
                bead = (y + i) % 3 == 2 or y == long - 1
                s.im.putpixel((i * 2 + k, 6 + y), rgb("d8fff0" if bead else "5fc9c0")[:3] + (255 if bead else 120,))
    s.save()


def crystalback():
    """The pale cave shrew and its crystal (CrystalbackRenderer), the crystal in greys the gem's colour tints."""
    s = Sheet("crystalback", 32, 32)
    body = s.box(0, 0, 4, 3, 6, "b9b0ac", "cfc7c0", "ece5da", fleck=.12)
    body("top", [(1, 2), (2, 2), (1, 3), (2, 3), (1, 4), (2, 1)], "8f8894")  # skin darkened round the crystal's root
    body("top", [(0, 2), (3, 3), (0, 4), (3, 1)], "a49ca0")
    both(body, [(0, 0), (2, 0), (3, 0), (5, 0)], "b0a7a4", 6)
    both(body, [(1, 1), (4, 1)], "ddd6cd", 6)
    s.box(20, 0, 1, 2, 1, "e2a39c", "d8918c", "c47c7c", fleck=0)
    head = s.box(0, 9, 3, 3, 3, "b9b0ac", "cfc7c0", "ece5da", fleck=.1)
    head("top", [(0, 0), (2, 0)], "e2a39c")  # the ears
    both(head, [(2, 0)], "e2a39c", 3)
    both(head, [(0, 1)], "1a1418", 3)
    both(head, [(1, 2), (2, 2)], "e6ded4", 3)
    head("front", [(0, 1), (2, 1)], "1a1418")
    head("front", [(1, 0)], "a49ca0")
    snout = s.box(12, 9, 1, 1, 2, "e8b0a6", "e2a39c", "d8918c", fleck=0)
    snout("front", [(0, 0)], "9c4c58")
    tail = s.box(0, 15, 1, 1, 4, "e2a39c", "d8918c", "c47c7c", fleck=0)
    tail("top", [(0, 0), (0, 2)], "c47c7c")
    s.save()
    s = Sheet("crystalback_crystal", 32, 32)
    for u, w, h, d in ((0, 2, 5, 2), (8, 2, 3, 2), (14, 2, 4, 2)):
        for y in range(d + h):
            for x in range(2 * (w + d)):
                if y < d:
                    grey = 255 if (x + y) % 2 else 226
                else:  # one bright edge a facet, dark in its lee, and darker toward the root
                    grey = (236, 168)[x % 2] - 14 * (y - d) * (x // 2 % 2 + 1) // 2
                    grey = 255 if y == d + x // 2 % 2 and x % 2 == 0 else grey
                s.im.putpixel((u + x, 20 + y), (grey, grey, min(255, grey + 6), 225 if y < d + h - 1 else 250))
    s.save()


if __name__ == "__main__":
    birds()
    insects()
    salamanders()
    tree_frogs()
    sky()
    crystalback()
