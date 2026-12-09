#!/usr/bin/env python3
"""Complicated Bees' wild nest, redrawn: our design over the mod's texture names (Ian, 2026-12-02).

The mod has one nest block for every species and tints all six faces with the species' nest colour, so its nest was
a grey copy of vanilla's dyed whole: cyan, red or violet cubes in a field. Now it is two layers in one model:

- the shell (untinted): chewed plant fibre, mud and resin in the pack's ramps, the same in every biome;
- the wax (tintindex 1, cutout): the comb on top, the entrance lip and the drips, drawn in neutral grey, so the
  game dyes only the wax with the species' nest colour and the nests still tell apart at a glance.

The eight species that nest in the wild get muted nest colours in exile-progression's species overrides (each the
mod's own file with `nest_color` changed; `--cb` re-copies them from the jar). The mod's colours were neon (forest
#03FCE8, plains #C92D02) against the pack's rule of saturation kept for glow and gems.

Designed from a ChatGPT draft (nest_drafts/nest_raw.png, its prompt beside it): row 1's scalloped side, entrance,
drips and rooty mud bottom, row 3's capped comb in a ring of shell on top. A straight fit of the draft blurred at
16 px (it is ~28 px a face), so the faces are drawn here by the block rules (tools/textures/README.md) instead. Exile Core ships the
result (assets/complicated_bees/) and loads after Complicated Bees (neoforge.mods.toml), so ours wins.

    python3 tools/textures/bee_nests.py [--check] [--sheet out.png] [--cb complicated_bees.jar]
"""
from __future__ import annotations

import argparse
import io
import json
import sys
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))
import pbr  # noqa: E402
from block_preview import view  # noqa: E402
from pixel_style import N, Canvas, clumps, path, stamp, streaks  # noqa: E402

DRAFT = HERE / "nest_drafts" / "nest_raw.png"
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/complicated_bees"
SPECIES = ROOT / "datapacks/exile-progression/data/complicated_bees/complicated_bees/species"
FACES = ("top", "side", "bottom")
PALETTE = json.loads((HERE / "palette.json").read_text())["ramps"]

# The wild species' nest colours: the mod's hue kept where it fits the place, muted to the pack's saturation.
NEST_COLOURS = {
    "forest": "76aeb0",   # was 03fce8: the same cyan, greyed to a sage teal
    "plains": "c8673a",   # was c92d02: meadow orange, not signal red
    "desert": "e0c27a",   # was ffdf87: sand gold
    "jungle": "7f9c46",   # was 4f721e: moss green, lifted so the wax still reads as wax
    "rocky": "a8698a",    # was 9d416b: lush caves' dusty mauve
    "crimson": "a3392e",  # was ad1e1b: crimson, a step toward brown
    "warped": "3d9478",   # was 14a87b: warped teal
    "ender": "8a6ba6",    # was 7f497c: lavender
}

RAMPS = {
    "shell": PALETTE["wood"],      # chewed fibre and resin
    "fibre": PALETTE["rope"],      # pale plant fibre in the shell and the mud
    "root": PALETTE["linen"],      # fine roots under the nest; also the wax as the shell layer sees it
    "wax": PALETTE["fur_tint"],    # neutral greys: the game multiplies them by the nest colour
}
Layers = tuple[Canvas, Canvas]  # (shell, wax overlay)

# The comb on top, hand-drawn: seven flat-topped hexagonal cells in staggered rows, as bold as vanilla's honeycomb,
# each cap domed (A lit, a, b in shade) inside walls (x); two cells open, o their dark inside and O the far wall
# catching the light. '.' is the
# shell, whose rim round the comb is lit on its far side and shadowed on its near side.
COMB = [
    "................",
    "..xxxxxxxxxxx...",
    "..xxAAxxxAAxx...",
    "..xAaabxAaabx...",
    "..xxbbxxxbbxx...",
    ".xxxxxxxxxxxxxx.",
    ".xooxxxAAxxxAAx.",
    ".ooooxAaabxAaab.",
    ".xOOxxxbbxxxbbx.",
    ".xxxxxxxxxxxxxx.",
    "..xxAAxxxooxx...",
    "..xAaabxoooox...",
    "..xxbbxxxOOxx...",
    "...xxxxxxxxx....",
    "................",
    "................",
]
COMB_SHADES = {"x": 2, "A": 5, "a": 4, "b": 3}


def _wax_layer() -> Canvas:
    c = Canvas("wax", 0)
    c.clear(np.ones((N, N), bool))
    return c


def _put_wax(base: Canvas, wax: Canvas, mask: np.ndarray, shade) -> None:
    """Wax at `mask`: grey on the overlay (tinted in game), the same shade in linen on the shell beneath it."""
    wax.set(mask, shade, "wax")
    wax.alpha[mask] = 255
    base.set(mask, shade, "root")


def _shell(seed: int) -> Canvas:
    """Papery shell: clumpy wood-brown with short pale fibres."""
    c = Canvas("shell", 3)
    c.set(np.ones((N, N), bool), clumps(seed, [2, 3, 4], [2, 5, 3], grain=1))
    fibres = streaks(seed + 1, 1, [0, 1], [7, 1], run=(1, 3)) == 1
    c.set(fibres, clumps(seed + 2, [2, 3], [1, 1]), "fibre")
    return c


def top() -> Layers:
    """Capped comb sunk in a rim of shell: the rim's near wall in shadow, its far wall lit, the comb's own edge
    under the rim's shadow."""
    base, wax = _shell(410), _wax_layer()
    art = stamp(COMB)
    comb = np.zeros((N, N), bool)
    for ch in "xAaboO":
        comb |= art.get(ch, comb & False)
    below, right = np.roll(comb, -1, 0), np.roll(comb, -1, 1)  # comb lies below / right of this pixel
    above, left = np.roll(comb, 1, 0), np.roll(comb, 1, 1)
    base.shift(~comb & (below | right), -2, 0)  # the rim's near wall, facing away from the light
    base.shift(~comb & (above | left) & ~(below | right), +2, 0, 6)  # the far wall catches it
    shade = np.zeros((N, N), int)
    for ch, v in COMB_SHADES.items():
        shade[art[ch]] = v
    capped = comb & ~art["o"] & ~art["O"]
    shade[capped & (np.roll(~comb, 1, 0) | np.roll(~comb, 1, 1))] -= 1  # the rim's shadow falls on the comb
    _put_wax(base, wax, capped, np.clip(shade, 0, 5))
    base.set(art["o"], 0, "shell")
    base.set(art["O"], 2, "shell")
    return base, wax


# The side: four bands of overlapping scales, 4 px each so it tiles down, the scales 8 px across and each band set
# over by half a scale. EDGE is the row of a scale's lower rim per column: deep in the middle, at the top at a cusp.
EDGE = (0, 1, 2, 2, 2, 2, 1, 0)
ENTRANCE = [
    "................", "................", "................", "................",
    "................", "................", "................", "................",
    "......lll.......", ".....lhhhhL.....", ".....lhhhhL.....", ".....LggggL.....",
    "......LLLL......", "........d.......", "................", "................",
]


def side() -> Layers:
    """Overlapping scales of papery shell, each lit on top, rimmed below and casting a shadow on the band beneath,
    no two alike in tone; a small round entrance low in the middle with a lip of wax, and drips of wax off the lip
    and under a scale. Tiles both ways."""
    base = Canvas("shell", 3)
    base.set(np.ones((N, N), bool), clumps(420, [3, 4], [3, 2], grain=1))
    wax = _wax_layer()
    tone = np.random.default_rng(421)
    for band in range(4):
        y0, off = band * 4, (band % 2) * 4
        for scale in range(2):  # each scale a step lighter or darker than its neighbours
            cols = [(scale * 8 + c - off) % N for c in range(8)]
            step = int(tone.choice((-1, 0, 0, 1)))
            for x in cols:
                for y in range(y0, y0 + EDGE[(x + off) % 8] + 1):
                    base.shift(_at(x, y), step, 2, 4)
        for x in range(N):
            e = EDGE[(x + off) % 8]
            for y in range(y0 + e + 2, y0 + 4):
                base.set(_at(x, y), 2, "shell")        # the scale behind, dim, between two cusps
            base.set(_at(x, y0), 4 if e else 5, "shell")  # the scale's top in the light, brightest at a cusp
            base.set(_at(x, y0 + e), 2, "shell")       # its rim
            base.set(_at(x, y0 + e + 1), 1, "shell")   # the shadow it casts on the scale below
    hole = stamp(ENTRANCE)
    base.set(hole["h"], 0, "shell")
    base.set(hole["g"], 1, "shell")  # the entrance's far wall, barely lit
    _put_wax(base, wax, hole["l"], 5)  # the lip's upper-left, lit
    _put_wax(base, wax, hole["L"], 3)  # its lower-right, in shade
    _put_wax(base, wax, hole["d"], 2)  # a drip off the lip
    _put_wax(base, wax, _at(13, 7), 4)  # and one under a scale
    _put_wax(base, wax, _at(13, 8), 2)
    return base, wax


def bottom() -> Layers:
    """Packed mud and chewed fibre, darker than the side, with fine pale roots."""
    c = Canvas("shell", 2)
    c.set(np.ones((N, N), bool), clumps(430, [1, 2, 3], [3, 5, 2], grain=1))
    for pts in (((2, 1), (4, 4), (4, 7), (6, 9)), ((11, 3), (12, 6), (14, 7)), ((9, 11), (10, 14), (8, 15))):
        root = path(list(pts))
        c.set(np.roll(np.roll(root, 1, 0), 1, 1) & ~root, 0, "shell")  # each root's shadow
        c.set(root, 2, "root")
    return c, _wax_layer()


def _at(x: int, y: int) -> np.ndarray:
    m = np.zeros((N, N), bool)
    m[y % N, x % N] = True
    return m


DESIGNS = {"top": top, "side": side, "bottom": bottom}
WAXED = ("top", "side")  # the faces with wax on them


# ---------------------------------------------------------------- the model and the species' colours

def model() -> dict:
    """The shell as one cube, the wax as a second cube over it with tintindex 1 (as vanilla's grass side overlay);
    a face with no wax (the bottom) has no overlay."""
    sides = (("down", "bottom"), ("up", "top"), ("north", "side"), ("south", "side"), ("west", "side"), ("east", "side"))
    shell = {f: {"texture": f"#{t}", "cullface": f} for f, t in sides}
    wax = {f: {"texture": f"#{t}_wax", "tintindex": 1, "cullface": f} for f, t in sides if t in WAXED}
    return {
        "parent": "minecraft:block/block",
        "render_type": "minecraft:cutout_mipped",
        "textures": {"particle": "complicated_bees:block/bee_nest_side",
                     **{t: f"complicated_bees:block/bee_nest_{t}" for t in FACES},
                     **{f"{t}_wax": f"complicated_bees:block/bee_nest_{t}_wax" for t in WAXED}},
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": shell},
                     {"from": [0, 0, 0], "to": [16, 16, 16], "faces": wax}],
    }


def species_override(original: dict, colour: str) -> dict:
    return {**original, "nest_color": colour}


# ---------------------------------------------------------------- build

def png(img: Image.Image) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def outputs(cb: zipfile.ZipFile | None) -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}
    tex = ASSETS / "textures/block"
    for name, draw in DESIGNS.items():
        base, wax = draw()
        shell = base.render(RAMPS)
        out[tex / f"bee_nest_{name}.png"] = png(shell)
        if name in WAXED:
            out[tex / f"bee_nest_{name}_wax.png"] = png(wax.render(RAMPS))
        n, s = pbr.maps(shell, "wood")
        out[tex / f"bee_nest_{name}_n.png"], out[tex / f"bee_nest_{name}_s.png"] = png(n), png(s)
    out[ASSETS / "models/block/bee_nest.json"] = (json.dumps(model(), indent=2) + "\n").encode()
    for sp, colour in NEST_COLOURS.items():
        target = SPECIES / f"{sp}.json"
        if cb is not None:
            original = json.loads(cb.read(f"data/complicated_bees/complicated_bees/species/{sp}.json"))
        elif target.exists():
            original = json.loads(target.read_text())
        else:
            raise SystemExit(f"{target} is missing: pass --cb <complicated_bees jar> to copy it from the mod")
        out[target] = (json.dumps(species_override(original, colour), indent=2) + "\n").encode()
    return out


def tinted(shell: Image.Image, wax: Image.Image, colour: str) -> Image.Image:
    """The face as the game draws it: the wax multiplied by the nest colour, laid over the shell."""
    w = np.array(wax).astype(float)
    w[..., :3] *= np.array([int(colour[i:i + 2], 16) for i in (0, 2, 4)]) / 255
    out = shell.copy()
    out.alpha_composite(Image.fromarray(w.astype(np.uint8)))
    return out


def sheet(path: Path, old: dict[str, Image.Image] | None) -> None:
    """Each wild species' nest as a block (three-quarter view at 8x, and at 1x), its faces, and the old nest."""
    layers = {name: tuple(c.render(RAMPS) for c in draw()) for name, draw in DESIGNS.items()}
    cube = {"elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": f"#{t}"} for f, t in
            (("down", "bottom"), ("up", "top"), ("north", "side"), ("south", "side"), ("west", "side"), ("east", "side"))}}]}
    rows = []
    for sp, colour in NEST_COLOURS.items():
        faces = {f"#{n}": tinted(*layers[n], colour) for n in FACES}
        block = view(cube, faces, px=8)
        small = view(cube, faces, px=1)
        cells = [block, small] + [f.resize((128, 128), Image.NEAREST) for f in faces.values()]
        if old:
            was = {f"#{n}": tinted(old[n].convert("RGBA"), old[n].convert("RGBA"), "ffffff") for n in FACES}
            was = {k: tinted(Image.new("RGBA", (N, N)), old[k[1:]].convert("RGBA"), OLD_COLOURS[sp]) for k in was}
            cells.append(view(cube, was, px=8))
        rows.append(cells)
    w = max(sum(c.width + 8 for c in r) for r in rows)
    h = sum(max(c.height for c in r) + 8 for r in rows)
    out = Image.new("RGBA", (w, h), (44, 44, 48, 255))
    y = 0
    for r in rows:
        x = 0
        for c in r:
            out.alpha_composite(c, (x, y))
            x += c.width + 8
        y += max(c.height for c in r) + 8
    out.save(path)


OLD_COLOURS = {"forest": "03fce8", "plains": "c92d02", "desert": "ffdf87", "jungle": "4f721e", "rocky": "9d416b",
               "crimson": "ad1e1b", "warped": "14a87b", "ender": "7f497c"}


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--check", action="store_true", help="exit 1 if any output is stale")
    ap.add_argument("--sheet", type=Path, help="write a review sheet here")
    ap.add_argument("--cb", type=Path, help="Complicated Bees' jar: re-copy the species files and show the old nest")
    a = ap.parse_args()
    cb = zipfile.ZipFile(a.cb) if a.cb else None
    stale = []
    for p, data in outputs(cb).items():
        if p.exists() and p.read_bytes() == data:
            continue
        stale.append(p)
        if not a.check:
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(data)
    if a.sheet:
        old = {n: Image.open(io.BytesIO(cb.read(f"assets/complicated_bees/textures/block/bee_nest_{n}.png")))
               for n in FACES} if cb else None
        sheet(a.sheet, old)
    for p in stale:
        print(("stale: " if a.check else "wrote ") + str(p.relative_to(ROOT)))
    if a.check and stale:
        sys.exit(1)


if __name__ == "__main__":
    main()
