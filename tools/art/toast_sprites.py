"""Draws the progression toast's sprites (docs/progression/advancements.md): a torn parchment slip in the Ledger's
paper palette, and two wax seals. Deterministic: re-running writes the same pixels."""
import random
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites/toast"
PAPER, PAPER2, SHADE, SHADE2, EDGE = (238, 223, 184), (214, 196, 154), (185, 164, 124), (172, 150, 110), (138, 115, 82)


def parchment():
    w, h = 160, 32
    rnd = random.Random(1130)
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = im.load()
    # torn left and right edges: each row starts and ends a pixel or two in
    left = [rnd.choice((0, 0, 1, 1, 2)) for _ in range(h)]
    right = [w - 1 - rnd.choice((0, 0, 1, 1, 2)) for _ in range(h)]
    for y in range(h):
        for x in range(left[y], right[y] + 1):
            c = PAPER
            r = rnd.random()
            if r < 0.06:
                c = PAPER2
            elif r < 0.075:
                c = SHADE2
            px[x, y] = c + (255,)
    # outline: the first and last pixel of every row, top and bottom rows
    for y in range(h):
        px[left[y], y] = EDGE + (255,)
        px[right[y], y] = EDGE + (255,)
    for x in range(w):
        for y in (0, h - 1):
            if px[x, y][3]:
                px[x, y] = EDGE + (255,)
    # a shaded lower lip, as the Ledger's pages have
    for x in range(w):
        if px[x, h - 2][3] and px[x, h - 2][:3] != EDGE:
            px[x, h - 2] = SHADE + (255,)
    # the icon's patch: a faintly darker square of paper
    for y in range(6, 26):
        for x in range(6, 26):
            if px[x, y][:3] == PAPER:
                px[x, y] = PAPER2 + (255,)
    # a faint ruled line under the title
    for x in range(30, 150, 1):
        if px[x, 27][:3] == PAPER and x % 7:
            px[x, 27] = SHADE2 + (255,)
    return im


SEAL = [
    "....xxxxx.....",
    "..xxooooxxx...",
    ".xoohhhoooxx..",
    ".xohhoooooox..",
    "xoohoommooox..",
    "xoooommmoooxx.",
    "xooommmmmoooxx",
    "xoooommmoooox.",
    "xooooomooooox.",
    ".xoooooooooox.",
    ".xxooooooooxx.",
    "..xxooooooxx..",
    "...xxxxxxxx...",
    "......xx......",
]


def seal(outline, body, high, mark):
    im = Image.new("RGBA", (14, 14), (0, 0, 0, 0))
    px = im.load()
    colors = {"x": outline, "o": body, "h": high, "m": mark}
    for y, row in enumerate(SEAL):
        for x, ch in enumerate(row):
            if ch in colors:
                px[x, y] = colors[ch] + (255,)
    return im


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    parchment().save(OUT / "parchment.png")
    seal((92, 18, 14), (150, 36, 26), (196, 70, 50), (112, 24, 18)).save(OUT / "seal_goal.png")
    seal((104, 72, 14), (190, 142, 40), (238, 200, 96), (142, 100, 24)).save(OUT / "seal_challenge.png")


if __name__ == "__main__":
    main()
