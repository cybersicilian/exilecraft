"""Fills Hearth & Timber's timber frames with its own white plaster (Ian, 2026-12-12: "This house is ugly").

Its frames are see-through cages (a 2 px border round a clear middle), so a converted town house walled in them showed
the frames of its far wall through the near one and read as stacked bare planks. Exile Compat ships these textures over
the mod's own (it loads after Hearth & Timber, neoforge.mods.toml), each the frame laid over `white_plaster`: the
half-timbered daub wall the Millénaire plans meant (tools/millenaire/block_map.json maps their timber frames here).

    python3 tools/textures/filled_timber.py PATH/TO/letsdo-hearth_and_timber-*.jar
"""
from __future__ import annotations

import io
import sys
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-compat/src/main/resources/assets/hearth_and_timber/textures/block"
SRC = "assets/hearth_and_timber/textures/block/"
FRAMES = ("timber_frame", "timber_cross_frame", "timber_grid_frame", "timber_diagonal_frame", "timber_stairs", "timber_slab")


def main(jar: str) -> int:
    with zipfile.ZipFile(jar) as z:
        plaster = Image.open(io.BytesIO(z.read(SRC + "white_plaster.png"))).convert("RGBA")
        OUT.mkdir(parents=True, exist_ok=True)
        for name in FRAMES:
            frame = Image.open(io.BytesIO(z.read(SRC + name + ".png"))).convert("RGBA")
            out = plaster.copy()
            out.alpha_composite(frame)
            out.save(OUT / f"{name}.png", optimize=True)
            print(OUT.relative_to(ROOT) / f"{name}.png")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1]))
