"""Thin baked GeckoLib (Bedrock 1.8.0) animation keyframes that linear interpolation already reproduces (#2725).

Boss animations are exported baked, one keyframe every 0.05 s on every bone channel. GeckoLib parses every file at
resource load and keeps it, so a 3 MB file costs load time and heap. A channel whose keyframes are all plain
[x, y, z] lists interpolates linearly between them, so a keyframe that lies on the line between its kept neighbours
(within a tolerance) can go. Ramer-Douglas-Peucker on each channel, per axis tolerance by channel kind, first and
last keyframes always kept. bosses.py and bake_clips.py thin every clip they bake. Channels with easing, catmull-rom, pre/post or Molang strings are left untouched.

After thinning, every original keyframe time is resampled from the thinned channel and compared with the original
value; the run fails if any differs by more than its tolerance (the sampled-pose check #2725 asks for).

    python3 tools/textures/anim_thin.py FILE...            # report bytes and keyframes saved, change nothing
    python3 tools/textures/anim_thin.py --write FILE...    # rewrite the files (bosses.py's JSON layout)
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Union

Vec = list[float]
Channel = dict[str, Vec]
Json = Union[dict, list, str, float, int, bool, None]

# Largest error a thinned channel may show at any original keyframe, per axis.
TOLERANCE: dict[str, float] = {"rotation": 0.05, "position": 0.005, "scale": 0.0005}


def is_plain(channel: Json) -> bool:
    """A keyframe map whose every value is a numeric 3-list (linear interpolation, no easing or Molang)."""
    return isinstance(channel, dict) and len(channel) > 2 and all(
        isinstance(v, list) and len(v) == 3 and all(isinstance(x, (int, float)) and not isinstance(x, bool) for x in v)
        for v in channel.values())


def lerp(t: float, t0: float, v0: Vec, t1: float, v1: Vec) -> Vec:
    if t1 == t0:
        return list(v0)
    f = (t - t0) / (t1 - t0)
    return [a + (b - a) * f for a, b in zip(v0, v1)]


def thin(times: list[float], values: list[Vec], tol: float) -> list[int]:
    """Indices to keep: iterative Ramer-Douglas-Peucker with the max-axis error as distance."""
    keep = {0, len(times) - 1}
    stack = [(0, len(times) - 1)]
    while stack:
        lo, hi = stack.pop()
        worst, at = -1.0, -1
        for i in range(lo + 1, hi):
            guess = lerp(times[i], times[lo], values[lo], times[hi], values[hi])
            err = max(abs(g - v) for g, v in zip(guess, values[i]))
            if err > worst:
                worst, at = err, i
        if at >= 0 and worst > tol:
            keep.add(at)
            stack += [(lo, at), (at, hi)]
    return sorted(keep)


def sample(times: list[float], values: list[Vec], t: float) -> Vec:
    for i in range(len(times) - 1):
        if times[i] <= t <= times[i + 1]:
            return lerp(t, times[i], values[i], times[i + 1], values[i + 1])
    return list(values[0] if t < times[0] else values[-1])


def thin_channel(channel: Channel, tol: float) -> tuple[Channel, float]:
    """The thinned channel (original key strings, in time order) and its worst error at the original times."""
    keys = sorted(channel, key=float)
    times = [float(k) for k in keys]
    values = [[float(x) for x in channel[k]] for k in keys]
    kept = thin(times, values, tol)
    kt, kv = [times[i] for i in kept], [values[i] for i in kept]
    worst = max(max(abs(a - b) for a, b in zip(sample(kt, kv, t), v)) for t, v in zip(times, values))
    return {keys[i]: channel[keys[i]] for i in kept}, worst


def thin_clips(clips: dict) -> dict:
    """The clips with their plain channels thinned in place (the bake pipeline's step); raises on a breach."""
    before, after, breaches = thin_file({"animations": clips})
    if breaches:
        raise ValueError("keyframe thinning over tolerance: " + "; ".join(breaches[:5]))
    return clips


def thin_file(data: dict) -> tuple[int, int, list[str]]:
    """Thin every plain channel in place. Returns keyframes before, after, and any tolerance breaches."""
    before = after = 0
    breaches: list[str] = []
    for anim_name, anim in data.get("animations", {}).items():
        for bone_name, bone in anim.get("bones", {}).items():
            for kind, channel in list(bone.items()):
                if kind not in TOLERANCE or not is_plain(channel):
                    continue
                thinned, worst = thin_channel(channel, TOLERANCE[kind])
                before += len(channel)
                after += len(thinned)
                if worst > TOLERANCE[kind] + 1e-9:
                    breaches.append(f"{anim_name}/{bone_name}/{kind}: {worst:.5f}")
                bone[kind] = thinned
    return before, after, breaches


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("files", nargs="+", type=Path)
    ap.add_argument("--write", action="store_true", help="rewrite the files (default: report only)")
    args = ap.parse_args(argv)
    total_in = total_out = 0
    failed = False
    for path in args.files:
        raw = path.read_bytes()
        data = json.loads(raw)
        before, after, breaches = thin_file(data)
        out = (json.dumps(data, indent=1) + "\n").encode()  # bosses.py text()'s format
        total_in += len(raw)
        total_out += len(out)
        print(f"{path.name}: {len(raw) / 1e6:.2f} MB -> {len(out) / 1e6:.2f} MB, keyframes {before} -> {after}")
        for b in breaches:
            print(f"  over tolerance: {b}")
        failed |= bool(breaches)
        if args.write and not breaches:
            path.write_bytes(out)
    print(f"total: {total_in / 1e6:.1f} MB -> {total_out / 1e6:.1f} MB" + ("" if args.write else " (report only)"))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
