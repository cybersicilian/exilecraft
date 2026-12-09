"""Exile Tinkers' own tool sprites from ChatGPT drafts (docs/sprite-style.md, #1794).

A draft shows each tool assembled, its parts told apart by a key hue (tinkers_tool_drafts/<sheet>_raw.png, prompt beside it, not
repeatable so committed). This lays it on the grid with sprite_fit's vote, so all layers of a tool line up, splits the
pixels by hue into the layers, turns each shade into the grey Tinkers recolours by, and writes every material's
variant with gen_part_sprites' maps. part_art.py's shapes still place the modifier overlays and draw the gun parts;
it must not write the sprites listed here. The table beside this script says where each drawing lies:

  keys    hue name -> six shades, dark to light, that the drafts are drawn in
  sheets  sheet -> grid [columns, rows] and cells, in reading order: null, an entry, or a list of them
    dir     folder under textures/item
    layers  layer (file name) -> its hue
    place   [left, top, right, bottom] of the drawing on the 16x16 plane; left out: centred, longest side 16
    sizes   ["", "large/"] as wanted; left out: [""]. The large set is 32 px in part_art's large frame: the same plane at
            2x, slid 5 units down the tool
    top     layer -> where its brightest shade goes, 5 the highlight (left out: 5); more lifts the whole part
    open    layers with no rim of their own: a thin part that would be all outline
    bevel   layers whose side away from the light goes one shade down (a shaft two lit pixels thick)
    under   layer -> layer drawn over it: it goes on beneath that one
    broken  layer -> [a, p, most]: <layer>_broken keeps where a * along + p * across <= most (part_art's frame)

    python3 tools/textures/tinkers_tool_drafts.py [--out DIR]    # write the textures (under DIR instead of the repository)
    python3 tools/textures/tinkers_tool_drafts.py --check        # exit 1 if a texture in the repository is stale
    python3 tools/textures/tinkers_tool_drafts.py --sheet p.png  # each tool before / after, 1x and 6x on the slot colour
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = next(p for p in (*HERE.parents, *Path.cwd().parents, Path.cwd()) if (p / "tools/textures/sprite_fit.py").exists())
sys.dont_write_bytecode = True
sys.path[:0] = [str(ROOT / "tools/textures"), str(ROOT / "mods/exile-tinkers/tools")]
from gen_material_parts import recolour  # noqa: E402
from gen_part_sprites import BASES, TEX, UNKNOWN, UNKNOWN_STRING, find_jar, materials, recolour_stops, takes  # noqa: E402
from part_art import SIZES  # noqa: E402
from sprite_fit import cells, keyed, ramp, rimmed, vote  # noqa: E402

NAME = "tinkers_tool_drafts"
DRAFTS = HERE / NAME
TABLE: dict = json.loads((HERE / f"{NAME}.json").read_text())
KEYS = {k: ramp(v) for k, v in TABLE["keys"].items()}
GREYS = np.array([63, 102, 140, 178, 216, 255], np.uint8)  # what Tinkers' grey-to-colour maps are keyed by
UNIT = 24  # canvas pixels to a plane unit
Grid = tuple[np.ndarray, np.ndarray]  # each pixel's layer (-1 where empty) and shade


def plane(part: np.ndarray, place: list[float] | None, corner: tuple[float, float]) -> np.ndarray:
    """The drawing laid on the plane: the 16x16 units whose top left is `corner`, as a canvas."""
    h, w = part.shape[:2]
    if place is None:
        s = 16 / max(h, w)
        place = [8 - w * s / 2, 8 - h * s / 2, 8 + w * s / 2, 8 + h * s / 2]
    x, y = (np.arange(16 * UNIT) + 0.5) / UNIT + corner[0], (np.arange(16 * UNIT) + 0.5) / UNIT + corner[1]
    col = np.floor((x - place[0]) / (place[2] - place[0]) * w).astype(int)
    row = np.floor((y - place[1]) / (place[3] - place[1]) * h).astype(int)
    out = np.zeros((16 * UNIT, 16 * UNIT, 4))
    inside = np.ix_((row >= 0) & (row < h), (col >= 0) & (col < w))
    out[inside] = part[np.ix_(row[(row >= 0) & (row < h)], col[(col >= 0) & (col < w)])]
    return out


def near(a: np.ndarray, dy: int, dx: int, fill: int) -> np.ndarray:
    """The neighbour at (dy, dx) of every pixel."""
    p = np.pad(a, 1, constant_values=fill)
    return p[1 + dy:p.shape[0] - 1 + dy, 1 + dx:p.shape[1] - 1 + dx]


AROUND = [(dy, dx) for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dy or dx]


def grown(mat: np.ndarray, idx: np.ndarray, known: np.ndarray, want: np.ndarray, shades: bool, n: int) -> None:
    """Gives each wanted pixel the layer (and, with `shades`, the shade) most of its known neighbours have."""
    known = known.copy()
    while (want & ~known).any():
        votes = np.array([sum(near((mat == k) & known, dy, dx, 0).astype(float) * (1.01 if 0 in (dy, dx) else 1)
                              for dy, dx in AROUND) for k in range(n)])
        ready = want & ~known & (votes.max(0) > 0)
        if not ready.any():
            return
        mat[ready] = votes.argmax(0)[ready]
        if shades:
            lit = np.max([np.where(near(known.astype(int), dy, dx, 0) > 0, near(idx, dy, dx, 0), -1)
                          for dy, dx in AROUND], axis=0)
            idx[ready] = lit[ready]
        known |= ready


def along(size: int, shift: float, scale: float) -> tuple[np.ndarray, np.ndarray]:
    """part_art's frame: how far along the tool each pixel lies, and how far across."""
    y, x = np.mgrid[0:size, 0:size] + 0.5
    return ((x - y) - shift * scale) / scale, (x + y - size) / scale


def drawn(part: np.ndarray, spec: dict, size: int, shift: float, scale: float) -> Grid:
    names = list(spec["layers"])
    canvas = plane(part, spec.get("place"), (-shift / 2, shift / 2))  # the frame's corner on the plane
    mat, idx = vote(canvas, [KEYS[spec["layers"][n]] for n in names], size)
    solid = mat >= 0
    grown(mat, idx, solid & (idx > 0), solid, False, len(names))  # an outline belongs to the part it bounds
    for k, n in enumerate(names):
        lit = (mat == k) & (idx > 0)
        idx[lit] = 1 + np.round((idx[lit] - 1) * (spec.get("top", {}).get(n, 5) - 1) / 4).astype(int).clip(0, 4)
    shade = idx.copy()
    rimmed(mat, idx)
    for k, n in enumerate(names):
        if n in spec.get("bevel", []):
            away = (near(idx, 1, 0, 0) == 0) & (near(idx, 0, 1, 0) == 0)
            toward = (near(idx, -1, 0, 0) > 0) | (near(idx, 0, -1, 0) > 0)
            low = (mat == k) & (idx > 1) & away & toward
            idx[low] -= 1
    bare = np.isin(mat, [names.index(n) for n in spec.get("open", [])])
    idx[bare] = shade[bare]
    return mat, idx


def layer(mask: np.ndarray, idx: np.ndarray) -> Image.Image:
    g = np.where(mask, GREYS[np.clip(idx, 0, 5)], 0).astype(np.uint8)
    return Image.fromarray(np.dstack([g, g, g, np.where(mask, 255, 0).astype(np.uint8)]), "RGBA")


def specs(sheet: str, s: dict):
    """Each bound entry of a sheet with its drawing."""
    for cell, part in zip(s["cells"], cells(keyed(DRAFTS / f"{sheet}_raw.png"), *s["grid"])):
        for spec in cell if isinstance(cell, list) else [cell] if cell else []:
            if part is None:
                raise SystemExit(f"{sheet}: no drawing for {spec['dir']}")
            yield spec, part


def bases() -> dict[str, Image.Image]:
    """Path under textures/item (without .png) -> grey sprite."""
    out: dict[str, Image.Image] = {}
    for sheet, s in TABLE["sheets"].items():
        for spec, part in specs(sheet, s):
            names = list(spec["layers"])
            for prefix in spec.get("sizes", [""]):
                size, shift, scale = SIZES[prefix]
                mat, idx = drawn(part, spec, size, shift, scale)
                for k, n in enumerate(names):
                    mask, shade = mat == k, idx.copy()
                    over = spec.get("under", {}).get(n)
                    if over:
                        m = np.where(mask, k, -1)
                        grown(m, shade, mask, mask | (mat == names.index(over)), True, len(names))
                        mask = m == k
                    out[f"{spec['dir']}/{prefix}{n}"] = layer(mask, shade)
                    if n in spec.get("broken", {}):
                        ca, cp, most = spec["broken"][n]
                        a, p = along(size, shift, scale)
                        jag = np.where(np.floor(p if ca else a) % 2 == 0, 0.0, 0.8)  # a torn edge
                        stays = mask & (ca * a + cp * p <= most + jag)
                        gone = (mask & ~stays).astype(int)
                        cut = stays & (sum(near(gone, *d, 0) for d in ((0, 1), (0, -1), (1, 0), (-1, 0))) > 0)
                        out[f"{spec['dir']}/{prefix}{n}_broken"] = layer(stays, np.where(cut, 0, idx))
    return out


def textures() -> dict[str, Image.Image]:
    """Every file: the bases and their variants, each material's that gen_part_sprites gives that part."""
    out, mats = {}, materials(find_jar(None))
    for base, img in bases().items():
        out[base] = img
        for suffix, shades, stats in mats:
            if takes(BASES[base], stats):
                if suffix == UNKNOWN and BASES[base] == "bowstring":
                    shades = UNKNOWN_STRING  # strings stay whole in the silhouette, as gen_part_sprites draws them
                # a 7-stop ramp (list) or ARGB stops (dict, the unknown silhouette, #2545)
                out[f"{base}_{suffix}"] = recolour(img, shades) if isinstance(shades, list) else recolour_stops(img, shades)
    return out


def assembled(imgs: dict[str, Image.Image], spec: dict, prefix: str, broken: bool) -> Image.Image:
    size = SIZES[prefix][0]
    im = Image.new("RGBA", (size, size))
    order = list(spec["layers"])
    for n in [n for n in order if n not in spec.get("under", {}).values()] + list(spec.get("under", {}).values()):
        key = f"{spec['dir']}/{prefix}{n}"
        im.alpha_composite(imgs[f"{key}_broken" if broken and f"{key}_broken" in imgs else key])
    return im


def review(out: Path) -> None:
    new = bases()
    now = {n: Image.open(Path(TEX) / f"{n}.png").convert("RGBA") for n in new}
    tiles = []
    for sheet, s in TABLE["sheets"].items():
        for spec, _ in specs(sheet, s):
            for prefix in spec.get("sizes", [""]):
                for broken in (False, True) if "broken" in spec else (False,):
                    tiles.append([assembled(d, spec, prefix, broken) for d in (now, new)])
    cols, cw, ch = 8, 136, 220
    img = Image.new("RGBA", (cols * cw, -(-len(tiles) // cols) * ch), (34, 28, 24, 255))
    for i, pair in enumerate(tiles):
        x, y = i % cols * cw, i // cols * ch
        for j, im in enumerate(pair):
            img.alpha_composite(im.resize((96, 96), Image.NEAREST), (x + 2, y + 2 + j * 104))
            img.alpha_composite(im, (x + 101, y + 66 + j * 104))
    img.save(out)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--out", type=Path)
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    if args.sheet:
        review(args.sheet)
        return
    imgs, folder = textures(), Path(TEX)
    stale = [n for n, im in imgs.items() if not (folder / f"{n}.png").exists() or not np.array_equal(
        np.array(Image.open(folder / f"{n}.png").convert("RGBA")), np.array(im))]
    if args.check:
        sys.exit(f"{len(stale)} stale, e.g. {stale[0]}" if stale else 0)
    for n in stale:
        path = folder / f"{n}.png"
        if args.out:
            path = args.out / path.resolve().relative_to(ROOT.resolve())
        path.parent.mkdir(parents=True, exist_ok=True)
        imgs[n].save(path)
    print(f"{len(stale)} of {len(imgs)} textures written")


if __name__ == "__main__":
    main()
