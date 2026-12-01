"""Exile Core item sprites, original designs drawn by vanilla's item rules (cohesion pass, 2026-11-29).

Lit from the top-left, rimmed in the darkest shade of each sprite's own material, palette.json ramps only.
- Clay: the moulds (fired and unfired, one drawing each: a slab seen from above with the cavity cut in) and the
  cooking pot, on the shipped crock's fired_clay ramp and raw_clay for unfired.
- Glass: flask, draught and coating vessels with their tinted liquid overlays. A brew's model puts the liquid in
  layer0 (tinted by BrewItem.tint) under the vessel in layer1, as vanilla's potion does, so the vessel's interior
  stays clear and each liquid fills exactly that interior.
- Lumps and crystals: alum, sea salt, saltpeter, rot; the cloak clasp overlay (layer1 over the dyed cloak).
- Hand-drawn ASCII for the rest lives in core_items_art.py.

    python3 tools/textures/core_items.py                      # write the textures
    python3 tools/textures/core_items.py --sheet review.png   # plus a vanilla / before / after review sheet
"""
from __future__ import annotations

import argparse
import io
import json
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from core_items_art import ART, DIGITS, Legend, pal  # noqa: E402
from pixel_style import N, Canvas  # noqa: E402
from sprite_kit import ascii_canvas, dome_shade, hotbar, mask_of, review_sheet, rims, stack  # noqa: E402

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
REL = "mods/exile-core/src/main/resources/assets/exile_core/textures/item"
OUT = ROOT / REL
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
# Brew liquids are greys that BrewItem.tint multiplies; not a material, so kept out of palette.json.
RAMPS = {**RAMPS, "tint": ["7c7c7c", "9c9c9c", "bcbcbc", "dadada", "f4f4f4"]}

# ---------------------------------------------------------------- clay

# Semantic shades so one drawing serves fired and unfired clay: O rim, d shadow, m dark, f mid, F face, h light.
CLAY = {"fired_clay": "OdmfFh", "raw_clay": "OdmFh"}


def clay_legend(material: str) -> Legend:
    leg = pal(material, CLAY[material])
    if material == "raw_clay":
        leg["f"] = (material, 2)
    return leg


SLAB = [
    "................",
    "..OOOOOOOOOOOO..",
    ".OhhhhhhhhhhhfO.",
    ".OhFFFFFFFFFFfO.",
    ".OhFFFFFFFFFFfO.",
    ".OhFFFFFFFFFFfO.",
    ".OhFFFFFFFFFFfO.",
    ".OhFFFFFFFFFFfO.",
    ".OhFFFFFFFFFFfO.",
    ".OhFFFFFFFFFFfO.",
    ".OhFFFFFFFFFFfO.",
    ".OhFFFFFFFFFffO.",
    ".OfmmmmmmmmmmdO.",
    ".OfmmmmmmmmmddO.",
    "..OOOOOOOOOOOO..",
    "................",
]

CAVITIES = {
    "ingot": [
        "...", "...", "...",
        "....xxxxxxxx", "....xxxxxxxx", "....xxxxxxxx", "....xxxxxxxx", "....xxxxxxxx", ".....xxxxxx",
    ],
    "blade": [
        "...", "...",
        ".......xx", "......xxxx", "......xxxx", "......xxxx", "......xxxx", "......xxxx", "......xxxx",
        "....xxxxxxxx", "....xxxxxxxx",
    ],
    "axe_head": [
        "...", "...", "...",
        "....xx", "...xxxx", "...xxxxxxxxx", "...xxxxxxxxx", "...xxxxxxxxx", "...xxxxxxxxx", "...xxxx", "....xx",
    ],
    "pick_head": [
        "...", "...", "...",
        ".....xxxxxx", "...xxxxxxxxxx", "...xx.xxxx.xx", "...x..xxxx..x", "......xxxx", "......xxxx",
    ],
}


def mould(cavity: list[str]) -> list[str]:
    """The slab with a cavity cut in: the cavity's top and left walls in shadow, its bottom and right walls lit
    (they face the light), the floor dark."""
    cav = mask_of([r.ljust(N, ".") for r in cavity] + ["." * N] * (N - len(cavity)), "x")
    top, left, bottom, right = rims(cav)
    rows = [list(r) for r in SLAB]
    for y in range(N):
        for x in range(N):
            if cav[y, x]:
                rows[y][x] = "d" if (top[y, x] or left[y, x]) else "h" if (bottom[y, x] or right[y, x]) else "m"
    return ["".join(r) for r in rows]


POT = [
    "................",
    "................",
    ".......OO.......",
    "......OhfO......",
    "....OOOfmOOO....",
    "...OhhFFFFFfO...",
    "..OOOOOOOOOOOO..",
    "OOOhhFFFFFFfmOOO",
    "O.OFmmmmmmmmdO.O",
    "OOOhFFFFFFFffOOO",
    ".OhFFFFFFFFfmmO.",
    ".OhFFFFFFFffmmO.",
    ".OfFFFFFFffmmdO.",
    "..OffffffmmmdO..",
    "...OOOOOOOOOO...",
    "................",
]

# ---------------------------------------------------------------- glass

# '~' is the clear interior (the liquid's place); digits glass, letters the cork (wood) or stopper (leather).
FLASK = [
    "................",
    ".....AAAAAA.....",
    ".....AFEEDA.....",
    ".....ACCCBA.....",
    "......4~~1......",
    "......4~~1......",
    ".....44~~11.....",
    "...34~~~~~~11...",
    "..3~5~~~~~~~~1..",
    "..3~5~~~~~~~~1..",
    "..2~~~~~~~~~~1..",
    "..2~~~~~~~~~~0..",
    "...2~~~~~~~~0...",
    "....11~~~~00....",
    ".....000000.....",
    "................",
]
FLASK_BODY = ["." * N, "." * N, "." * N, ".....44~~11....."] + FLASK[4:]
DRAUGHT = [
    "................",
    "......AAAA......",
    "......AFDA......",
    "......ACBA......",
    ".....44~~11.....",
    "......4~~1......",
    ".....44~~11.....",
    ".....3~~~~1.....",
    ".....3~5~~1.....",
    ".....3~5~~1.....",
    ".....3~~~~1.....",
    ".....2~~~~1.....",
    ".....2~~~~0.....",
    ".....2~~~~0.....",
    ".....100000.....",
    "................",
]
COATING = [
    "............AA..",
    "...........AFDA.",
    "..........AFDA..",
    ".........AFDA...",
    ".....aeeAFDAa...",
    ".....adddccba...",
    "......4~~~~1....",
    "....44~~~~~~11..",
    "...3~5~~~~~~~~1.",
    "...3~5~~~~~~~~1.",
    "...2~~~~~~~~~~1.",
    "...2~~~~~~~~~~0.",
    "....2~~~~~~~~0..",
    ".....00000000...",
    "................",
    "................",
]
GLASS: Legend = {**pal("glass", DIGITS), **pal("wood", "ABCDEFG"), **pal("leather", "abcdef")}


def liquid(vessel: list[str], top_row: int) -> Canvas:
    """The tint layer: the vessel's interior from `top_row` down, a bright surface row, lit left, dark bottom."""
    inside = mask_of(vessel, "~5") & (np.arange(N)[:, None] >= top_row)  # '5' glints sit on the glass over it
    c = Canvas("tint", 3)
    c.alpha[:] = 0
    top, left, bottom, right = rims(inside)
    idx = np.full((N, N), 3)
    idx[left] = 3
    idx[right | bottom] = 2
    idx[bottom & right] = 1
    idx[top] = 4
    c.idx[inside], c.alpha[inside] = idx[inside], 255
    return c


def vessel(art: list[str]) -> Canvas:
    return ascii_canvas(art, GLASS)


# ---------------------------------------------------------------- lumps and crystals

def outline(c: Canvas, mask: np.ndarray, material: str, seed: int, shades: tuple[int, int], **kw) -> None:
    """A dome-shaded lump of `material`, its whole rim in the material's darkest shade."""
    dome_shade(c, mask, material, seed, shades=shades, **kw)
    t, l, b, r = rims(mask)
    c.idx[t | l | b | r] = 0


def octahedron(c: Canvas, cx: float, cy: float, a: float, b: float, material: str = "salt") -> None:
    yy, xx = np.mgrid[0:N, 0:N]
    m = np.abs(xx - cx) / a + np.abs(yy - cy) / b <= 1.0
    up, lt = yy <= cy, xx <= cx
    idx = np.where(up & lt, 4, np.where(up, 3, np.where(lt, 2, 1)))
    idx[up & (np.abs(xx - cx) < 0.6)] = 5          # the upper ridge catches the light
    t, l, bt, r = rims(m)
    idx[t | l | bt | r] = 0
    c.mat[m], c.idx[m], c.alpha[m] = material, idx[m], 255


def blank() -> Canvas:
    c = Canvas("salt", 0)
    c.alpha[:] = 0
    return c


def alum() -> Canvas:
    c = blank()
    octahedron(c, 11.0, 5.0, 3.2, 4.2)
    octahedron(c, 6.5, 7.5, 5.2, 6.7)
    octahedron(c, 11.5, 11.5, 3.2, 3.6)
    return c


def ellipse(cx: float, cy: float, a: float, b: float) -> np.ndarray:
    yy, xx = np.mgrid[0:N, 0:N]
    return ((xx - cx) / a) ** 2 + ((yy - cy) / b) ** 2 <= 1.0


def saltpeter() -> Canvas:
    c = blank()
    for x, top in ((3, 6), (6, 2), (9, 4), (11, 7)):
        m = np.zeros((N, N), bool)
        m[top:12, x - 1:x + 3] = True
        m[top, x - 1] = m[top, x + 2] = False
        c.mat[m], c.alpha[m] = "salt", 255
        c.idx[m] = 3
        c.idx[top + 1:12, x] = 5
        c.idx[top + 1:12, x + 1] = 2
        t, l, b, r = rims(m)
        c.idx[t | l | b | r] = 0
    crust = ellipse(7.5, 13.5, 7.0, 3.2)
    outline(c, crust, "linen", 5, (1, 5), noise=0.6)
    return c


def rot() -> Canvas:
    c = blank()
    lump = (ellipse(7.5, 10.5, 6.5, 4.5) | ellipse(5.5, 7.5, 3.5, 3.0)) & (np.arange(N)[:, None] <= 14)
    outline(c, lump, "leather", 23, (1, 5), noise=0.6)
    for x, y, s in ((5, 6, 4), (6, 6, 3), (5, 7, 2), (9, 9, 4), (10, 9, 3), (10, 10, 2), (4, 11, 3), (11, 12, 3)):
        c.mat[y, x], c.idx[y, x] = "foliage", s + 1
    return c


def cloak_clasp() -> Canvas:
    c = blank()
    for x, y, s in ((6, 3, 6), (7, 3, 4), (8, 3, 6), (9, 3, 4), (6, 4, 3), (7, 4, 1), (8, 4, 3), (9, 4, 1)):
        c.mat[y, x], c.idx[y, x], c.alpha[y, x] = "brass", s, 255
    return c


# ---------------------------------------------------------------- the set

def sprites() -> dict[str, Canvas]:
    out: dict[str, Canvas] = {name: ascii_canvas(art, leg) for name, (art, leg) in ART.items()}
    for cav, shape in CAVITIES.items():
        art = mould(shape)
        out[f"{cav}_mould"] = ascii_canvas(art, clay_legend("fired_clay"))
        out[f"unfired_{cav}_mould"] = ascii_canvas(art, clay_legend("raw_clay"))
    out["clay_cooking_pot"] = ascii_canvas(POT, clay_legend("fired_clay"))
    out["flask_vessel"] = out["flask_empty"] = vessel(FLASK)
    out["flask_body"] = vessel(FLASK_BODY)
    out["draught_vessel"] = vessel(DRAUGHT)
    out["coating_vessel"] = vessel(COATING)
    out["flask_liquid_3"] = liquid(FLASK, 7)
    out["flask_liquid_2"] = liquid(FLASK, 9)
    out["flask_liquid_1"] = liquid(FLASK, 11)
    out["draught_liquid"] = liquid(DRAUGHT, 7)
    out["coating_liquid"] = liquid(COATING, 9)
    out.update(alum=alum(), saltpeter=saltpeter(), rot=rot(), cloak_clasp=cloak_clasp())
    return out


COMPARE = {
    "alum": "quartz", "rock_salt": "quartz", "sea_salt": "sugar", "spice_mix": "redstone", "saltpeter": "gunpowder", "rot": "rotten_flesh",
    "bandage": "paper", "splint": "stick", "recipe_card": "paper", "ladle": "bowl", "mortar_and_pestle": "bowl",
    "bellows": "leather", "clay_cooking_pot": "brick", "cloak_clasp": "gold_nugget",
}
BREWS = {"flask": ("flask_liquid_3", "flask_vessel", (200, 60, 60)),
         "draught": ("draught_liquid", "draught_vessel", (90, 150, 220)),
         "coating": ("coating_liquid", "coating_vessel", (120, 190, 80))}


def tinted(liq: Image.Image, rgb: tuple[int, int, int]) -> Image.Image:
    a = np.array(liq).astype(float)
    a[..., :3] *= np.array(rgb) / 255
    return Image.fromarray(np.uint8(a), "RGBA")


def composite(layers: list[Image.Image]) -> Image.Image:
    out = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for im in layers:
        out.alpha_composite(im)
    return out


def before(name: str) -> Image.Image | None:
    r = subprocess.run(["git", "-C", str(ROOT), "show", f"HEAD:{REL}/{name}.png"], capture_output=True)
    return Image.open(io.BytesIO(r.stdout)).convert("RGBA") if r.returncode == 0 else None


def build_sheet(imgs: dict[str, Image.Image], path: Path) -> None:
    try:
        from vanilla_kit import VanillaJar
        jar = VanillaJar.find()
        ref = lambda n: jar.texture(f"item/{n}").convert("RGBA")  # noqa: E731
    except (FileNotFoundError, ImportError):
        ref = lambda n: None  # noqa: E731
    rows = []
    for name in sorted(imgs):
        v = "brick" if "mould" in name else "potion" if any(k in name for k in ("flask", "draught", "coating")) \
            else COMPARE.get(name, "paper")
        rows.append((name, [("vanilla " + v, ref(v)), ("before", before(name)), ("after", imgs[name])]))
    cloak = Image.open(OUT / "cloak.png").convert("RGBA")
    rows.append(("cloak + clasp", [("before", composite([cloak, before("cloak_clasp")])),
                                   ("after", composite([cloak, imgs["cloak_clasp"]]))]))
    for k, (liq, ves, rgb) in BREWS.items():
        rows.append((f"{k} (brewed)", [("before", composite([tinted(before(liq), rgb), before(ves)])),
                                       ("after", composite([tinted(imgs[liq], rgb), imgs[ves]]))]))
    shipped = [Image.open(OUT / f"{n}.png").convert("RGBA") for n in ("crock", "storage_jar", "herb_tea",
                                                                      "unfired_crock")]
    shipped.append(Image.open(ROOT / "mods/exile-tinkers/src/main/resources/assets/exile_tinkers/textures/item/"
                                     "loose_stone.png").convert("RGBA"))
    mine = [im for n, im in sorted(imgs.items()) if "liquid" not in n and n != "cloak_clasp"]
    mine += [composite([tinted(imgs[l], rgb), imgs[v]]) for l, v, rgb in BREWS.values()]
    bars = [hotbar(shipped)] + [hotbar(mine[i:i + 9]) for i in range(0, len(mine), 9)]
    stack([review_sheet(rows, cols=3)] + bars).save(path)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    imgs = {name: c.render(RAMPS) for name, c in sprites().items()}
    if args.sheet:
        build_sheet(imgs, args.sheet)
    for name, im in imgs.items():
        im.save(OUT / f"{name}.png")
    print(f"{len(imgs)} sprites -> {OUT}")


if __name__ == "__main__":
    main()
