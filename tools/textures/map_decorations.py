"""Exile Core's map decoration sprites (8x8, the size of vanilla's map icons), drawn by vanilla's rules: an ink rim,
light from the top-left, palette.json ramps only.

- legend: Legend Seeker's mark (#1153), a gold fish with a glint over the water where a legendary bites.

    python3 tools/textures/map_decorations.py
"""
from __future__ import annotations

import json
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[1] / "mods/exile-core/src/main/resources/assets/exile_core/textures/map/decorations"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]

# char -> (material, shade); '.' is clear.
LEGEND = {"0": ("ink", 1), "k": ("ink", 0), "w": ("gold", 6), "Y": ("gold", 5), "y": ("gold", 4), "d": ("gold", 2)}

ART = {
    "legend": [
        "........",
        "..0000.0",
        ".0wYYy00",
        "0YkYyyd0",
        "0YYyyyd0",
        ".0yydd00",
        "..0000.0",
        "........",
    ],
}


def render(art: list[str]) -> Image.Image:
    im = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for y, row in enumerate(art):
        assert len(row) == 8, row
        for x, ch in enumerate(row):
            if ch in LEGEND:
                mat, shade = LEGEND[ch]
                h = RAMPS[mat][shade]
                im.putpixel((x, y), (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255))
    return im


def main() -> None:
    for name, art in ART.items():
        render(art).save(OUT / f"{name}.png")
    print(f"{len(ART)} map decorations -> {OUT}")


if __name__ == "__main__":
    main()
