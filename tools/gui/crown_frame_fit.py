"""Fits the crown frame's ChatGPT draft (tools/gui/crown_frame/frame_raw.png) to the HUD's sprites.

Ian, 2026-12-10: "use chatgpt to help generate graphics, and we need an ornate frame". The draft is drawn by
`codex exec -m gpt-6.1-sol --image=../../../docs/art/sprite-style-draft.png < frame_prompt.txt` in tools/gui/crown_frame/.
Each piece is cut from its cell (tools/textures/sprite_fit.keyed/cells), fitted by rule to its game size (a pixel is
solid when ink covers half of it; its colour is the median of what it covers) and snapped to the Dusk gilt and panel
colours. The pieces land in exile_core's GUI atlas at hud/crown/; hud/client/HudWing draws them, and a plain code-drawn
frame stands in for any that is missing.

    python3 tools/gui/crown_frame_fit.py
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "textures"))
from sprite_fit import cells, keyed  # noqa: E402

DRAFT = ROOT / "tools/gui/crown_frame/frame_raw.png"
OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites/hud/crown"
# Reading order of the sheet's 2 x 3 cells; None: not shipped (the spine cap, cut when the spine ran border to border;
# the panel tile and the corner, for later).
PIECES = [("crest", 45, 9), ("finial", 14, 15), (None, 9, 7), ("strip", 32, 4), (None, 32, 16), (None, 8, 8)]
PALETTE = np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in (
    "080504", "1B1510", "2A2118", "7D6334", "C9A45A", "F0D58E", "B8352B", "4F86D8")], dtype=float)


def fit(part: np.ndarray, w: int, h: int) -> Image.Image:
    """The piece on a w x h grid: solid where ink covers half a cell, the median colour, snapped to the palette."""
    ph, pw = part.shape[:2]
    out = np.zeros((h, w, 4), dtype=np.uint8)
    for y in range(h):
        for x in range(w):
            block = part[y * ph // h:max(y * ph // h + 1, (y + 1) * ph // h),
                         x * pw // w:max(x * pw // w + 1, (x + 1) * pw // w)]
            ink = block[..., 3] > 0.5
            if ink.mean() < 0.5:
                continue
            rgb = np.median(block[ink][:, :3], axis=0) * (255 if block[..., :3].max() <= 1.0 else 1)
            out[y, x, :3] = PALETTE[np.argmin(((PALETTE - rgb) ** 2).sum(axis=1))]
            out[y, x, 3] = 255
    return Image.fromarray(out, "RGBA")


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for (name, w, h), part in zip(PIECES, cells(keyed(DRAFT), 2, 3)):
        if name is None or part is None:
            continue
        fit(part, w, h).save(OUT / f"{name}.png")
        print(f"{name}: {w}x{h}")
    (OUT / "strip.png.mcmeta").write_text('{"gui": {"scaling": {"type": "tile", "width": 32, "height": 4}}}\n')


if __name__ == "__main__":
    main()
