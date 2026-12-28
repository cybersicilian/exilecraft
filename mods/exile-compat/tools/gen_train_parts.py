#!/usr/bin/env python3
"""Vehicle parts in every pack wood and metal (#958): one table, and every file the parts need.

    python3.13 mods/exile-compat/tools/gen_train_parts.py [--mods PACK_RUN/server/mods] [--check]

Logical completion (docs/progression/README.md, rules 5 and 6): Steam 'n' Rails makes train tracks only in vanilla's
woods (and Quark's), and Bells & Whistles makes its pilots, bogie steps and grab bars only in andesite, brass and copper.
Exile Compat registers the rest (`trains/TrainParts.java`) from the table this writes:

- tracks: one per wood family variant (the family manifest, families/pack.json) that has planks and a slab and no
  Steam 'n' Rails track; the slab is the sleeper, as for Steam 'n' Rails' own woods (`exile_compat:track_<wood>`).
- metal parts: pilot, bogie steps and grab bars for every metal family variant Bells & Whistles lacks
  (`exile_compat:<metal>_pilot`, `_bogie_steps`, `_grab_rails`). Door steps are cut (Train Parts' steps do that job).

Track icons use cut sleepers and raised rails. Block textures are recolours of the mods' own: Steam 'n' Rails' oak track (its wood texels moved onto a 7-shade ramp taken from
the wood's planks, the rails left as they are) and Bells & Whistles' copper parts (onto the metal's ramp in
tools/textures/palette.json). Also written: blockstates, block and item models, loot tables, tags, recipes (behind
mod_loaded conditions, since the woods come from other mods), names, and the family manifest members `train_track`
(wood) and `train_pilot`, `bogie_steps` and `grab_rails` (metal), so tools/pack-audit/check.py and FamilyGameTest find
any gap. Needs Pillow and numpy, and the pack's jars (pack/tools/boot-test.sh installs them into pack-run).
"""
from __future__ import annotations

import argparse
import glob
import io
import json
import os
import re
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
sys.path.insert(0, os.path.join(ROOT, "tools/extinguish"))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
sys.path.insert(0, os.path.join(ROOT, "mods/exile-core/tools"))
from assets import Assets, state_models  # noqa: E402
from repo_paths import PACK_RUN  # noqa: E402
from gen_crates import ramp_of  # noqa: E402

NS = "exile_compat"
RES = os.path.join(ROOT, "mods/exile-compat/src/main/resources")
A, D = os.path.join(RES, "assets", NS), os.path.join(RES, "data")
TABLE = os.path.join(RES, NS, "train_parts.json")
MANIFEST = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/families/pack.json")
PALETTE = os.path.join(ROOT, "tools/textures/palette.json")
WILD = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/assets/exile_wilderness")

# Woods Steam 'n' Rails already lays track in (railways:track_<wood>; Quark's as track_quark_<wood>).
RAILWAYS_WOODS = {w: f"railways:track_{w}" for w in (
    "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped")}
RAILWAYS_WOODS.update({w: f"railways:track_quark_{w}" for w in ("ancient", "azalea", "blossom")})
TRACK_SHAPES = ("ascending", "cross_d1_xo", "cross_d1_zo", "cross_d2_xo", "cross_d2_zo", "cross_diag", "cross_ortho",
                "diag", "diag_2", "segment_left", "segment_right", "teleport", "tie", "x_ortho", "z_ortho")
TRACK_SHEETS = ("standard_track", "standard_track_mip", "standard_track_crossing", "portal_track", "portal_track_mip")
# The compat track Steam 'n' Rails ships whose files ours copy (its blockstate and models name only paths).
TEMPLATE_NS, TEMPLATE_WOOD = "biomesoplenty", "redwood"

# Bells & Whistles' metal parts: our member name, its block suffix, B&W's copper model, its family member.
PARTS = {
    "pilot": ("pilot", "bellsandwhistles:block/pilots/copper_pilot", "train_pilot"),
    "bogie_steps": ("bogie_steps", "bellsandwhistles:block/copper_bogie_steps", "bogie_steps"),
    "grab_rails": ("grab_rails", "bellsandwhistles:block/copper_grab_rails", "grab_rails"),
}
BW_METALS = ("copper", "brass")  # Bells & Whistles' own (andesite is no metal family variant)
CLIMBABLE = ("bogie_steps", "grab_rails")


class Out:
    """Writes files, or with --check only counts the ones that would change."""

    def __init__(self, check: bool) -> None:
        self.check, self.stale, self.written = check, [], 0

    def bytes(self, path: str, data: bytes) -> None:
        if os.path.exists(path) and open(path, "rb").read() == data:
            return
        if self.check:
            self.stale.append(os.path.relpath(path, ROOT))
            return
        os.makedirs(os.path.dirname(path), exist_ok=True)
        open(path, "wb").write(data)
        self.written += 1

    def json(self, path: str, obj, indent: int = 2) -> None:
        self.bytes(path, (json.dumps(obj, indent=indent, ensure_ascii=False) + "\n").encode("utf-8"))

    def png(self, path: str, img: Image.Image) -> None:
        buf = io.BytesIO()
        img.save(buf, "PNG", optimize=True)
        self.bytes(path, buf.getvalue())


# --- the table ---------------------------------------------------------------------------------------------------

def item_of(member) -> str | None:
    return member.get("item") if isinstance(member, dict) else None


def planks_texture_ref(assets: Assets, planks: str) -> str | None:
    """The planks' own texture id, through its blockstate and model (as gen_crates.planks_texture finds the image)."""
    ns, path = planks.split(":")
    if ns == "exile_wilderness":
        return f"{ns}:block/{path}"
    for model in state_models(assets.blockstate(planks) or {}):
        tex = assets.resolved_textures(model)
        for key in ("all", "side", "particle", *tex):
            ref = tex.get(key)
            if ref and not ref.startswith("#"):
                return ref if ":" in ref else f"minecraft:{ref}"
    return None


def texture(assets: Assets, ref: str) -> Image.Image | None:
    ns, path = ref.split(":")
    if ns == "exile_wilderness":
        p = os.path.join(WILD, "textures", path + ".png")
        return Image.open(p) if os.path.exists(p) else None
    return assets.texture(ref)


def wood_name(assets: Assets, planks: str) -> str:
    ns, path = planks.split(":")
    if ns == "exile_wilderness":
        lang = json.load(open(os.path.join(WILD, "lang/en_us.json")))
    else:
        lang = assets.json(f"assets/{ns}/lang/en_us.json") or {}
    name = re.sub(r"\s+Planks$", "", lang.get(f"block.{ns}.{path}", "")).strip()
    return name or path.removesuffix("_planks").replace("_", " ").title()


def build_table(assets: Assets, manifest: dict) -> dict:
    tracks = []
    for wood, v in manifest["families"]["wood"]["variants"].items():
        m = v.get("members", {})
        planks, slab = item_of(m.get("planks")), item_of(m.get("slab"))
        if wood in RAILWAYS_WOODS or not planks or not slab:
            continue
        ref = planks_texture_ref(assets, planks)
        if ref is None or texture(assets, ref) is None:
            print(f"skipped {wood}: no planks texture for {planks} in the jars", file=sys.stderr)
            continue
        tracks.append({"wood": wood, "mod": planks.split(":")[0], "name": wood_name(assets, planks),
                       "planks": planks, "slab": slab, "particle": ref})
    names = [t["name"] for t in tracks]
    for t in tracks:  # two mods' woods of one name (Goety's and Spawn's rotten) are told apart by mod
        if names.count(t["name"]) > 1:
            t["name"] = f"{t['name']} ({t['mod'].replace('_', ' ').title()})"
    ramps = json.load(open(PALETTE))["ramps"]
    metals = [{"metal": k, "name": k.replace("_", " ").title(), "ramp": k}
              for k in manifest["families"]["metal"]["variants"] if k not in BW_METALS and k in ramps]
    return {"_doc": "Written by mods/exile-compat/tools/gen_train_parts.py (#958); read by trains/TrainParts.java.",
            "tracks": tracks, "metals": metals, "parts": list(PARTS)}


# --- textures ----------------------------------------------------------------------------------------------------

def hexes(ramp: list[str]) -> np.ndarray:
    return np.array([[int(h[i:i + 2], 16) for i in (0, 2, 4)] for h in ramp], dtype=float)


def onto_ramp(img: Image.Image, ramp: np.ndarray, mask_fn) -> Image.Image:
    """Moves the texels mask_fn picks onto the ramp by their luminance (darkest to darkest, lightest to lightest),
    between shades where the source has more of them; the rest and every alpha stay as they are."""
    a = np.array(img.convert("RGBA")).astype(float)
    rgb = a[..., :3]
    pick = (a[..., 3] > 0) & mask_fn(rgb)
    if not pick.any():
        return img.convert("RGBA")
    lum = rgb @ np.array([0.299, 0.587, 0.114])
    lo, hi = lum[pick].min(), lum[pick].max()
    t = (lum - lo) / max(hi - lo, 1e-6) * (len(ramp) - 1)
    i = np.clip(np.floor(t).astype(int), 0, len(ramp) - 2)
    f = np.clip(t - i, 0, 1)[..., None]
    mixed = ramp[i] * (1 - f) + ramp[i + 1] * f
    rgb[pick] = mixed[pick]
    a[..., :3] = rgb
    return Image.fromarray(np.round(a).astype(np.uint8), "RGBA")


def wood_texels(rgb: np.ndarray) -> np.ndarray:
    """Steam 'n' Rails' wood is brown (saturation over ~0.25); its rails and bolts are grey."""
    mx, mn = rgb.max(axis=-1), rgb.min(axis=-1)
    return (mx - mn) / np.maximum(mx, 1) > 0.25


def every_texel(rgb: np.ndarray) -> np.ndarray:
    return np.ones(rgb.shape[:2], dtype=bool)


# --- files ---------------------------------------------------------------------------------------------------------

def replaced(obj, swaps: dict[str, str]):
    text = json.dumps(obj)
    for old, new in swaps.items():
        text = text.replace(old, new)
    return json.loads(text)


def loot(block: str) -> dict:
    return {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
            "entries": [{"type": "minecraft:item", "name": block}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": block.replace(":", ":blocks/")}


def loaded(*mods: str) -> list[dict]:
    return [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]


def tag_filled(*tags: str) -> list[dict]:
    return [{"type": "neoforge:not", "value": {"type": "neoforge:tag_empty", "tag": t}} for t in tags]


def track_icon(wood: str, ramp: np.ndarray) -> Image.Image:
    """Three hewn sleepers with raised steel rails. Cut ends and grain follow the wood ID."""
    from zlib import crc32

    cut = crc32(wood.encode())
    im = Image.new("RGBA", (16, 16))
    ramp = np.maximum(ramp, [32, 28, 38] + np.arange(len(ramp))[:, None] * 9)
    shades = [tuple(int(c) for c in row) + (255,) for row in ramp]
    steel = [(35, 32, 42, 255), (73, 75, 90, 255), (140, 150, 163, 255), (228, 229, 216, 255)]
    for y in range(16):
        for x in range(16):
            u, v = x+y-15, x-y
            for n, center in enumerate((-8, 0, 8)):
                dist = u-center
                length = 14 - abs(center)//2 - ((cut >> (n*2 + int(v > 0))) & 1)*2
                if abs(v) > length or abs(dist) > 3:
                    continue
                line = (cut >> (6+3*n)) % 5
                value = 0 if abs(v) >= length-1 or abs(dist) == 3 else (
                    5 if dist <= -1 else 2 if dist >= 1 else 3 if (v+line)%5 < 2 else 4)
                im.putpixel((x, y), shades[value])
            rail = abs(v)-5
            if abs(u) <= 11 and abs(rail) <= 2:
                value = 0 if abs(rail) == 2 or abs(u) == 11 else (
                    3 if rail == 0 else 2 if rail == -1 else 1)
                im.putpixel((x, y), steel[value])
            elif abs(v) == 8 and u in (-8, 0, 8):
                im.putpixel((x, y), steel[3])
    return im


def write_tracks(out: Out, assets: Assets, table: dict, lang: dict, tags: dict) -> None:
    tmpl = f"railways:block/track/compat/{TEMPLATE_NS}/{TEMPLATE_WOOD}/"
    state = assets.json(f"assets/railways/blockstates/track_{TEMPLATE_NS}_{TEMPLATE_WOOD}.json")
    oak = {s: assets.texture(f"railways:block/track/oak/{s}_oak") for s in TRACK_SHEETS}
    for t in table["tracks"]:
        w, block = t["wood"], f"{NS}:track_{t['wood']}"
        ramp = hexes(ramp_of(texture(assets, t["particle"])))
        tex = f"{NS}:block/track/{w}/"
        swaps = {f"{TEMPLATE_NS}:block/track/{TEMPLATE_WOOD}/": tex, f"_{TEMPLATE_WOOD}\"": f"_{w}\""}
        out.json(f"{A}/blockstates/track_{w}.json", replaced(state, {tmpl: f"{NS}:block/track/{w}/"}))
        for shape in TRACK_SHAPES:
            model = replaced(assets.json(f"assets/railways/models/block/track/compat/{TEMPLATE_NS}/{TEMPLATE_WOOD}/{shape}.json"), swaps)
            model["render_type"] = "minecraft:cutout_mipped"
            out.json(f"{A}/models/block/track/{w}/{shape}.json", model)
        for sheet, img in oak.items():
            out.png(f"{A}/textures/block/track/{w}/{sheet}_{w}.png", onto_ramp(img, ramp, wood_texels))
        out.png(f"{A}/textures/item/track/track_{w}.png", track_icon(w, ramp))
        out.json(f"{A}/models/item/track_{w}.json",
                 {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/track/track_{w}"}})
        out.json(f"{D}/{NS}/loot_table/blocks/track_{w}.json", loot(block))
        step = {"type": "create:deploying", "ingredients": [{"item": "create:incomplete_track"},
                [{"tag": "c:nuggets/iron"}, {"tag": "c:nuggets/zinc"}]], "results": [{"id": "create:incomplete_track"}]}
        out.json(f"{D}/{NS}/recipe/train_parts/track_{w}.json", {
            "neoforge:conditions": loaded("create", "railways", t["mod"]),
            "type": "create:sequenced_assembly", "ingredient": {"item": t["slab"]}, "results": [{"id": block}],
            "sequence": [step, step, {"type": "create:pressing", "ingredients": [{"item": "create:incomplete_track"}],
                                      "results": [{"id": "create:incomplete_track"}]}],
            "transitional_item": {"id": "create:incomplete_track"}})
        lang[f"block.{NS}.track_{w}"] = f"{t['name']} Train Track"
        for tag in ("create:tracks", "create:girdable_tracks", "minecraft:mineable/pickaxe", "c:relocation_not_supported"):
            tags.setdefault(tag, []).append(block)


def bogie_steps(metal: str, ramp: np.ndarray) -> Image.Image:
    """Side brackets, two projecting treads and the pair of mounting lugs."""
    lug = {
        "tin":  ("00000", "05430", "03210"),
        "zinc": ("..000", ".0540", "04320"),
        "lead": (".000.", "05430", "04320"),
        "silver": ("000..", "0540.", "04320"),
        "gold": ("..00.", ".0550", "05430"),
        "iron": ("0000.", "0540.", "0320."),
        "bronze": (".0000", "05430", "0320."),
        "steel": ("00000", "05410", ".0320"),
        "cast_iron": ("0000.", "05430", "04320"),
    }[metal]
    rows = [f".{line}....{line[::-1]}." for line in lug] + [
        "..040......030..", "..040......030..", ".00000000000000.",
        "0544444444444320", "0433333333333210", ".01000000000110.",
        ".040........030.", ".040........030.", ".040........030.",
        "0000000000000000", "0554444444444430", "0433333333333210", ".00000000000000.",
    ]
    shades = ramp[np.linspace(0, len(ramp) - 1, 6).round().astype(int)]
    img = Image.new("RGBA", (16, 16))
    for y, line in enumerate(rows):
        for x, ch in enumerate(line):
            if ch != ".":
                img.putpixel((x, y), (*map(int, shades[int(ch)]), 255))
    return img


def write_metal_parts(out: Out, assets: Assets, table: dict, lang: dict, tags: dict) -> None:
    ramps = json.load(open(PALETTE))["ramps"]
    bw_lang = assets.json("assets/bellsandwhistles/lang/en_us.json") or {}
    for m in table["metals"]:
        metal, ramp = m["metal"], hexes(ramps[m["ramp"]])
        for part, (suffix, model_ref, _member) in PARTS.items():
            name, block = f"{metal}_{suffix}", f"{NS}:{metal}_{suffix}"
            src_model = assets.model(model_ref)
            swaps, textures = {}, {}
            for key, ref in src_model["textures"].items():  # each copper texture, recoloured once per metal
                ours = f"{NS}:block/train_parts/{metal}/{ref.split('/')[-1].replace('copper', metal)}"
                swaps[ref] = ours
                textures[key] = ours
                out.png(f"{A}/textures/{ours.split(':')[1]}.png", onto_ramp(assets.texture(ref), ramp, every_texel))
            out.json(f"{A}/models/block/train_parts/{name}.json",
                     {"parent": model_ref, "render_type": "minecraft:cutout", "textures": textures})
            bw_block = f"bellsandwhistles:copper_{suffix}"
            out.json(f"{A}/blockstates/{name}.json",
                     replaced(assets.json(f"assets/bellsandwhistles/blockstates/copper_{suffix}.json"),
                              {f"\"{model_ref}\"": f"\"{NS}:block/train_parts/{name}\""}))
            item = assets.json(f"assets/bellsandwhistles/models/item/copper_{suffix}.json")
            item = replaced(item, {**swaps, f"\"{model_ref}\"": f"\"{NS}:block/train_parts/{name}\""})
            if suffix == "bogie_steps":
                # Its handheld layer uses a different copper texture from the block.
                item["textures"]["layer0"] = f"{NS}:item/train_parts/{name}"
                out.png(f"{A}/textures/item/train_parts/{name}.png", bogie_steps(metal, ramp))
            out.json(f"{A}/models/item/{name}.json", item)
            out.json(f"{D}/{NS}/loot_table/blocks/{name}.json", loot(block))
            lang[f"block.{NS}.{name}"] = bw_lang.get(f"block.{bw_block.replace(':', '.')}", "").replace("Copper", m["name"]) \
                or f"{m['name']} {suffix.replace('_', ' ').title()}"
            for kind in ("", "_stonecutting"):
                src = assets_data(assets, f"data/bellsandwhistles/recipe/{part if part != 'pilot' else 'pilots'}/copper_{suffix}{kind}.json")
                if src is None:
                    continue
                need = sorted({f"c:{f}/{metal}" for f in ("ingots", "nuggets", "plates")
                               if f"c:{f}/copper" in json.dumps(src) or (f == "plates" and "copper_sheet" in json.dumps(src))
                               or (f == "nuggets" and "copper_nugget" in json.dumps(src))})
                recipe = replaced(src, {"\"c:ingots/copper\"": f"\"c:ingots/{metal}\"", "\"c:nuggets/copper\"": f"\"c:nuggets/{metal}\"",
                                        "{\"item\": \"create:copper_sheet\"}": f"{{\"tag\": \"c:plates/{metal}\"}}",
                                        "{\"item\": \"create:copper_nugget\"}": f"{{\"tag\": \"c:nuggets/{metal}\"}}",
                                        f"\"{bw_block}\"": f"\"{block}\""})
                out.json(f"{D}/{NS}/recipe/train_parts/{name}{kind}.json",
                         {"neoforge:conditions": loaded("bellsandwhistles") + tag_filled(*need), **recipe})
            tags.setdefault("minecraft:mineable/pickaxe", []).append(block)
            if part in CLIMBABLE:
                tags.setdefault("minecraft:climbable", []).append(block)


def assets_data(assets: Assets, path: str) -> dict | None:
    """A data file from a jar (Assets indexes assets/ only)."""
    for z in set(assets._where.values()):
        if path in z.namelist():
            return json.loads(z.read(path))
    return None


def write_tags(out: Out, tags: dict, ours) -> None:
    """Optional entries (a part exists only when its mods are loaded), merged into a tag file the mod may already have."""
    for tag, blocks in tags.items():
        ns, path = tag.split(":")
        file = f"{D}/{ns}/tags/block/{path}.json"
        have = json.load(open(file)) if os.path.exists(file) else {"replace": False, "values": []}
        keep = [v for v in have["values"] if not ours(v if isinstance(v, str) else v["id"])]
        have["values"] = keep + [{"id": b, "required": False} for b in sorted(set(blocks))]
        out.json(file, have)


def write_lang(out: Out, lang: dict) -> None:
    path = f"{A}/lang/en_us.json"
    have = json.load(open(path)) if os.path.exists(path) else {}
    keep = {k: v for k, v in have.items() if not (k.startswith(f"block.{NS}.track_") or
            any(k.startswith(f"block.{NS}.") and k.endswith(f"_{s}") for s, _m, _f in PARTS.values()))}
    out.json(path, dict(sorted({**keep, **lang}.items())))


def write_manifest(out: Out, manifest: dict, table: dict) -> None:
    """Family members: a track for each wood (Steam 'n' Rails' or ours), the three parts for each metal."""
    wood = manifest["families"]["wood"]
    ours = {t["wood"] for t in table["tracks"]}
    if "train_track" not in wood["required"]:
        wood["required"].append("train_track")
    for name, v in wood["variants"].items():
        track = RAILWAYS_WOODS.get(name) or (f"{NS}:track_{name}" if name in ours else None)
        if track is None:
            continue
        v.setdefault("members", {})["train_track"] = {"item": track}
        if "required" in v and "train_track" not in v["required"]:
            v["required"].append("train_track")
    metal = manifest["families"]["metal"]
    for _s, _m, member in PARTS.values():
        if member not in metal["required"]:
            metal["required"].append(member)
    for name, v in metal["variants"].items():
        for part, (suffix, _m, member) in PARTS.items():
            ns = "bellsandwhistles" if name in BW_METALS else NS
            v.setdefault("members", {})[member] = {"item": f"{ns}:{name}_{suffix}"}
            if "required" in v and member not in v["required"]:
                v["required"].append(member)
    lines = open(MANIFEST).read().splitlines()
    indent = len(lines[1]) - len(lines[1].lstrip()) if len(lines) > 1 else 2
    out.json(MANIFEST, manifest, indent=indent)


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--mods", default=os.path.join(PACK_RUN, "server/mods"))
    p.add_argument("--check", action="store_true", help="exit 1 if any output is stale")
    args = p.parse_args()
    jars = sorted(glob.glob(os.path.join(args.mods, "*.jar")))
    assets = Assets(jars)
    if not assets.has("assets/railways/blockstates/track_oak.json") or not assets.has("assets/bellsandwhistles/lang/en_us.json"):
        print(f"Steam 'n' Rails or Bells & Whistles not in {args.mods}: install the pack (pack/tools/boot-test.sh)", file=sys.stderr)
        return 1
    out = Out(args.check)
    manifest = json.load(open(MANIFEST))
    table = build_table(assets, manifest)
    out.json(TABLE, table)
    lang, tags = {}, {}
    write_tracks(out, assets, table, lang, tags)
    write_metal_parts(out, assets, table, lang, tags)
    suffixes = tuple(f"_{s}" for s, _m, _f in PARTS.values())
    write_tags(out, tags, lambda b: b.startswith(f"{NS}:track_") or (b.startswith(f"{NS}:") and b.endswith(suffixes)))
    write_lang(out, lang)
    write_manifest(out, manifest, table)
    if args.check:
        for s in out.stale:
            print(f"stale: {s}")
        return 1 if out.stale else 0
    print(f"{len(table['tracks'])} wood tracks, {len(table['metals'])} metals x {len(PARTS)} parts; {out.written} files written")
    return 0


if __name__ == "__main__":
    sys.exit(main())
