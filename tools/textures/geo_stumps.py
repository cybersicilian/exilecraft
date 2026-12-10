#!/usr/bin/env python3
"""Give every breakable limb of a GeckoLib model a stump, so losing it leaves a wound rather than nothing.

    python3 tools/textures/geo_stumps.py MODEL.geo.json ZONE [ZONE ...] [--out OUT.geo.json]

A broken zone's bone hides with everything under it (Exile Frontier's ``BossWear``), and ``<zone>_stump`` shows in its
place. ``stumps`` adds one for each limb zone that has none: a bone beside the limb (under the limb's parent, so it
stays when the limb hides), on the limb's pivot and rest rotation, holding the root end of each of the limb's own cubes
cut off ``STUB`` of the way out, its torn end ragged: the cut face steps back in two narrower blocks, a texel apart, so
it reads as snapped, not sawn. It takes the limb's look, chipped where it is plated. ``bosses.py`` calls it on every
boss model before painting, for the zones ``bosses.CRACKS`` names that are limbs (``LIMB``).
"""
from __future__ import annotations

import argparse
import copy
import json
import re
import sys

import numpy as np

# A bone named as a limb: a leg, an arm and its parts, a claw, a tail, a wing.
LIMB = re.compile(r"(^|_)(leg|legs|arm|arms|claw|claws|hand|foot|tail|wing|femur|forearm|fore|thigh|shin|tibia)(_|$|\d)")
# How far out along the limb its stump reaches, as a share of the limb's own cubes' reach, and at least (pixels).
STUB, LEAST = 0.4, 2.0
# Materials whose broken edge shows chipped plate (skin.py's "chipped" finish); others keep their own finish.
PLATED = {"iron", "steel", "brass", "bronze", "enamel", "copper", "engine_bronze"}


def reach(bone: dict) -> tuple[int, int, float, float] | None:
    """The limb's long axis (0 x, 1 y, 2 z), which way it runs from the pivot (+1 or -1), and where its cubes start and
    end along it, or None when it has no plain cubes."""
    cubes = [c for c in bone.get("cubes", []) if "rotation" not in c and min(c["size"]) > 0]
    if not cubes:
        return None
    pivot = np.array(bone.get("pivot", [0, 0, 0]), dtype=float)
    lo = np.min([np.array(c["origin"], dtype=float) for c in cubes], axis=0)
    hi = np.max([np.array(c["origin"], dtype=float) + np.array(c["size"], dtype=float) for c in cubes], axis=0)
    far = np.where(np.abs(lo - pivot) > np.abs(hi - pivot), lo, hi) - pivot
    axis = int(np.argmax(np.abs(far)))
    sign = 1 if far[axis] >= 0 else -1
    near = hi[axis] if sign < 0 else lo[axis]
    end = lo[axis] if sign < 0 else hi[axis]
    return axis, sign, float(near), float(end)


def stump_cubes(bone: dict, k: int = 2) -> list[dict]:
    """The root end of the limb's cubes, cut and torn (sizes on the texel grid, ``k`` texels a pixel)."""
    found = reach(bone)
    if found is None:
        return []
    axis, sign, _, end = found
    pivot = float(bone.get("pivot", [0, 0, 0])[axis])
    length = max(LEAST, abs(end - pivot) * STUB)
    cut = round((pivot + sign * length) * k) / k  # where the stump ends, on the texel grid
    texel = 1.0 / k
    out: list[dict] = []
    for c in bone.get("cubes", []):
        if "rotation" in c or min(c["size"]) <= 0:
            continue
        o, s = list(map(float, c["origin"])), list(map(float, c["size"]))
        a, b = o[axis], o[axis] + s[axis]
        lo, hi = (a, min(b, cut)) if sign > 0 else (max(a, cut), b)
        if hi - lo < texel:
            continue
        piece = {**copy.deepcopy(c), "origin": o[:], "size": s[:]}
        piece["origin"][axis], piece["size"][axis] = lo, hi - lo
        out.append(piece)
        # the torn face: the cut steps back on two sides, a texel apart (whole texels: a piece 1.5 px long tears 0.5)
        tear = min(2 * texel, (hi - lo) / 2 // texel * texel)
        if tear < texel:
            continue
        piece["size"][axis] -= tear
        if sign < 0:
            piece["origin"][axis] += tear
        across = [i for i in range(3) if i != axis]
        for n, side in enumerate(across):
            w = s[side]
            if w < 2 * texel:
                continue
            frag = {**copy.deepcopy(c), "origin": piece["origin"][:], "size": piece["size"][:]}
            half = round(w / 2 / texel) * texel
            frag["size"][side] = half
            if n == 1:
                frag["origin"][side] += w - half
            step = tear if n == 0 else texel
            frag["size"][axis] = step
            frag["origin"][axis] = (piece["origin"][axis] + piece["size"][axis]) if sign > 0 else piece["origin"][axis] - step
            frag.pop("uv", None)
            out.append(frag)
    for piece in out:
        piece.pop("uv", None)
    return out


def stumps(geo: dict, materials: dict, zones: list[str], k: int = 2) -> list[str]:
    """Adds ``<zone>_stump`` for each of ``zones`` that has none (and a material for it); returns the stumps added."""
    bones = {b["name"]: b for b in geo["bones"]}
    parents = {n: b.get("parent") for n, b in bones.items()}
    added = []
    for zone in zones:
        name = zone + "_stump"
        if zone not in bones or name in bones:
            continue
        limb = bones[zone]
        cubes = stump_cubes(limb, k)
        if not cubes:
            continue
        stump = {"name": name, "pivot": limb.get("pivot", [0, 0, 0]), "cubes": cubes}
        if limb.get("parent"):
            stump["parent"] = limb["parent"]
        if limb.get("rotation"):
            stump["rotation"] = limb["rotation"]
        geo["bones"].insert(geo["bones"].index(limb) + 1, stump)
        at = zone
        while at is not None and at not in materials:
            at = parents.get(at)
        if at is not None and name not in materials:
            look = copy.deepcopy(materials[at])
            look.pop("same", None)  # a mirrored limb's stump is cut its own size: it paints its own skin
            if look.get("material") in PLATED:
                look["finish"] = sorted(set(look.get("finish", [])) | {"chipped"})
            materials[name] = look
        added.append(name)
    return added


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("model")
    ap.add_argument("zones", nargs="+")
    ap.add_argument("--out", help="write the model with its stumps here (default: list them only)")
    args = ap.parse_args()
    data = json.load(open(args.model))
    geo = data["minecraft:geometry"][0]
    added = stumps(geo, {}, args.zones)
    for name in added:
        bone = next(b for b in geo["bones"] if b["name"] == name)
        print(f"{name}: {len(bone['cubes'])} cubes under {bone.get('parent')}")
    if args.out:
        with open(args.out, "w") as f:
            json.dump(data, f, indent=1)
    return 0


if __name__ == "__main__":
    sys.exit(main())
