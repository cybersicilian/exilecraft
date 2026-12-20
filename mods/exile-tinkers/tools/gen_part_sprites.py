"""Recolour our own greyscale Tinkers part sprites for every material (#144, #492).

Run from the repo root: python3 mods/exile-tinkers/tools/gen_part_sprites.py [jar] [--check]

Tinkers ships each part of each tool pre-recoloured per material (`<base>_<ns>_<material>.png`); a sprite without
them falls back to the greyscale base tinted one colour. For the parts we draw ourselves (part_art.py; the gun
parts), this does what Tinkers' generator does: every material whose render info recolours grey to colour (Tinkers'
own, read from its jar, and ours in exile_tinkers/tinkering/materials) gets each base whose stat type it supports.
Materials drawn from a sprite (woods, some stones) keep the tinted fallback.
"""
from __future__ import annotations

import io
import json
import os
import sys
import zipfile

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_material_parts import RES, STOPS, recolour  # noqa: E402
from tinkers_sprites import jar as find_jar  # noqa: E402
import class_tool_art  # noqa: E402

TEX = os.path.join(RES, "exile_tinkers/textures/item")
# base sprite (under textures/item, without .png) -> the stat type of the part it draws
BASES: dict[str, str] = {}
for size in ("", "large/"):
    for part, stat in (("head", "head"), ("head_broken", "head"), ("guard", "binding"), ("grip", "handle"),
                       ("handle", "handle")):
        BASES[f"tool/spear/{size}{part}"] = stat
    for part, stat in (("head", "head"), ("head_broken", "head"), ("front", "head"), ("front_broken", "head"),
                       ("back", "head"), ("back_broken", "head"), ("handle", "handle")):
        BASES[f"tool/warhammer/{size}{part}"] = stat
for part, stat in class_tool_art.STATS.items():  # the class tools (#542)
    BASES[f"tool/{part}"] = stat
for part, stat in (("saw/blade", "head"), ("saw/handle", "handle"),  # craft tools (processing-ladders.md, #2333)
                   ("file/blade", "head"), ("file/ferrule", "binding"), ("file/handle", "handle"),
                   ("wire_cutters/jaws", "head"), ("wire_cutters/pivot", "binding"), ("wire_cutters/handles", "handle"),
                   ("screwdriver/shaft", "head"), ("screwdriver/ferrule", "binding"), ("screwdriver/handle", "handle"),
                   ("chisel/blade", "head"), ("chisel/ferrule", "binding"), ("chisel/handle", "handle"),  # #2689
                   ("soft_mallet/head", "head"), ("soft_mallet/handle", "handle")):
    BASES[f"tool/{part}"] = stat
for part, stat in (("barrel", "head"), ("lock", "binding"), ("stock", "handle")):
    BASES[f"gun/{part}"] = stat
# the gun forms' own sprites (#728), each named by its material model (models/item/gun_form/<part>/<form>.json, written
# by gen_gun_forms.py): run that first
_FORMS = os.path.join(RES, "exile_tinkers/models/item/gun_form")
for _part, _stat in (("barrel", "head"), ("lock", "binding"), ("stock", "handle")):
    _dir = os.path.join(_FORMS, _part)
    for _f in sorted(os.listdir(_dir)) if os.path.isdir(_dir) else []:
        _tex = json.load(open(os.path.join(_dir, _f)))["textures"]["texture"]
        BASES[_tex.split(":", 1)[1][len("item/"):]] = _stat
for tool in ("wand", "staff"):  # vessels (#736): a crystal of a crystal material, a shaft and binding of the usual
    for part, stat in (("crystal", "crystal"), ("shaft", "handle"), ("binding", "binding")):
        BASES[f"tool/{tool}/{part}"] = stat
for part, stat in (("focus_crystal", "crystal"), ("wand_shaft", "handle"), ("wand_binding", "binding")):
    BASES[f"tool/parts/{part}"] = stat
# the jewel setting and the gem staff (#684, #1515): the setting on head stats, the staff's shaft a wand shaft
BASES["tool/parts/jewel_setting"] = "head"
for part, stat in (("setting", "head"), ("shaft", "handle")):
    BASES[f"tool/gem_staff/{part}"] = stat
OWN_STATS = {"crystal"}  # our own stat types: drawn only for the materials that list them


def takes(stat: str, stats: set[str] | None) -> bool:
    """Whether a material supporting `stats` (None: all of Tinkers') gets a part of `stat`."""
    return stat in stats if stats is not None else stat not in OWN_STATS


# A material's recolouring: Tinkers' usual 7-stop RGB ramp (list, at STOPS), or any other stops as ARGB (dict).
Ramp = list[str] | dict[int, str]
# Tinkers draws a tool that has no materials (the Tinker Station's layout buttons) in this material: a dark
# silhouette. Every part needs it, or the button shows black squares (#2545).
UNKNOWN = "tconstruct_unknown"
# Tinkers keeps a string whole in that silhouette, its light greys dark grey rather than gone (read off its longbow).
UNKNOWN_STRING = {178: "FF000000", 216: "FF222222"}


def palette(info: dict) -> Ramp | None:
    t = info.get("generator", {}).get("transformer", {})
    cm = t.get("color_mapping", {})
    if t.get("type") != "tconstruct:recolor_sprite" or cm.get("type") != "tconstruct:grey_to_color":
        return None
    pal = {int(k): v for k, v in cm["palette"].items()}
    if all(s in pal for s in STOPS):
        return [pal[s][-6:] for s in STOPS]
    return {s: c.rjust(8, "F") for s, c in pal.items()}


def recolour_stops(img: Image.Image, stops: dict[int, str]) -> Image.Image:
    """Tinkers' grey-to-colour over arbitrary ARGB stops (clamped at the ends); the colour's alpha scales the pixel's."""
    a = np.asarray(img.convert("RGBA")).astype(float)
    grey = a[..., :3].mean(-1)
    keys = sorted(stops)
    argb = np.array([[int(stops[k][i:i + 2], 16) for i in (0, 2, 4, 6)] for k in keys], float)
    out = np.empty_like(a)
    for ch in range(3):
        out[..., ch] = np.interp(grey, keys, argb[:, ch + 1])
    out[..., 3] = a[..., 3] * np.interp(grey, keys, argb[:, 0]) / 255
    return Image.fromarray(np.round(out).astype(np.uint8), "RGBA")


def materials(jar_path: str) -> list[tuple[str, Ramp, set[str] | None]]:
    """(suffix, recolouring, supported stat types or None for all) for every grey-to-colour material."""
    found = []
    with zipfile.ZipFile(jar_path) as z:
        for n in sorted(z.namelist()):
            if n.startswith("assets/tconstruct/tinkering/materials/") and n.endswith(".json"):
                info = json.loads(z.read(n))
                ours = os.path.join(RES, n[len("assets/"):])  # a Tinkers material the pack recolours (pig iron)
                if os.path.exists(ours):
                    info = json.load(open(ours))
                ramp = palette(info)
                if ramp:
                    suffix = "tconstruct_" + os.path.basename(n)[:-5]
                    stats = {s.split(":")[1] for s in info["generator"].get("supported_stats", [])} or None
                    found.append((suffix, ramp, set(BASES.values()) if suffix == UNKNOWN else stats))
    own = os.path.join(RES, "exile_tinkers/tinkering/materials")
    for f in sorted(os.listdir(own)):
        info = json.load(open(os.path.join(own, f)))
        ramp = palette(info)
        if ramp:  # ours draw every part, but a material only of our own stat types (a crystal) only those
            listed = {s.split(":")[1] for s in info["generator"].get("supported_stats", [])}
            found.append(("exile_tinkers_" + f[:-5], ramp, listed if listed and listed <= OWN_STATS else None))
    return found


def outputs(jar_path: str) -> dict[str, bytes]:
    out = {}
    mats = materials(jar_path)
    for base, stat in BASES.items():
        path = os.path.join(TEX, base + ".png")
        if not os.path.exists(path):
            continue
        img = Image.open(path)
        for suffix, ramp, stats in mats:
            if takes(stat, stats):
                if suffix == UNKNOWN and stat == "bowstring":
                    ramp = UNKNOWN_STRING
                buf = io.BytesIO()
                (recolour(img, ramp) if isinstance(ramp, list) else recolour_stops(img, ramp)).save(buf, "PNG")
                out[f"{base}_{suffix}.png"] = buf.getvalue()
    return out


def main(argv: list[str]) -> int:
    args = [a for a in argv if not a.startswith("--")]
    stale = []
    for rel, data in outputs(find_jar(args[0] if args else None)).items():
        path = os.path.join(TEX, rel)
        if "--check" in argv:
            if not os.path.exists(path) or open(path, "rb").read() != data:
                stale.append(rel)
            continue
        with open(path, "wb") as f:
            f.write(data)
    if stale:
        print(f"{len(stale)} stale, e.g. {stale[0]}")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
