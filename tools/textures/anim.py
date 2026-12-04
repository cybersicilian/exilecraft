#!/usr/bin/env python3
"""Bake GeckoLib clips from key poses: eased in-betweens, then overlap and sway from springs.

    python3 tools/textures/anim.py CHOREO.json MODEL.geo.json OUT.animation.json

A clip is authored the way an animator blocks one: a few key poses (anticipation, contact, recoil, settle), each
reached with an easing, and the in-betweens are computed. Parts that hang or trail (chimneys, a bucket on its pole,
a chain, a fist at the end of a long arm) are not keyed: a spring on each follows its driver bone, lagging as it
moves and overshooting as it stops, so the motion carries through the body. Everything is baked at ``fps`` samples a
second (GeckoLib interpolates linearly between them), so springs and easing play the same on every client.

CHOREO (JSON)::

    {"model": "slag_regent", "fps": 20,
     "springs": {"flue_1": {"driver": "torso", "stiffness": 60, "damping": 6, "gain": 0.12, "limit": 18,
                            "axes": [1, 0, 1]}},
     "clips": {"maul_slam": {"length": 1.5, "loop": false, "keys": [
         {"t": 0.0, "pose": {}},
         {"t": 0.8, "ease": "in_out", "pose": {"right_arm": [-160, -10, -20], "torso": [-15, -20, 0]}},
         {"t": 0.95, "ease": "in_cubic", "pose": {"right_arm": [-20, 0, 0], "body": {"position": [0, -2, 0]}}},
         {"t": 1.5, "ease": "out", "pose": {}}]}}}

Times are seconds, or beats when the clip gives ``"bpm"`` (``"beats"`` then sets its length). A key's pose lists each
bone's rotation in degrees, Bedrock's axes, added to the bone's rest rotation as GeckoLib does (``[x, y, z]``, or
``{"rotation": [...], "position": [...], "scale": [...]}``); a bone a key leaves out is at rest at that key. ``loop``
is true, false or ``"hold"`` (hold the last frame). Easing names are in ``EASE``.

A clip may also (or instead) give ``"tracks"``: each bone its own keys (``{"t", "ease", "pose": {channel: value}}``),
repeated every ``period`` seconds from ``offset`` when given, so bubbles and drips run on cycles of their own. A track
takes over only the channels its keys name, so a head can turn on its own clock while the clip's keys still lift it.

A spring drives off the summed rotation of its driver's chain from the root, so a chimney sways with the hips as well
as the spine; a spring of ``stiffness`` k trails by ``gain`` x the driver's angular acceleration / k degrees (0 none),
wobbles out by ``damping``, never further than ``limit`` degrees (soft), and sways only on ``axes``.

A hang (``"hangs": {"ladle": {"damping": 0.8, "limit": 70, "floor": 0.5}}``) is a pendulum: the bone swings about its
pivot under gravity (``gravity`` blocks/s², 9.8) as its parent carries the pivot, so a bucket or censer lags a swing,
overshoots a stop and settles plumb; ``grip`` (1/s²) turns it back toward where its parent holds it, as a loose fist
does, ``damping`` (1/s) bleeds the swing, and ``soften`` (seconds, 0.08) smooths the path its pivot is carried
along, since an arm is no rigid rod. It is never more than ``limit`` degrees from that hold and never below
``floor`` model pixels (it comes to rest on the ground). It starts each clip hanging still. Springs driven by a hanging
bone see its swing, so the slag in a ladle sloshes. ``only`` / ``except`` list the clips a spring or hang plays in.
Looping clips run springs and hangs three times round and keep the last.

A clip with ``"ground": true`` stands on the floor in every frame: after easing and before springs and hangs, the
model's root bone (or the bone ``"ground"`` names) is raised or lowered so the posed model's lowest corner sits where
the rest pose's does. A kneel, a sit or a rise then meets the ground however its joints are keyed, and a stamp lands on
it, not in it. Hanging bones and what they carry are left out (their ``floor`` holds them). ``"ground": {"on":
["left_foot", "right_foot"]}`` names the parts that bear the weight (each with what it carries): only they meet the
floor, so a maul swung low in a walk grazes the ground instead of lifting the feet off it (``"bone"`` names the bone to
move). A clip that leaves the ground on purpose (a hop, a fall, a burrow) is not grounded.

    python3 tools/textures/anim.py --ground CLIPS.animation.json MODEL.geo.json

lists each baked clip's lowest point against the rest pose's (below 0 sinks into the ground, above it floats), so a
pose that misses the floor shows before the game does.

A clip's ``"waves"`` add ripples on top of its keys and tracks: ``{"left_forearm": {"rotation": [8, 0, 0], "period": 4,
"phase": 0.1}}`` (or a list of such) sways that channel by amp x sin over the period, from ``phase`` (a share of a
period); ``from`` / ``to`` / ``fade`` keep it to part of a clip. The same wave down a chain with each bone's phase a
little later (arm, forearm, hand, fingers) is the successive break of a dancer's port de bras; a looping clip wants
periods that divide its length.

A choreography's ``"steady"`` (``{"head": {"weight": [0.8, 1, 1], "to": "root", "except": ["death"]}}``) holds a bone's
turn still while the bones it rides on move: its keyed rotation is read in the frame of ``to`` (an ancestor, default the
model's own frame) and its parents' turns between are undone, by ``weight`` per axis (1 all, 0 none). A bird's head
level on a bobbing body, a mask that stares on while the torso winds round under it. It is worked out after easing
and grounding, before hangs and springs.
"""
from __future__ import annotations

import argparse
import json
from typing import Callable

import numpy as np

Ease = Callable[[np.ndarray], np.ndarray]
EASE: dict[str, Ease] = {
    "linear": lambda x: x,
    "step": lambda x: np.where(x >= 1.0, 1.0, 0.0),
    "in_out": lambda x: 0.5 - 0.5 * np.cos(np.pi * x),
    "in": lambda x: 1.0 - np.cos(np.pi * x / 2.0),
    "out": lambda x: np.sin(np.pi * x / 2.0),
    "in_quad": lambda x: x * x,
    "out_quad": lambda x: 1.0 - (1.0 - x) ** 2,
    "in_cubic": lambda x: x ** 3,
    "out_cubic": lambda x: 1.0 - (1.0 - x) ** 3,
    "out_back": lambda x: 1.0 + 2.70158 * (x - 1.0) ** 3 + 1.70158 * (x - 1.0) ** 2,
    "in_back": lambda x: 2.70158 * x ** 3 - 1.70158 * x ** 2,
    # Long, gliding curves: most of the move happens mid-way, the ends linger (a dancer's, or something too smooth).
    "in_out_cubic": lambda x: np.where(x < 0.5, 4.0 * x ** 3, 1.0 - (2.0 - 2.0 * x) ** 3 / 2.0),
    "in_out_quint": lambda x: np.where(x < 0.5, 16.0 * x ** 5, 1.0 - (2.0 - 2.0 * x) ** 5 / 2.0),
    "out_quint": lambda x: 1.0 - (1.0 - x) ** 5,
    # A snap: all but done in the first fifth of the span (out), or held back to the last fifth (in).
    "in_expo": lambda x: np.where(x <= 0.0, 0.0, 2.0 ** (10.0 * x - 10.0)),
    "out_expo": lambda x: np.where(x >= 1.0, 1.0, 1.0 - 2.0 ** (-10.0 * x)),
}


KINDS = ("rotation", "position", "scale")
REST = {"rotation": [0, 0, 0], "position": [0, 0, 0], "scale": [1, 1, 1]}


def channel(pose: dict, bone: str, kind: str) -> np.ndarray:
    v = pose.get(bone)
    if v is None:
        return np.array(REST[kind], dtype=float)
    if isinstance(v, list):
        return np.array(v if kind == "rotation" else REST[kind], dtype=float)
    return np.array(v.get(kind, REST[kind]), dtype=float)


def tracked(clip: dict, scale: float, length: float) -> dict[str, tuple[list[float], list[str], list[dict]]]:
    """Each tracked bone's own keys, repeated over the clip when the track has a period."""
    out = {}
    for bone, track in clip.get("tracks", {}).items():
        keys = track["keys"] if isinstance(track, dict) else track
        period, offset = (track.get("period"), track.get("offset", 0.0)) if isinstance(track, dict) else (None, 0.0)
        reps = range(-1, int(np.ceil(length / (period * scale))) + 2) if period else [0]
        ks = sorted(({"t": (k["t"] + offset + r * (period or 0)) * scale, "ease": k.get("ease", "in_out"),
                      "pose": {bone: k.get("pose", {})}} for r in reps for k in keys), key=lambda k: k["t"])
        out[bone] = ([k["t"] for k in ks], [k["ease"] for k in ks], [k["pose"] for k in ks])
    return out


def rots(e: np.ndarray) -> np.ndarray:
    """(N, 3) Bedrock rotations in degrees as (N, 3, 3) matrices in the file's axes, as geo_preview.rot draws them."""
    x, y, z = np.radians(-e[:, 0]), np.radians(e[:, 1]), np.radians(-e[:, 2])
    o, i = np.zeros(len(e)), np.ones(len(e))
    mx = np.stack([i, o, o, o, np.cos(x), -np.sin(x), o, np.sin(x), np.cos(x)], 1).reshape(-1, 3, 3)
    my = np.stack([np.cos(y), o, np.sin(y), o, i, o, -np.sin(y), o, np.cos(y)], 1).reshape(-1, 3, 3)
    mz = np.stack([np.cos(z), -np.sin(z), o, np.sin(z), np.cos(z), o, o, o, i], 1).reshape(-1, 3, 3)
    return mz @ my @ mx


def euler(m: np.ndarray) -> np.ndarray:
    """(N, 3, 3) matrices back to Bedrock rotations in degrees (the inverse of ``rots``), unwrapped over time."""
    b = np.arcsin(np.clip(-m[:, 2, 0], -1.0, 1.0))
    a = np.unwrap(np.arctan2(m[:, 1, 0], m[:, 0, 0]))
    c = np.unwrap(np.arctan2(m[:, 2, 1], m[:, 2, 2]))
    return np.degrees(np.stack([-c, b, -a], 1))


def turn(u: np.ndarray, v: np.ndarray) -> np.ndarray:
    """The smallest rotation taking unit vector u to unit vector v."""
    w, c = np.cross(u, v), float(np.dot(u, v))
    if c < -0.9999:
        return np.eye(3)  # opposite: no unique turn; hold
    k = np.array([[0, -w[2], w[1]], [w[2], 0, -w[0]], [-w[1], w[0], 0]])
    return np.eye(3) + k + k @ k / (1.0 + c)


def wave(waves: list[dict], kind: str, ts: np.ndarray, scale: float, length: float) -> np.ndarray:
    """A bone's waves on one channel at times ts, summed, (len(ts), 3): each ``amp`` x sin over its ``period`` from
    ``phase`` (a share of the period), inside its ``from``-``to`` window and faded in and out over ``fade``."""
    out = np.zeros((len(ts), 3))
    for w in waves:
        if kind not in w:
            continue
        s = np.sin(2.0 * np.pi * (ts / (w["period"] * scale) + w.get("phase", 0.0)))
        t0, t1 = w.get("from", 0.0) * scale, w["to"] * scale if "to" in w else length
        env = ((ts >= t0) & (ts <= t1)).astype(float)
        fade = w.get("fade", 0.0) * scale
        if fade > 0:
            env = 0.5 - 0.5 * np.cos(np.pi * env * np.clip((ts - t0) / fade, 0, 1) * np.clip((t1 - ts) / fade, 0, 1))
        out += np.array(w[kind], dtype=float) * (s * env)[:, None]
    return out


def euler_near(m: np.ndarray, ref: np.ndarray, follow: bool = False) -> np.ndarray:
    """(N, 3, 3) matrices as Bedrock rotations, each the one of its two Euler readings (moved by whole turns) nearest
    ``ref``; with ``follow``, ``ref`` picks the first frame's and each later frame takes the reading nearest the frame
    before, so a turn past 90 degrees stays one smooth curve instead of flipping between readings."""
    b = np.degrees(np.arcsin(np.clip(-m[:, 2, 0], -1.0, 1.0)))
    a = np.degrees(np.arctan2(m[:, 1, 0], m[:, 0, 0]))
    c = np.degrees(np.arctan2(m[:, 2, 1], m[:, 2, 2]))
    pair = np.stack([np.stack([-c, b, -a], 1), np.stack([-c - 180.0, 180.0 - b, -a - 180.0], 1)])  # (2, N, 3)

    def nearest(cand: np.ndarray, r: np.ndarray) -> np.ndarray:  # cand (2, ..., 3), r (..., 3)
        cand = cand + 360.0 * np.round((r - cand) / 360.0)
        return np.where((np.abs(cand[0] - r).sum(-1) <= np.abs(cand[1] - r).sum(-1))[..., None], cand[0], cand[1])

    if not follow:
        return nearest(pair, np.broadcast_to(ref, pair.shape[1:]))
    out = np.empty(pair.shape[1:])
    prev = np.broadcast_to(ref, out.shape)[0]
    for i in range(len(out)):
        out[i] = prev = nearest(pair[:, i], prev)
    return out


def steadied(bone: str, spec: dict, geo: dict, parents: dict[str, str | None], at, ts: np.ndarray) -> np.ndarray:
    """A steadied bone's rotation at ts: the one that keeps it turned as keyed in the frame of ``to`` (an ancestor;
    default the model's own) whatever the bones between do, blended per axis by ``weight`` with its plain rotation."""
    rest = {b["name"]: np.array(b.get("rotation", [0, 0, 0]), dtype=float) for b in geo["bones"]}
    up = chain(parents, parents[bone])  # its parent, up to the root
    if spec.get("to") in up:
        up = up[:up.index(spec["to"])]
    own = at(bone, "rotation", ts)
    live, still = np.repeat(np.eye(3)[None], len(ts), 0), np.eye(3)
    for b in reversed(up):
        live = live @ rots(rest[b] + at(b, "rotation", ts))
        still = still @ rots(rest[b][None])[0]
    local = np.einsum("nji,njk->nik", live, still @ rots(rest[bone] + own))  # live^T . (rest chain . own)
    guess = own - sum((at(b, "rotation", ts) for b in up), np.zeros_like(own))
    locked = euler_near(local, rest[bone] + guess, follow=True) - rest[bone]
    return own + (locked - own) * np.broadcast_to(np.array(spec.get("weight", 1.0), dtype=float), (3,))


def keyed(clip: dict, scale: float) -> tuple[list[float], list[str], list[dict]]:
    keys = sorted(clip["keys"], key=lambda k: k["t"])
    return [k["t"] * scale for k in keys], [k.get("ease", "in_out") for k in keys], [k.get("pose", {}) for k in keys]


def curve(times: list[float], eases: list[str], poses: list[dict], bone: str, kind: str,
          ts: np.ndarray) -> np.ndarray:
    """The bone's keyed values at times ts, (len(ts), 3): each key eased toward the next by the next key's easing."""
    vals = np.array([channel(p, bone, kind) for p in poses])
    out = np.repeat(vals[:1], len(ts), axis=0)
    for i in range(1, len(times)):
        seg = (ts > times[i - 1]) & (ts <= times[i])
        if seg.any():
            span = times[i] - times[i - 1]
            x = np.ones(seg.sum()) if span <= 0 else (ts[seg] - times[i - 1]) / span
            out[seg] = vals[i - 1] + (vals[i] - vals[i - 1]) * EASE[eases[i]](x)[:, None]
    out[ts > times[-1]] = vals[-1]
    return out


def chain(parents: dict[str, str | None], bone: str) -> list[str]:
    out = []
    while bone is not None:
        out.append(bone)
        bone = parents.get(bone)
    return out


def plays(spec: dict, name: str) -> bool:
    return (not spec.get("only") or name in spec["only"]) and name not in spec.get("except", ())


def hang(bone: str, spec: dict, geo: dict, parents: dict[str, str | None], at, fine: np.ndarray,
         loop: bool) -> np.ndarray:
    """A hanging bone's rotation on the fine grid (keyed rotation included), as its pendulum swings."""
    bones = {b["name"]: b for b in geo["bones"]}
    up = chain(parents, parents[bone])[::-1]  # root first, to the hanging bone's parent
    wr, wt = np.repeat(np.eye(3)[None], len(fine), 0), np.zeros((len(fine), 3))
    for b in up:
        piv = np.array(bones[b].get("pivot", [0, 0, 0]), dtype=float)
        r = rots(np.array(bones[b].get("rotation", [0, 0, 0]), dtype=float) + at(b, "rotation"))
        t = piv - r @ piv + at(b, "position")
        wt = wt + np.einsum("nij,nj->ni", wr, t)
        wr = wr @ r
    me = bones[bone]
    piv = np.array(me.get("pivot", [0, 0, 0]), dtype=float)
    rest = np.array(me.get("rotation", [0, 0, 0]), dtype=float)
    own = rots(rest + at(bone, "rotation"))
    pts, mass = [], []  # the bone's and its children's cube corners and centres, relative to its pivot
    for b in [bone] + [c for c, p in parents.items() if p == bone]:
        for c in bones[b].get("cubes", []):
            o, s = np.array(c["origin"], dtype=float), np.array(c["size"], dtype=float)
            pts += [o + s * np.array(d) - piv for d in np.ndindex(2, 2, 2)]
            mass.append((np.prod(s), o + s / 2 - piv))
    pts = np.array(pts)
    com = sum(v * c for v, c in mass) / sum(v for v, _ in mass)
    length = float(np.linalg.norm(com))
    g = np.array([0.0, -spec.get("gravity", 9.8) * 16.0, 0.0])
    decay, limit, floor = spec.get("damping", 0.8), np.radians(spec.get("limit", 70.0)), spec.get("floor")
    grip = spec.get("grip", 0.0)  # 1/s²: how hard the hand turns it back toward where it holds it
    pivot = np.einsum("nij,j->ni", wr, piv) + wt
    drawn = pivot.copy()  # where the pivot is drawn: the floor holds against this, the swing is driven by the softened
    soft = spec.get("soften", 0.08)  # seconds: an arm is no rigid rod, so the kinks between keys don't jolt it
    if soft > 0 and len(fine) > 2:
        step = fine[1] - fine[0]
        w = np.exp(-0.5 * (np.arange(-int(3 * soft / step), int(3 * soft / step) + 1) * step / soft) ** 2)
        pad = len(w) // 2
        ext = np.concatenate([pivot[-pad - 1:-1], pivot, pivot[1:pad + 1]]) if loop else np.pad(pivot, ((pad, pad), (0, 0)), "edge")
        pivot = np.stack([np.convolve(ext[:, k], w / w.sum(), "valid") for k in range(3)], 1)
    held = np.einsum("nij,nj->ni", wr, np.einsum("nij,j->ni", own, com)) / length  # where the parent holds it

    def lowest(i: int, u: np.ndarray) -> float:
        s = turn(held[i], u) @ wr[i] @ own[i]
        return float((pts @ s.T)[:, 1].min() + drawn[i, 1])

    def settle(i: int, b: np.ndarray) -> np.ndarray:
        u = (b - pivot[i]) / max(np.linalg.norm(b - pivot[i]), 1e-9)
        ang = np.arccos(np.clip(u @ held[i], -1.0, 1.0))
        if ang > limit:  # no further from where the parent holds it than limit
            w = np.cross(held[i], u)
            w = w / max(np.linalg.norm(w), 1e-9)
            u = np.cos(limit) * held[i] + np.sin(limit) * np.cross(w, held[i])  # toward u, limit from held
        if floor is not None and lowest(i, u) < floor:
            # Rest on the ground: tip it up the way it already leans (or the way it is held) until it clears.
            h = np.array([u[0], 0.0, u[2]])
            if np.linalg.norm(h) < 0.05:
                h = np.array([held[i, 0], 0.0, held[i, 2]])
            h = h / np.linalg.norm(h) if np.linalg.norm(h) > 1e-6 else np.array([0.0, 0.0, -1.0])
            dip = lambda e: h * np.cos(e) + np.array([0.0, np.sin(e), 0.0])  # e: elevation, below 0 under level
            lo, hi = float(np.arcsin(np.clip(u[1], -1.0, 1.0))), 0.6  # from where it is, up to a little over level
            for _ in range(12):
                mid = (lo + hi) / 2
                lo, hi = (mid, hi) if lowest(i, dip(mid)) < floor else (lo, mid)
            u = dip(hi)
        return pivot[i] + u * length

    dt = fine[1] - fine[0] if len(fine) > 1 else 1.0
    plumb = settle(0, pivot[0] + np.array([0.0, -length, 0.0]))
    b, prev = plumb.copy(), plumb.copy()
    bobs = np.zeros((len(fine), 3))
    for _ in range(3 if loop else 1):
        for i in range(len(fine)):
            pull = g + grip * (pivot[i] + held[i] * length - b)
            nxt = settle(i, b + (b - prev) * (1.0 - decay * dt) + pull * dt * dt)
            prev, b = b, nxt
            bobs[i] = b
    u = (bobs - pivot) / length
    swing = np.array([turn(h, v) for h, v in zip(held, u)])
    local = np.einsum("nji,njk,nkl->nil", wr, swing @ wr, own)  # parent^T . swing . parent . own
    return euler(local) - rest


def grounding(spec: bool | str | dict, geo: dict, parents: dict[str, str | None], at, grid: np.ndarray,
              hung: set[str]) -> tuple[str, np.ndarray]:
    """The bone a grounded clip moves, and how far up (model pixels, on grid) each frame's lowest corner goes to sit
    where the rest pose's does. Hanging bones and what they carry are left out: they find the floor themselves. A dict
    spec's ``on`` keeps to the parts that bear the weight, its ``bone`` names the bone to move."""
    from geo_preview import extent
    roots = [b for b, p in parents.items() if p is None]
    named = spec.get("bone") if isinstance(spec, dict) else spec if isinstance(spec, str) else None
    bone = named or (roots[0] if len(roots) == 1 else "")
    if bone not in parents:
        raise SystemExit(f'"ground": name the bone to move (the model\'s roots: {roots})')
    hanging = {b for b in parents if set(chain(parents, b)) & hung}
    bearing = set(spec.get("on", [])) if isinstance(spec, dict) else set()
    if bearing - set(parents):
        raise SystemExit(f'"ground": no such bones to stand on: {sorted(bearing - set(parents))}')
    skip = hanging | ({b for b in parents if not set(chain(parents, b)) & bearing} if bearing else set())
    floor = extent(geo, {}, skip)[0]
    keyed_at = {b: {k: at(b, k, grid) for k in ("rotation", "position")} for b in parents if b not in hanging}
    lift = np.zeros(len(grid))
    for i in range(len(grid)):
        pose = {b: {k: v[k][i].tolist() for k in v} for b, v in keyed_at.items()}
        lift[i] = floor - extent(geo, pose, skip)[0]
    return bone, lift


def bake_clip(name: str, clip: dict, springs: dict, parents: dict[str, str | None], fps: int,
              hangs: dict | None = None, geo: dict | None = None, steady: dict | None = None) -> dict:
    scale = 60.0 / clip["bpm"] if "bpm" in clip else 1.0
    length = clip["beats"] * scale if "beats" in clip else clip["length"]
    times, eases, poses = keyed(clip, scale) if clip.get("keys") else ([0.0], ["linear"], [{}])
    tracks = tracked(clip, scale, length)
    waves = {b: w if isinstance(w, list) else [w] for b, w in clip.get("waves", {}).items()}
    owns = {b: {ch for p in ps for ch in (p[b] if isinstance(p[b], dict) else ("rotation",))}
            for b, (_, _, ps) in tracks.items()}  # the channels each track drives
    loop = clip.get("loop", False)
    n = int(round(length * fps))
    grid = np.arange(n + 1) / fps
    sub = 12
    dt = 1.0 / (fps * sub)
    fine = np.minimum(np.arange(n * sub + 1) * dt, length)
    sim: dict[str, np.ndarray] = {}  # rotations a hang worked out, on the fine grid
    lifted: dict[str, np.ndarray] = {}  # a grounded clip's root, raised or lowered onto the floor, on the output grid

    def at(bone: str, kind: str, ts: np.ndarray = fine) -> np.ndarray:
        if kind == "rotation" and bone in sim:
            return np.stack([np.interp(ts, fine, sim[bone][:, k]) for k in range(3)], 1)
        if kind in owns.get(bone, ()):
            vals = curve(*tracks[bone], bone, kind, ts)
        else:
            vals = curve(times, eases, poses, bone, kind, ts)
        if bone in waves:
            vals = vals + wave(waves[bone], kind, ts, scale, length)
        if kind == "position" and bone in lifted:
            vals[:, 1] += np.interp(ts, grid, lifted[bone])
        return vals

    playing = {b for b, spec in (hangs or {}).items() if plays(spec, name)}
    if clip.get("ground") and geo is not None:
        root, lift = grounding(clip["ground"], geo, parents, at, grid, playing)
        lifted[root] = lift
    for bone, spec in (steady or {}).items():
        if plays(spec, name) and geo is not None:
            sim[bone] = steadied(bone, spec, geo, parents, at, fine)
    for bone, spec in (hangs or {}).items():
        if bone in playing and geo is not None:
            sim[bone] = hang(bone, spec, geo, parents, at, fine, loop is True)
    bones = sorted({b for p in poses for b in p} | set(tracks) | set(waves) | set(sim) | set(lifted))
    out: dict[str, dict] = {}
    for bone in bones:
        for kind in KINDS:
            vals = at(bone, kind, grid)
            if np.abs(vals - np.array(REST[kind])).max() > 1e-6:
                out.setdefault(bone, {})[kind] = vals
    # Springs: each sprung bone trails the summed rotation of its driver's chain.
    for bone, spec in springs.items():
        if not plays(spec, name):
            continue
        drivers = chain(parents, spec["driver"])
        drive = sum(at(d, "rotation") for d in drivers)
        acc = np.gradient(np.gradient(drive, dt, axis=0), dt, axis=0)
        k, c, g = spec.get("stiffness", 120.0), spec.get("damping", 9.0), spec.get("gain", 0.1)
        limit = spec.get("limit", 25.0)
        axes = np.array(spec.get("axes", [1, 1, 1]), dtype=float)
        s, vel = np.zeros(3), np.zeros(3)
        offsets = np.zeros((len(fine), 3))
        for _ in range(3 if loop is True else 1):
            for i in range(len(fine)):
                force = -k * s - c * vel - g * acc[i]
                vel += force * dt
                s += vel * dt
                offsets[i] = limit * np.tanh(s / limit) * axes
        if np.abs(offsets).max() < 0.05:
            continue
        rot = out.setdefault(bone, {}).get("rotation")
        if rot is None:
            rot = at(bone, "rotation", grid)
        out[bone]["rotation"] = rot + offsets[::sub][: n + 1]
    bones_json = {}
    for bone, chans in sorted(out.items()):
        bones_json[bone] = {kind: {f"{grid[i]:.4g}": [round(float(c), 3) for c in vals[i]] for i in range(n + 1)}
                            for kind, vals in chans.items()}
    return {"loop": "hold_on_last_frame" if loop == "hold" else bool(loop), "animation_length": round(length, 4),
            "bones": bones_json}


def bake(choreo: dict, geo: dict) -> dict:
    """Every clip of a choreography, as GeckoLib's {"animation.<model>.<clip>": clip}."""
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}
    unknown = {b for c in choreo["clips"].values() for k in c.get("keys", []) for b in k.get("pose", {})}
    unknown |= {b for c in choreo["clips"].values() for part in ("tracks", "waves") for b in c.get(part, {})}
    unknown |= set(choreo.get("springs", {})) | set(choreo.get("hangs", {})) | set(choreo.get("steady", {}))
    unknown -= set(parents)
    if unknown:
        raise SystemExit(f"bones not in the model: {sorted(unknown)}")
    fps = choreo.get("fps", 20)
    return {f"animation.{choreo['model']}.{name}": bake_clip(name, clip, choreo.get("springs", {}), parents, fps,
                                                                 choreo.get("hangs", {}), geo, choreo.get("steady"))
            for name, clip in choreo["clips"].items()}


def ground_report(geo: dict, anims: dict, tolerance: float = 1.0) -> list[str]:
    """Each baked clip's lowest point over its frames against the rest pose's, model pixels: below 0 it sinks into the
    ground, above 0 it floats. Clips past ``tolerance`` either way are marked."""
    from geo_preview import extent, keyframe
    floor = extent(geo, {})[0]
    lines = []
    for name, clip in anims.items():
        lows = []
        for t in np.arange(0.0, float(clip.get("animation_length", 0.0)) + 1e-6, 0.05):
            pose = {b: {k: keyframe(ch.get(k), t) or REST[k] for k in ("rotation", "position")}
                    for b, ch in clip.get("bones", {}).items()}
            lows.append((extent(geo, pose)[0] - floor, float(t)))
        (lo, t_lo), (hi, t_hi) = min(lows), max(lows)
        mark = "  <- off the floor" if lo < -tolerance or hi > tolerance else ""
        lines.append(f"{name.split('.')[-1]:20s} sinks {lo:7.2f} at {t_lo:5.2f} s   floats {hi:7.2f} at {t_hi:5.2f} s{mark}")
    return lines


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("choreo", help="the choreography (with --ground: the baked .animation.json)")
    ap.add_argument("model")
    ap.add_argument("out", nargs="?")
    ap.add_argument("--ground", action="store_true", help="report each baked clip's lowest point instead of baking")
    args = ap.parse_args()
    with open(args.choreo) as f:
        choreo = json.load(f)
    with open(args.model) as f:
        geo = json.load(f)["minecraft:geometry"][0]
    if args.ground:
        print("\n".join(ground_report(geo, choreo["animations"])))
        return
    if not args.out:
        ap.error("the output .animation.json is needed to bake")
    with open(args.out, "w") as f:
        json.dump({"format_version": "1.8.0", "animations": bake(choreo, geo)}, f, indent=1)
    print("wrote", args.out)


if __name__ == "__main__":
    main()
