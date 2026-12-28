"""Read representative inventory silhouettes from installed gear. No writes to the instance.

Usage: python3 gear_masks.py INSTANCE/mods
Print one tab-separated row per unique tool definition for CheckGear. Only occupancy
is read. This isn't a model baker: runtime material swaps and transforms remain in-game checks.
"""
import io
import json
import sys
from contextlib import ExitStack
from pathlib import Path
from zipfile import ZipFile

from PIL import Image


def path(ref, folder, ext):
    ns, name = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    return f"assets/{ns}/{folder}/{name}.{ext}"


def model(ref, assets, depth=0):
    file = path(ref, "models", "json")
    if depth > 8 or file not in assets:
        return {}
    data = json.loads(assets[file].read(file))
    if "gui" in data.get("perspectives", {}):
        data = data["perspectives"]["gui"]
    parent = model(data.get("parent", ""), assets, depth + 1)
    return {**parent, **data, "textures": {**parent.get("textures", {}), **data.get("textures", {})}}


def mask(data, assets):
    tex = data.get("textures", {})
    keys = [entry["name"] for entry in data.get("parts", []) if "name" in entry]
    if not keys:
        keys = [k for k in tex if k.startswith("layer") or k == "tool"]
    if not keys and data.get("elements"):
        # Orthographic occupancy of Blockbench boxes, prior to display rotations.
        out = bytearray(1024)
        for e in data["elements"]:
            if not {"north", "south"}.intersection(e.get("faces", {})):
                continue
            x0, y0, _ = e["from"]
            x1, y1, _ = e["to"]
            for y in range(32):
                if y0 <= 16 - (y + .5) / 2 <= y1:
                    for x in range(32):
                        if x0 <= (x + .5) / 2 <= x1:
                            out[y * 32 + x] = 1
        if any(out):
            return "".join("1" if v else "0" for v in out)
    images = []
    for key in keys:
        ref = tex.get(key, "")
        base = path(ref, "textures", "png")[:-4]
        for suffix in ("", "_tconstruct_iron", "_tconstruct_wood", "_tconstruct_leather",
                       "_tconstruct_string", "_tconstruct_flint", "_tconstruct_bone"):
            file = base + suffix + ".png"
            if file in assets:
                with Image.open(io.BytesIO(assets[file].read(file))) as im:
                    images.append(im.convert("RGBA").getchannel("A"))
                break
    if not images:
        return "-"
    n = min(32, max(im.width for im in images))
    out = bytearray(n * n)
    for im in images:
        w = im.width
        alpha = im.tobytes()
        for y in range(n):
            for x in range(n):
                pos = (y * w // n) * w + x * w // n
                if pos < len(alpha) and alpha[pos]:
                    out[y * n + x] = 1
    return "".join("1" if p else "0" for p in out)


def main(directory):
    items = set()
    sources = []
    for jar in sorted(directory.glob("*.jar")):
        with ZipFile(jar) as z:
            ids = [f for f in z.namelist() if f.startswith("data/")
                   and "/tinkering/tool_definitions/" in f and f.endswith(".json")]
            items.update(s.split("/")[1] + ":" + s.split("/tool_definitions/")[1][:-5] for s in ids)
            if ids or any(s.startswith(("assets/iceandfire/", "assets/hexalia/", "assets/immersive_armors/",
                                        "assets/monsterexpansion/", "assets/vampirism/", "assets/celestisynth/"))
                          for s in z.namelist()):
                sources.append(jar)
    if not items:
        raise ValueError(f'No tool definitions in {directory}')
    assets = {}
    with ExitStack() as stack:
        for jar in sources:
            z = stack.enter_context(ZipFile(jar))
            for p in z.namelist():
                if p.startswith("assets/") and ("/models/item/" in p or "/textures/item/" in p):
                    assets[p] = z
        for item in sorted(items):
            ns, name = item.split(":")
            data = model(ns + ":item/" + name, assets)
            if item == "tconstruct:slime_chestplate" and not data:
                # The port ships the definition and layers with no matching flat item model.
                base = "tconstruct:item/tool/armor/slime/chestplate/"
                data = {"parent": "layers", "textures": {"layer0": base + "slime",
                          "layer1": base + "ribcage_tconstruct_necrotic_bone"}}
            bits = mask(data, assets)
            parent = data.get("parent", "")
            if bits == "-" and parent != "builtin/entity" and not parent.startswith(
                    ("iceandfire:item/deathworm_gauntlet_", "iceandfire:item/tide_trident", "iceandfire:item/troll_weapon_")):
                raise ValueError(f"Missing inventory surface for {item} ({parent})")
            print(item, parent or "flat", bits, sep="\t")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
