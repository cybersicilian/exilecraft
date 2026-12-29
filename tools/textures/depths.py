"""Grounded and suspended cutouts for the sea and caverns. Run with --check for parity.

Native stamps use one symbol per texel. A leading dot is a transparent column.
Rows run from top to bottom. Short drawings stand on the floor unless hanging.
"""
from __future__ import annotations

import argparse
import json
from collections.abc import Iterator
from pathlib import Path

from PIL import Image

from sprite_kit import ascii_canvas

ROOT = Path(__file__).resolve().parents[2]
WILD = ROOT / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/block"
OVERRIDES = ROOT / "mods/exile-core/src/main/resources/resourcepacks/mod_look/assets"


def draw(pattern: str, palette: str, *, hanging: bool = False) -> Image.Image:
    rows = pattern.split()
    inks = palette.split()
    legend = {format(i, "x"): ("ink", i) for i in range(len(inks))}
    if len(rows) > 16 or any(len(row) > 16 or set(row) - legend.keys() - {"."} for row in rows):
        raise ValueError(f"Invalid native cutout: {rows}")
    rows = [line.ljust(16, ".") for line in rows]
    padding = ["." * 16] * (16 - len(rows))
    return ascii_canvas(rows + padding if hanging else padding + rows, legend).render({"ink": inks})


def check_mode(description: str | None) -> bool:
    parser = argparse.ArgumentParser(description=description)
    parser.add_argument("--check", action="store_true")
    return parser.parse_args().check


def sync(sprites: Iterator[tuple[Path, Image.Image]], *, check: bool,
         timing: dict[str, int] | None = None) -> None:
    stale = []
    for path, image in sprites:
        if image.height > 16:
            meta = path.with_suffix(".png.mcmeta")
            body = json.dumps({"animation": {"frametime": (timing or {})[path.stem]}}) + "\n"
            if not meta.exists() or meta.read_text() != body:
                if check:
                    stale.append(str(meta.relative_to(ROOT)))
                else:
                    meta.parent.mkdir(parents=True, exist_ok=True)
                    meta.write_text(body)
        if path.is_file():
            with Image.open(path) as src:
                if src.convert("RGBA") == image:
                    continue
        if check:
            stale.append(str(path.relative_to(ROOT)))
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            image.save(path)
    if stale:
        raise SystemExit("Stale textures: " + ", ".join(stale))


# Stipe returns to x=7 at both ends. Blades curl alternately towards the light.
COAST = {
    "giant_kelp": ("243e29 365b32 52803a 799338 9eae45 c6c45e", """
        .......2
        .......2.4433
        ..544..2332
        .3..33.21
        .....212
        .......1..45
        .......2.4334
        ...54...232.2
        ..4333..21
        ..2..22.1
        ......12...44
        .......2..4323
        ...44..1.32..2
        ..3.33.121
        .....212
        .......2"""),
    "glasswort": ("394826 53652f 748537 98a446 b3b755 964026 c15932 e48643", """
        .......7
        .......6..7
        ....5..4..6
        ....5..3.54
        ....43.4353
        ...6.2.321..5
        ...4..22...34
        ...33..2..22
        ....2121.21
        ......1211
        ......101
        .......0"""),
    "manganese_nodule": ("28222a 41323a 60403a 845344 a77355 cd9869", """
        ......443
        .....53223
        ....4321122
        ....3224311
        ...43132100.32
        ..3221110014211
        ..110000..2100"""),
    # Horizontal mat. Air channels separate floating bladders from the blades.
    "sargassum": ("473b23 645124 88702c a28432 be9940 d5b349 eac76a", """
        ...........43
        ...54..3..32.3
        ..32..43.32
        ...232.22..43
        .54..211..32..4
        ..23.12.231.32
        ...121.21..22
        .32..112.541..4
        .2..432111..432
        ...32..121121
        ..2..43.21.3.43
        ..54.2.32..22
        .....122.43.23
        ...43..2..32
        ...2..32...3
        ......2"""),
}

REEF = {
    "anemone": ("783641 a84550 ce5b55 e7816a f3a280 fbd3a1", """
        .....5....5
        ...5.4.5..4.4
        ...3..34.3..3
        ..4.3.23.2.34
        ..32.3213232
        ...23455432
        ....3211231
        .....21112
        ....2110011
        ...11000001"""),
    "sea_fan": ("412450 673175 92448d b75bad d680bf f0accb", """
        ........5
        ....4..43..5
        ..4.3..3.4.3
        ..3.23.23.32.4
        ...32..2..2..3
        .4..2.32.32.32
        .33.21.212.2
        ...212.12.21.3
        .....211.12.2
        ......211112
        .......101
        .......11
        ......1001"""),
    # The prickly crown fits the nine-pixel collision silhouette.
    "urchin": ("201633 332047 48265f 68377b 925090 c677a9", """
        .......4..3
        ....4..3.3
        .....3.232..4
        ...4.2432232
        ....3231212
        ...2123121123
        ....2110210
        ...210010112
        .....00010"""),
}

# The gypsum column grows in either direction. Vertical cleavage planes
# repeat through the seam. End faces expose nested, offset crystal facets.
GYPSUM = "78788a 9297a6 a8afbb bcc6cd cfd8d9 e3e5df f2f1e7"
SIDE = """
    2344321454322341
    2344321454322341
    2345321444322341
    2345321444321342
    2344321454321342
    2344321455321342
    2344321465422342
    2344311455422342
    2454311454322442
    2454321444322442
    2454321444322341
    2454321454322341
    2344321454322341
    2344321455322341
    2344321454322341
    2344321454322341"""
END = """
    3444445544444332
    3445555544444332
    3455554444433332
    3455443333332332
    3454433454432332
    3454334555432332
    3454345554332232
    3454345543332232
    3454344433322232
    3444333333222232
    3443332222222332
    3443222222223332
    3433222222233332
    3332222233333322
    3322223333333222
    2222222222222222"""


def reef_sprites() -> Iterator[tuple[Path, Image.Image]]:
    for name, (palette, pattern) in REEF.items():
        yield WILD / "reef" / f"{name}.png", draw(pattern, palette)


def sprites() -> Iterator[tuple[Path, Image.Image]]:
    for name, (palette, pattern) in COAST.items():
        yield WILD / f"{name}.png", draw(pattern, palette)
    yield from reef_sprites()
    yield WILD / "selenite_crystal.png", draw(SIDE, GYPSUM)
    yield WILD / "selenite_crystal_end.png", draw(END, GYPSUM)


if __name__ == "__main__":
    sync(sprites(), check=check_mode(__doc__))
