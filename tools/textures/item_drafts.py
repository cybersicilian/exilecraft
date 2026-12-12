"""Item sprites from ChatGPT drafts (docs/sprite-style.md, #1794): item_drafts/<sheet>_raw.png, cut and fitted to 16x16
by sprite_fit in the ramps item_drafts/sheets.json names. The drafts are not repeatable, so they and their prompts are
committed; this step is.

    python3 tools/textures/item_drafts.py                  # write the textures
    python3 tools/textures/item_drafts.py --check          # exit 1 if a texture is stale
    python3 tools/textures/item_drafts.py --sheet out.png  # before / after, 1x and 6x on the slot colour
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
from sprite_fit import cells, fit, keyed, ramp  # noqa: E402

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
DRAFTS = HERE / "item_drafts"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
SHEETS: dict = json.loads((DRAFTS / "sheets.json").read_text())


def drawn() -> set[str]:
    """Every texture this script or layered_drafts.py owns, as <namespace>:<path under textures>."""
    layered = json.loads((HERE / "layered_drafts.json").read_text())
    return {name for s in SHEETS.values() for cell in s["cells"] for name in cell} | {
        name for s in layered.values() for cell in s["cells"].values() for e in cell for name in e["textures"]}


MOD_LOOK = ROOT / "mods/exile-core/src/main/resources/resourcepacks/mod_look/assets"  # Core's top pack for other mods


def path(name: str) -> Path:
    """A texture's file, in whichever mod's resources (or Core's top packs) hold it."""
    ns, rest = name.split(":")
    found = [p for tree in ("src", "common/src") for p in
             ROOT.glob(f"mods/*/{tree}/main/resources/assets/{ns}/textures/{rest}.png")]
    if not found:
        found = list(ROOT.glob(f"mods/exile-core/src/main/resources/resourcepacks/*/assets/{ns}/textures/{rest}.png"))
    if not found:  # a new texture goes to the one mod whose resources hold its namespace
        found = [p / f"textures/{rest}.png" for tree in ("src", "common/src") for p in
                 ROOT.glob(f"mods/*/{tree}/main/resources/assets/{ns}")]
    if not found:  # another mod's texture (Create, Steam 'n' Rails, Bells & Whistles) goes in Core's mod_look pack
        found = [MOD_LOOK / ns / f"textures/{rest}.png"]
    if len(found) != 1:
        raise SystemExit(f"{name}: {len(found)} files")
    return found[0]


def colours(ramps: list) -> list[np.ndarray]:
    """Ramps by palette name, or given as their own shades."""
    return [ramp(RAMPS[r] if isinstance(r, str) else r) for r in ramps]


def sprites() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    for sheet, spec in SHEETS.items():
        columns, rows = spec["grid"]
        for wanted, part in zip(spec["cells"], cells(keyed(DRAFTS / f"{sheet}_raw.png"), columns, rows)):
            for name, ramps in wanted.items():  # a later sheet's drawing replaces an earlier one's
                if part is None:
                    raise SystemExit(f"{sheet}: no drawing for {name}")
                snap, paint = (ramps["snap"], ramps["paint"]) if isinstance(ramps, dict) else (ramps, None)
                out[name] = fit(part, colours(snap), paint and colours(paint))
    return out


def before(name: str) -> Image.Image | None:
    got = subprocess.run(["git", "show", f"HEAD:{path(name).relative_to(ROOT)}"], cwd=ROOT, capture_output=True)
    return Image.open(io.BytesIO(got.stdout)).convert("RGBA") if got.returncode == 0 else None


def review(imgs: dict[str, Image.Image], out: Path, columns: int = 10) -> None:
    cell_w, cell_h = 100, 222
    img = Image.new("RGBA", (columns * cell_w, -(-len(imgs) // columns) * cell_h), (34, 28, 24, 255))
    for i, (name, icon) in enumerate(imgs.items()):
        x, y = i % columns * cell_w, i // columns * cell_h
        for j, im in enumerate((before(name), icon)):
            if im is not None:
                im = im.crop((0, 0, 16, 16))
                img.alpha_composite(im.resize((80, 80), Image.NEAREST), (x + 2, y + 2 + j * 104))
                img.alpha_composite(im, (x + 83, y + 66 + j * 104))
    img.save(out)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    imgs = sprites()
    if args.sheet:
        review(imgs, args.sheet)
        return
    stale = [n for n, im in imgs.items()
             if not path(n).exists() or not np.array_equal(np.array(Image.open(path(n)).convert("RGBA")), np.array(im))]
    if args.check:
        sys.exit("stale: " + ", ".join(stale) if stale else 0)
    for n in stale:
        path(n).parent.mkdir(parents=True, exist_ok=True)
        imgs[n].save(path(n))
    print(f"{len(stale)} of {len(imgs)} textures written")


if __name__ == "__main__":
    main()
