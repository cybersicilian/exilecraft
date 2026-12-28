#!/usr/bin/env python3
"""Build the pack's Mystical Agriculture art (#332): our own designs, written over MA's texture names.

Reads tools/textures/mystical_agriculture.json (ramps, members, per-crop kinds and ramps, model overrides) and
writes PNGs (and .mcmeta for animations, glow overlays, LabPBR maps for full cubes) under
<root>/assets/mysticalagriculture/, which Exile Core ships and loads after MA. Designs live in
mystical_grist.py (crop samples), mystical_agriculture_items.py (tiers, seeds, compounds, small items), mystical_agriculture_crops.py (growth stages
and heads) and mystical_agriculture_blocks.py (storage, altar, machines); primitives in sprite_kit.py.

    uv run --with pillow --with numpy python3 tools/textures/mystical_agriculture.py [--ma MA.jar|assets dir]
        [--sheet docs/media/mystical-agriculture] [--check] [--derive]

--ma points at MA's jar or its extracted assets/mysticalagriculture folder. It is needed for the GUI repaints
(a tone remap of MA's sheets, so slot positions stay exact), for the review sheets' "before" column and for
--derive (re-sampling the per-crop ramps into the JSON). Without it those steps are skipped; everything else is
built from the JSON alone. Output is deterministic (fixed seeds).
"""
from __future__ import annotations

import argparse
import io
import json
import os
import sys
import zipfile
from typing import Callable

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mystical_agriculture_blocks as B  # noqa: E402
import mystical_agriculture_crops as C  # noqa: E402
import mystical_agriculture_items as I  # noqa: E402
from crop_mineral_drafts import BINDINGS, kernel  # noqa: E402
from mystical_grist import crop_grist, grist_ramp  # noqa: E402
import pbr  # noqa: E402
from build_families import GLOW_META, Out, glow_model, glow_strip  # noqa: E402
from mystical_agriculture_derive import derive, write_crops  # noqa: E402
from pixel_style import Canvas  # noqa: E402
from sprite_kit import Ramps, hotbar, remap_palette, review_sheet, stack  # noqa: E402
from vanilla_kit import VanillaJar, strip  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
SPEC = os.path.join(HERE, "mystical_agriculture.json")
Design = tuple[Canvas, np.ndarray | None]
Row = tuple[str, list[tuple[str, Image.Image | None]]]

DRAW: dict[str, Callable[..., Design]] = {
    "grist": I.grist, "crop_grist": crop_grist, "seeds": I.seeds, "seed_blank": I.seed_blank,
    "compound": I.compound, "star_grit": I.star_grit, "fertilizer_pouch": I.fertilizer_pouch,
    "fertile_grist": I.fertile_grist, "watering_can": I.watering_can, "altar_striker": I.altar_striker,
    "crop_stage": C.crop_stage, "head": C.head, "pressed_cakes": B.pressed_cakes,
    "star_grit_block": B.star_grit_block, "altar_top": B.altar_top, "altar_side": B.altar_side,
    "altar_bottom": B.altar_bottom, "machine_side": B.machine_side, "machine_frame": B.machine_frame,
    "harvester_front": B.harvester_front, "growth_accelerator": B.growth_accelerator,
}

# GUI theme (the pack UI kit: dark parchment, brass trim, Resonance blue-white for highlights and progress)
GUI_EXACT = {"c6c6c6": "3a2e22", "ffffff": "b08a3e", "555555": "6e5020", "000000": "17110c",
             "8b8b8b": "241c15", "373737": "120d09"}
GUI_GREYS = [(0, "17110c"), (55, "120d09"), (85, "6e5020"), (139, "241c15"), (198, "3a2e22"), (255, "b08a3e")]
GUI_RESONANCE = ["1d3550", "3d6f9c", "6aa3d1", "9fcdef", "d4ecfa"]
GUIS = ("gui/harvester", "jei/infusion", "jei/crux")


class MaAssets:
    """MA's own textures (jar or extracted assets/mysticalagriculture dir), for 'before' and GUI sources."""

    def __init__(self, path: str | None):
        self.path = path
        self.zip = zipfile.ZipFile(path) if path and path.endswith(".jar") else None

    def texture(self, rel: str) -> Image.Image | None:
        if not self.path:
            return None
        try:
            if self.zip:
                data = self.zip.read(f"assets/mysticalagriculture/textures/{rel}.png")
            else:
                data = open(os.path.join(self.path, "textures", rel + ".png"), "rb").read()
        except (KeyError, OSError):
            return None
        return Image.open(io.BytesIO(data)).convert("RGBA")


def anim_meta(frametime: int, interpolate: bool = True) -> bytes:
    a: dict[str, int | bool] = {"frametime": frametime}
    if interpolate:
        a["interpolate"] = True
    return (json.dumps({"animation": a}, indent=2) + "\n").encode()


def frames_of(c: Canvas, ramps: Ramps, anim: str | None, crops: dict) -> tuple[list[Image.Image], bytes | None]:
    """One frame, or one per frame ramp when `anim` names an animated crop's material."""
    if anim:
        crop = crops[anim.split(":", 1)[1]]
        if "frames" in crop:
            return [c.render({**ramps, anim: f}) for f in crop["frames"]], anim_meta(crop["frametime"])
    return [c.render(ramps)], None


class Builder:
    def __init__(self, spec: dict, out: Out, ma: MaAssets, jar: VanillaJar):
        self.spec, self.out, self.ma, self.jar = spec, out, ma, jar
        self.ramps: Ramps = {**spec["ramps"], **{f"crop:{k}": v["ramp"] for k, v in spec["crops"].items()}}
        self.tex = os.path.join(spec["root"], "assets", spec["namespace"], "textures")
        self.sheets: dict[str, list[Row]] = {}
        self.after: dict[str, Image.Image] = {}
        self.count: dict[str, int] = {}

    def vanilla(self, rel: str | None) -> Image.Image | None:
        try:
            return self.jar.texture(rel) if rel else None
        except KeyError:
            return None

    def emit(self, rel: str, imgs: list[Image.Image], meta: bytes | None, group: str):
        path = os.path.join(self.tex, rel + ".png")
        img = strip(imgs) if len(imgs) > 1 else imgs[0]
        self.out.png(path, img)
        if len(imgs) > 1 and meta:
            self.out.write(path + ".mcmeta", meta)
        self.after[rel] = img
        self.count[group] = self.count.get(group, 0) + 1
        return path

    def member(self, m: dict):
        rel = m["out"]
        if "turns" in m:  # a turning machine part: one drawing per step of a quarter turn
            n = m["turns"]
            designs = [DRAW[m["draw"]](**m.get("args", {}), angle=90 * k / n) for k in range(n)]
            imgs = [d[0].render(self.ramps) for d in designs]
            meta: bytes | None = anim_meta(m["frametime"], interpolate=False)
            canvas, sel = designs[0]
        else:
            canvas, sel = DRAW[m["draw"]](**m.get("args", {}))
            imgs, meta = frames_of(canvas, self.ramps, m.get("anim"), self.spec["crops"])
        path = self.emit(rel, imgs, meta, m["sheet"])
        stem = path[:-4]
        if m.get("glow") and sel is not None and sel.any():
            g = glow_strip(canvas, sel, self.ramps)
            self.out.png(stem + "_glow.png", g)
            self.out.write(stem + "_glow.png.mcmeta", GLOW_META)
            self.out.json(os.path.join(self.spec["root"], "assets", self.spec["namespace"], "models",
                                       rel + ".json"), glow_model(self.spec["namespace"], rel))
        if m.get("pbr"):
            n, s = pbr.maps(imgs[0], m["pbr"], sel if m.get("glow") else None)
            self.out.png(stem + "_n.png", n)
            self.out.png(stem + "_s.png", s)
        self.sheets.setdefault(m["sheet"], []).append(
            (rel.split("/")[-1].replace("mystical_resource_", ""), [("vanilla", self.vanilla(m.get("compare"))), ("before", self.ma.texture(rel)),
                                  ("after", imgs[0])]))

    def crop(self, name: str, crop: dict):
        mat, anim = f"crop:{name}", f"crop:{name}" if "frames" in crop else None
        seed = sum(map(ord, name))
        rows: list[tuple[str, Image.Image | None]] = [("vanilla", self.vanilla(crop.get("compare")))]
        if crop.get("essence", True):
            c, _ = crop_grist(crop["kind"], mat, seed)
            palettes = crop.get("frames", [crop["ramp"]])
            imgs = [c.render({mat: grist_ramp(name, shades)}) for shades in palettes]
            meta = anim_meta(crop["frametime"]) if anim else None
            self.emit(f"item/essence/{name}_essence", imgs, meta, "per-crop grist")
            rows += [("before", self.ma.texture(f"item/essence/{name}_essence")), ("grist", imgs[0])]
        palettes = crop.get("frames", [crop["ramp"]])
        imgs = [kernel(*BINDINGS[name], grist_ramp(name, shades)) for shades in palettes]
        meta = anim_meta(crop["frametime"]) if anim else None
        self.emit(f"item/seeds/{name}_seeds", imgs, meta, "per-crop seeds")
        rows += [("before", self.ma.texture(f"item/seeds/{name}_seeds")), ("seeds", imgs[0])]
        c, _ = C.head(crop["kind"], mat)
        imgs, meta = frames_of(c, self.ramps, anim, self.spec["crops"])
        self.emit(f"block/flower/{name}_flower", imgs, meta, "per-crop heads")
        rows += [("before", self.plant(self.ma.texture("block/mystical_resource_crop_7"),
                                       self.ma.texture(f"block/flower/{name}_flower"))),
                 ("plant", self.plant(self.after["block/mystical_resource_crop_7"], imgs[0]))]
        self.sheets.setdefault("per-crop", []).append((name, rows))

    @staticmethod
    def plant(stem: Image.Image | None, head: Image.Image | None) -> Image.Image | None:
        if stem is None or head is None:
            return None
        out = stem.copy()
        out.alpha_composite(head.crop((0, 0, head.width, head.width)).resize(stem.size, Image.NEAREST))
        return out

    def gui(self):
        for rel in GUIS:
            src = self.ma.texture(rel)
            if src is None:
                continue
            img = remap_palette(src, GUI_EXACT, GUI_GREYS, GUI_RESONANCE)
            self.emit(rel, [img], None, "gui")
            self.sheets.setdefault("gui", []).append((rel, [("before", src), ("after", img)]))

    def models(self):
        root = os.path.join(self.spec["root"], "assets", self.spec["namespace"], "models")
        for rel, model in self.spec.get("models", {}).items():
            self.out.json(os.path.join(root, rel + ".json"), model)

    def run(self):
        for m in self.spec["members"]:
            self.member(m)
        for name, crop in self.spec["crops"].items():
            self.crop(name, crop)
        self.gui()
        self.models()


# ---------------------------------------------------------------- review sheets

def gui_sheet(rows: list[Row]) -> Image.Image:
    parts = []
    for _, cells in rows:
        before, after = cells[0][1], cells[1][1]
        assert before is not None and after is not None
        box = before.getbbox() or (0, 0, before.width, before.height)
        b, a = before.crop(box), after.crop(box)
        pair = Image.new("RGBA", (b.width * 6 + 12, b.height * 3), (34, 34, 38, 255))
        pair.alpha_composite(b.resize((b.width * 3, b.height * 3), Image.NEAREST), (0, 0))
        pair.alpha_composite(a.resize((a.width * 3, a.height * 3), Image.NEAREST), (b.width * 3 + 12, 0))
        parts.append(pair)
    return stack(parts)


HOTBARS = [
    ["item/inferium_essence", "item/prudentium_essence", "item/tertium_essence", "item/imperium_essence",
     "item/supremium_essence", "item/fertilized_essence", "item/prosperity_shard", "item/prosperity_seed_base",
     "item/seeds/inferium_seeds"],
    ["item/mystical_fertilizer", "item/watering_can", "item/wand", "item/nature_agglomeratio",
     "item/honey_agglomeratio", "item/end_agglomeratio", "item/nether_agglomeratio", "item/prismarine_agglomeratio",
     "item/dye_agglomeratio"],
    ["item/essence/iron_essence", "item/essence/gold_essence", "item/essence/diamond_essence",
     "item/essence/redstone_essence", "item/essence/coal_essence", "item/essence/emerald_essence",
     "item/essence/nether_quartz_essence", "item/essence/stone_essence", "item/essence/wood_essence"],
    ["item/seeds/iron_seeds", "item/seeds/gold_seeds", "item/seeds/diamond_seeds", "item/seeds/redstone_seeds",
     "item/seeds/coal_seeds", "item/seeds/emerald_seeds", "item/seeds/nether_quartz_seeds",
     "block/inferium_block", "block/infusion_pedestal_top"],
]


def write_sheets(b: Builder, out_dir: str):
    os.makedirs(out_dir, exist_ok=True)
    for name, rows in b.sheets.items():
        if name == "gui":
            gui_sheet(rows).save(os.path.join(out_dir, "gui.png"), optimize=True)
        elif name == "per-crop":
            half = (len(rows) + 1) // 2
            for k, part in enumerate((rows[:half], rows[half:])):
                review_sheet(part, px=64, cols=3).save(os.path.join(out_dir, f"per-crop-{k + 1}.png"), optimize=True)
        else:
            review_sheet(rows, px=128, cols=2).save(os.path.join(out_dir, f"{name}.png"), optimize=True)
    stack([hotbar([b.after.get(r) for r in bar]) for bar in HOTBARS]).save(
        os.path.join(out_dir, "hotbar-gui3.png"), optimize=True)


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--ma", help="MA jar or extracted assets/mysticalagriculture dir (GUI, 'before', --derive)")
    ap.add_argument("--jar", help="Minecraft 1.21.1 client jar (found automatically if omitted)")
    ap.add_argument("--sheet", help="write review sheets here")
    ap.add_argument("--check", action="store_true", help="write nothing; exit 1 if any output differs")
    ap.add_argument("--derive", action="store_true", help="re-sample per-crop kinds and ramps into the JSON (--ma)")
    args = ap.parse_args()
    jar = VanillaJar.find(args.jar)
    if args.derive:
        if not args.ma or args.ma.endswith(".jar"):
            sys.exit("--derive needs --ma pointing at an extracted assets/mysticalagriculture dir")
        write_crops(SPEC, derive(args.ma, jar))
    spec = json.load(open(SPEC))
    out = Out(args.check)
    b = Builder(spec, out, MaAssets(args.ma), jar)
    b.run()
    if args.sheet:
        write_sheets(b, args.sheet)
    if not args.ma:
        print("note: no --ma; GUI repaints skipped")
    if args.check and out.stale:
        print("stale:\n  " + "\n  ".join(out.stale))
        sys.exit(1)
    print("ok" if args.check else "built " + ", ".join(f"{k}: {v}" for k, v in b.count.items()))


if __name__ == "__main__":
    main()
