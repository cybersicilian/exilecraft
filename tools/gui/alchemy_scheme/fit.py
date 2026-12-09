"""Fits the alchemist's scheme drafts (ChatGPT image generation through draft.sh, the prompts beside this file) to the
pixel grid by docs/sprite-style.md: key the magenta, cut the cells, snap to the pack's ramps, then the rim. Then builds
what the game draws from them: every effect's icon (its kind's medallion with its symbol set in it, tiers as pips),
the frames and markers, the seals, the curdle blots at the sizes the scheme draws, the mist clouds and the filled tube.

    python3 tools/gui/alchemy_scheme/fit.py

The drafts are committed: generation is not repeatable. Previews go to docs/media/gui/alchemy-scheme/.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "tools/textures"))
sys.path.insert(0, str(HERE))
import glyphs as gl  # noqa: E402
import sprite_fit as sf  # noqa: E402

ALCHEMY = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/alchemy"
SCHEME = ALCHEMY / "scheme"
ROSTER = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/alchemy_effects/roster.json"
MEDIA = ROOT / "docs/media/gui/alchemy-scheme"
RAMPS = {k: sf.ramp(v) for k, v in json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"].items()
         if isinstance(v, list)}

# parts.png, 4 x 4 in reading order: (name, size, ramps); None skips a cell (the quill nib)
PARTS = [
    ("compass", 25, ["brass", "leather", "garnet"]),
    ("ring_brass", 16, ["brass", "leather"]),
    ("ring_glass", 16, ["glass", "iron"]),
    ("frame_iron", 16, ["iron", "blackened_iron"]),
    ("flask", 16, ["glass", "topaz", "wood"]),
    ("vial", 16, ["glass", "gold", "wood"]),
    ("seal", 16, ["garnet"]),
    ("cross", 7, ["leather"]),
    ("cloud_wide", 40, ["steam", "parchment"]),
    ("cloud_round", 26, ["steam", "parchment"]),
    ("cloud_low", 34, ["steam", "parchment"]),
    ("curdle", 32, ["blood"]),
    ("tube", 56, ["glass", "brass"]),
    ("pin", 5, ["brass"]),
    ("tag", 40, ["parchment"]),
    None,
]
PAPER, GLYPH = 120, 10
CURDLES = (6, 8, 10, 12, 14, 16, 20, 24, 28, 32)   # the scheme picks the nearest to a curdle's true size
FRAME = {"draught": "ring_brass", "flask": "ring_glass", "coating": "frame_iron"}
# each kind's medallion face (light, so every symbol's dark rim reads) and its inset shadow along the top and left
FACE = {"draught": ("parchment", 5, 3), "flask": ("glass", 4, 3), "coating": ("iron", 5, 4)}


def hexes(name: str) -> list[tuple[int, int, int]]:
    return [tuple(int(c) for c in shade) for shade in RAMPS[name]]


PARCH, STEAM, GLASS = hexes("parchment"), hexes("steam"), hexes("glass")
# a cloud's parchment, shade for shade, as mist; its rim becomes mid mist so overlapping clouds merge into one bank
MIST = dict(zip(PARCH, [STEAM[2], STEAM[0], STEAM[1], STEAM[2], STEAM[2], STEAM[3], STEAM[4]]))
HALO = PARCH[-1]
PIP_LIT, PIP_RIM = hexes("gold")[5], hexes("gold")[1]


def draft(name: str) -> np.ndarray:
    return sf.keyed(HERE / f"{name}.png")


def trim(img: Image.Image) -> Image.Image:
    box = img.getbbox()
    return img.crop(box) if box else img


def fit_parts() -> dict[str, Image.Image]:
    out, parts = {}, list(sf.cells(draft("parts"), 4, 4))
    for spec, part in zip(PARTS, parts):
        if spec is None or part is None:
            continue
        name, size, ramps = spec
        out[name] = trim(sf.fit(part, [RAMPS[r] for r in ramps], size=size))
        if name == "seal":
            out["seal_small"] = trim(sf.fit(part, [RAMPS[r] for r in ramps], size=8))
        if name == "curdle":
            for n in CURDLES:
                out[f"curdle_{n}"] = sf.fit(part, [RAMPS[r] for r in ramps], size=n)
    return out


def fit_paper() -> Image.Image:
    """The sheet, at twice its draft's own grid (about 60 pixels a side), so its deckle stays whole."""
    return sf.fit(next(sf.cells(draft("paper"), 1, 1)), [RAMPS["parchment"]], size=PAPER)


def fit_glyphs() -> dict[str, Image.Image]:
    """Every drafted sheet's symbols; a sheet not drafted yet is skipped."""
    out = {}
    for n, sheet in enumerate(gl.SHEETS):
        path = HERE / f"effects_{n + 1:02d}.png"
        if not path.exists():
            continue
        for (name, ramps, _), part in zip(sheet, sf.cells(draft(path.stem), 5, 4)):
            if part is not None:
                out[name] = sf.fit(part, [RAMPS[r] for r in ramps], size=GLYPH)
    return out


def recoloured(img: Image.Image, table: dict) -> Image.Image:
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            if px[x, y][3] and px[x, y][:3] in table:
                px[x, y] = (*table[px[x, y][:3]], 255)
    return out


def haloed(img: Image.Image) -> Image.Image:
    """The art's silhouette grown by one pixel in pale paper, drawn under it so it stands clear of what's beneath."""
    a = np.array(img)[..., 3] > 0
    p = np.pad(a, 1)
    grown = a | p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]
    out = np.zeros((*a.shape, 4), np.uint8)
    out[grown & ~a] = (*HALO, 255)
    return Image.fromarray(out, "RGBA")


def square(img: Image.Image, size: int = 16) -> Image.Image:
    """On a size x size canvas, centred, standing on the bottom row."""
    out = Image.new("RGBA", (size, size))
    out.alpha_composite(img, ((size - img.width) // 2, size - img.height))
    return out


def filled(tube: Image.Image) -> Image.Image:
    """The tube with liquid to its middle (the surface): the glass a shade deeper below, a bright meniscus at it."""
    out = tube.copy()
    px = out.load()
    deeper = {GLASS[i]: GLASS[i - 1] for i in range(2, len(GLASS))}
    top, bottom = 7, tube.height - 5
    mid = (top + bottom) // 2
    for y in range(mid, tube.height):
        for x in range(tube.width):
            c = px[x, y]
            if c[3] and c[:3] in deeper:
                px[x, y] = (*(deeper[c[:3]] if y > mid else GLASS[-1]), 255)
    return out


def faced(frame: Image.Image, kind: str) -> Image.Image:
    """The frame with its dark middle (everything of the middle pixel's colour joined to it) turned to a light face,
    shadowed a shade along its top and left as if set in."""
    ramp, face, shadow = FACE[kind]
    out = frame.copy()
    px = out.load()
    dark, seen, todo = px[8, 8], set(), [(8, 8)]
    while todo:
        x, y = todo.pop()
        if (x, y) in seen or not (0 <= x < 16 and 0 <= y < 16) or px[x, y] != dark:
            continue
        seen.add((x, y))
        todo += [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
    shades = hexes(ramp)
    for (x, y) in seen:
        inset = (x - 1, y) not in seen or (x, y - 1) not in seen
        px[x, y] = (*shades[shadow if inset else face], 255)
    return out


def medallion(frame: Image.Image, glyph: Image.Image | None, tier: int) -> Image.Image:
    """An effect's icon: its kind's frame, its symbol set in the middle, and its tier as gold pips along the foot."""
    out = frame.copy()
    if glyph is not None:
        out.alpha_composite(glyph, ((16 - glyph.width) // 2, (16 - glyph.height) // 2))
    px = out.load()
    for i in range(tier):
        x = 8 - tier + 2 * i
        for dx, dy in ((0, 0), (-1, 0), (1, 0), (0, -1), (0, 1)):
            if 0 <= x + dx < 16:
                px[x + dx, 14 + dy] = (*PIP_RIM, 255) if (dx, dy) != (0, 0) else (*PIP_LIT, 255)
    return out


def tier_of(effect: str) -> int:
    tail = effect.rsplit("_", 1)[-1]
    return int(tail) if tail.isdigit() else 0


def sheet_preview(icons: dict[str, Image.Image], path: Path, columns: int = 20, scale: int = 4) -> None:
    """Every icon at 16 px on paper (top) and on a dark slot (bottom), enlarged."""
    rows = (len(icons) + columns - 1) // columns
    w, h = columns * 18 + 2, rows * 18 + 2
    sheet = Image.new("RGBA", (w, 2 * h), (0xEA, 0xDC, 0xB8, 255))
    sheet.paste((0x2A, 0x22, 0x1C, 255), (0, h, w, 2 * h))
    for i, icon in enumerate(icons.values()):
        for top in (0, h):
            sheet.alpha_composite(icon, (2 + (i % columns) * 18, top + 2 + (i // columns) * 18))
    sheet.resize((w * scale, 2 * h * scale), Image.NEAREST).save(path)


def main() -> None:
    SCHEME.mkdir(parents=True, exist_ok=True)
    parts = fit_parts()
    fit_paper().save(SCHEME / "paper.png")
    for name in ("compass", "pin", "cross", "tag"):
        parts[name].save(SCHEME / f"{name}.png")
    for name in ("cloud_wide", "cloud_round", "cloud_low"):
        recoloured(parts[name], MIST).save(SCHEME / f"{name}.png")
    for n in CURDLES:
        parts[f"curdle_{n}"].save(SCHEME / f"curdle_{n}.png")
    filled(parts["tube"]).save(SCHEME / "tube.png")
    parts["seal"].save(ALCHEMY / "seal.png")
    parts["seal_small"].save(ALCHEMY / "seal_small.png")
    for kind, marker in (("draught", "flask"), ("coating", "vial")):
        art = square(parts[marker])
        art.save(ALCHEMY / f"marker_{kind}.png")
        haloed(art).save(ALCHEMY / f"marker_{kind}_halo.png")
    frames = {kind: faced(square(parts[name]), kind) for kind, name in FRAME.items()}
    for kind, frame in frames.items():
        frame.save(ALCHEMY / f"frame_{kind}.png")
    frames["draught"].save(ALCHEMY / "frame_unknown.png")

    glyphs = fit_glyphs()
    roster = json.loads(ROSTER.read_text())["effects"]
    icons = {}
    for effect, spec in sorted(roster.items()):
        symbol = gl.glyph_for(effect)
        if symbol in glyphs:
            icons[effect] = medallion(frames[spec.get("kind", "draught")], glyphs[symbol], tier_of(effect))
            icons[effect].save(ALCHEMY / "effect" / f"{effect}.png")
    waiting = sorted(e for e in roster if e not in icons)
    MEDIA.mkdir(parents=True, exist_ok=True)
    sheet_preview(icons, MEDIA / "effects-fit.png")
    print(f"{len(icons)} effect icons written; still waiting on a drafted symbol: {len(waiting)}")


if __name__ == "__main__":
    main()
