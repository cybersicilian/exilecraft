#!/usr/bin/env python3
"""Audit baked GeckoLib clips for motion that reads wrong: sliding feet, pops, weightless blows, sinking, bad joints,
lost balance, and idles and walks that feel as if from another engine (Ian, 2026-12-09: "audit animations as well and
make sure everything is cohesive and fluid and 'realistic'").

    python3 tools/textures/anim_audit.py [--only MODEL ...] [--json OUT] [--md OUT] [--clips N]

Reads every model with a baked ``.animation.json`` in the mods (bosses, shots, adds and Exile Core's creature remodels,
``MODEL_ROOTS``) and poses it frame by frame at 20 fps with ``geo_preview``'s maths (``transforms``, ``rot``,
``affine``; ``anim.rots`` for a channel's turns), so what is measured is what the game draws. ``sample`` is
``geo_preview.keyframe``'s linear rule over a whole channel at once. Bones the game hides are left out: ``bosses.HIDDEN``,
the viewer's revealed bones, stumps and crack shells, and any bone a clip scales to nothing. Per clip:

``DESIGNED`` names clips that break a check on purpose (a dancer's glide, a whip in a frame): reported as ``meant``,
not scored. Per clip:

- **slide**: a foot or hand (a limb's end: ``LIMB`` names; shots have none) planted within 0.5 px of the
  floor drifts more than 1.5 px while it stays down. In a walk loop a planted foot must instead travel back at the
  entity's own speed (a mob on the ground covers 44 x speed² blocks a second, speed its ``MOVEMENT_SPEED`` attribute
  at a navigation modifier of 1, since ``Mob.setSpeed`` also sets its input; over the renderer's scale), and a stride
  more than half again or a third short of it skates. Legs a client IK plants (``IK_LEGS``) are left out.
- **pop**: a bone's turn that flips its Euler reading in one frame (more than 150 degrees between keys under 0.15 s
  apart: GeckoLib lerps the long way round), that jolts out and back (the frame sits more than 15 degrees off the
  midway of its neighbours, three quarters of its own step), or that snaps (over 1200 degrees/s, four times either
  neighbour); a moved bone that jolts likewise (3 px). **seam**: a loop's last frame more than 8 degrees or 1 px from
  its first. **start**: a clip's first frame more than 45 degrees from idle's (``CutBlend`` eases it; a long ease is
  still a sweep).
- **weight**: an attack (``ATTACK`` names, or a mark that ``IMPACT`` words) whose impact (its mark, else the fastest
  limb end's top speed) comes before 0.3 s, whose striking limb is not drawn back first, that carries on through the
  impact (no sharp stop or hold), or that ends within 0.2 s of it or freezes there (stops dead).
- **ground**: sinks more than 4 px (``boss_audit.UNDER`` clips go under on purpose), or floats over 4 px most of a clip
  that is not ``AERIAL`` (a choreo's ``aloft`` puts a hanging or flying boss's floor that far under its rest pose, and
  it never floats). **joint**: a knee or elbow (``JOINT`` names) bent past straight the wrong way by over 10
  degrees, or folded past 170. **balance**: the centre of mass (cube volumes) more than 2 px outside the hull of what
  touches the floor for 0.3 s or more, in a clip that is not a fall or a lunge (0.5 s and 4 px in a walk), for a model
  that stands balanced at rest.

Per model (**cohesion**, against the bosses' median): idle breathing period and amplitude (the upper body's height),
walk cadence over body size (a stride's beat times the root of its height in blocks), and the share of big moves (over
25 degrees) eased linearly, from a choreography's keys or a draft's sparse keyframes.

``--json`` writes everything for ``boss_audit.py --anim`` and ``geo_viewer/build_index.py --anim``; ``--md`` writes the
tables for ``docs/bosses/audit-<date>.md``. Reads only.
"""
from __future__ import annotations

import argparse
import json
import math
import re
import sys
from dataclasses import asdict, dataclass, field
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE / "geo_viewer"))
from anim import rots  # noqa: E402
from geo_preview import affine, rot, transforms  # noqa: E402
import boss_audit  # noqa: E402
from build_index import viewer_cfg  # noqa: E402

ROOT = HERE.parents[1]
MODEL_ROOTS = [(boss_audit.ASSETS, ""), (ROOT / "mods/exile-core/src/main/resources/assets/exile_core", "remodel/")]
DRAFTS = HERE / "boss_drafts"
JAVA = ROOT / "mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier"
FPS = 20
DT = 1.0 / FPS

LIMB = re.compile(r"foot|feet|hoof|paw|toe|hand|fist|claw|talon|tibia|shin|leg|spade")
NOT_LIMB = re.compile(r"wheel|tread|track|fuzz|glint|band|rivet|patina|flash|sleeve|_ram$|mesh|vein|stump|crack|wing")
JOINT = re.compile(r"shin|tibia|calf|lower_leg|forearm|lower_arm|_fore$")
ARMISH = re.compile(r"forearm|lower_arm|_fore$")
HIDE = re.compile(r"_stump$|_crack\d*$")
LOCO = re.compile(r"walk|run|stride|crawl|hobble|crutch|trot|gallop|march|scuttle|skitter|creep|drag|stalk|prowl|lope"
                  r"|amble|patrol|chase|trail")
ATTACK = re.compile(r"slam|strike|swing|smash|stomp|stamp|bite|swipe|lunge|ram|pound|punch|slash|reap|cleave|clap"
                    r"|sweep|throw|hurl|spit|rake|pierce|stab|thrust|kick|bash|crush|maul|pummel|snap|chop|hack|gore"
                    r"|butt|toss|flail|lash|whip|scythe|axe|hammer|jab|uppercut|grab|seize")
IMPACT = re.compile(r"\b(lands?|hits?|impact|strikes?|struck|slams?|claps?|bites?|comes? down|crash|smash|leaves|fires?"
                    r"|stamps?|stomps?|rakes?|crush|snaps?|reaped|the hit|meets?|shut)\b", re.I)
AERIAL = re.compile(r"hop|leap|jump|fly|flight|hover|soar|glide|swoop|launch|rise|float|air|vault|pounce|bounce|toss"
                    r"|thrown|lift|hang|swing_in|ascend|orbit|spin")
FALLING = re.compile(r"fall|topple|death|die|dive|collapse|stagger|knock|tumble|trip|leap|jump|hop|lunge|charge|throw"
                     r"|downed|prone|summon|rise|wake|kneel|push_up|stun|flip|roll|bound|climb|return|rear|vault|pounce")
NOT_ATTACK = re.compile(r"windup|wind_up|tell|held|hold|aim|ready|brace|summon|death|land|fallen|wake|rise|idle|stun"
                        r"|dazed|recover")
# (model, clip): the checks it breaks on purpose, and why; reported, not scored.
OOZE_RIND = "a face rind slides its height into the ground to open the gape (ooze_regent_rig.py); the body stays on the floor"
"""Why the Ooze Regent's gapes read as a sink (#3138): measured without the rinds, these clips keep the body up."""
DESIGNED: dict[tuple[str, str], tuple[set[str], str]] = {
    ("vohr_ym_terat", "walk"): ({"slide"}, "pas de bourrée couru: she glides over the boards on pointe"),
    ("vohr_ym_terat", "sweep_held"): ({"pop"}, "the held sweep whips round into second in a frame"),
    ("vohr_ym_terat", "lights_out"): ({"pop"}, "the music-box turn: her body snaps on ahead each quarter"),
    ("gale_orrery", "crackle"): ({"pop"}, "lightning: the bolts flicker frame to frame"),
    ("ooze_regent", "gape_open"): ({"ground"}, OOZE_RIND),
    ("ooze_regent", "gape_two"): ({"ground"}, OOZE_RIND),
    ("ooze_regent", "clench"): ({"ground"}, OOZE_RIND),
    ("ooze_regent", "clench_two"): ({"ground"}, OOZE_RIND),
    ("ooze_regent", "half_clench_front"): ({"ground"}, OOZE_RIND),
    ("ooze_regent", "half_clench_back"): ({"ground"}, OOZE_RIND),
    ("ooze_regent", "subsume"): ({"ground"}, OOZE_RIND),
    ("ooze_regent", "expel"): ({"ground"}, OOZE_RIND),
    ("ooze_regent", "drink"): ({"ground"}, "the Drink: it sinks under its island on purpose"),
}
IK_LEGS = {"splinter_matriarch": re.compile(r"^leg_"), "splinterling": re.compile(r"^leg_")}  # client/legs/LegIk
CHECKS = ["slide", "pop", "seam", "start", "weight", "ground", "joint", "balance"]
# A finding's size over this is one unit of a clip's score (the worst clips are ranked by the sum).
UNIT = {"slide": 3.0, "pop": 30.0, "seam": 15.0, "start": 120.0, "weight": 1.0, "ground": 8.0, "joint": 20.0,
        "balance": 4.0}


@dataclass
class Finding:
    check: str
    kind: str  # e.g. drift, skate, flip, jolt, snap, short_windup, no_draw, soft, dead, sink, float, hyper, fold
    t: float
    bone: str
    value: float
    note: str = ""


@dataclass
class ClipReport:
    length: float
    loop: str
    findings: list[Finding] = field(default_factory=list)
    score: float = 0.0


# --- posing -----------------------------------------------------------------------------------------------------


def sample(channel, ts: np.ndarray, rest: list[float]) -> np.ndarray | None:
    """A channel's values at ts, (len(ts), 3): ``geo_preview.keyframe``'s linear rule, held before the first key and
    after the last; None when the clip leaves the channel alone."""
    if channel is None:
        return None
    if isinstance(channel, list) or (isinstance(channel, dict) and "vector" in channel):
        v = channel if isinstance(channel, list) else channel["vector"]
        return np.repeat(np.array([[float(c) if not isinstance(c, str) else 0.0 for c in v]]), len(ts), 0)
    keys = sorted((float(k), v) for k, v in channel.items())

    def vec(v):
        v = v.get("post", v.get("vector", v)) if isinstance(v, dict) else v
        if isinstance(v, dict):
            v = v.get("vector", rest)
        return [float(c) if not isinstance(c, str) else 0.0 for c in v]

    kt = np.array([k for k, _ in keys])
    kv = np.array([vec(v) for _, v in keys])
    return np.stack([np.interp(ts, kt, kv[:, a]) for a in range(3)], 1)


@dataclass
class Model:
    name: str
    kind: str
    geo: dict
    clips: dict
    parents: dict[str, str | None]
    hidden: set[str]
    local: dict[str, np.ndarray]  # bone: its cubes' corners (8 each) in its own space, (k, 4)
    floor: float = 0.0
    height: float = 1.0
    ends: list[str] = field(default_factory=list)  # limb ends: each the top of a chain, the floor met by its subtree
    subtree: dict[str, list[str]] = field(default_factory=dict)
    choreo: dict = field(default_factory=dict)
    speed: float | None = None  # px/s a walk's planted foot must travel back
    scale: float = 1.0
    bones: dict[str, dict] = field(default_factory=dict)
    order: list[str] = field(default_factory=list)  # parents before children
    vol: dict[str, np.ndarray] = field(default_factory=dict)  # bone: each cube's volume


def chain_of(parents: dict[str, str | None], bone: str) -> list[str]:
    out = []
    while bone is not None:
        out.append(bone)
        bone = parents.get(bone)
    return out


def descendants(parents: dict[str, str | None], bone: str) -> list[str]:
    out, todo = [], [bone]
    while todo:
        b = todo.pop()
        out.append(b)
        todo += [c for c, p in parents.items() if p == b]
    return out


def load(name: str, kind: str, geo: dict, clips: dict, hidden: set[str]) -> Model:
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}
    gone = set()
    for b in parents:
        if b in hidden or HIDE.search(b):
            gone |= set(descendants(parents, b))
    local = {}
    for b in geo["bones"]:
        pts = []
        for c in b.get("cubes", []):
            (x0, y0, z0), (w, h, d) = c["origin"], c["size"]
            cs = np.array([[x, y, z, 1.0] for x in (x0, x0 + w) for y in (y0, y0 + h) for z in (z0, z0 + d)])
            if "rotation" in c:
                cs = (affine(c.get("pivot", [0, 0, 0]), rot(*c["rotation"])) @ cs.T).T
            pts.append(cs)
        if pts and b["name"] not in gone:
            local[b["name"]] = np.concatenate(pts)
    m = Model(name, kind, geo, clips, parents, gone, local)
    m.bones = {b["name"]: b for b in geo["bones"]}
    m.order = sorted(parents, key=lambda b: len(chain_of(parents, b)))
    m.vol = {b["name"]: np.array([max(float(np.prod(c["size"])), 1e-3) for c in b.get("cubes", [])])
             for b in geo["bones"] if b["name"] in local}
    rest = world_corners(m, transforms(geo, {}))
    ys = np.concatenate([p[:, 1] for p in rest.values()]) if rest else np.zeros(1)
    m.floor, m.height = float(ys.min()), float(max(ys.max() - ys.min(), 1.0))
    m.subtree = {b: [d for d in descendants(parents, b) if d in local] for b in parents}
    ik = IK_LEGS.get(name)
    cand = {b for b in parents if LIMB.search(b) and not NOT_LIMB.search(b) and b not in gone and m.subtree[b]
            and not (ik and ik.search(b)) and kind != "shot"}

    def top(b):
        p = parents[b]
        while p is not None:
            if p in cand:
                return False
            p = parents[p]
        return True

    m.ends = sorted(b for b in cand if top(b))
    return m


def world_corners(m: Model, mats: dict[str, np.ndarray]) -> dict[str, np.ndarray]:
    return {b: (mats[b] @ c.T).T[:, :3] for b, c in m.local.items()}


@dataclass
class Posed:
    ts: np.ndarray
    corners: dict[str, np.ndarray]  # bone: (n, k, 3) world corners
    vis: dict[str, np.ndarray]  # bone: (n,) shown
    rot: dict[str, np.ndarray]  # bone: (n, 3) keyed rotation (degrees, rest left out)
    pos: dict[str, np.ndarray]
    turn: dict[str, np.ndarray]  # bone: (n, 3, 3) its local turn, rest included
    gone: set[str] = field(default_factory=set)  # bones the clip plays without (a wounded gait's broken shins)


def world(m: Model, rot_: dict[str, np.ndarray], pos_: dict[str, np.ndarray], n: int,
          scl_: dict[str, np.ndarray] | None = None) -> dict[str, np.ndarray]:
    """Each bone's model-space matrix over n frames, (n, 4, 4): ``geo_preview.transforms`` over every frame at once
    (``anim.rots`` is ``geo_preview.rot`` for a stack of turns; ``--verify`` checks the two agree). ``scl_`` is each
    bone's keyed scale, about its pivot as GeckoLib scales it, so what hangs from a shrunk bone is drawn in with it
    (Vohr's fallen mask under her thinned shadow read 43 px under the floor without it, #2962)."""
    out: dict[str, np.ndarray] = {}
    for b in m.order:
        bone = m.bones[b]
        piv = np.array(bone.get("pivot", [0, 0, 0]), float)
        r = rots(np.array(bone.get("rotation", [0, 0, 0]), float) + (rot_[b] if b in rot_ else np.zeros((n, 3))))
        if scl_ and b in scl_:
            r = r * scl_[b][:, None, :]
        local = np.repeat(np.eye(4)[None], n, 0)
        local[:, :3, :3] = r
        local[:, :3, 3] = piv - r @ piv + (pos_[b] if b in pos_ else 0.0)
        parent = m.parents[b]
        out[b] = out[parent] @ local if parent in out else local
    return out


def broken(m: Model, name: str) -> set[str]:
    """A wounded gait plays once a shin has broken off: that shin and what hangs from it are gone (kneel.py, gait.py)."""
    if not boss_audit.GAIT.match(name):
        return set()
    sides = [s for s in ("left", "right") if name.endswith("_" + s)] or ["left", "right"]
    return {d for b in m.parents if any(b == f"{s}_shin" for s in sides) for d in descendants(m.parents, b)}


def pose(m: Model, clip: dict, name: str = "", scaled: bool = True) -> Posed:
    length = float(clip.get("animation_length", 0.0))
    n = max(2, int(round(length * FPS)) + 1)
    ts = np.minimum(np.arange(n) * DT, length)
    chans = clip.get("bones", {})
    rot_, pos_, scl = {}, {}, {}
    for b, ch in chans.items():
        if b not in m.parents:
            continue
        for kind, store, rest in (("rotation", rot_, [0, 0, 0]), ("position", pos_, [0, 0, 0]),
                                  ("scale", scl, [1, 1, 1])):
            v = sample(ch.get(kind), ts, rest)
            if v is not None:
                store[b] = v
    shrunk = {b: np.abs(v).min(1) < 0.05 for b, v in scl.items()}
    vis = {}
    for b in m.local:
        hide = np.zeros(n, bool)
        p: str | None = b
        while p is not None:
            if p in shrunk:
                hide |= shrunk[p]
            p = m.parents[p]
        vis[b] = ~hide
    mats = world(m, rot_, pos_, n, scl if scaled else None)
    corners = {b: np.einsum("nij,kj->nki", mats[b], c)[..., :3] for b, c in m.local.items()}
    rest = {b["name"]: np.array(b.get("rotation", [0, 0, 0]), float) for b in m.geo["bones"]}
    turn = {b: rots(rest[b] + v) for b, v in rot_.items()}
    gone = broken(m, name)
    for b in gone & set(vis):
        vis[b] = np.zeros(n, bool)
    return Posed(ts, corners, vis, rot_, pos_, turn, gone)


def angle(a: np.ndarray, b: np.ndarray) -> np.ndarray:
    """Degrees between rotation matrices, (..., 3, 3) each."""
    tr = np.einsum("...ji,...ji->...", a, b)
    return np.degrees(np.arccos(np.clip((tr - 1.0) / 2.0, -1.0, 1.0)))


def lowest(p: Posed, bones: list[str], i: int | slice = slice(None)) -> np.ndarray:
    """Each frame's lowest shown corner height among bones, (n,) (inf where none show)."""
    ys = [np.where(p.vis[b][:, None], p.corners[b][..., 1], np.inf) for b in bones if b in p.corners]
    return np.min(np.concatenate(ys, 1), 1)[i] if ys else np.full(len(p.ts), np.inf)[i]


# --- per-clip checks --------------------------------------------------------------------------------------------


def spans(mask: np.ndarray, loop: bool) -> list[tuple[int, int]]:
    """Runs of True as (start, end exclusive); a loop's run over its seam is one run, its end past n."""
    n, out, i = len(mask), [], 0
    while i < n:
        if mask[i]:
            j = i
            while j < n and mask[j]:
                j += 1
            out.append((i, j))
            i = j
        else:
            i += 1
    if loop and len(out) > 1 and out[0][0] == 0 and out[-1][1] == n:
        out = [(out[-1][0], n + out[0][1])] + out[1:-1]
    return out


def slide(m: Model, p: Posed, name: str, loop: bool) -> list[Finding]:
    out, n = [], len(p.ts)
    if boss_audit.UNDER.search(name):
        return out
    walk = bool(LOCO.search(name)) and loop
    for end in m.ends:
        if end in p.gone:
            continue
        bones = m.subtree[end]
        pts = np.concatenate([np.where(p.vis[b][:, None, None], p.corners[b], np.inf) for b in bones], 1)
        low = pts[..., 1].min(1)
        for a, b in spans((low < m.floor + 0.5) & (low > m.floor - 4.0), loop):
            if b - a < 3:
                continue
            idx = [k % n for k in range(a, b)]
            if loop and b > n:  # the frames past the seam repeat its first: skip the duplicate frame
                idx = [k for k in idx[: n - a]] + [k for k in range(1, b - n)]
            corner = int(np.argmin(pts[idx[0], :, 1]))
            # The corner followed is one that bears: of those that stay on the floor the whole time, the stillest. The
            # lowest corner of the first frame alone can be a shin's, which reaches the floor inside the boot and
            # swings as the knee folds over a sole that never moves (#3151).
            run = pts[idx]
            down = np.nonzero(np.isfinite(run[..., 1]).all(0) & (run[..., 1] < m.floor + 0.5).all(0))[0]
            if len(down):
                moved = np.linalg.norm(run[:, down][..., [0, 2]] - run[0, down][:, [0, 2]], axis=2).max(0)
                corner = int(down[int(np.argmin(moved))])
            path = pts[idx, corner][:, [0, 2]]
            if not np.isfinite(path).all():
                continue
            if walk:
                v = np.diff(path, axis=0) * FPS
                back, side = float(v[:, 1].mean()), float(np.abs(path[:, 0] - path[0, 0]).max())
                if m.speed and re.search(r"walk|run", name):
                    ratio = back / m.speed
                    if not 0.67 <= ratio <= 1.5:
                        out.append(Finding("slide", "skate", float(p.ts[idx[0]]), end, round(abs(1 - ratio) * 100, 0),
                                           f"planted foot travels {back:.1f} px/s, the body {m.speed:.1f}"))
                if side > 2.0:
                    out.append(Finding("slide", "drift", float(p.ts[idx[0]]), end, round(side, 2), "sideways"))
            else:
                drift = float(np.linalg.norm(path - path[0], axis=1).max())
                if drift > 1.5:
                    out.append(Finding("slide", "drift", float(p.ts[idx[0]]), end, round(drift, 2),
                                       f"planted {len(idx) * DT:.2f} s"))
    return out


def quat(r: np.ndarray) -> np.ndarray:
    """(n, 3, 3) to (n, 4) unit quaternions (w, x, y, z), signs made continuous."""
    w = np.sqrt(np.maximum(0.0, 1 + r[:, 0, 0] + r[:, 1, 1] + r[:, 2, 2])) / 2
    x = np.sqrt(np.maximum(0.0, 1 + r[:, 0, 0] - r[:, 1, 1] - r[:, 2, 2])) / 2 * np.sign(r[:, 2, 1] - r[:, 1, 2])
    y = np.sqrt(np.maximum(0.0, 1 - r[:, 0, 0] + r[:, 1, 1] - r[:, 2, 2])) / 2 * np.sign(r[:, 0, 2] - r[:, 2, 0])
    z = np.sqrt(np.maximum(0.0, 1 - r[:, 0, 0] - r[:, 1, 1] + r[:, 2, 2])) / 2 * np.sign(r[:, 1, 0] - r[:, 0, 1])
    q = np.stack([w, x, y, z], 1)
    q /= np.linalg.norm(q, axis=1, keepdims=True)
    flip = np.concatenate([[1.0], np.where((q[1:] * q[:-1]).sum(1) < 0, -1.0, 1.0)])
    return q * np.cumprod(flip)[:, None]


def pops(m: Model, p: Posed, clip: dict) -> list[Finding]:
    out = []
    for b, ch in clip.get("bones", {}).items():
        if b in m.hidden or b not in m.parents:
            continue
        rc = ch.get("rotation")
        if isinstance(rc, dict) and "vector" not in rc and len(rc) > 1:  # flips, read off the keys themselves
            keys = sorted((float(k), v) for k, v in rc.items())
            for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
                v0 = v0.get("post", v0.get("vector")) if isinstance(v0, dict) else v0
                v1 = v1.get("post", v1.get("vector")) if isinstance(v1, dict) else v1
                if t1 - t0 < 0.15 and isinstance(v0, list) and isinstance(v1, list):
                    jump = max(abs(float(a) - float(c)) for a, c in zip(v0, v1) if not isinstance(a, str))
                    if jump > 150:
                        same = float(angle(*rots(np.array([v0, v1], float)))) < 40
                        out.append(Finding("pop", "flip" if same else "whip", t0, b, round(jump, 1),
                                           "Euler reading flips: lerps the long way" if same
                                           else f"turns {jump:.0f} degrees in {t1 - t0:.2f} s"))
        if b in p.turn:
            q = quat(p.turn[b])
            step = np.degrees(2 * np.arccos(np.clip(np.abs((q[1:] * q[:-1]).sum(1)), 0, 1)))
            mid = q[:-2] + q[2:]
            mid /= np.maximum(np.linalg.norm(mid, axis=1, keepdims=True), 1e-9)
            dev = np.degrees(2 * np.arccos(np.clip(np.abs((mid * q[1:-1]).sum(1)), 0, 1)))
            big = np.maximum(step[:-1], step[1:])
            for i in np.nonzero((dev > 15) & (dev > 0.75 * big))[0]:
                out.append(Finding("pop", "jolt", float(p.ts[i + 1]), b, round(float(dev[i]), 1), "out and back in a frame"))
            for i in range(1, len(step) - 1):
                if step[i] * FPS > 1200 and step[i] > 4 * max(step[i - 1], step[i + 1], 1.0):
                    out.append(Finding("pop", "snap", float(p.ts[i]), b, round(float(step[i]), 1),
                                       f"{step[i] * FPS:.0f} deg/s in one frame"))
        if b in p.pos and len(p.ts) > 2:
            v = p.pos[b]
            dev = np.linalg.norm(v[1:-1] - (v[:-2] + v[2:]) / 2, axis=1)
            big = np.maximum(np.linalg.norm(np.diff(v, axis=0), axis=1)[:-1], np.linalg.norm(np.diff(v, axis=0), axis=1)[1:])
            for i in np.nonzero((dev > 3) & (dev > 0.75 * big))[0]:
                out.append(Finding("pop", "jolt", float(p.ts[i + 1]), b, round(float(dev[i]) * 10, 1), "moves out and back"))
    return merge_runs(out)


def merge_runs(fs: list[Finding]) -> list[Finding]:
    """One finding per bone and kind for a run of frames in a row (the worst of the run)."""
    fs = sorted(fs, key=lambda f: (f.check, f.kind, f.bone, f.t))
    out: list[Finding] = []
    seen = -1.0  # the last frame of the run the last finding heads
    for f in fs:
        last = out[-1] if out else None
        if last and (last.check, last.kind, last.bone) == (f.check, f.kind, f.bone) and f.t - seen <= 0.11:
            seen = f.t
            if f.value > last.value:
                last.value, last.t = f.value, f.t
            continue
        seen = f.t
        out.append(f)
    return out


def seam_and_start(m: Model, p: Posed, name: str, loop: bool, idle: Posed | None) -> list[Finding]:
    out = []
    if loop:
        worst = max(((float(angle(r[-1], r[0])), b) for b, r in p.turn.items() if b not in m.hidden), default=(0.0, ""))
        moved = max(((float(np.linalg.norm(v[-1] - v[0])), b) for b, v in p.pos.items() if b not in m.hidden),
                    default=(0.0, ""))
        if worst[0] > 8:
            out.append(Finding("seam", "turn", float(p.ts[-1]), worst[1], round(worst[0], 1), "last frame off the first"))
        if moved[0] > 1:
            out.append(Finding("seam", "move", float(p.ts[-1]), moved[1], round(moved[0] * 10, 1),
                               f"{moved[0]:.1f} px off the first"))
    if idle is not None and name != "idle":
        rest = {b["name"]: np.array(b.get("rotation", [0, 0, 0]), float) for b in m.geo["bones"]}
        gap = []
        for b in (set(p.turn) | set(idle.turn)) - m.hidden:
            a = p.turn[b][0] if b in p.turn else rots(rest[b][None])[0]
            c = idle.turn[b][0] if b in idle.turn else rots(rest[b][None])[0]
            gap.append((float(angle(a, c)), b))
        worst = max(gap, default=(0.0, ""))
        if worst[0] > 45:
            out.append(Finding("start", "from_idle", 0.0, worst[1], round(worst[0], 1), "first frame far from idle's"))
    return out


def tip_speed(p: Posed, bones: list[str]) -> tuple[np.ndarray, str, np.ndarray]:
    """The fastest corner of each bone: (n-1,) speed px/s of the fastest bone's fastest corner, its name, and its path."""
    best = (np.zeros(len(p.ts) - 1), "", np.zeros((len(p.ts), 3)))
    for b in bones:
        c = p.corners[b]
        sp = np.linalg.norm(np.diff(c, axis=0), axis=2) * FPS  # (n-1, k)
        k = int(np.unravel_index(np.argmax(sp), sp.shape)[1])
        if sp[:, k].max() > best[0].max():
            best = (sp[:, k], b, c[:, k])
    return best


def weight(m: Model, p: Posed, name: str, clip: dict, marks: list[dict]) -> list[Finding]:
    hit = next((mk for mk in marks if IMPACT.search(str(mk.get("note", mk.get("label", ""))))), None)
    if not (hit or ATTACK.search(name)) or boss_audit.GAIT.match(name) or len(p.ts) < 4 or NOT_ATTACK.search(name):
        return []
    length = float(p.ts[-1])
    loose = {d for b in list(m.choreo.get("hangs", {})) + list(m.choreo.get("springs", {})) if b in m.parents
             for d in descendants(m.parents, b)}  # they swing on through a blow by design
    strikers = [b for b in m.local if b not in m.hidden and b not in loose and b not in p.gone]
    speed, bone, path = tip_speed(p, strikers)
    if not bone:
        return []
    ti = int(round(float(hit["t"]) * FPS)) if hit else int(np.argmax(speed)) + 1
    ti = min(max(ti, 1), len(p.ts) - 1)
    if hit:  # the limb that lands: fastest around the mark
        w = slice(max(0, ti - 3), min(len(p.ts) - 1, ti + 1))
        best = max(((float(np.linalg.norm(np.diff(p.corners[b][w], axis=0), axis=2).max()), b) for b in strikers))
        bone = best[1]
        sp = np.linalg.norm(np.diff(p.corners[bone], axis=0), axis=2) * FPS
        k = int(np.argmax(sp[w].max(0)))
        speed, path = sp[:, k], p.corners[bone][:, k]
    t_hit, out, tag = float(p.ts[ti]), [], ("mark" if hit else "fastest")
    if t_hit < 0.3:
        out.append(Finding("weight", "short_windup", t_hit, bone, round(0.3 - t_hit, 2), f"impact ({tag}) at {t_hit:.2f} s"))
    pre = path[: ti + 1]
    far = int(np.argmax(np.linalg.norm(pre - path[ti], axis=1)))
    draw, strike = float(np.linalg.norm(pre[far] - pre[0])), float(np.linalg.norm(path[ti] - pre[far]))
    if strike > 2 and (far == 0 or draw < max(1.5, 0.12 * strike)):
        out.append(Finding("weight", "no_draw", t_hit, bone, 1.0, f"strikes {strike:.0f} px with no draw-back"))
    before = float(speed[max(0, ti - 2): ti].mean()) if ti > 0 else 0.0
    after = float(speed[ti: ti + 2].mean()) if ti < len(speed) else 0.0
    if before > 20 and after > 0.7 * before:
        out.append(Finding("weight", "soft", t_hit, bone, round(after / before, 2), "carries on through the impact"))
    tail = p.corners[bone][ti:]
    settle = float(max((np.linalg.norm(tail - tail[0], axis=2).max(0)).max(), 0.0)) if len(tail) > 1 else 0.0
    if length - t_hit < 0.2:
        out.append(Finding("weight", "dead", t_hit, bone, round(0.2 - (length - t_hit), 2), "the clip ends on the impact"))
    elif settle < 1.0 and clip.get("loop") != "hold_on_last_frame":
        out.append(Finding("weight", "dead", t_hit, bone, 0.5, "frozen after the impact: no follow-through"))
    return out


def cross2(o, a, b) -> float:
    return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])


def hull(pts: np.ndarray) -> list[tuple[float, float]]:
    """The convex hull of xz points, counter-clockwise (a point or a segment when that is all there is)."""
    ps = sorted({(round(float(x) * 2) / 2, round(float(z) * 2) / 2) for x, z in pts})
    if len(ps) < 3:
        return ps

    def half(seq):
        h: list = []
        for q in seq:
            while len(h) >= 2 and cross2(h[-2], h[-1], q) <= 0:
                h.pop()
            h.append(q)
        return h

    return half(ps)[:-1] + half(ps[::-1])[:-1]


def outside(poly: list[tuple[float, float]], q) -> float:
    """How far q lies outside the convex polygon (or point, or segment), 0 inside."""
    qx, qz = float(q[0]), float(q[1])
    if len(poly) == 1:
        return math.hypot(qx - poly[0][0], qz - poly[0][1])
    segs = list(zip(poly, poly[1:] + poly[:1])) if len(poly) > 2 else [(poly[0], poly[1])]
    if len(poly) > 2 and all(cross2(a, b, (qx, qz)) >= 0 for a, b in segs):
        return 0.0
    best = math.inf
    for (ax, az), (bx, bz) in segs:
        dx, dz = bx - ax, bz - az
        u = min(1.0, max(0.0, ((qx - ax) * dx + (qz - az) * dz) / max(dx * dx + dz * dz, 1e-9)))
        best = min(best, math.hypot(ax + u * dx - qx, az + u * dz - qz))
    return best


def com(m: Model, p: Posed) -> np.ndarray:
    """Each frame's centre of mass, (n, 3): cube centres weighted by their volumes (a rigid turn keeps a volume)."""
    acc, tot = np.zeros((len(p.ts), 3)), np.zeros(len(p.ts))
    for b, c in p.corners.items():
        w = m.vol[b][None, :] * p.vis[b][:, None]
        acc += (w[..., None] * c.reshape(len(p.ts), -1, 8, 3).mean(2)).sum(1)
        tot += w.sum(1)
    return acc / np.maximum(tot, 1e-9)[:, None]


def body(m: Model, p: Posed, name: str, loop: bool, rest_off: float) -> list[Finding]:
    out = []
    low = lowest(p, list(p.corners)) - m.floor
    if not boss_audit.UNDER.search(name) and low.min() < -4:
        i = int(np.argmin(low))
        out.append(Finding("ground", "sink", float(p.ts[i]), "", round(-float(low.min()), 1), "below the floor"))
    if m.kind != "shot" and m.ends and not AERIAL.search(name) and not m.choreo.get("aloft") and (low > 4).mean() > 0.6:
        out.append(Finding("ground", "float", float(p.ts[int(np.argmax(low))]), "", round(float(np.median(low)), 1),
                           f"off the floor {100 * (low > 4).mean():.0f}% of the clip"))
    for b in p.turn:
        if not JOINT.search(b) or b in m.hidden or m.parents.get(b) is None or b not in m.local:
            continue
        bones = {x["name"]: x for x in m.geo["bones"]}
        piv = np.array(bones[b].get("pivot", [0, 0, 0]), float)
        d_p = piv - np.array(bones[m.parents[b]].get("pivot", [0, 0, 0]), float)
        kids = [np.array(m.bones[c].get("pivot", [0, 0, 0]), float) for c, q in m.parents.items() if q == b]
        tip = (max(kids, key=lambda k: float(np.linalg.norm(k - piv))) if kids
               else m.local[b][:, :3].mean(0)) - piv
        if np.linalg.norm(d_p) < 1 or np.linalg.norm(tip) < 1:
            continue
        rest_r = rots(np.array(bones[b].get("rotation", [0, 0, 0]), float)[None])[0]
        d_c = np.einsum("nij,j->ni", p.turn[b], tip)
        c0 = rest_r @ tip
        bend0 = math.degrees(math.acos(np.clip(d_p @ c0 / np.linalg.norm(d_p) / np.linalg.norm(c0), -1, 1)))
        if bend0 <= 20 and abs(d_p[1]) < 0.7 * np.linalg.norm(d_p):
            continue  # straight at rest and not hung down: no telling which way it bends (an insect's, a crab's)
        hinge = np.cross(d_p, c0) if bend0 > 20 else np.array([1.0 if ARMISH.search(b) else -1.0, 0, 0])
        hinge = hinge / max(np.linalg.norm(hinge), 1e-9)
        s = np.degrees(np.arctan2(np.cross(d_p, d_c) @ hinge * 1.0 / np.linalg.norm(d_p), (d_c @ d_p) / np.linalg.norm(d_p)))
        if s.min() < -10:
            i = int(np.argmin(s))
            out.append(Finding("joint", "hyper", float(p.ts[i]), b, round(-float(s[i]), 1), "bent past straight the wrong way"))
        if s.max() > 170:
            i = int(np.argmax(s))
            out.append(Finding("joint", "fold", float(p.ts[i]), b, round(float(s[i]) - 170, 1), "folded past 170"))
    if m.ends and m.kind != "shot" and rest_off <= 2 and not FALLING.search(name):
        walk = bool(LOCO.search(name))
        need, margin = (0.5, max(4.0, 0.06 * m.height)) if walk else (0.3, max(2.0, 0.04 * m.height))
        off, centre, low_all = np.zeros(len(p.ts)), com(m, p), lowest(p, list(p.corners)) - m.floor
        low = {b: np.where(p.vis[b][:, None], c[..., 1], np.inf) < m.floor + 1.0 for b, c in p.corners.items()}
        for i in range(len(p.ts)):
            sup = [p.corners[b][i][low[b][i]][:, [0, 2]] for b in p.corners if low[b][i].any()]
            if sup and abs(low_all[i]) <= 2.0:
                off[i] = outside(hull(np.concatenate(sup)), centre[i, [0, 2]])
        for a, b in spans(off > margin, False):
            if (b - a) * DT >= need:
                i = a + int(np.argmax(off[a:b]))
                out.append(Finding("balance", "tips", float(p.ts[i]), "", round(float(off[i]), 1),
                                   f"centre of mass outside its feet {(b - a) * DT:.2f} s"))
    return out


# --- per-model cohesion ---------------------------------------------------------------------------------------


def breath(m: Model, p: Posed, length: float) -> tuple[float, float]:
    """Idle breathing: (period s, amplitude px) of the upper body's height over the loop."""
    rest = world_corners(m, transforms(m.geo, {}))
    mid = np.median(np.concatenate([c[:, 1] for c in rest.values()]))
    upper = [b for b, c in rest.items() if c[:, 1].mean() > mid] or list(rest)
    ys = np.array([np.mean(np.concatenate([p.corners[b][i][:, 1] for b in upper])) for i in range(len(p.ts))])
    ys = ys[:-1] if len(ys) > 2 else ys
    amp = float(np.ptp(ys) / 2)
    f = np.abs(np.fft.rfft(ys - ys.mean()))
    k = int(np.argmax(f[1:]) + 1) if len(f) > 1 else 1
    return round(length / k, 2), round(amp, 2)


def cadence(m: Model, p: Posed, length: float) -> float | None:
    plants = []
    for end in m.ends:
        low = lowest(p, m.subtree[end]) - m.floor
        plants.append(len([s for s in spans(low < 0.5, True) if s[1] - s[0] >= 2]))
    if not plants or not any(plants) or length <= 0:
        return None
    return float(np.mean([c for c in plants if c]) / length)


def linear_moves(m: Model) -> tuple[int, int]:
    """(big moves eased linearly, big moves): over 25 degrees between keys, from the choreography's keys where it
    keys the clip, else the baked file's own keyframes (a draft's sparse keys play linearly)."""
    lin = big = 0
    keyed = set()
    for cname, c in m.choreo.get("clips", {}).items():
        keys = sorted(c.get("keys", []), key=lambda k: k["t"])
        if keys:
            keyed.add(cname)
        for k0, k1 in zip(keys, keys[1:]):
            for b in set(k0.get("pose", {})) | set(k1.get("pose", {})):
                a, z = (np.array((k.get("pose", {}).get(b) or [0, 0, 0]) if isinstance(k.get("pose", {}).get(b), list)
                                 else (k.get("pose", {}).get(b) or {}).get("rotation", [0, 0, 0]), float) for k in (k0, k1))
                if np.abs(z - a).max() > 25:
                    big += 1
                    lin += k1.get("ease", "in_out") == "linear" and k1["t"] - k0["t"] >= 0.15
    for full, c in m.clips.items():
        if full.split(".")[-1] in keyed:
            continue
        for ch in c.get("bones", {}).values():
            r = ch.get("rotation")
            if not isinstance(r, dict) or "vector" in r:
                continue
            keys = sorted((float(t), v.get("post", v.get("vector")) if isinstance(v, dict) else v) for t, v in r.items())
            for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
                if isinstance(v0, list) and isinstance(v1, list) and \
                        max(abs(float(a) - float(z)) for a, z in zip(v0, v1) if not isinstance(a, str)) > 25:
                    big += 1
                    lin += t1 - t0 > 0.12
    return lin, big


# --- discovery and the run ------------------------------------------------------------------------------------


def speeds() -> dict[str, tuple[float, float]]:
    """model: (MOVEMENT_SPEED attribute, renderer scale), read off the Java where it is a literal or a constant."""
    out: dict[str, tuple[float, float]] = {}
    snake = lambda s: re.sub(r"(?<!^)(?=[A-Z])", "_", s).lower()
    for f in JAVA.rglob("*Entity.java"):
        text = f.read_text()
        hit = re.search(r"MOVEMENT_SPEED,\s*([\w.]+)\)", text)
        if not hit:
            continue
        v = hit.group(1)
        if not re.match(r"[\d.]+$", v):
            c = re.search(rf"\b{re.escape(v)}\s*=\s*([\d.]+)F?", text)
            v = c.group(1) if c else ""
        if v:
            out[snake(f.name[: -len("Entity.java")])] = (float(v), 1.0)
    client = (JAVA / "client/FrontierClient.java").read_text() if (JAVA / "client/FrontierClient.java").exists() else ""
    for model in list(out):
        camel = "".join(w.title() for w in model.split("_"))
        hit = re.search(rf"new {camel}GeoModel\(\)[^;]*?withScale\(([\d.]+)F?\)", client, re.S)
        if hit:
            out[model] = (out[model][0], float(hit.group(1)))
    return out


def models(only: set[str]) -> list[tuple[str, str, Path, Path]]:
    data = boss_audit.BOSS_DATA
    shots = {m for ms in {**data["SHOTS"], **boss_audit.OTHER_SHOTS}.values() for m in ms}
    adds = {m for ms in data["BOSSES"].values() for m in ms[1:]}
    out = []
    for assets, sub in MODEL_ROOTS:
        for geo in sorted((assets / "geo/entity" / sub).glob("*.geo.json")):
            stem = geo.name[: -len(".geo.json")]
            anim = assets / "animations/entity" / sub / f"{stem}.animation.json"
            if not anim.exists() or (only and stem not in only):
                continue
            kind = ("creature" if sub else "shot" if stem in shots else "add" if stem in adds
                    else "boss" if stem in data["BOSSES"] or stem in boss_audit.ROSTER else "creature")
            out.append((stem, kind, geo, anim))
    return out


def audit_model(stem: str, kind: str, geo_path: Path, anim_path: Path, hidden: set[str], speed) -> dict:
    geo = json.loads(geo_path.read_text())["minecraft:geometry"][0]
    clips = json.loads(anim_path.read_text()).get("animations", {})
    m = load(stem, kind, geo, clips, hidden)
    cp = DRAFTS / f"{stem}.choreo.json"
    m.choreo = json.loads(cp.read_text()) if cp.exists() else {}
    # A boss that hangs or flies names in its choreo the px its lowest point is held over the floor at rest ("aloft"):
    # its floor lies that far under its rest pose, not at it.
    m.floor -= float(m.choreo.get("aloft", 0.0))
    if speed:
        m.speed = 44.05 * speed[0] ** 2 * 16.0 / speed[1]  # Mob.setSpeed feeds zza = speed: 2.2 x speed² a tick
    short = {k.split(".")[-1]: v for k, v in clips.items()}
    posed = {c: pose(m, v, c) for c, v in short.items()}
    idle_name = "idle" if "idle" in short else next((c for c in short if "idle" in c and short[c].get("loop") is True), None)
    idle = posed.get(idle_name) if idle_name else None
    rest_off = 0.0
    if m.ends and idle is not None:
        sup = np.concatenate([c[0] for c in idle.corners.values()])
        sup = sup[sup[:, 1] < m.floor + 1.0][:, [0, 2]]
        rest_off = outside(hull(sup), com(m, idle)[0, [0, 2]]) if len(sup) else 0.0
    reports: dict[str, ClipReport] = {}
    for c, clip in short.items():
        p, loop = posed[c], clip.get("loop") is True
        marks = m.choreo.get("clips", {}).get(c, {}).get("marks", [])
        if isinstance(marks, dict):  # {"ring": [from, to]}: a ring that lands at its start (kneel.py, gait.py)
            marks = [{"t": v[0], "note": f"{k} lands"} for k, v in marks.items() if isinstance(v, list) and v]
        fs = (slide(m, p, c, loop) + pops(m, p, clip) + seam_and_start(m, p, c, loop, idle)
              + weight(m, p, c, clip, marks) + body(m, p, c, loop, rest_off))
        r = ClipReport(float(clip.get("animation_length", 0)), str(clip.get("loop", False)), fs)
        meant, why = DESIGNED.get((stem, c), (set(), ""))
        for f in fs:
            if f.check in meant and f.kind != "flip":  # a flip is never meant: it spins the long way round
                f.note, f.kind = why, "meant"
        r.score = round(sum(min(f.value / UNIT[f.check], 5.0) for f in fs if f.check != "start" and f.kind != "meant"), 2)
        reports[c] = r
    walk = next((c for c in ("walk", "stride", "crawl") if c in short and short[c].get("loop") is True), None)
    lin, big = linear_moves(m)
    cohesion = {"height_px": round(m.height, 1), "scale": speed[1] if speed else 1.0,
                "idle": breath(m, idle, float(short[idle_name]["animation_length"])) if idle is not None else None,
                "cadence": round(cadence(m, posed[walk], float(short[walk]["animation_length"])) or 0, 3) if walk and m.ends else None,
                "linear": [lin, big], "speed_px_s": round(m.speed, 1) if m.speed else None, "ends": m.ends,
                "rest_off": round(rest_off, 1)}
    counts = {k: sum(1 for r in reports.values() for f in r.findings if f.check == k and f.kind != "meant") for k in CHECKS}
    return {"kind": kind, "clips": {c: {**asdict(r), "findings": [asdict(f) for f in r.findings]} for c, r in reports.items()},
            "counts": counts, "cohesion": cohesion}


def ladder(result: dict) -> None:
    """Marks each boss's cohesion outliers against the bosses' median (``cohesion.flags``)."""
    bosses = {m: r for m, r in result.items() if r["kind"] == "boss"}

    def med(vals):
        vals = [v for v in vals if v]
        return float(np.median(vals)) if vals else None

    rel = lambda r: r["cohesion"]["idle"][1] / r["cohesion"]["height_px"] if r["cohesion"]["idle"] else None
    beat = lambda r: (r["cohesion"]["cadence"] * math.sqrt(r["cohesion"]["height_px"] * r["cohesion"]["scale"] / 16)
                      if r["cohesion"]["cadence"] else None)
    period = med([r["cohesion"]["idle"][0] for r in bosses.values() if r["cohesion"]["idle"]])
    amp, cad = med([rel(r) for r in bosses.values()]), med([beat(r) for r in bosses.values()])
    for m, r in result.items():
        flags, c = [], r["cohesion"]
        if c["idle"] and period:
            if not 0.5 <= c["idle"][0] / period <= 2:
                flags.append(f"idle period {c['idle'][0]} s (median {period:.1f})")
            if c["idle"][1] < 0.001 * c["height_px"]:
                flags.append("idle does not breathe")
            elif amp and r["kind"] == "boss" and not 0.4 <= rel(r) / amp <= 2.5:
                flags.append(f"idle breath {100 * rel(r):.2f}% of height (median {100 * amp:.2f}%)")
        if beat(r) and cad and r["kind"] == "boss" and not 0.6 <= beat(r) / cad <= 1.6:
            flags.append(f"walk beat {beat(r):.2f} (median {cad:.2f})")
        lin, big = c["linear"]
        if big >= 4 and lin / big > 0.3:
            flags.append(f"{lin} of {big} big moves linear")
        c["flags"] = flags
        c["medians"] = {"idle_period": period, "idle_amp_rel": amp, "beat": cad}


def markdown(result: dict, top: int) -> str:
    rows = ["| Model | " + " | ".join(CHECKS) + " | cohesion | worst clips |", "|" + "---|" * (len(CHECKS) + 3)]
    for m, r in sorted(result.items(), key=lambda kv: ({"boss": 0, "add": 1, "shot": 2}.get(kv[1]["kind"], 3), kv[0])):
        worst = sorted(r["clips"].items(), key=lambda kv: -kv[1]["score"])[:2]
        named = "; ".join(f"`{c}` {v['score']:.0f} ({worst_note(v)})" for c, v in worst if v["score"] > 0)
        rows.append(f"| {m} | " + " | ".join(str(r["counts"][k] or "") for k in CHECKS)
                    + f" | {'; '.join(r['cohesion']['flags'])} | {named} |")
    clips = sorted(((v["score"], m, c, v) for m, r in result.items() for c, v in r["clips"].items()), reverse=True)
    lines = ["", f"Worst {top} clips (score: each finding over its unit, capped at 5):", ""]
    for i, (s, m, c, v) in enumerate(clips[:top], 1):
        lines.append(f"{i}. **{m} `{c}`** ({s:.0f}): {worst_note(v, 4)}")
    return "\n".join(rows + lines) + "\n"


def worst_note(v: dict, k: int = 1) -> str:
    fs = sorted(v["findings"], key=lambda f: -min(f["value"] / UNIT[f["check"]], 5) if f["check"] != "start" else 0)
    return ", ".join(f"{f['kind']} {f['bone'] or ''} {f['value']:g} at {f['t']:.2f} s".replace("  ", " ") for f in fs[:k])


def verify(only: set[str]) -> int:
    """The batched posing (``world``, ``sample``) against ``geo_preview.transforms`` and ``keyframe``, frame by frame."""
    from geo_preview import keyframe
    worst = 0.0
    for stem, kind, geo_path, anim_path in models(only):
        geo = json.loads(geo_path.read_text())["minecraft:geometry"][0]
        clips = json.loads(anim_path.read_text()).get("animations", {})
        m = load(stem, kind, geo, clips, set())
        for clip in list(clips.values())[:3]:
            p = pose(m, clip, scaled=False)  # geo_preview.transforms, the reference, turns and moves only
            for i in (0, len(p.ts) // 2, len(p.ts) - 1):
                t = float(p.ts[i])
                ref = transforms(geo, {b: {"rotation": keyframe(ch.get("rotation"), t), "position": keyframe(ch.get("position"), t)}
                                       for b, ch in clip.get("bones", {}).items() if b in m.parents})
                for b, c in m.local.items():
                    worst = max(worst, float(np.abs((ref[b] @ c.T).T[:, :3] - p.corners[b][i]).max()))
    print(f"largest corner difference: {worst:.2e} px")
    return 0 if worst < 1e-6 else 1


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--only", nargs="*", default=[])
    ap.add_argument("--json", type=Path)
    ap.add_argument("--md", type=Path)
    ap.add_argument("--clips", type=int, default=10, help="how many of the worst clips to list")
    ap.add_argument("--verify", action="store_true", help="check the batched posing against geo_preview, then stop")
    args = ap.parse_args()
    if args.verify:
        sys.exit(verify(set(args.only)))
    hidden = boss_audit.literal_dicts(HERE / "bosses.py", {"HIDDEN"})["HIDDEN"]
    viewer, speed = viewer_cfg(), speeds()
    result = {}
    for stem, kind, geo, anim in models(set(args.only)):
        hide = set(hidden.get(stem, [])) | set(viewer.get(stem, {}).get("reveal", []))
        result[stem] = audit_model(stem, kind, geo, anim, hide, speed.get(stem))
        c = result[stem]["counts"]
        print(f"{stem:22s} {kind:8s} " + " ".join(f"{k} {c[k]:3d}" for k in CHECKS), file=sys.stderr)
    ladder(result)
    if args.json:
        args.json.write_text(json.dumps(result, indent=1) + "\n")
    text = markdown(result, args.clips)
    if args.md:
        args.md.write_text(text)
    else:
        print(text)


if __name__ == "__main__":
    main()
