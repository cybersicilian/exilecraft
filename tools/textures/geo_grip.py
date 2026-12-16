#!/usr/bin/env python3
"""Props held properly: a fist that wraps a haft, whatever the clip does with it.

A prop held in two hands (an axe, a maul, a pole) is animated the way animators do it: the prop's own path is keyed,
in smooth arcs, and each gripping arm is solved every frame so its fist closes on the haft, the haft running through
the fist's grip (its "tube", the hollow its curled fingers make). A prop held in one hand can go the other way: the arm
is keyed and the prop is carried rigidly by the fist. A hand may slide along the haft (a felling stroke's top hand runs
down it), let go and take hold again, blended over a few frames.

Nothing here knows any boss. A model names its grips (each fist's hollow and tube, in its geo file's coordinates), its
props (each haft's foot and axis) and the joints each arm may turn; a clip names who holds what, where along the haft,
and when; ``held`` turns the clip's keys into dense keys (one a frame, linear between, exactly what ``anim.py`` bakes),
so the springs and hangs ``anim.py`` adds still play over it.

    from geo_grip import Rig, Grip, Prop, held
    clip = held(clip, Rig(geo), props={"axe": AXE}, grips={"right": RIGHT, "left": LEFT}, arms={...})

Positions are model pixels in the geo file's axes (y up, front -z), rotations Bedrock degrees as ``geo_preview.rot``
draws them, both through ``geo_preview``'s own transforms, so the solve is exactly what the preview and the game show.
"""
from __future__ import annotations

from dataclasses import dataclass

import math
import numpy as np

from anim import EASE, curve, euler_near, keyed
from geo_preview import affine, rot

Vec = tuple[float, float, float]
RETRY = 3.0  # model pixels: a solve that misses its haft by more is tried again from the keyed arm and the arm at rest
Pose = dict[str, dict[str, list[float]]]
CHANNELS = ("rotation", "position")


class Rig:
    """A model's bones, posed one chain at a time (cheaper than posing every bone when a solve asks thousands of
    times)."""

    def __init__(self, geo: dict):
        self.bones: dict[str, dict] = {b["name"]: b for b in geo["bones"]}

    def chain(self, name: str) -> list[str]:
        out = []
        while name in self.bones:
            out.append(name)
            name = self.bones[name].get("parent")
        return out[::-1]

    def local(self, pose: Pose, name: str) -> np.ndarray:
        b = self.bones[name]
        extra = pose.get(name, {})
        dr = extra.get("rotation") or (0.0, 0.0, 0.0)
        dp = extra.get("position") or (0.0, 0.0, 0.0)
        return affine(b.get("pivot", [0, 0, 0]), rot(*(a + d for a, d in zip(b.get("rotation", [0, 0, 0]), dr))),
                      np.array(dp, dtype=float))

    def matrix(self, pose: Pose, name: str) -> np.ndarray:
        m = np.eye(4)
        for n in self.chain(name):
            m = m @ self.local(pose, n)
        return m

    def point(self, pose: Pose, name: str, local) -> np.ndarray:
        return (self.matrix(pose, name) @ np.array([*local, 1.0]))[:3]


@dataclass(frozen=True)
class Grip:
    """A fist: the hollow its curled fingers close round (``at``) and the way a haft runs through it toward the prop's
    head (``along``), both in the geo file's coordinates on bone ``hand``; ``face``, the way the back of the fist
    looks, which a carried prop's blade follows."""
    hand: str
    at: Vec
    along: Vec
    face: Vec = (0.0, 0.0, -1.0)


@dataclass(frozen=True)
class Prop:
    """A haft: bone ``bone``, its foot (``foot``, s = 0) and its axis toward the head (``axis``), and the way its blade
    faces (``face``), in the geo file's coordinates."""
    bone: str
    foot: Vec
    axis: Vec = (0.0, 1.0, 0.0)
    face: Vec = (0.0, 0.0, -1.0)


@dataclass(frozen=True)
class Joint:
    """A joint the solve may turn: its axes (1 free, 0 held where the clip keys it) and limits per axis, degrees."""
    bone: str
    axes: Vec = (1.0, 1.0, 1.0)
    low: Vec = (-180.0, -180.0, -180.0)
    high: Vec = (180.0, 180.0, 180.0)


def unit(v: np.ndarray) -> np.ndarray:
    n = float(np.linalg.norm(v))
    return v / n if n > 1e-9 else v


def haft(rig: Rig, pose: Pose, prop: Prop, s: float) -> tuple[np.ndarray, np.ndarray]:
    """The point ``s`` pixels up the haft from its foot, and the haft's direction there, posed."""
    m = rig.matrix(pose, prop.bone)
    foot = np.array(prop.foot) + np.array(prop.axis) * s
    p0 = (m @ np.array([*foot, 1.0]))[:3]
    return p0, unit(m[:3, :3] @ np.array(prop.axis, dtype=float))


def fist(rig: Rig, pose: Pose, grip: Grip) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """The fist's hollow, its tube's direction and the way its back faces, posed."""
    m = rig.matrix(pose, grip.hand)
    p0 = (m @ np.array([*grip.at, 1.0]))[:3]
    return p0, unit(m[:3, :3] @ np.array(grip.along, dtype=float)), unit(m[:3, :3] @ np.array(grip.face, dtype=float))


def with_angles(pose: Pose, joints: list[Joint], q: np.ndarray) -> Pose:
    out = dict(pose)
    i = 0
    for j in joints:
        rot3 = list(out.get(j.bone, {}).get("rotation") or [0.0, 0.0, 0.0])
        for k in range(3):
            if j.axes[k]:
                rot3[k] = float(q[i])
                i += 1
        out[j.bone] = {**out.get(j.bone, {}), "rotation": rot3}
    return out


def angles(pose: Pose, joints: list[Joint]) -> np.ndarray:
    vals = []
    for j in joints:
        rot3 = pose.get(j.bone, {}).get("rotation") or [0.0, 0.0, 0.0]
        vals += [rot3[k] for k in range(3) if j.axes[k]]
    return np.array(vals, dtype=float)


def limits(joints: list[Joint]) -> tuple[np.ndarray, np.ndarray]:
    lo, hi = [], []
    for j in joints:
        lo += [j.low[k] for k in range(3) if j.axes[k]]
        hi += [j.high[k] for k in range(3) if j.axes[k]]
    return np.array(lo), np.array(hi)


def reach(rig: Rig, pose: Pose, joints: list[Joint], grip: Grip, target: np.ndarray, direction: np.ndarray,
          prefer: np.ndarray, seed: np.ndarray | None = None, soft: float = 0.04, turn: float = 60.0,
          iters: int = 24) -> tuple[Pose, float]:
    """``pose`` with ``joints`` turned so ``grip``'s hollow sits on ``target`` and its tube runs along ``direction``:
    damped least squares from ``seed`` (or the clip's own angles), drawn toward ``prefer`` by ``soft`` pixels a degree
    so the elbow stays where the clip puts it. ``turn`` weighs the tube's line (pixels a radian). Returns the pose and
    how far the hollow is left from the target, pixels."""
    lo, hi = limits(joints)
    q = np.clip(np.array(seed if seed is not None else angles(pose, joints), dtype=float), lo, hi)

    def resid(qv: np.ndarray) -> np.ndarray:
        p0, along, _ = fist(rig, with_angles(pose, joints, qv), grip)
        return np.concatenate([p0 - target, turn * (along - direction), soft * (qv - prefer)])

    mu = 1.0
    f = resid(q)
    for _ in range(iters):
        if np.abs(f[:3]).max() < 0.25 and np.abs(f[3:6]).max() < 0.25:
            break
        jac = np.empty((len(f), len(q)))
        for i in range(len(q)):
            dq = np.zeros(len(q))
            dq[i] = 0.25
            jac[:, i] = (resid(q + dq) - f) / 0.25
        step = np.linalg.solve(jac.T @ jac + mu * np.eye(len(q)), -jac.T @ f)
        biggest = np.abs(step).max()
        if biggest > 25.0:
            step *= 25.0 / biggest
        cand = np.clip(q + step, lo, hi)
        fc = resid(cand)
        if fc @ fc < f @ f:
            q, f, mu = cand, fc, max(mu * 0.4, 1e-3)
        else:
            mu *= 4.0
    return with_angles(pose, joints, q), float(np.linalg.norm(f[:3]))


def place(rig: Rig, pose: Pose, prop: Prop, s: float, at: np.ndarray, along: np.ndarray, face: np.ndarray,
          ref: np.ndarray | None = None) -> dict[str, list[float]]:
    """The prop's own key (rotation and position) that puts the point ``s`` up its haft at ``at``, the haft along
    ``along`` and its blade facing as near ``face`` as the haft's line allows (a carried prop, or a keyed one aimed at a
    spot): its parent's posed frame undone, its rest turn taken off, the Euler reading nearest ``ref``."""
    b = rig.bones[prop.bone]
    parent = rig.matrix(pose, b["parent"]) if b.get("parent") in rig.bones else np.eye(4)
    pinv = np.linalg.inv(parent)
    axis = unit(pinv[:3, :3] @ along)
    blade = pinv[:3, :3] @ face
    blade = unit(blade - axis * float(blade @ axis))
    a0, f0 = unit(np.array(prop.axis, dtype=float)), np.array(prop.face, dtype=float)
    f0 = unit(f0 - a0 * float(f0 @ a0))
    src = np.stack([a0, f0, np.cross(a0, f0)], 1)
    dst = np.stack([axis, blade, np.cross(axis, blade)], 1)
    r_local = dst @ src.T
    rest = np.array(b.get("rotation", [0, 0, 0]), dtype=float)
    full = euler_near(r_local[None], ref + rest if ref is not None else rest)[0]
    r_used = rot(*full)
    pivot = np.array(b.get("pivot", [0, 0, 0]), dtype=float)
    local_pt = np.array(prop.foot) + np.array(prop.axis) * s
    want = (pinv @ np.array([*at, 1.0]))[:3]
    move = want - pivot - r_used @ (local_pt - pivot)
    return {"rotation": [round(float(v), 4) for v in full - rest], "position": [round(float(v), 4) for v in move]}


def steady(rig: Rig, prop: Prop, key: dict[str, list[float]], before: dict[str, list[float]]) -> dict[str, list[float]]:
    """``key`` with its rotation read as the Euler triple nearest ``before``'s (the same turn, so the same position):
    frames baked one apart then blend along the short way, never through a flip of readings."""
    rest = np.array(rig.bones[prop.bone].get("rotation", [0, 0, 0]), dtype=float)
    full = np.array(key["rotation"], dtype=float) + rest
    near = euler_near(rot(*full)[None], np.array(before["rotation"], dtype=float) + rest)[0]
    return {**key, "rotation": [round(float(v), 4) for v in near - rest]}


# -- clips ----------------------------------------------------------------------------------------------------------

def track(keys: list[tuple[float, float | None]], t: float) -> tuple[float, float]:
    """A hand's hold over time, ``[(t, s), ...]``: where along the haft it grips at t (linear between keys) and how
    firmly (1 gripping, 0 free; a key with s None lets go, eased over the span into or out of it)."""
    keys = sorted(keys)
    if t <= keys[0][0]:
        return (keys[0][1] or 0.0), (0.0 if keys[0][1] is None else 1.0)
    for (t0, s0), (t1, s1) in zip(keys, keys[1:]):
        if t0 <= t <= t1:
            x = 0.0 if t1 <= t0 else (t - t0) / (t1 - t0)
            w0, w1 = (0.0 if s0 is None else 1.0), (0.0 if s1 is None else 1.0)
            a = s0 if s0 is not None else s1
            b = s1 if s1 is not None else s0
            e = float(EASE["in_out"](np.array([x]))[0])
            return (a or 0.0) + ((b or 0.0) - (a or 0.0)) * x, w0 + (w1 - w0) * e
    return (keys[-1][1] or 0.0), (0.0 if keys[-1][1] is None else 1.0)


def sample(clip: dict, bones: list[str], t: float) -> Pose:
    """The clip's keyed pose at time t (its keys eased as ``anim.py`` eases them)."""
    times, eases, poses = keyed(clip, 1.0)
    ts = np.array([t])
    out: Pose = {}
    for bone in bones:
        for kind in CHANNELS:
            if any(bone in p and (kind in p[bone] if isinstance(p[bone], dict) else kind == "rotation")
                   for p in poses):
                out.setdefault(bone, {})[kind] = [float(v) for v in curve(times, eases, poses, bone, kind, ts)[0]]
    return out


SNAP = 45.0  # degrees an arm's bone may turn in one frame before its hold is solved again as a whole (``steadied``)
LINE = 40.0  # what a fist's tube a radian off the haft costs, in pixels of miss


def turned(a: np.ndarray, b: np.ndarray) -> float:
    """The angle between two bones' turns in the world, degrees."""
    return math.degrees(math.acos(min(1.0, max(-1.0, (float(np.trace(a[:3, :3].T @ b[:3, :3])) - 1.0) / 2.0))))


def snap(rig: Rig, frames: list[tuple[float, Pose]], joints: list[Joint]) -> float:
    """The most any of ``joints``' bones turns between two frames, degrees."""
    posed = [[rig.matrix(p, j.bone) for j in joints] for _, p in frames]
    return max((turned(a, b) for x, y in zip(posed, posed[1:]) for a, b in zip(x, y)), default=0.0)


def steadied(rig: Rig, joints: list[Joint], grip: Grip, asks: list[tuple[Pose, np.ndarray, np.ndarray, float]]
             ) -> list[tuple[Pose, float]]:
    """One hand's hold over a whole clip (2026-12-16). Solved frame after frame, an arm carried into a corner can only
    leave it by flipping over at once. Here every frame keeps each way of holding found from its neighbours on both
    sides and from afresh, and the run through them that misses least and turns least is the one taken. ``asks`` is
    (the pose with the arm as keyed, where the haft is, its line, how much of the hold counts) a frame."""
    owns = [angles(pose, joints) for pose, *_ in asks]
    ways: list[list[np.ndarray]] = [[] for _ in asks]

    def tries(i: int, seeds: list[np.ndarray]) -> None:
        pose, target, line, w = asks[i]
        for seed in seeds if w > 0 else []:
            q = angles(reach(rig, pose, joints, grip, target, line, owns[i], seed)[0], joints)
            if all(np.abs(q - other).max() > 8.0 for other in ways[i]):
                ways[i].append(q)

    for i in range(len(asks)):
        tries(i, [owns[i], np.zeros_like(owns[i])] + (ways[i - 1] if i else []))
    for i in range(len(asks) - 2, -1, -1):
        tries(i, list(ways[i + 1]))
    runs: list[list[tuple[float, int, Pose, float, list[np.ndarray]]]] = []
    for (pose, target, line, w), own, found in zip(asks, owns, ways):
        here = []
        for q in found or [own]:
            put = with_angles(pose, joints, own + (q - own) * w)
            at, along, _ = fist(rig, put, grip)
            miss = float(np.linalg.norm(at - target)) * (w >= 1.0)
            cost = miss ** 2 + (LINE * float(np.linalg.norm(along - line)) * (w >= 1.0)) ** 2
            bones = [rig.matrix(put, j.bone) for j in joints]
            back = min(((r[0] + sum((turned(a, b) / 8.0) ** 2 for a, b in zip(r[4], bones)), k)
                        for k, r in enumerate(runs[-1])), default=(0.0, -1)) if runs else (0.0, -1)
            here.append((cost + back[0], back[1], put, miss, bones))
        runs.append(here)
    k = min(range(len(runs[-1])), key=lambda n: runs[-1][n][0])
    out = []
    for here in reversed(runs):
        out.append((here[k][2], here[k][3]))
        k = here[k][1]
    return out[::-1]


def held(clip: dict, rig: Rig, props: dict[str, Prop], grips: dict[str, Grip], arms: dict[str, list[Joint]],
         fps: int = 20) -> dict:
    """``clip`` with its ``"hold"`` worked out frame by frame, as dense keys (linear between, one a frame).

    ``clip["hold"]`` is ``{"prop": NAME, "lead": "prop" | HAND, "hands": {HAND: [(t, s), ...]}, "path": f}``: with
    lead "prop" the prop flies its own keys, or ``path(rig, pose, t)`` (its key, given the body's pose at t), and every
    hand holding it is solved onto it; with a hand as lead, that arm flies its keys and carries the prop at its grip
    (the other hands still solved onto it). Each frame's solve starts from the
    last, so the arms move as one smooth curve; a hand that lets go eases back to its own keys."""
    spec = clip["hold"]
    prop = props[spec["prop"]]
    lead = spec.get("lead", "prop")
    length = clip["length"]
    n = int(round(length * fps))
    bones = sorted({b for k in clip.get("keys", []) for b in k.get("pose", {})} | {prop.bone}
                   | {j.bone for h in spec["hands"] for j in arms[h]})
    seeds: dict[str, np.ndarray] = {}
    frames: list[tuple[float, Pose]] = []
    worst = 0.0
    misses: list[tuple[float, str, float]] = []
    asks: dict[str, list[tuple[Pose, np.ndarray, np.ndarray, float]]] = {}
    for i in range(n + 1):
        t = min(length, i / fps)
        pose = sample(clip, bones, t)
        if "path" in spec:  # the prop's own path, worked out from the posed body (an arc from the shoulders, say)
            pose[prop.bone] = spec["path"](rig, pose, t)
        elif lead != "prop":
            s, _ = track(spec["hands"][lead], t)
            at, along, face = fist(rig, pose, grips[lead])
            ref = np.array(frames[-1][1].get(prop.bone, {}).get("rotation", [0, 0, 0])) if frames else None
            pose[prop.bone] = place(rig, pose, prop, s, at, along, face, ref)
        if frames and prop.bone in frames[-1][1]:  # the prop's turn read nearest the frame before: no flips
            pose[prop.bone] = steady(rig, prop, pose[prop.bone], frames[-1][1][prop.bone])
        for hand, keys in spec["hands"].items():
            if hand == lead:
                continue
            s, w = track(keys, t)
            asks.setdefault(hand, []).append((pose, *haft(rig, pose, prop, s), w))
            if w <= 0.0:
                seeds.pop(hand, None)
                continue
            joints = arms[hand]
            own = angles(pose, joints)
            target, direction = haft(rig, pose, prop, s)
            solved, miss = reach(rig, pose, joints, grips[hand], target, direction, own, seeds.get(hand))
            if miss * w > RETRY:  # stuck in a poor fold (a first grip, or an arm carried into a corner): try afresh
                for seed in (own, np.zeros_like(own)):
                    again, other = reach(rig, pose, joints, grips[hand], target, direction, own, seed)
                    if other < miss - 1.0:
                        solved, miss = again, other
            q = angles(solved, joints)
            seeds[hand] = q
            misses.append((round(t, 2), hand, round(miss * w, 1)))
            worst = max(worst, miss * w)
            pose = with_angles(pose, joints, own + (q - own) * w)
        frames.append((t, pose))
    for hand, asked in asks.items():
        if (was := snap(rig, frames, arms[hand])) <= SNAP:
            continue
        better = steadied(rig, arms[hand], grips[hand], asked)
        tried = [(t, {**pose, **{j.bone: new[j.bone] for j in arms[hand]}})
                 for (t, pose), (new, _) in zip(frames, better)]
        if snap(rig, tried, arms[hand]) < was - 5.0:
            frames = tried
            misses = [m for m in misses if m[1] != hand] + [
                (round(t, 2), hand, round(miss, 1)) for (t, _), (_, miss) in zip(frames, better)]
            worst = max((m[2] for m in misses), default=0.0)
    out = {k: v for k, v in clip.items() if k not in ("keys", "hold")}
    out["keys"] = [{"t": round(t, 4), "ease": "linear", "pose": pose} for t, pose in frames]
    out["_grip_miss"] = round(worst, 2)
    out["_grip_misses"] = misses  # (t, hand, px) a frame, for tuning; pop both before writing
    return out

