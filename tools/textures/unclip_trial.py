#!/usr/bin/env python3
"""Trial the self-collision pass on some clips of one boss model, without writing anything (#2962).

    python3 tools/textures/unclip_trial.py BOSS MODEL CLIP[,CLIP] [--whole] [--src geo_unclip.py] [NAME=VALUE ...]

Bakes the clips as ``bake_clips.py`` does up to (not including) ``unclip`` once, caching the result in
``$TMPDIR/unclip_trial_<model>_<clips>.pkl``; then runs ``unclip`` and the hands pass (with ``--whole``, both use the
whole-clip solve) from ``--src`` (default the repo's ``geo_unclip.py``, so a variant can be tried from a scratch copy)
with any module constants overridden (``SMOOTH=0.3``), and reports per clip what ``boss_checks.py`` would: the pairs
left, the worst depth, and the added turn's worst second difference (its jerk, degrees a frame squared) and its bone.
Needs scipy (the bake's crack step): on Ian's Mac that is ``python3.13``.
"""
from __future__ import annotations

import copy
import importlib.util
import json
import os
import pickle
import sys
import tempfile
import time

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)


def prepare(boss: str, model: str, names: set[str]) -> dict:
    from bosses import (CRACKS, DRAFTS, HIDDEN, LIMB, bodiless, PINS, UNCLIP_SKIP, bake, bake_effects, paint, separate, still,
                        stumps)
    materials = json.load(open(os.path.join(DRAFTS, boss + ".materials.json")))
    own = os.path.join(DRAFTS, model + ".materials.json")
    if model != boss and os.path.exists(own):
        materials = {**materials, **json.load(open(own))}
    geo = json.load(open(os.path.join(DRAFTS, model + ".geo.json")))["minecraft:geometry"][0]
    choreo = json.load(open(os.path.join(DRAFTS, model + ".choreo.json")))
    if model in CRACKS:
        stumps(geo, materials, [z for z in CRACKS[model]["zones"] if LIMB.search(z)])
    paint(geo, materials, 2, 256, {})
    separate(geo)
    sub = copy.deepcopy(choreo)
    sub["clips"] = {n: c for n, c in choreo["clips"].items() if n in names}
    clips = bake(sub, geo)
    path = os.path.join(DRAFTS, model + ".effects.json")
    if os.path.exists(path):
        effects = json.load(open(path))
        effects["clips"] = {n: e for n, e in effects.get("clips", {}).items() if n in names}
        clips = bake_effects(clips, effects, model, {b["name"] for b in geo["bones"]},
                             {n: c["bpm"] for n, c in sub["clips"].items() if "bpm" in c})
    return dict(model=model, geo=geo, clips=clips, hide=still(geo, materials, bodiless(model)),
                skip=UNCLIP_SKIP.get(model, set()), pins=PINS.get(model))


def main(argv: list[str]) -> int:
    args = [a for a in argv if not a.startswith("--") and "=" not in a]
    if len(args) < 3:
        print(__doc__)
        return 2
    boss, model, names = args[0], args[1], set(args[2].split(","))
    whole = "--whole" in argv
    src = next((argv[i + 1] for i, a in enumerate(argv) if a == "--src"), os.path.join(HERE, "geo_unclip.py"))
    cache = os.path.join(tempfile.gettempdir(), f"unclip_trial_{model}_{'_'.join(sorted(names))}.pkl")
    if os.path.exists(cache):
        data = pickle.load(open(cache, "rb"))
    else:
        data = prepare(boss, model, names)
        pickle.dump(data, open(cache, "wb"))
    spec = importlib.util.spec_from_file_location("geo_unclip", src)
    gu = importlib.util.module_from_spec(spec)
    sys.modules["geo_unclip"] = gu
    spec.loader.exec_module(gu)
    for kv in (a for a in argv if "=" in a and not a.startswith("--")):
        k, v = kv.split("=", 1)
        setattr(gu, k, type(getattr(gu, k))(json.loads(v)))
    import boss_hands
    from boss_checks import collisions
    from geo_preview import keyframe
    plain = gu.unclip

    def unclip(*a, **k):
        k.setdefault("whole", whole)
        return plain(*a, **k)

    gu.unclip = boss_hands.unclip = unclip
    start = time.time()
    clips, _ = unclip(data["geo"], data["clips"], data["hide"], data["skip"], pins=data["pins"])
    clips = boss_hands.posed(model, data["geo"], clips, data["hide"], data["skip"], data["pins"])
    took = time.time() - start
    for name, clip in clips.items():
        pairs = list(collisions(data["geo"], {name: clip}, data["hide"], 1.0, 0.5, gu.STEP))
        pre = data["clips"][name]
        times = np.round(np.arange(0.0, float(clip.get("animation_length", 0.0)) + 1e-6, gu.STEP), 4)
        jerk, bone_of = 0.0, None
        for bone, ch in clip.get("bones", {}).items():
            after = np.array([keyframe(ch.get("rotation"), float(t)) or [0, 0, 0] for t in times], dtype=float)
            before = np.array([keyframe(pre.get("bones", {}).get(bone, {}).get("rotation"), float(t)) or [0, 0, 0]
                               for t in times], dtype=float)
            x = after - before
            if len(x) > 2 and (d := float(np.abs(x[:-2] - 2 * x[1:-1] + x[2:]).max())) > jerk:
                jerk, bone_of = d, bone
        worst = max((p[3] for p in pairs), default=0.0)
        print(f"{name.split('.')[-1]}: {len(pairs)} pairs, worst {worst:.2f} px, jerk {jerk:.1f} deg ({bone_of}), "
              f"{took:.0f} s")
        for p in pairs:
            print(f"    {p[1]} / {p[2]}: {p[3]:.2f} px at {p[4]:.2f} s, {p[5]} frames")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
