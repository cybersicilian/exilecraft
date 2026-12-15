#!/usr/bin/env python3
"""Build our block families from vanilla textures, and root their variants in Chipped.

Reads tools/textures/families.json. For each member it re-colours a vanilla texture onto the family's ramp
(vanilla_kit.gradient_map), optionally adds glow (ember pixels plus an emissive overlay texture and model), and
writes LabPBR _n/_s maps beside it (pbr.maps). For each family with a "chipped" group it writes an item tag
`<ns>:chipped/<group>` and a `chipped:workbench` recipe over it, so every member converts to every other at any
Chipped bench (Chipped 4.x pools all workbench recipes, whichever bench is used), the same way vanilla stones do.

    python3 tools/textures/build_families.py                # build everything
    python3 tools/textures/build_families.py --family redwood --sheet /tmp/sheets
    python3 tools/textures/build_families.py --check        # exit 1 if any output is stale

Run from the repository root. Needs Pillow and numpy (`uv run --with pillow --with numpy python3 ...`).
"""
from __future__ import annotations

import argparse
import io
import json
import os
import subprocess
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from vanilla_kit import (VanillaJar, brightest_in, classify, contact_sheet, darkest, differs, frames, gradient_map,  # noqa: E402
                         luminance, parse_ramp, sample_ramp, saturated, strip, tone_map)
import ctm  # noqa: E402
import item_drafts  # noqa: E402
import pbr  # noqa: E402
from designs import DESIGNS  # noqa: E402
from designs_foundry import DESIGNS as FOUNDRY_DESIGNS  # noqa: E402
from designs_wild import DESIGNS as WILD_DESIGNS  # noqa: E402
from designs_hollows import DESIGNS as HOLLOW_DESIGNS  # noqa: E402
from designs_town import DESIGNS as TOWN_DESIGNS  # noqa: E402
from designs_redwood_items import DESIGNS as REDWOOD_ITEMS  # noqa: E402
from designs_palms import DESIGNS as PALM_DESIGNS  # noqa: E402
from designs_fruitwoods import DESIGNS as FRUITWOOD_DESIGNS  # noqa: E402
from designs_dyeplants import DESIGNS as DYEPLANT_DESIGNS  # noqa: E402
from designs_fogwood import DESIGNS as FOGWOOD_DESIGNS  # noqa: E402
from designs_rings import DESIGNS as RING_DESIGNS  # noqa: E402
from designs_geode import DESIGNS as GEODE_DESIGNS  # noqa: E402
from designs_ores import DESIGNS as ORE_DESIGNS  # noqa: E402
from designs_petrified import DESIGNS as PETRIFIED_DESIGNS  # noqa: E402
from designs_palette import DESIGNS as PALETTE_DESIGNS  # noqa: E402
from designs_caverns import DESIGNS as CAVERN_DESIGNS  # noqa: E402
from designs_windspar import DESIGNS as WINDSPAR_DESIGNS  # noqa: E402
from pixel_style import clumps  # noqa: E402
import blockdata  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
DESIGNS = {**DESIGNS, **FOUNDRY_DESIGNS, **WILD_DESIGNS, **HOLLOW_DESIGNS, **TOWN_DESIGNS, **REDWOOD_ITEMS, **PALM_DESIGNS,
           **FRUITWOOD_DESIGNS, **DYEPLANT_DESIGNS, **FOGWOOD_DESIGNS, **RING_DESIGNS, **GEODE_DESIGNS,
           **PETRIFIED_DESIGNS, **ORE_DESIGNS, **PALETTE_DESIGNS, **CAVERN_DESIGNS, **WINDSPAR_DESIGNS}
DIRS = ("north", "south", "east", "west", "up", "down")


def glow_model(ns: str, tex: str) -> dict:
    """A cube with an emissive overlay (blockdata.cube_model's glow form); mystical_agriculture.py imports it too."""
    return blockdata.cube_model(ns, tex, True)


class Out:
    """Collects (path, bytes) so --check can compare without writing."""

    def __init__(self, check: bool):
        self.check, self.stale = check, []
        self.drafted = {os.path.realpath(item_drafts.path(n)) for n in item_drafts.drawn()}

    def write(self, path: str, data: bytes):
        if os.path.realpath(path) in self.drafted:  # redrawn from a draft (item_drafts.py)
            return
        old = open(path, "rb").read() if os.path.exists(path) else None
        if old == data:
            return
        if self.check:
            self.stale.append(path)
            return
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(data)

    def png(self, path: str, img: Image.Image):
        buf = io.BytesIO()
        img.save(buf, "PNG", optimize=True)
        self.write(path, buf.getvalue())

    def json(self, path: str, obj):
        self.write(path, (json.dumps(obj, indent=2) + "\n").encode())


def apply_ramp(img: Image.Image, ramp_spec, mask: np.ndarray | None = None) -> Image.Image:
    """A ramp is a list of hex stops (rank-and-luminance gradient map) or {"stops": [...], "key": hex}
    (tone map: keeps vanilla's contrast around the key colour)."""
    if isinstance(ramp_spec, dict):
        return tone_map(img, parse_ramp(ramp_spec["stops"]), parse_ramp([ramp_spec["key"]])[0], mask)
    return gradient_map(img, parse_ramp(ramp_spec), mask=mask)


def recolour(jar: VanillaJar, m: dict, ramps: dict) -> Image.Image:
    src = jar.texture(m["from"])
    if m.get("copy"):
        return src
    if "regions" in m:
        refs = [jar.texture(r["like"]) for r in m["regions"]]
        label = classify(src, refs, m.get("max_dist", 40.0))
        out = src
        for k, r in enumerate(m["regions"]):
            if "ramp" in r:
                out = apply_ramp(out, ramps[r["ramp"]], label == k)
        return out
    return apply_ramp(src, ramps[m["ramp"]])


def glow_mask(jar: VanillaJar, src: Image.Image, g: dict) -> np.ndarray:
    """Intersection of the selections named in g["select"] (one name or a list)."""
    sel = np.ones((src.height, src.width), bool)
    for kind in [g["select"]] if isinstance(g["select"], str) else g["select"]:
        if kind == "darkest":
            sel &= darkest(src, g.get("levels", 1))
        elif kind == "differs":
            sel &= differs(src, jar.texture(g["against"]))
        elif kind == "saturated":
            sel &= saturated(src, g.get("saturation", 0.35))
        else:
            raise ValueError(f"unknown glow select {kind}")
    if "mask_quantile" in g:
        sel &= brightest_in(frames(jar.texture(g["mask"]))[0], g["mask_quantile"])
    return sel


def add_glow(jar: VanillaJar, base: Image.Image, sel: np.ndarray, g: dict, ramps: dict):
    """Ember colours from the (animated) mask texture's own light; returns (albedo, glow strip, mcmeta)."""
    ramp = parse_ramp(ramps[g["ramp"]])
    fr = frames(jar.texture(g["mask"]))
    overlays = []
    for f in fr:
        lum = luminance(np.array(f, dtype=float))
        t = 0.35 + 0.65 * (lum - lum.min()) / max(np.ptp(lum), 1)
        col = sample_ramp(ramp, t)
        o = np.zeros((16, 16, 4))
        o[sel, :3], o[sel, 3] = col[sel], 255
        overlays.append(Image.fromarray(np.uint8(np.round(o)), "RGBA"))
    albedo = base.copy()
    albedo.alpha_composite(overlays[0])
    meta = jar.mcmeta(g["mask"])
    return albedo, strip(overlays) if len(overlays) > 1 else overlays[0], meta


def glow_strip(canvas, sel: np.ndarray, ramps: dict, count: int = 4) -> Image.Image:
    """Emissive overlay for a drawn design: only the glowing pixels, flickering a shade up and down out of step."""
    phase = clumps(97, [0, 1, 2, 3], [1, 1, 1, 1])
    wave = np.array([0, 1, 0, -1])
    base = canvas.idx.copy()
    out = []
    for k in range(count):
        canvas.idx = np.where(sel, base + wave[(phase + k) % count], base)
        im = np.array(canvas.render(ramps))
        im[~sel, 3] = 0
        out.append(Image.fromarray(im, "RGBA"))
    canvas.idx = base
    return strip(out)


GLOW_META = json.dumps({"animation": {"frametime": 10, "interpolate": True}}, indent=2).encode() + b"\n"


def old_texture(path: str) -> Image.Image | None:
    try:
        data = subprocess.run(["git", "show", f"HEAD:{path}"], capture_output=True, check=True).stdout
        return Image.open(io.BytesIO(data)).convert("RGBA")
    except (subprocess.CalledProcessError, OSError):
        return None


def build_family(jar: VanillaJar, fam: dict, ramps: dict, out: Out, sheet_rows: list | None):
    ns, root = fam["namespace"], fam["root"]
    tex_dir = os.path.join(root, "assets", ns, "textures")
    for m in fam["members"]:
        path = os.path.join(tex_dir, m["out"] + ".png")
        stem = path[:-4]
        glow_img, sel, meta = None, None, None
        if "draw" in m:
            canvas, sel = DESIGNS[m["draw"]]()
            img = canvas.render(ramps)
            if sel is not None and sel.any():
                glow_img, meta = glow_strip(canvas, sel, ramps), GLOW_META
            else:
                sel = None
        else:
            img = recolour(jar, m, ramps)
        if "glow" in m:
            sel = glow_mask(jar, jar.texture(m["from"]), m["glow"])
            img, glow_img, meta = add_glow(jar, img, sel, m["glow"], ramps)
        if glow_img is not None:
            out.png(stem + "_glow.png", glow_img)
            if glow_img.height > 16 and meta:
                for suffix in ("_glow", "_glow_n", "_glow_s"):
                    out.write(stem + suffix + ".png.mcmeta", meta)
            if m.get("glow_model", True):  # a face texture (one side of an orientable block) has its own model
                out.json(os.path.join(root, "assets", ns, "models", m["out"] + ".json"), glow_model(ns, m["out"]))
        out.png(path, img)
        kind = m.get("pbr", fam.get("pbr", "none"))
        if kind != "none":
            n, s = pbr.maps(img, kind, sel)
            out.png(stem + "_n.png", n)
            out.png(stem + "_s.png", s)
            if glow_img is not None:
                gn, gs = pbr.maps(glow_img, kind, sel)
                out.png(stem + "_glow_n.png", gn)
                out.png(stem + "_glow_s.png", gs)
        if m.get("ctm"):  # Athena connected textures: four more sprites cut from this one, with their maps
            for name, piece in ctm.sprites(img).items():
                out.png(f"{stem}_ctm/{name}.png", piece)
                if kind != "none":
                    for suffix, mp in zip(("_n", "_s"), pbr.maps(piece, kind)):
                        out.png(f"{stem}_ctm/{name}{suffix}.png", mp)
            if "block" not in m:  # a family without block data: its blockstate is the simple one, wrapped
                bid = m["out"].split("/")[-1]
                out.json(os.path.join(root, "assets", ns, "blockstates", bid + ".json"), ctm.blockstate(
                    ns, m["out"], {"variants": {"": {"model": f"{ns}:block/{bid}"}}}))
        if sheet_rows is not None:
            ref = m.get("compare", m.get("from"))
            sheet_rows.append((m["out"].split("/")[-1], [("vanilla", jar.texture(ref) if ref else None),
                                                         ("before", old_texture(path)), ("after", img)]))
    if fam.get("chipped"):
        group = fam["chipped"]
        ids = [f"{ns}:{m['block']}" for m in fam["members"] if "block" in m and m.get("chipped", True)]
        data = os.path.join(root, "data", ns)
        out.json(os.path.join(data, "tags", "item", "chipped", group + ".json"), {"values": ids})
        out.json(os.path.join(data, "recipe", "chipped", group + ".json"), {
            "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "chipped"}],
            "type": "chipped:workbench",
            "ingredients": [{"tag": f"{ns}:chipped/{group}"}],
        })
    if "blocks" in fam:
        blockdata.build(fam, out, tex_dir)


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--jar", help="Minecraft 1.21.1 client jar (found automatically if omitted)")
    ap.add_argument("--family", action="append", help="only these families")
    ap.add_argument("--sheet", help="write <family>.png comparison sheets (vanilla / before / after) here")
    ap.add_argument("--check", action="store_true", help="write nothing; exit 1 if any output differs")
    args = ap.parse_args()
    spec = json.load(open(os.path.join(HERE, "families.json")))
    fams = [f for f in spec["families"] if not args.family or f["name"] in args.family]
    needs_jar = bool(args.sheet) or any("draw" not in m or "glow" in m for f in fams for m in f["members"])
    jar, out = (VanillaJar.find(args.jar) if needs_jar else None), Out(args.check)
    for fam in fams:
        rows = [] if args.sheet else None
        build_family(jar, fam, spec["ramps"], out, rows)
        if rows:
            os.makedirs(args.sheet, exist_ok=True)
            contact_sheet(rows).save(os.path.join(args.sheet, fam["name"] + ".png"))
    if args.check and out.stale:
        print("stale:\n  " + "\n  ".join(out.stale))
        sys.exit(1)
    print("ok" if args.check else "built")


if __name__ == "__main__":
    main()
