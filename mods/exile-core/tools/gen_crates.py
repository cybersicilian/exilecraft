#!/usr/bin/env python3
"""A crate for every pack wood (#1025): Exile Core's `<wood>_crate` for each third-party wood, with its own textures.

    python3 mods/exile-core/tools/gen_crates.py [--index CONTENT_INDEX] [--mods PACK_RUN/server/mods]

The woods are gen_drying_racks.pack_woods(): every pack planks whose mod also registers its log or stem. Skipped: woods
with a crate already (StorageRegistry.WOODS: vanilla's and redwood) and woods whose planks the ledger cuts, merges or
hides. A wood whose name two mods share gets the mod in its id (`aether_skyroot_crate`) and in its name, and keeps
that id if its namesake is later merged away (issued_ids).

Textures: the crate is our own design (a framed box of boards with a hand-hole; a lid of boards under a batten), drawn
by pixel_style's vanilla rules in a 7-shade ramp taken from that wood's own planks texture in its jar. Not a recolour of
oak's crate: the layout is drawn here and every colour is the wood's own.

Writes, under mods/exile-core/src/main/resources: textures/block/crate/<id>_{side,top}.png, the blockstate, block and
item models, loot table, recipe (two planks over a plank and cordage, behind neoforge:item_exists on the planks), the
block tag exile_core:pack_wood_crates (which the storage tags include), lang names in en_us.json; and the Java list
storage/PackWoodCrates.java that StorageRegistry registers from. Ledger rows: --ledger prints them (act = the planks').
Exile Wilderness's woods (OWN: core woods whose planks are in our source, not a jar) get their textures and model here
too; the redwood's recipe, loot and name stay hand-written, and the fruit woods' are the redwood's with the name swapped.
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
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(ROOT, "tools/textures"))
sys.path.insert(0, os.path.join(ROOT, "tools/extinguish"))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
from gen_drying_racks import pack_woods  # noqa: E402
from pixel_style import Canvas, clumps, stamp  # noqa: E402
from assets import Assets, state_models  # noqa: E402
from repo_paths import CONTENT_INDEX, PACK_RUN  # noqa: E402

RES = os.path.join(ROOT, "mods/exile-core/src/main/resources")
A = os.path.join(RES, "assets/exile_core")
D = os.path.join(RES, "data/exile_core")
JAVA = os.path.join(ROOT, "mods/exile-core/src/main/java/com/cybersicilian/exile_core/storage/PackWoodCrates.java")
REGISTRY = os.path.join(ROOT, "mods/exile-core/src/main/java/com/cybersicilian/exile_core/storage/StorageRegistry.java")
PROGRESSION = os.path.join(D, "exile/progression")
TAG = "pack_wood_crates"
GONE = {"cut", "merge", "hide"}
# Core woods whose planks are ours, not in a pack jar: their crates are drawn here too, from the planks in source (#1253).
sys.path.insert(0, os.path.join(ROOT, "tools/wood"))
from gen_woods import WOODS as WILD  # noqa: E402  (Exile Wilderness's woods: the redwood and the fruit woods, #1458)
OWN = {w: os.path.join(ROOT, f"mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/block/{w}_planks.png")
       for w in WILD}


def own_files(wood: str) -> dict[str, str]:
    """An Exile Wilderness wood's crate files and name, the redwood's (hand-written) with the name swapped."""
    out = {}
    for rel in ("assets/exile_core/blockstates/{w}_crate.json", "assets/exile_core/models/item/{w}_crate.json",
                "data/exile_core/loot_table/blocks/{w}_crate.json", "data/exile_core/recipe/{w}_crate.json"):
        text = open(os.path.join(RES, rel.format(w="redwood"))).read()
        out[rel.format(w=wood)] = text.replace("redwood", wood)
    return out

# --- the design: 16x16 stamps; a character names a shade of the wood's ramp (0 darkest .. 6 lightest) ---
KEY = {  # char -> (shade, noisy)
    "W": (4, True),   # board face
    "S": (6, False),  # lit top edge of a board
    "w": (3, False),  # board's shadow row
    "F": (2, True),   # frame rail
    "f": (3, False),  # frame rail's lit edge
    "j": (0, False),  # joint
    "h": (0, False),  # hand-hole, back
    "H": (1, False),  # hand-hole, lit lower lip inside
    "B": (5, True),   # batten face
    "b": (1, False),  # batten's cast shadow
}


def _boards(rows: list[str]) -> list[str]:
    return ["fF" + r + "Fj" for r in rows]


_RAIL = "fFFFFFFFFFFFFFFj"
SIDE = ["ffffffffffffffff", _RAIL] + _boards([
    "jjjjjjjjjjjj",
    "SSSSSSSSSSSj",
    "SWWWWWWWWWWj",
    "wwwwwwwwwwwj",
    "jjjjjjjjjjjj",
    "SSSShhhhSSSj",
    "SWWWHHHHWWWj",
    "wwwwwwwwwwwj",
    "jjjjjjjjjjjj",
    "SSSSSSSSSSSj",
    "SWWWWWWWWWWj",
    "wwwwwwwwwwwj",
]) + [_RAIL, "jjjjjjjjjjjjjjjj"]

_LID_BOARD = "SWWwjSWWwjSj"
TOP = ["ffffffffffffffff", _RAIL] + _boards(
    [_LID_BOARD] * 5 + ["BBBBBBBBBBBB", "BBBBBBBBBBBB", "bbbbbbbbbbbb"] + [_LID_BOARD] * 4
) + [_RAIL, "jjjjjjjjjjjjjjjj"]


def draw(art: list[str], ramp: list[str], seed: int) -> bytes:
    assert len(art) == 16 and all(len(r) == 16 for r in art), "crate art must be 16x16"
    c = Canvas("wood", 0)
    for i, (ch, mask) in enumerate(sorted(stamp(art).items())):
        shade, noisy = KEY[ch]
        values = clumps(seed + i * 7, [shade - 1, shade, shade + 1], [1, 2, 1]) if noisy else np.full((16, 16), shade)
        c.set(mask, values, "wood")
    buf = io.BytesIO()
    c.render({"wood": ramp}).save(buf, "PNG")
    return buf.getvalue()


def ramp_of(img) -> list[str]:
    """Seven shades, darkest first, all taken from the planks texture's own colours (interpolated only when it has
    fewer than seven): evenly spaced through its colours sorted by luminance, so the joint and the highlight survive."""
    a = np.array(img.convert("RGBA"))
    w = a.shape[1]
    a = a[:w]  # first frame of an animated strip
    px = a[a[..., 3] > 0][:, :3].astype(float)
    cols, counts = np.unique(px, axis=0, return_counts=True)
    lum = cols @ np.array([0.299, 0.587, 0.114])
    order = np.argsort(lum)
    cols, counts, lum = cols[order], counts[order], lum[order]
    if len(cols) > 12:  # a hi-res or noisy texture: sample its luminance distribution, not its outliers
        cum = np.cumsum(counts) / counts.sum()
        picks = [cols[min(np.searchsorted(cum, q), len(cols) - 1)] for q in (0.03, 0.15, 0.32, 0.5, 0.68, 0.85, 0.98)]
    elif len(cols) >= 7:
        picks = [cols[int(round(i))] for i in np.linspace(0, len(cols) - 1, 7)]
    else:
        t = np.linspace(0, len(cols) - 1, 7)
        picks = [cols[int(np.floor(x))] * (1 - x % 1) + cols[min(int(np.floor(x)) + 1, len(cols) - 1)] * (x % 1) for x in t]
    return ["%02x%02x%02x" % tuple(int(round(v)) for v in p) for p in picks]


def planks_texture(assets: Assets, planks: str):
    state = assets.blockstate(planks)
    for model in state_models(state or {}):
        tex = assets.resolved_textures(model)
        for key in ("all", "side", "particle", *tex):
            ref = tex.get(key)
            if ref and not ref.startswith("#"):
                img = assets.texture(ref)
                if img is not None:
                    return img
    return None


def lang_name(assets: Assets, ns: str, wood: str) -> str:
    raw = assets.json(f"assets/{ns}/lang/en_us.json") or {}
    name = raw.get(f"block.{ns}.{wood}_planks", "")
    name = re.sub(r"\s+Planks$", "", name).strip()
    return name or wood.replace("_", " ").title()


def mod_name(assets: Assets, ns: str) -> str:
    z = assets._where.get(next((p for p in assets._where if p.startswith(f"assets/{ns}/")), ""))
    try:
        toml = z.read("META-INF/neoforge.mods.toml").decode("utf-8", "replace") if z else ""
    except KeyError:
        toml = ""
    m = re.search(r'modId\s*=\s*"' + re.escape(ns) + r'"(.*?)(?:\[\[|\Z)', toml, re.S)
    d = re.search(r'displayName\s*=\s*"([^"]+)"', m.group(1)) if m else None
    return re.sub(r"^\[[^]]*\]\s*", "", d.group(1)) if d else ns.replace("_", " ").title()


def ledger_acts() -> dict[str, tuple[int, str]]:
    acts = {}
    for f in glob.glob(os.path.join(PROGRESSION, "*.json")):
        data = json.load(open(f))
        for e in data.get("entries", []) if isinstance(data, dict) else []:
            if isinstance(e, dict) and "id" in e:
                acts[e["id"]] = (e.get("act"), e.get("change", "keep"))
    return acts


def core_woods() -> list[str]:
    src = open(REGISTRY).read()
    m = re.search(r"List<String> WOODS = List\.of\((.*?)\);", src, re.S)
    return re.findall(r'"([a-z_]+)"', m.group(1))


def issued_ids() -> set[str]:
    """The crate ids PackWoodCrates.java already registers (empty before the first run)."""
    if not os.path.exists(JAVA):
        return set()
    m = re.search(r"List\.of\((.*?)\);", open(JAVA).read(), re.S)
    return set(re.findall(r'"([a-z0-9_]+)"', m.group(1))) if m else set()


# Pack woods pack_woods() misses: Ars' archwood (its logs are blue_/red_/green_/purple_archwood_log, no archwood_log)
# and the Twilight Forest's (pack_woods skips the namespace because TF makes its own drying racks). Each gets a crate,
# and so the pack's chest, barrel and specimen case (#3437: their own chests merge into these).
EXTRA_WOODS = [("ars_nouveau", "archwood")] + [("twilightforest", w) for w in (
    "twilight_oak", "canopy", "mangrove", "dark", "time", "transformation", "mining", "sorting")]


def crates(index: str, acts: dict) -> list[dict]:
    have = set(core_woods())
    found = pack_woods(index)
    found += [w for w in EXTRA_WOODS if w not in found]
    woods = [(ns, w) for ns, w in found if not (ns == "exile_wilderness" and w in have)]  # redwood
    woods = [(ns, w) for ns, w in woods if acts.get(f"{ns}:{w}_planks", (0, "keep"))[1] not in GONE]
    names = [w for _, w in woods] + sorted(have)
    issued = issued_ids()
    out = []
    for ns, w in woods:
        # a wood keeps the id it was registered with: when its namesake is merged away (Goety's pine into Meadow's,
        # #1626) it does not lose its prefix, and a registered id never changes under a world
        shared = names.count(w) > 1 or f"{ns}_{w}" in issued
        out.append({"ns": ns, "wood": w, "id": f"{ns}_{w}" if shared else w, "shared": shared,
                    "planks": f"{ns}:{w}_planks", "act": acts.get(f"{ns}:{w}_planks", (0, "keep"))[0]})
    return out


def write_json(path: str, obj) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        f.write(json.dumps(obj, indent=2, ensure_ascii=False) + "\n")


def draw_crate(cid: str, img) -> None:
    """The crate's side and top textures, drawn in the ramp of a planks texture, and its block model."""
    ramp, seed = ramp_of(img), sum(map(ord, cid))
    for face, art in (("side", SIDE), ("top", TOP)):
        out = os.path.join(A, "textures/block/crate", f"{cid}_{face}.png")
        os.makedirs(os.path.dirname(out), exist_ok=True)
        with open(out, "wb") as f:
            f.write(draw(art, ramp, seed + (0 if face == "side" else 101)))
    # the framed 3D crate (gen_pack_chests.py writes pack_crate, and these models too)
    write_json(os.path.join(A, "models/block", cid + "_crate.json"), {"parent": "exile_core:block/pack_crate", "textures": {
        "side": f"exile_core:block/crate/{cid}_side", "top": f"exile_core:block/crate/{cid}_top"}})


def write_files(c: dict) -> None:
    cid = c["id"] + "_crate"
    rid = "exile_core:" + cid
    # its cube, and its grade's fittings over it (#3436; gen_pack_chests.py writes the crate_fit_g* models)
    write_json(os.path.join(A, "blockstates", cid + ".json"), {"multipart": [{"apply": {"model": f"exile_core:block/{cid}"}}] + [
        {"when": {"grade": str(g)}, "apply": {"model": f"exile_core:block/crate_fit_g{g}"}} for g in (0, 2, 3, 4)]})
    write_json(os.path.join(A, "models/item", cid + ".json"), {"parent": f"exile_core:block/{cid}"})
    write_json(os.path.join(D, "loot_table/blocks", cid + ".json"), {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": rid}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}], "random_sequence": f"exile_core:blocks/{cid}"})
    write_json(os.path.join(D, "recipe", cid + ".json"), {
        "neoforge:conditions": [{"type": "neoforge:item_exists", "item": c["planks"]}],
        "type": "minecraft:crafting_shaped", "category": "misc", "group": "exile_core:crate", "pattern": ["PP", "PC"],
        "key": {"P": {"item": c["planks"]}, "C": {"tag": "exile_core:cordage"}}, "result": {"id": rid, "count": 1}})


def write_java(cs: list[dict]) -> None:
    lines = ",\n".join("            " + ", ".join(f'"{c["id"]}"' for c in cs[i:i + 6]) for i in range(0, len(cs), 6))
    src = f"""package com.cybersicilian.exile_core.storage;

import java.util.List;

/**
 * Generated by mods/exile-core/tools/gen_crates.py (#1025); do not edit. The pack's third-party woods that get a
 * {{@code <id>_crate}} beside {{@link StorageRegistry#WOODS}}: an id is the wood, or mod_wood where two mods share the
 * name. Each crate's recipe sits behind neoforge:item_exists on its planks, so the block registers without its mod.
 */
final class PackWoodCrates {{
    private PackWoodCrates() {{}}

    static final List<String> IDS = List.of(
{lines});
}}
"""
    with open(JAVA, "w") as f:
        f.write(src)


def write_lang(entries: dict[str, str]) -> None:
    path = os.path.join(A, "lang/en_us.json")
    lang = json.load(open(path))
    out, done = {}, False
    for k, v in lang.items():
        if k in entries:
            continue
        out[k] = v
        if k == "block.exile_core.warped_crate":
            out.update(entries)
            done = True
    if not done:
        out.update(entries)
    write_json(path, out)


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--index", default=CONTENT_INDEX)
    p.add_argument("--mods", default=os.path.join(PACK_RUN, "server/mods"))
    p.add_argument("--ledger", action="store_true", help="print ledger rows for gear.csv and stop")
    args = p.parse_args()
    cs = crates(args.index, ledger_acts())
    assets = Assets(sorted(glob.glob(os.path.join(args.mods, "*.jar"))))
    names = {}
    for c in cs:
        base = lang_name(assets, c["ns"], c["wood"])
        names[c["id"]] = f"{base} Crate ({mod_name(assets, c['ns'])})" if c["shared"] else f"{base} Crate"
    if args.ledger:
        for c in cs:
            print(f'exile_core,exile_core:{c["id"]}_crate,{names[c["id"]]},block,{c["act"]},"Its planks and cordage, on the '
                  f'crafting stump",,,,keep,none,,#1025 a crate per pack wood (logical completion); act of {c["planks"]}')
        return 0
    for old in glob.glob(os.path.join(A, "textures/block/crate/*.png")):
        os.remove(old)
    missing = []
    for wood, planks in OWN.items():
        draw_crate(wood, Image.open(planks))
        if wood != "redwood":
            for rel, text in own_files(wood).items():
                os.makedirs(os.path.dirname(os.path.join(RES, rel)), exist_ok=True)
                open(os.path.join(RES, rel), "w").write(text)
    issued, absent = issued_ids(), []
    for c in list(cs):
        img = planks_texture(assets, c["planks"])
        if img is None and assets.blockstate(c["planks"]) is None and c["id"] not in issued:
            # no jar in --mods has its planks (the mod is in the pack but not downloaded here): skip it this run, it
            # joins when the jar is present; a crate already registered never drops out, so that still fails (#2771)
            absent.append(c["planks"])
            cs.remove(c)
            continue
        if img is None:
            missing.append(c["planks"])
            continue
        draw_crate(c["id"], img)
        write_files(c)
    if missing:
        print("no planks texture found for:", ", ".join(missing), file=sys.stderr)
        return 1
    if absent:
        print("skipped, no jar in --mods has their planks:", ", ".join(absent), file=sys.stderr)
    write_json(os.path.join(D, "tags/block", TAG + ".json"),
               {"replace": False, "values": [f"exile_core:{c['id']}_crate" for c in cs]})
    write_java(cs)
    write_lang({f"block.exile_core.{w}_crate": f"{n} Crate" for w, n in WILD.items() if w != "redwood"}
               | {f"block.exile_core.{c['id']}_crate": names[c["id"]] for c in cs})
    print(f"{len(cs)} pack wood crates written")
    return 0


if __name__ == "__main__":
    sys.exit(main())
