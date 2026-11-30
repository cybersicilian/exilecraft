"""Night soil and the unfired toilet (items, 16x16) and Soiled (mob effect, 18x18), hand-placed pixel maps in vanilla's item style:
a dark outline, light from the top left, four to five shades per material. Run from the repo root."""
from pathlib import Path
from PIL import Image

OUT = Path("mods/exile-core/src/main/resources/assets/exile_core/textures")

# shades: o outline, 1 darkest .. 5 lightest earth, s straw fleck, g stink haze
PALETTE = {
    "o": (38, 24, 14), "1": (64, 42, 24), "2": (86, 58, 33), "3": (108, 75, 43), "4": (131, 94, 56),
    "5": (152, 114, 70), "s": (176, 152, 92), "g": (148, 160, 96), "h": (118, 132, 74),
    # raw clay, the unfired pottery greys (as unfired_crock)
    "O": (44, 42, 41), "D": (71, 67, 63), "M": (138, 132, 123), "L": (176, 170, 159),
}

NIGHT_SOIL = [
    "................",
    "................",
    "................",
    "................",
    "......oooo......",
    ".....o4543o.....",
    "....o454332o....",
    "...oo43s3321o...",
    "..o4543322211o..",
    ".o453s33222s11o.",
    ".o44332222s111o.",
    "o45332222111111o",
    "o3322s2211111s1o",
    "o2221111111111oo",
    ".oo1111111111oo.",
    "...oooooooooo...",
]

SOILED = [
    "..................",
    "....g.....g....h..",
    "...g.h...g.h..g...",
    "....g.....g....h..",
    "...h.g...h.g..g...",
    "....h.....h.......",
    "..................",
    "......oooooo......",
    "....oo455432oo....",
    "...o4543332221o...",
    "..o453332222211o..",
    ".o45332222221111o.",
    ".o3322221111111o..",
    "..o2211111111o1o..",
    "...oo11o111oo.o...",
    ".....oo.ooo.......",
    "..................",
    "..................",
]


# side view: tank at the back (left), bowl and seat to the right, a narrow foot
UNFIRED_TOILET = [
    "................",
    "..OOOOO.........",
    ".OLLLLLO........",
    ".OOOOOOO........",
    "..OLMMO.........",
    "..OLMMO.........",
    "..OLMMOOOOOOOOO.",
    "..OLMMLLLLLLLLLO",
    "..OLMMOOOOOOOOOO",
    "..OLMMMMMMMMMMDO",
    "...OLMMMMMMMMDO.",
    "....OOMMMMMMDO..",
    "......OLMMDO....",
    "......OLMMDO....",
    ".....OLMMMDDO...",
    ".....OOOOOOOO...",
]


def draw(rows: list[str], path: Path) -> None:
    w, h = len(rows[0]), len(rows)
    assert all(len(r) == w for r in rows), path
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), PALETTE[ch] + (255,))
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


if __name__ == "__main__":
    draw(NIGHT_SOIL, OUT / "item/night_soil.png")
    draw(SOILED, OUT / "mob_effect/soiled.png")
    draw(UNFIRED_TOILET, OUT / "item/unfired_toilet.png")
