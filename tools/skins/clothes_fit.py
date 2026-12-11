"""Fits the clothes' icon drafts to the pixel grid: clothes_drafts/*_raw.png (ChatGPT image generation, prompts beside
them; not deterministic, so they are committed) to clothes_drafts/icons.png, the 16x16 icons clothes.py reads.

    python3 tools/skins/clothes_fit.py              # rewrite icons.png after replacing a draft
    python3 tools/skins/clothes_fit.py --sheet out  # also a review sheet, each icon in its natural colour

In a draft, cloth is neutral grey and trim is coloured, on magenta. In icons.png cloth is exactly grey (a shade of the
cloth ramp, which the game tints) and trim is not; a piece with no cloth is all trim.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent / "clothes_drafts"
ATLAS = HERE / "icons.png"
COLUMNS = 8
# a draft's grid (columns, rows), and its pieces in reading order
SHEETS: dict[str, tuple[int, int, tuple[str, ...]]] = {
    "head": (5, 3, ("cap", "wide_brim", "tricorn", "tall_hat", "beret", "kerchief", "headscarf", "hood", "skullcap",
                    "wool_hat", "headband", "circlet", "spectacles", "eyepatch", "face_scarf")),
    "chest": (5, 4, ("shirt", "smock", "tunic", "blouse", "jerkin", "waistcoat", "doublet", "jacket", "long_coat", "robe",
                     "apron", "poncho", "shawl", "scarf", "bandolier", "tabard", "fur_mantle")),
    "legfeet": (4, 4, ("trousers", "work_trousers", "striped_trousers", "breeches", "baggy_trousers", "kilt", "long_skirt",
                       "short_skirt", "leg_wraps", "shoes", "boots", "tall_boots", "sandals", "foot_wraps", "fur_boots",
                       "clogs")),
    # the second set (2026-12-03)
    "head2": (5, 4, ("straw_hat", "bowler", "fez", "turban", "bonnet", "chaperon", "coif", "pointed_hat", "flat_cap", "bandana",
                     "deerstalker", "fur_hat", "bicorne", "feathered_cap", "nightcap", "toque", "flower_crown", "laurel", "hair_bow",
                     "coronet")),
    "facewaist": (5, 5, ("monocle", "goggles", "round_shades", "half_mask", "porcelain_mask", "fox_mask", "skull_mask",
                         "plague_mask", "veil", "blindfold", "nose_ring", "earrings", "belt", "sash", "rope_belt", "tool_belt",
                         "pouch_belt", "coin_purse", "chain_belt", "corset_belt", "obi", "hip_scarf", "key_ring", "powder_horn",
                         "satchel")),
    "neckhands": (5, 5, ("cravat", "ruff", "choker", "pendant", "locket", "torc", "bead_necklace", "shell_necklace",
                         "tooth_necklace", "neckerchief", "bow_tie", "fur_collar", "chain", "gloves", "work_gloves",
                         "fingerless_gloves", "long_gloves", "mittens", "bracers", "arm_wraps", "hand_wraps", "rings", "bangles",
                         "lace_cuffs", "archers_glove")),
    "chest2": (5, 3, ("sweater", "cardigan", "frock_coat", "duster", "greatcoat", "fur_coat", "oilskin_coat", "lab_coat",
                      "gambeson", "corset", "cassock", "wrap_robe", "dress", "gown", "sleeveless_tunic")),
    "legfeet2": (6, 4, ("shorts", "overalls", "hose", "loincloth", "sarong", "chaps", "patched_trousers", "leggings", "wrap_skirt",
                        "layered_skirt", "pleated_skirt", "fur_leggings", "slippers", "moccasins", "riding_boots", "buckled_shoes",
                        "pointed_shoes", "ankle_boots", "wool_socks", "spats", "pattens", "straw_sandals", "hobnail_boots",
                        "wading_boots")),
}
PIECES = tuple(p for _, _, ids in SHEETS.values() for p in ids)
CLOTH_SHADES = (0x5A, 0x86, 0xA0, 0xB8, 0xCE, 0xE2, 0xF6)  # the outline, then clothes.CLOTH's ramp
NEUTRAL = 26  # a pixel whose channels differ by less is cloth
DARK = 62  # a pixel darker is a draft's outline or an opening
SIZE, MOST = 16, 16
RAMPS = json.loads((HERE.parents[1] / "textures/palette.json").read_text())["ramps"]
# what trim is made of: parchment only in its light shades, its dark ones being too near leather's
TRIM = np.array([[int(h[i:i + 2], 16) for i in (0, 2, 4)]
                 for h in RAMPS["brass"] + RAMPS["leather"] + RAMPS["parchment"][3:] + RAMPS["sapphire"]], float)
TRIM_RAMPS = ("brass", "leather", "parchment", "sapphire")
# Pieces whose icon draws their cloth in a trim ramp: those texels become the tinted cloth (split). A belt is leather (#2792).
CLOTH_ICON = {"belt": "leather"}


def snapped(c: np.ndarray) -> np.ndarray:
    """A trim colour as the nearest shade of the pack's materials (tools/textures/palette.json)."""
    return TRIM[((TRIM - c) ** 2).sum(1).argmin()]


def keyed(path: Path) -> np.ndarray:
    """A draft as RGBA floats, the magenta keyed out."""
    a = np.array(Image.open(path).convert("RGB")).astype(float)
    magenta = np.minimum(a[..., 0], a[..., 2]) - a[..., 1]
    return np.dstack([a, np.where(magenta > 60, 0.0, 255.0)])


def spans(filled: np.ndarray, n: int) -> list[tuple[int, int]]:
    """The n runs along an axis that hold ink: cut at the emptiest line near each even division."""
    size = len(filled)
    cuts = [0]
    for i in range(1, n):
        mid, reach = size * i // n, size // (n * 4)
        near = filled[mid - reach:mid + reach]
        empty = np.flatnonzero(near == near.min())
        cuts.append(mid - reach + int(empty[len(empty) // 2]))
    return list(zip(cuts, cuts[1:] + [size]))


def cells(a: np.ndarray, columns: int, rows: int):
    """Each garment of a draft, trimmed to its ink, in reading order."""
    ink = a[..., 3] > 0
    for y0, y1 in spans(ink.sum(1), rows):
        for x0, x1 in spans(ink[y0:y1].sum(0), columns):
            part = a[y0:y1, x0:x1]
            ys, xs = np.flatnonzero((part[..., 3] > 0).sum(1) > 2), np.flatnonzero((part[..., 3] > 0).sum(0) > 2)
            yield part[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1] if len(ys) and len(xs) else None


def fit(part: np.ndarray, cloth: bool) -> np.ndarray:
    """A garment on the 16x16 grid: each pixel the middle colour of what it covers, cloth stretched over the ramp, with a
    one-pixel outline. Trim wins a pixel it holds a third of, so that buttons and laces survive."""
    h, w = part.shape[:2]
    scale = SIZE / max(h, w)
    gw, gh = max(1, round(w * scale)), max(1, round(h * scale))
    left, top = (SIZE - gw) // 2, (SIZE - gh) // 2
    colour, light = part[..., :3], part[..., :3].mean(2)
    grey = (colour.max(2) - colour.min(2) < NEUTRAL) & (part[..., 3] > 0)
    lit = light[grey & (light > DARK)]
    low, high = (np.percentile(lit, 4), np.percentile(lit, 97)) if len(lit) else (DARK, 255)
    out = np.zeros((SIZE, SIZE, 4), np.uint8)
    for y in range(gh):
        for x in range(gw):
            box = np.s_[h * y // gh:h * (y + 1) // gh, w * x // gw:w * (x + 1) // gw]
            solid = part[box][..., 3] > 0
            if solid.mean() < 0.5:
                continue
            c, g, l = colour[box][solid], grey[box][solid], light[box][solid]
            trim = ~g & (l > DARK)
            if trim.mean() > (0.34 if cloth else 0.2):
                c = snapped(np.median(c[trim], axis=0))
            elif cloth:
                body = l[g & (l > DARK)]
                t = (np.median(body) - low) / max(1, high - low) if len(body) * 2 > len(l) else -1
                c = np.array([CLOTH_SHADES[0] if t < 0 and len(body) * 2 <= len(l) else
                              CLOTH_SHADES[1 + int(np.clip(round(t * 5), 0, 5))]] * 3)
            else:
                c = snapped(np.median(c, axis=0))
            out[top + y, left + x] = (*np.clip(c, 0, 255).astype(int), 255)
    return capped(outlined(out, cloth))


def capped(a: np.ndarray) -> np.ndarray:
    """At most MOST colours (docs/sprite-style.md): the rarest trim shade becomes its nearest, until it is so."""
    while True:
        shades, n = np.unique(a[a[..., 3] > 0][:, :3], axis=0, return_counts=True)
        if len(shades) <= MOST:
            return a
        trim = np.flatnonzero(shades.max(1) != shades.min(1))
        rare = trim[n[trim].argmin()]
        others = [i for i in trim if i != rare]
        near = others[((shades[others].astype(float) - shades[rare]) ** 2).sum(1).argmin()]
        a[(a[..., :3] == shades[rare]).all(2) & (a[..., 3] > 0), :3] = shades[near]


def outlined(a: np.ndarray, cloth: bool) -> np.ndarray:
    """The silhouette's edge in its dark shade: the cloth's outline, or its trim a good deal darker."""
    solid = np.pad(a[..., 3] > 0, 1)
    inner = solid[:-2, 1:-1] & solid[2:, 1:-1] & solid[1:-1, :-2] & solid[1:-1, 2:]
    for y, x in zip(*np.nonzero(~inner & (a[..., 3] > 0))):
        c = a[y, x, :3]
        if cloth and c.max() == c.min():
            c[:] = CLOTH_SHADES[0]
        else:
            c[:] = snapped(c * 0.6)
    return a


def atlas(no_cloth: set[str]) -> Image.Image:
    img = Image.new("RGBA", (COLUMNS * SIZE, -(-len(PIECES) // COLUMNS) * SIZE))
    for sheet, (columns, rows, ids) in SHEETS.items():
        for ident, part in zip(ids, cells(keyed(HERE / f"{sheet}_raw.png"), columns, rows)):
            if part is None:
                raise SystemExit(f"{sheet}: no drawing for {ident}")
            img.paste(Image.fromarray(fit(part, ident not in no_cloth), "RGBA"), place(ident))
    return img


def place(ident: str) -> tuple[int, int]:
    i = PIECES.index(ident)
    return i % COLUMNS * SIZE, i // COLUMNS * SIZE


def ramp_of(rgb: np.ndarray) -> np.ndarray:
    """Which of the trim's ramps (TRIM_RAMPS) each colour is nearest a shade of."""
    names = [n for n in TRIM_RAMPS for _ in RAMPS[n]]
    shades = np.array([[int(h[i:i + 2], 16) for i in (0, 2, 4)] for n in TRIM_RAMPS for h in RAMPS[n]], float)
    near = ((rgb[..., None, :].astype(float) - shades) ** 2).sum(-1).argmin(-1)
    return np.array(names, object)[near]


def _greyed(px: np.ndarray) -> np.ndarray:
    """Texels of a trim ramp greyed to the cloth ramp by their lightness, to be tinted."""
    lit = px[..., :3].astype(float) @ np.array([0.3, 0.59, 0.11])
    ramp = np.array(CLOTH_SHADES[1:], float)
    on = px[..., 3] > 0
    lo, hi = lit[on].min(initial=0), lit[on].max(initial=1)
    shade = ramp[np.clip(((lit - lo) / max(hi - lo, 1) * (len(ramp) - 1)).round().astype(int), 0, len(ramp) - 1)]
    out = px.copy()
    out[..., :3] = shade[..., None].astype(np.uint8)
    out[~on] = 0
    return out


def split(ident: str, second: str = "", as_cloth: str = "") -> tuple[Image.Image, Image.Image, Image.Image]:
    """The cloth, the second cloth and the trim of a piece's icon, from the atlas. With a second cloth whose icon shows it
    (clothes.SECONDS), the trim of that ramp (`second`, one of TRIM_RAMPS) is it, greyed to the cloth ramp by its
    lightness, to be tinted. `as_cloth` names a trim ramp drawn as the cloth itself (clothes.CLOTH_ICON: a belt's
    leather strap), greyed the same way into the cloth layer."""
    x, y = place(ident)
    a = np.array(Image.open(ATLAS).convert("RGBA").crop((x, y, x + SIZE, y + SIZE)))
    grey = (a[..., 0] == a[..., 1]) & (a[..., 1] == a[..., 2])
    cloth, trim = a.copy(), a.copy()
    cloth[~grey], trim[grey] = 0, 0
    if as_cloth:
        mine = (trim[..., 3] > 0) & (ramp_of(trim[..., :3]) == as_cloth)
        moved = np.zeros_like(a)
        moved[mine], trim[mine] = trim[mine], 0
        moved = _greyed(moved)
        cloth[mine] = moved[mine]
    sec = np.zeros_like(a)
    if second:
        mine = (trim[..., 3] > 0) & (ramp_of(trim[..., :3]) == second)
        sec[mine], trim[mine] = trim[mine], 0
        sec = _greyed(sec)
    return Image.fromarray(cloth, "RGBA"), Image.fromarray(sec, "RGBA"), Image.fromarray(trim, "RGBA")


def review(naturals: dict[str, str], out: Path) -> None:
    """Every icon in its natural colour, at 1x and 4x, on the inventory's slot colour."""
    cell = 84
    img = Image.new("RGBA", (12 * cell, -(-len(PIECES) // 12) * cell), (24, 18, 14, 255))
    for i, ident in enumerate(PIECES):
        cloth, _, trim = (np.array(c).astype(float) for c in split(ident, as_cloth=CLOTH_ICON.get(ident, "")))
        tint = naturals[ident]
        if tint:
            cloth[..., :3] *= np.array([int(tint[j:j + 2], 16) for j in (0, 2, 4)]) / 255
        icon = Image.alpha_composite(*(Image.fromarray(c.astype(np.uint8), "RGBA") for c in (cloth, trim)))
        x, y = i % 12 * cell, i // 12 * cell
        img.alpha_composite(icon.resize((64, 64), Image.NEAREST), (x, y))
        img.alpha_composite(icon, (x + 66, y + 48))
    img.save(out)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    from clothes import CLOTHES

    assert set(PIECES) == set(CLOTHES), set(PIECES) ^ set(CLOTHES)
    atlas({i for i, p in CLOTHES.items() if not p.natural}).save(ATLAS)
    if args.sheet:
        review({i: p.natural for i, p in CLOTHES.items()}, args.sheet)
