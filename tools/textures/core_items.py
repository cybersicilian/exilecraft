"""Exile Core item sprites, original designs drawn by vanilla's item rules (cohesion pass, 2026-11-29).

Lit from the top-left, rimmed in the darkest shade of each sprite's own material, palette.json ramps only.
- Glass: flask, draught and coating vessels with their tinted liquid overlays. A brew's model puts the liquid in
  layer0 (tinted by BrewItem.tint) under the vessel in layer1, as vanilla's potion does, so the vessel's interior
  stays clear and each liquid fills exactly that interior.
- The cloak clasp overlay (layer1 over the dyed cloak).
- Loose fur, bundled bristles and tail hair for felting.
The other items are ChatGPT drafts fitted to the grid (item_drafts.py, docs/sprite-style.md).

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
from item_drafts import drawn  # noqa: E402
from core_items_art import DIGITS, Legend, pal  # noqa: E402
from pixel_style import N, Canvas  # noqa: E402
from sprite_kit import ascii_canvas, hotbar, mask_of, review_sheet, rims, stack  # noqa: E402

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
REL = "mods/exile-core/src/main/resources/assets/exile_core/textures/item"
OUT = ROOT / REL
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
# Brew liquids are greys that BrewItem.tint multiplies; not a material, so kept out of palette.json.
RAMPS = {**RAMPS, "tint": ["7c7c7c", "9c9c9c", "bcbcbc", "dadada", "f4f4f4"]}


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


def blank() -> Canvas:
    c = Canvas("salt", 0)
    c.alpha[:] = 0
    return c


def cloak_clasp() -> Canvas:
    c = blank()
    for x, y, s in ((6, 3, 6), (7, 3, 4), (8, 3, 6), (9, 3, 4), (6, 4, 3), (7, 4, 1), (8, 4, 3), (9, 4, 1)):
        c.mat[y, x], c.idx[y, x], c.alpha[y, x] = "brass", s, 255
    return c


# Brushed fibres. The two soft coats are loose tufts. The longer fibres are tied at the root.
COAT_COLOURS: Legend = {
    **pal("hedgehog_dark_fur", "0123"), **pal("hedgehog_fur", "__45"),
    **pal("lizard_tan_throat", "_67"), **pal("rat_fur_white", "abcdef"),
    **pal("ape_fur", "ABCDEF"), **pal("linen", "uvwxyz"),
}
COATS = {
    "capybara_fur": [
        "................",
        "..........00....",
        "......00.050....",
        ".....0600540.00.",
        "....05505530540.",
        "...054555445330.",
        ".0056544435420..",
        ".065543543330...",
        ".05454543423000.",
        ".0543443233430..",
        "..03323233320...",
        "..0233231220....",
        "...01212200.....",
        "....00000.......",
        "................",
        "................",
    ],
    "gazelle_fur": [
        "................",
        ".....0......0...",
        ".....060..060...",
        "....056500750...",
        "....056565650...",
        "..00565756440...",
        "..05767545340...",
        "...056554324500.",
        "...0fed5432140..",
        "..0efedc42120...",
        "..0fdecba320....",
        "...0edcba20.....",
        "...0bbaa00......",
        "....0000........",
        "................",
        "................",
    ],
    "boar_bristles": [
        "................",
        "....A..A........",
        "..A.AE.AE..A....",
        "..AaACAAF.AE.A..",
        "..AFACADaAEDAF..",
        "..AEAaADFAECDA..",
        "...DEADCDEADA...",
        "...ACDEADCDA....",
        "....ACDCDCAA....",
        "....AABBAAxA....",
        "....AAzyxwA.....",
        "....AyxwAAA.....",
        ".....AADCEA.....",
        "......ADCAA.....",
        ".......AA.......",
        "................",
    ],
    "zebra_tail_hair": [
        "................",
        "..........AAA...",
        ".........AefCA..",
        "........AyyxA...",
        "........AxwCA...",
        ".......AeDBAA...",
        "......AefECaA...",
        ".....AfeDAdeCA..",
        "....AfeDAAcdDA..",
        "...AeeDA.AcCDA..",
        "..AedDA.AcDEA...",
        ".AedDA.AcdDA....",
        ".AcAA.AabAA.....",
        ".AA..AAA........",
        "................",
        "................",
    ],
}


# ---------------------------------------------------------------- the set

def sprites() -> dict[str, Canvas]:
    out: dict[str, Canvas] = {}
    out["flask_vessel"] = out["flask_empty"] = vessel(FLASK)
    out["flask_body"] = vessel(FLASK_BODY)
    out["draught_vessel"] = vessel(DRAUGHT)
    out["coating_vessel"] = vessel(COATING)
    out["flask_liquid_3"] = liquid(FLASK, 7)
    out["flask_liquid_2"] = liquid(FLASK, 9)
    out["flask_liquid_1"] = liquid(FLASK, 11)
    out["draught_liquid"] = liquid(DRAUGHT, 7)
    out["coating_liquid"] = liquid(COATING, 9)
    out["cloak_clasp"] = cloak_clasp()
    out.update({name: ascii_canvas(art, COAT_COLOURS) for name, art in COATS.items()})
    return out


COMPARE = {
    "cloak_clasp": "gold_nugget",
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
        v = "potion" if any(k in name for k in ("flask", "draught", "coating")) \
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
    ours = drawn()  # redrawn from a draft (item_drafts.py, layered_drafts.py)
    imgs = {name: im for name, im in imgs.items() if f"exile_core:item/{name}" not in ours}
    for name, im in imgs.items():
        im.save(OUT / f"{name}.png")
    print(f"{len(imgs)} sprites -> {OUT}")


if __name__ == "__main__":
    main()
