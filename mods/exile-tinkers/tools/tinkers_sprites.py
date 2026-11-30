"""Tinkers' part sprites as 16-row pixel patterns, for the generators that lay a part out pixel for pixel.

A part's sprite is the texture its item model names (assets/tconstruct/models/item/<part>.json), so a cell worked
on a bench or an anvil is the same pixel on the item and on the tool it goes into (Ian, 2026-11-29).
"""
import glob
import io
import json
import os
import sys
import zipfile

from PIL import Image


def jar(path=None):
    """Neo Tinkers' jar: the path given, else the newest in the Gradle cache."""
    if path:
        return path
    found = [f for f in glob.glob(os.path.expanduser(
        "~/.gradle/caches/modules-2/files-2.1/curse.maven/neotinkers-1809650/*/*/neotinkers-*.jar")) if "sources" not in f]
    if not found:
        sys.exit("no Neo Tinkers' jar in the Gradle cache: pass its path")
    return sorted(found)[-1]


def rows(z: zipfile.ZipFile, part: str) -> list:
    """The part's sprite as 16 rows of '#' (opaque) and '.' (clear), top row first."""
    if ":" in part:  # one of our own parts: its model is in Exile Tinkers' resources, its sprite may be Tinkers'
        ns, name = part.split(":", 1)
        here = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")
        with open(os.path.join(here, "assets", ns, "models", "item", f"{name}.json")) as f:
            model = json.load(f)
    else:
        model = json.loads(z.read(f"assets/tconstruct/models/item/{part}.json"))
    texture = next(iter(model["textures"].values()))
    ns, path = texture.split(":", 1)
    ours = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", ns, "textures", path + ".png")
    # our own sprite (the gun parts' are drawn here, #728) wins over the jar's; a Tinkers path is read from the jar (#989)
    img = Image.open(ours if os.path.exists(ours) else io.BytesIO(z.read(f"assets/{ns}/textures/{path}.png"))).convert("RGBA")
    if img.size != (16, 16):
        sys.exit(f"{part}: expected a 16x16 sprite, got {img.size}")
    px = img.load()
    return ["".join("#" if px[x, y][3] > 0 else "." for x in range(16)) for y in range(16)]
