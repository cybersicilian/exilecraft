"""Wild gardens (#2494). Existing kind and ripe properties drive the art.
Rich gardens have the same appearance as ordinary ones. Keep the windy
pair at the original paths, so references to the original pair remain valid.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

from PIL import Image

from meadow import GREEN, SAGE, cutout

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness"
RED = "a12625 df3e29 ff8740"
BLUE = "42345e 655992 9e97ca"

# Digits are the five leaf shades. Each ripe head has its own extra pixels
# (xyz for fruit, abc for dry seed), so the cue survives a change in hue.
# The crops are drawn from harvestcraft_table.GARDEN_CROPS.
GARDENS = {
    "windy": (GREEN, "b96016 ed9e1e fbd85a", """
        .....4.....3
        .....3.....3
        ..4..3.....2..4
        ...432..4..2.32
        ....32..34.232
        ...3213..3.12
        .43..12..321.4
        ..33..1..21.432
        ...21.2.32132
        ...122121021
        .....101101
        """, [(4, 0, "z. yx xy .x"), (10, 0, ".z zy xy x."), (5, 6, ".zy zyx .x.")]),
    "arid": ("365036 4c713e 73974b 94ae57 bed177", RED, """
        ......43
        .....4322
        .....3231
        ..43..21..432
        .4321.11.4322
        .2321..2.3211
        ..12..43221.34
        ...11.3221.322
        .43.122211221
        ..32121110
        ....110010
        """, [(7, 0, "zy yx"), (11, 1, ".z zy yx"), (2, 1, ".z zy yx")]),
    "shaded": ("1f4a29 31632e 478335 64a143 90bb58", "682b4f ab3650 ed6456", """
        .......432
        ....43.32...4
        ....3212..432
        ..4...12.321
        .4321..212.34
        ..221.32..322
        ....122.321
        ..43.1.21..43
        ..321211..321
        ....1101211
        .....10101
        """, [(3, 2, "zy yx .x"), (10, 3, ".z. zyx .x."), (6, 6, "zy yx")]),
    "soggy": ("215339 317653 4a9260 71ac5c 9ac761", BLUE, """
        ....3
        ....3.....4
        ....2.....3
        ...42..4..2..3
        .4.32..3..2.32
        .3321..2..122
        ..211..1.21..43
        ....1.432..4321
        ..4313321.321
        ...211211211
        .....101101
        """, [(3, 0, "cb cb ab"), (10, 1, "c b a"), (4, 6, "zy yx"), (9, 7, "zyy .xx")]),
    "frost": ("23483a 346453 478364 70a578 9dc390", "b54e20 ef8422 ffca4f", """
        .....43
        ....4321...34
        ......21..432
        ...34..13221
        ...321.12...43
        .43..121..4321
        .321.211.321
        ...12101221
        .....10101
        """, [(4, 1, ".z zy yx"), (10, 2, "zz. yyx"), (7, 5, "zy yx")]),
    "tropical": (SAGE, "946021 cd8424 f3bb33", """
        .........4
        ...43...43
        ...432.332.43
        ....32132.4321
        .43..2221.3211
        .432.121.21..1
        .3211.1.21.43
        .1..21321.3321
        ...432121.21.1
        ...32110121
        .....10011
        """, [(6, 0, ".z. zyz yxy .x."), (2, 6, "zy yx"), (10, 6, "zy yx")]),
}


def garden(kind: str, ripe: bool) -> Image.Image:
    leaves, fruit, tuft, crops = GARDENS[kind]
    rows = [list(line.ljust(16, ".")) for line in tuft.split()]
    if ripe:
        for x, y, shape in crops:
            for dy, line in enumerate(shape.split()):
                for dx, pixel in enumerate(line):
                    if pixel != ".":
                        rows[y + dy][x + dx] = pixel
    return cutout(["".join(row) for row in rows], leaves, fruit)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    variants = {}
    stale = []

    def write(path: Path, data: dict) -> None:
        text = json.dumps(data, indent=2) + "\n"
        if args.check:
            if not path.exists() or json.loads(path.read_text()) != data:
                stale.append(path.name)
        else:
            path.write_text(text)

    for kind in GARDENS:
        for ripe in (False, True):
            name = "wild_garden" + ("" if kind == "windy" else "_" + kind) + ("_ripe" if ripe else "")
            key = f"exile_wilderness:block/{name}"
            variants[f"kind={kind},ripe={str(ripe).lower()}"] = {"model": key}
            write(ASSETS / f"models/block/{name}.json", {
                "parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": key}})
            path = ASSETS / f"textures/block/{name}.png"
            image = garden(kind, ripe)
            if args.check:
                if not path.exists() or image != Image.open(path).convert("RGBA"):
                    stale.append(name)
            else:
                image.save(path)
    write(ASSETS / "blockstates/wild_garden.json", {"variants": variants})
    if stale:
        raise SystemExit(f"Stale garden assets: {stale}")


if __name__ == "__main__":
    main()
