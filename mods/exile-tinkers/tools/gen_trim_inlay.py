"""Trim inlay looks: how well a trim was struck in shows on the armor (Ian, 2026-11-29).

A trim is inlaid by hand on the assembly bench (assembly/TrimPlans). A Superior or better fit leaves the trim as Tinkers
draws it; a looser fit adds the look-only modifier exile_tinkers:inlay_loose (gaps and lifted burrs along the trim
line), a Rough fit exile_tinkers:inlay_askew (a stretch of the line doubled a pixel off as well). This script writes
what draws them, in the trim's own metal:

  worn   one trim pattern of ours per look and vanilla pattern (data/exile_tinkers/trim_pattern/inlay_<look>/), whose
         64x32 textures use the vanilla trim palette's key greys, so the armor_trims atlas recolours them per material
         like any trim (assets/minecraft/atlases/armor_trims.json); Tinkers' armor models get a second "tconstruct:trim"
         layer per look (assets/tconstruct/tinkering/armor_models/, copies of Tinkers' with our layers appended).
  item   a 16x16 grey overlay per armor slot and look, tinted by the material's colour by Tinkers' custom_trim model
         (assets/tconstruct/tinkering/modifiers/sprites/, merged with Tinkers' own maps).
  tag    #exile_tinkers:inlay_trim_materials: the trim materials the worn textures have palettes for. TrimPlans writes
         the worn pattern only for those, so a material without one never draws a missing texture.

The pixels are our own (gaps, burrs, an offset ghost of the line); vanilla's and Tinkers' trim textures are read only
for their shapes. Deterministic: the same jars give the same files.

Run from the repo root:
  python3 mods/exile-tinkers/tools/gen_trim_inlay.py mods/exile-tinkers/src/main/resources [mods dir with the pack's jars]
The mods dir (default pack-run/server/mods) adds the trim materials other pack mods register (Aether, Twilight...).
"""
import glob
import io
import json
import os
import sys
import zipfile

from PIL import Image

OUT = sys.argv[1]
MODS = sys.argv[2] if len(sys.argv) > 2 else "pack-run/server/mods"
CLIENT = os.path.expanduser("~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar")
TINKERS = sorted(f for f in glob.glob(os.path.expanduser(
    "~/.gradle/caches/modules-2/files-2.1/curse.maven/neotinkers-1809650/*/*/neotinkers-*.jar")) if "sources" not in f)
if not os.path.exists(CLIENT) or not TINKERS:
    sys.exit("need the 1.21.1 client jar (neoformruntime) and Neo Tinkers' in the Gradle cache")
TINKERS = TINKERS[-1]

LOOKS = ("loose", "askew")
PATTERNS = ("coast", "dune", "eye", "host", "raiser", "rib", "sentry", "shaper", "silence", "snout", "spire", "tide",
            "vex", "ward", "wayfinder", "wild", "flow", "bolt")
SLOTS = ("helmet", "chestplate", "leggings", "boots")
# Tinkers' armor models that draw a trim layer; our inlay layers go after it.
ARMOR_MODELS = ("plate", "travelers", "slime", "slime_wings")
# Item trims Tinkers draws with its own root instead of the slot's vanilla one: sprite map -> (mask texture, name).
CUSTOM_ITEM = {"travelers/goggles": ("tconstruct:item/tool/armor/travelers/goggles/trim", "goggles"),
               "slime/wings": ("tconstruct:item/tool/armor/slime/wings/trim", "wings")}
# Vanilla's trim palette keys, light to dark; the atlas swaps exactly these for a material's colours.
KEY = [(224, 224, 224), (192, 192, 192), (160, 160, 160), (128, 128, 128), (96, 96, 96), (64, 64, 64), (32, 32, 32),
       (0, 0, 0)]


def h(x, y, salt):
    """A stable per-pixel hash in [0, 1)."""
    v = (x * 73856093) ^ (y * 19349663) ^ (salt * 83492791)
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v & 0xFFFF) / 65536.0


def tex(z, ref):
    ns, path = ref.split(":", 1)
    return Image.open(io.BytesIO(z.read(f"assets/{ns}/textures/{path}.png"))).convert("RGBA")


def mask(img):
    w, hgt = img.size
    return {(x, y) for x in range(w) for y in range(hgt) if img.getpixel((x, y))[3] > 0}, (w, hgt)


def inlay(shape, size, look, salt, burr, ghost, gap):
    """Our overlay for a trim line: gaps on its edge, burrs lifted beside it and, askew, the line doubled a pixel off."""
    m, (w, hgt) = shape, size
    out = Image.new("RGBA", size, (0, 0, 0, 0))
    near = lambda x, y: [(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
                         if 0 <= x + dx < w and 0 <= y + dy < hgt]
    edge = sorted(p for p in m if any(q not in m for q in near(*p)))
    rim = sorted({q for p in m for q in near(*p) if q not in m})
    gaps, burrs = (0.11, 0.07) if look == "loose" else (0.18, 0.12)
    if look == "askew":
        # Blocky stretches of the line set one pixel off: a ghost beside the line and a gap where it pulled away.
        for x, y in sorted(m):
            if (x // 4 + y // 3 + salt) % 3 == 0 and (x + 1, y) not in m and x + 1 < w:
                out.putpixel((x + 1, y), ghost)
                if (x - 1, y) not in m:
                    out.putpixel((x, y), gap)
    for x, y in edge:
        if h(x, y, salt) < gaps:
            out.putpixel((x, y), gap)
    for x, y in rim:
        if h(x, y, salt + 7) < burrs and out.getpixel((x, y))[3] == 0:
            out.putpixel((x, y), burr)
    return out


def save(img, rel):
    path = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def wjson(rel, obj):
    path = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def trim_materials(z):
    """(asset_name, palette, ingredient) for each trim material a jar registers, with the palette its atlas names."""
    names = z.namelist()
    palettes = {}
    for n in names:
        if n.startswith("assets/") and n.endswith("atlases/armor_trims.json"):
            for src in json.loads(z.read(n)).get("sources", []):
                palettes.update(src.get("permutations", {}))
    out = []
    for n in names:
        if n.startswith("data/") and "/trim_material/" in n and n.endswith(".json"):
            d = json.loads(z.read(n))
            ing = d.get("ingredient")
            if isinstance(ing, dict):
                ing = ing.get("id") or ing.get("item")
            name = d.get("asset_name")
            if name in palettes and isinstance(ing, str):
                out.append((name, palettes[name], ing))
    return out


client, tinkers = zipfile.ZipFile(CLIENT), zipfile.ZipFile(TINKERS)
permutations, items = {}, {}
sources = [client, tinkers] + [zipfile.ZipFile(j) for j in sorted(glob.glob(os.path.join(MODS, "*.jar")))
                                if os.path.basename(j) != os.path.basename(TINKERS)]
for z in sources:
    try:
        found = trim_materials(z)
    except (zipfile.BadZipFile, json.JSONDecodeError):
        continue
    for name, palette, ing in found:
        permutations[name] = palette
        items[ing] = name
for darker in ("iron", "gold", "diamond", "netherite"):   # vanilla's own-material variants
    permutations[f"{darker}_darker"] = f"minecraft:trims/color_palettes/{darker}_darker"

textures = []
for look in LOOKS:
    burr, ghost, gap = KEY[0] + (255,), KEY[2] + (255,), KEY[7] + (255,)
    for i, pattern in enumerate(PATTERNS):
        for suffix in ("", "_leggings"):
            shape, size = mask(tex(client, f"minecraft:trims/models/armor/{pattern}{suffix}"))
            save(inlay(shape, size, look, i * 2 + len(suffix), burr, ghost, gap),
                 f"assets/exile_tinkers/textures/trims/models/armor/inlay_{look}/{pattern}{suffix}.png")
            textures.append(f"exile_tinkers:trims/models/armor/inlay_{look}/{pattern}{suffix}")
        wjson(f"data/exile_tinkers/trim_pattern/inlay_{look}/{pattern}.json", {
            "asset_id": f"exile_tinkers:inlay_{look}/{pattern}",
            "description": {"translate": f"trim_pattern.exile_tinkers.inlay_{look}"},
            "template_item": "minecraft:structure_void",
            "decal": False})
    # Items: grey, tinted by the material's colour; white burrs, a light ghost, dark gaps.
    grey = ((255, 255, 255, 255), (200, 200, 200, 255), (24, 24, 24, 220))
    for j, slot in enumerate(SLOTS):
        shape, size = mask(tex(client, f"minecraft:trims/items/{slot}_trim"))
        save(inlay(shape, size, look, 40 + j, *grey), f"assets/exile_tinkers/textures/item/inlay/{slot}_{look}.png")
    for j, (ref, name) in enumerate(CUSTOM_ITEM.values()):
        shape, size = mask(tex(tinkers, ref))
        save(inlay(shape, size, look, 50 + j, *grey), f"assets/exile_tinkers/textures/item/inlay/{name}_{look}.png")

wjson("assets/minecraft/atlases/armor_trims.json", {"sources": [{
    "type": "minecraft:paletted_permutations",
    "palette_key": "minecraft:trims/color_palettes/trim_palette",
    "permutations": dict(sorted(permutations.items())),
    "textures": textures}]})


def constants(root_of):
    return {"constant": {f"_trim_inlay_{look}": {
        "type": "tconstruct:crafted",
        "model": {"type": "tconstruct:custom_trim", "root": root_of(look)},
        "modifier": f"exile_tinkers:inlay_{look}"} for look in LOOKS}}


for slot in SLOTS:
    wjson(f"assets/tconstruct/tinkering/modifiers/sprites/armor/{slot}.json",
          constants(lambda look, s=slot: f"exile_tinkers:item/inlay/{s}_{look}"))
for sprite_map, (_, name) in CUSTOM_ITEM.items():
    wjson(f"assets/tconstruct/tinkering/modifiers/sprites/{sprite_map}.json",
          constants(lambda look, n=name: f"exile_tinkers:item/inlay/{n}_{look}"))
for model in ARMOR_MODELS:
    d = json.loads(tinkers.read(f"assets/tconstruct/tinkering/armor_models/{model}.json"))
    d["layers"] = [l for l in d["layers"] if not (isinstance(l, dict) and str(l.get("modifier", "")).startswith(
        "exile_tinkers:inlay_"))] + [{"type": "tconstruct:trim", "modifier": f"exile_tinkers:inlay_{look}"}
                                     for look in LOOKS]
    wjson(f"assets/tconstruct/tinkering/armor_models/{model}.json", d)

wjson("data/exile_tinkers/tags/item/inlay_trim_materials.json", {"values": [
    ing if ing.startswith(("minecraft:", "tconstruct:")) else {"id": ing, "required": False}
    for ing in sorted(items)]})
print(f"{len(textures)} worn textures, {len(permutations)} palettes, {len(items)} materials")
