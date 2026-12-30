"""Left bookmarks for Ars Nouveau's spell editor. Run with --check to verify the shipped art.

Keep the 23 x 20 DocAssets blits and their native widgets. The ten numbered spell slots
have their own independent selected and idle textures.
"""
import argparse

from PIL import Image

from dusk_textures import Art, CORE

OUT = CORE / "resources/resourcepacks/mod_look/assets/ars_nouveau/textures/gui"

# Cream ink and gilt details. Each mark is centred in the same 13 x 12 area beside the binding.
MARKS = {
    "documentation": """
.####...####.
######.######
#....#+#....#
#.##.#+#.##.#
#....#+#....#
#.##.#+#.##.#
#....#+#....#
#....#+#....#
######+######
.....#+#.....
""",
    "spell_style": """
.........##..
..+.....####.
..+....####..
+++++.####...
..+..####....
..+.####...+.
....###...+++
..++......+..
.++++..+.....
.++++........
++++.........
""",
    "familiar": """
.##.......##.
.###.....###.
.#++#####++#.
.###########.
.##.#####.##.
.##.#####.##.
..####.####..
##.#######.##
..#########..
##..#####..##
.....+++.....
......+......
""",
    "settings": """
...++........
###++########
...++........
.........++..
#########++##
.........++..
.....++......
#####++######
.....++......
""",
}


def bookmark(mark: str) -> Image.Image:
    tab = Art(23, 20)
    # The clipped outer corners leave a single gilt line running into the book cover.
    for y in range(tab.h):
        inset = max(0, 4 - min(y, tab.h - 1 - y))
        tab.fill(inset, y, tab.w - inset, 1, "EDGE")
        if 1 <= y < tab.h - 1:
            x = inset + 1
            tab.fill(x, y, tab.w - x, 1, "GILT")
            if 2 <= y < tab.h - 2:
                tab.fill(x + 1, y, tab.w - x - 1, 1, "BUTTON")
    rows = mark.strip().splitlines()
    if len(rows) > 12 or any(len(row) != 13 or set(row) - set(".#+") for row in rows):
        raise ValueError(f"Bad bookmark mark: {mark}")
    top = (tab.h - len(rows)) // 2
    tab.mask(6, top, rows, "TEXT")
    tab.mask(6, top, [row.replace("#", ".").replace("+", "#") for row in rows], "GILT_HI")
    return tab.im


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    stale = []
    for name, mark in MARKS.items():
        path = OUT / f"{name}_tab.png"
        expected = bookmark(mark)
        if not args.check:
            path.parent.mkdir(parents=True, exist_ok=True)
            expected.save(path)
        elif not path.is_file():
            stale.append(path.name)
        else:
            with Image.open(path) as actual:
                if actual.size != expected.size or actual.convert("RGBA").tobytes() != expected.tobytes():
                    stale.append(path.name)
    if stale:
        raise SystemExit("Missing or stale bookmarks: " + ", ".join(stale))
    print(f"{len(MARKS)} spell book bookmarks {'verified' if args.check else 'drawn'}")


if __name__ == "__main__":
    main()
