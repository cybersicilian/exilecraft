#!/usr/bin/env python3
"""Bakes the art for Exilecraft's own startup window (mods/exile-earlywindow, #2869).

Writes into mods/exile-earlywindow/src/main/resources/exile_earlywindow/:

  backdrop.png    the loading backdrop with the loading screen's vignette laid over it (960x540)
  logo_atlas.png  every frame of the title logo's tech-ladder animation, FRAME_W wide, COLS to a row
  logo.txt        the atlas layout, each era's bar colours, and each frame's time and era

The frames come from title-logo-anim.py itself, so the startup window and the title screen show the same animation.
A bar takes its colours from the era the logo is in: a mid and a light step of the era's material ramp for the fill,
and the glow of the front that sweeps the era in for the bar's leading edge.

Usage: python3 pack/tools/earlywindow-art.py   (needs Pillow; takes a minute, like title-logo-anim.py)
"""
import importlib.util
from pathlib import Path

from PIL import Image

TOOLS = Path(__file__).resolve().parent
ASSETS = TOOLS.parent / "config" / "fancymenu" / "assets"
OUT = TOOLS.parent.parent / "mods" / "exile-earlywindow" / "src" / "main" / "resources" / "exile_earlywindow"
FRAME_W = 512  # the window is 854 logical px wide; the logo is drawn 520 wide at framebuffer scale 1
COLS = 8  # 8 x 512 = 4096 px, a texture every GL 3.2 driver takes


def logo_anim():
    spec = importlib.util.spec_from_file_location("title_logo_anim", TOOLS / "title-logo-anim.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def backdrop():
    base = Image.open(ASSETS / "exilecraft_loading.png").convert("RGBA")
    vignette = Image.open(ASSETS / "exilecraft_vignette.png").convert("RGBA").resize(base.size, Image.LANCZOS)
    return Image.alpha_composite(base, vignette).convert("RGB")


def atlas(frames):
    first = frames[0][0]
    frame_h = round(first.height * FRAME_W / first.width)
    rows = -(-len(frames) // COLS)
    sheet = Image.new("RGBA", (FRAME_W * COLS, frame_h * rows), (0, 0, 0, 0))
    for n, (img, _, _) in enumerate(frames):
        cell = img.resize((FRAME_W, frame_h), Image.LANCZOS)
        sheet.paste(cell, ((n % COLS) * FRAME_W, (n // COLS) * frame_h))
    return sheet, frame_h


def rgb(c):
    return ",".join(str(v) for v in c[:3])


def layout(anim, frames, frame_h):
    lines = ["# Written by pack/tools/earlywindow-art.py; read by LogoAnimation.", f"frame {FRAME_W} {frame_h}",
             f"cols {COLS}"]
    for name, ramp, _, glow, _ in anim.ERAS:
        lines.append(f"era {name} {rgb(ramp[150])} {rgb(ramp[215])} {rgb(glow)}")
    lines += [f"f {ms} {era}" for _, ms, era in frames]
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    anim = logo_anim()
    frames = anim.frames()
    sheet, frame_h = atlas(frames)
    sheet.save(OUT / "logo_atlas.png", optimize=True)
    (OUT / "logo.txt").write_text(layout(anim, frames, frame_h))
    backdrop().save(OUT / "backdrop.png", optimize=True)
    size = sum(p.stat().st_size for p in OUT.iterdir()) // 1024
    print(f"wrote {OUT}: {len(frames)} frames at {FRAME_W}x{frame_h}, {size} KiB in all")
