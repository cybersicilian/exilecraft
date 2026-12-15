"""Part textures for our own Tinkers metals (#144, #766, #991, #1073): Bellbronze, Scorchsteel, Botania's three, the
Undergarden's three, adamant, starsteel, verdigris alloy and Enderite on the pack's ramps.

Run from the repo root: python3 mods/exile-tinkers/tools/gen_material_parts.py [jar] [--check]

Tinkers ships every part of every metal as a pre-recoloured sprite (`<base>_<ns>_<material>.png`); a material
without them falls back to the grey `metal` sprite tinted one colour, so Bellbronze and Scorchsteel looked like any
tinted metal in the Tinker Station. This recolours each greyscale base that Tinkers recolours for copper (the same
set of parts, armour included) through a grey-to-colour palette, as Tinkers' own generator does, and writes the
palette into the material's render info so Tinkers' `generate_part_textures` command gives the same result.

Palettes come from tools/textures/palette.json: Bellbronze is its `bellbronze` ramp (the Tolling Ring's golden bell
metal); Scorchsteel is `blackened_iron` with its brightest highlights in `ember`, metal that never quite cools.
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
from tinkers_sprites import jar as find_jar  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../.."))
RES = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/assets")
with open(os.path.join(ROOT, "tools/textures/palette.json")) as f:
    R: dict[str, list[str]] = json.load(f)["ramps"]

STOPS = (0, 63, 102, 140, 178, 216, 255)
PALETTES = {
    "bellbronze": R["bellbronze"],
    "scorchsteel": [R["blackened_iron"][i] for i in (0, 1, 2, 3, 4, 5)] + [R["ember"][1]],
    # Botania's metals (#766) on their own colours: manasteel's blue, terrasteel's green, elementium's pink
    "manasteel": R["manasteel"],
    "terrasteel": R["terrasteel"],
    "elementium": R["elementium"],
    # the Undergarden's three (#991): froststeel and forgotten metal take maille, utherium is a crystal with no armour
    "froststeel": R["froststeel"],
    "utherium": R["utherium"],
    "forgotten": R["forgotten_metal"],
    # Oritech's adamant (#934): Hardbite, a mining head only, so no armour sprites
    "adamant": R["adamant"],
    # Starsteel (#934), Act 7: steel cast over a Nether Star, Resonant on heads, grips and bow limbs; no armour
    # sprites (the trait is a melee verb). Steel's cool greys running up to a star-white highlight.
    "starsteel": R["starsteel"],
    # Verdigris alloy (#934), Act 3: copper with verdigris, Sunfed on heads and armour plating; the Verdigris Wilds'
    # patina green run down to a deep copper-green shadow
    "verdigris_alloy": R["verdigris_alloy"],
    # Enderite (#1073), Act 8: Displace on heads, grips and bow limbs, so no armour sprites
    "enderite": R["enderite"],
    # Cinderite (#1337), Act 5: Slagcutter, a cutting head for Foundry stone, so no armour sprites
    "cinderite": R["cinderite"],
    # Moonhorn (#2290), Act 9, the Selenarch's horn: Unmoored on heads, bow limbs and armour plating; the anorthosite
    # plate's pale cream with the impact glass's black-teal at the edges
    "moonhorn": R["moonhorn"],
    # Chiavellite (#3002), Act 9, the Iron Harrier's key metal: Passkey on heads, so no armour sprites; a pale
    # key-brass, greenish in the shadows
    "chiavellite": R["chiavellite"],
    # Drawsteel (#3078), Act 7, the Hundredcar's drawbar steel: Disjoint on heads, so no armour sprites; a dark
    # drawn steel, blue in the shadows
    "drawsteel": R["drawsteel"],
    # The six mod metals (#3511): nickel (Disarming), energite (Dynamo), sky steel (Holdover), prometheum (Entangled)
    # and iridium (Containment) are tool metals with no armour sprites; titanium (Ablative) is plating and maille.
    # Nickel, energite and prometheum are on the ramps the pack's ingots already use.
    "nickel": R["nickel"],
    "energite": R["energite"],
    "sky_steel": R["sky_steel"],
    "prometheum": R["prometheum"],
    "titanium": R["titanium"],
    "iridium": R["iridium"],
}
# Tinkers' own materials the pack recolours in place (#934): pig iron is the pack's cast iron (gear ledger: pig iron
# merged into #c:ingots/cast_iron), so its parts are cast iron's graphite grey, not Tinkers' pink. These overwrite
# Tinkers' pre-recoloured sprites under assets/tconstruct, and its render info, so its generator agrees.
RECOLOURED = {"pig_iron": R["cast_iron"]}
# materials without armour stats skip Tinkers' armour bases, and their render info names the stats they support
TOOL_ONLY = {"utherium": ["head", "handle", "binding", "limb"], "adamant": ["head", "handle", "binding"],
             "enderite": ["head", "handle", "binding", "limb", "grip"], "cinderite": ["head", "handle", "binding"],
             "starsteel": ["head", "handle", "binding", "limb", "grip"],
             "chiavellite": ["head", "handle", "binding"],
             "drawsteel": ["head", "handle", "binding"]}
TOOL_ONLY.update({m: ["head", "handle", "binding"] for m in ("nickel", "energite", "sky_steel", "prometheum", "iridium")})
ARMOUR = ("/tool/armor/", "/plate/", "/travelers/")
TEMPLATE = "_tconstruct_copper.png"   # the parts Tinkers recolours for a metal


def recolour(img: Image.Image, ramp: list[str]) -> Image.Image:
    a = np.asarray(img.convert("RGBA")).astype(float)
    grey = a[..., :3].mean(-1)
    cols = np.array([[int(h[i:i + 2], 16) for i in (0, 2, 4)] for h in ramp], float)
    out = np.empty_like(a)
    for ch in range(3):
        out[..., ch] = np.interp(grey, STOPS, cols[:, ch])
    out[..., 3] = a[..., 3]
    return Image.fromarray(np.round(out).astype(np.uint8), "RGBA")


def render_info(material: str, ramp: list[str]) -> dict:
    path = os.path.join(RES, f"exile_tinkers/tinkering/materials/{material}.json")
    info = json.load(open(path))
    info["generator"] = {"transformer": {"type": "tconstruct:recolor_sprite", "color_mapping": {
        "type": "tconstruct:grey_to_color",
        "palette": {f"{s:03d}": "FF" + h.upper() for s, h in zip(STOPS, ramp)}}}}
    if material in TOOL_ONLY:
        info["generator"]["supported_stats"] = [f"tconstruct:{s}" for s in TOOL_ONLY[material]]
    return info


def outputs(jar_path: str) -> dict[str, bytes]:
    out: dict[str, bytes] = {}
    with zipfile.ZipFile(jar_path) as z:
        names = set(z.namelist())
        for n in sorted(names):
            if not n.endswith(TEMPLATE):
                continue
            base = n[: -len(TEMPLATE)]
            img = Image.open(io.BytesIO(z.read(base + ".png")))
            meta = base + ".png.mcmeta"
            for material, ramp in RECOLOURED.items():
                rel = os.path.relpath(f"{base}_tconstruct_{material}.png", "assets")
                if f"{base}_tconstruct_{material}.png" in names:
                    buf = io.BytesIO()
                    recolour(img, ramp).save(buf, "PNG")
                    out[rel] = buf.getvalue()
            for material, ramp in PALETTES.items():
                if material in TOOL_ONLY and any(a in base for a in ARMOUR):
                    continue
                rel = os.path.relpath(f"{base}_exile_tinkers_{material}.png", "assets")
                buf = io.BytesIO()
                recolour(img, ramp).save(buf, "PNG")
                out[rel] = buf.getvalue()
                if meta in names:
                    out[rel + ".mcmeta"] = z.read(meta)
        for material, ramp in RECOLOURED.items():
            info = json.loads(z.read(f"assets/tconstruct/tinkering/materials/{material}.json"))
            info["color"] = "FF" + ramp[5].upper()
            info["generator"]["transformer"]["color_mapping"]["palette"] = {
                f"{s:03d}": "FF" + h.upper() for s, h in zip(STOPS, ramp)}
            out[f"tconstruct/tinkering/materials/{material}.json"] = (json.dumps(info, indent=2) + "\n").encode()
    for material, ramp in PALETTES.items():
        out[f"exile_tinkers/tinkering/materials/{material}.json"] = (
            json.dumps(render_info(material, ramp), indent=2) + "\n").encode()
    return out


def main(argv: list[str]) -> int:
    check = "--check" in argv
    args = [a for a in argv if not a.startswith("--")]
    stale = []
    for rel, data in outputs(find_jar(args[0] if args else None)).items():
        path = os.path.join(RES, rel)
        if check:
            if not os.path.exists(path) or open(path, "rb").read() != data:
                stale.append(rel)
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(data)
    if stale:
        print(f"{len(stale)} stale, e.g. {stale[0]}")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
