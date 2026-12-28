"""Common shading, outline and lossless export for 16px pack icons."""
import io
import json
from pathlib import Path

from PIL import Image

from icon_drafts import Grid as Painted

ROOT = Path(__file__).resolve().parents[2]
RAMPS: dict[str, list[str]] = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]
INK = "140c07"
N = 16


def paint(grid: Painted) -> Image.Image:
    """Shades a picture given as pixel -> (letter, ramp or "#" for ink, light), and outlines it."""
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))

    def same(x: int, y: int, letter: str) -> bool:
        return grid.get((x, y), (".", "", False))[0] == letter

    def put(x: int, y: int, colour: str) -> None:
        im.putpixel((x, y), tuple(int(colour[i:i + 2], 16) for i in (0, 2, 4)) + (255,))

    for (x, y), (letter, ramp, bright) in grid.items():
        if ramp == "#":
            put(x, y, INK)
            continue
        r = RAMPS[ramp]
        mid = len(r) // 2
        if isinstance(bright, float):  # a draft's own shade
            put(x, y, r[0] if bright < 0 else r[1 + round(bright * (len(r) - 2))])
            continue
        if bright:
            put(x, y, r[-2])
            continue
        lit = not same(x, y - 1, letter) or not same(x - 1, y, letter)
        dim = not same(x, y + 1, letter) or not same(x + 1, y, letter)
        put(x, y, r[mid + (1 if lit and not dim else -1 if dim and not lit else 0)])
    for y in range(N):
        for x in range(N):
            if (x, y) in grid:
                continue
            near = [grid[p] for p in ((x, y - 1), (x - 1, y), (x + 1, y), (x, y + 1)) if p in grid]
            if near:
                put(x, y, INK if near[0][1] == "#" else RAMPS[near[0][1]][0])
    return im


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()
