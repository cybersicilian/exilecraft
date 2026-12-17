#!/usr/bin/env python3
"""Carry a held weapon clear of the body that swings it (Ian, 2026-12-16: "Kaplan clips into himself").

``geo_grip.held`` puts the fists on the haft and lets the arms fall where they may, so a short-armed giant's overhead
swing ran his forearms through his hood and chest. ``clear`` takes that solved clip and, frame by frame, shifts the
weapon a little and turns the arms that hold it until neither passes through the body, the fists kept on the haft:
damped least squares over the weapon's place and turn and every joint of the arms, paying for

- a fist off the haft or out of line with it (most of all);
- every pair of parts sunk into each other (``geo_unclip.Body``'s depths past what they share at rest);
- leaving the choreography (``still`` frames, such as the blow's landing, cost many times more);
- moving otherwise than the frames on either side, so the clip stays one smooth curve.

It runs forward through the clip, then back and forward again with both neighbours known.
"""
from __future__ import annotations

import os
from concurrent.futures import ProcessPoolExecutor

import numpy as np

from geo_grip import Grip, Joint, Prop, Rig, angles, fist, haft, sample, track, with_angles
from geo_unclip import Body, local

GRIP, LINE = 10.0, 80.0  # what a pixel off the haft and a radian off its line cost
SINK = 2.0  # a pixel of one part in another
AWAY = {"move": 0.06, "turn": 0.08, "joint": 0.03, "free": 0.10}  # leaving the choreography: a pixel, a degree, a degree
SMOOTH = {"move": 0.35, "turn": 0.35, "joint": 0.25, "free": 0.35}  # moving unlike the neighbours
STUCK = 4.0  # pixels: a frame left sunk deeper than this is tried again from other folds of the arms
FOLDS = [(45, 0, 0), (-45, 0, 0), (0, 45, 0), (0, -45, 0), (0, 0, 45), (0, 0, -45)]  # each shoulder swung so, mirrored
Pose = dict[str, dict]


Moved = tuple[np.ndarray, np.ndarray]  # every cube's centre and half axes


class Frame:
    """One frame of the clip: the weapon and the arms moved from where the clip has them, their cubes carried along."""

    def __init__(self, solver: "Clearer", i: int) -> None:
        self.s, self.pose, self.t = solver, solver.poses[i], solver.times[i]
        self.mats = solver.body.matrices(self.pose)
        self.c, self.h = solver.body.place(self.mats)
        firm = 1.0 + 9.0 * max((np.exp(-((self.t - t) / 0.08) ** 2) for t in solver.still), default=0.0)
        self.away = solver.away * np.where(solver.scale < 3, firm, 1.0)
        self.holds = [(h, *track(solver.hands[h], self.t)) for h in solver.sides] if solver.prop else []

    def posed(self, x: np.ndarray) -> Pose:
        pose, at = dict(self.pose), 0
        if self.s.prop:
            bone = self.s.prop.bone
            was = pose.get(bone, {})
            pose[bone] = {**was, "position": list(np.array(was.get("position") or [0, 0, 0], float) + x[:3]),
                          "rotation": list(np.array(was.get("rotation") or [0, 0, 0], float) + x[3:6])}
            at = 6
        for side in self.s.sides:
            joints = self.s.arms[side]
            n = int(sum(sum(1 for a in j.axes if a) for j in joints))
            pose = with_angles(pose, joints, angles(self.pose, joints) + x[at:at + n])
            at += n
        return with_angles(pose, self.s.free, angles(self.pose, self.s.free) + x[at:]) if self.s.free else pose

    def turns(self, x: np.ndarray) -> dict[str, np.ndarray]:
        """What each moved bone's world matrix is multiplied by, from the clip's own pose."""
        pose, new, out = self.posed(x), {}, {}
        for bone in self.s.movers:
            up = self.s.body.parent[bone]
            above = new.get(up, self.mats[up] if up else np.eye(4))
            new[bone] = above @ local(self.s.body.bones[bone], pose.get(bone, {}))
            out[bone] = new[bone] @ np.linalg.inv(self.mats[bone])
        return out

    def residual(self, x: np.ndarray, near: list[np.ndarray], pick: np.ndarray) -> np.ndarray:
        s, turns = self.s, self.turns(x)
        c, h = self.c.copy(), self.h.copy()
        for bone, cubes in s.cubes.items():
            m = turns[bone]
            c[cubes] = self.c[cubes] @ m[:3, :3].T + m[:3, 3]
            h[cubes] = self.h[cubes] @ m[:3, :3].T
        out = [self.away * x] + [s.smooth * (x - y) for y in near]
        for side, up, firm in self.holds:
            m = turns[s.grips[side].hand]
            at, line, _ = s.fists(self, side)
            to, way = s.haft_at(self, up)
            axe = turns[s.prop.bone]
            out += [GRIP * firm * (m[:3, :3] @ at + m[:3, 3] - axe[:3, :3] @ to - axe[:3, 3]),
                    LINE * firm * (m[:3, :3] @ line - axe[:3, :3] @ way)]
        out.append(SINK * np.maximum(s.excess(c, h, pick), 0.0))
        return np.concatenate(out)


class Clearer:
    """What the frames share: which cubes move with what, and the pairs of cubes that may not meet."""

    def __init__(self, rig: Rig, body: Body, clip: dict, prop: Prop | None, grips: dict[str, Grip],
                 arms: dict[str, list[Joint]], hands: dict, still: list[float], free: list[Joint] = ()) -> None:
        self.rig, self.body, self.prop, self.grips, self.still = rig, body, prop, grips, list(still)
        self.poses: list[Pose] = [k["pose"] for k in clip["keys"]]
        self.times = [k["t"] for k in clip["keys"]]
        self.hands, self.arms = hands, arms
        self.sides = list(arms)
        self.free = list(free)
        self.movers = ([prop.bone] if prop else []) + [j.bone for side in self.sides for j in arms[side]] + [
            j.bone for j in self.free]
        group = np.full(len(body.owner), -1)
        for g, bone in enumerate(self.movers):  # a joint further down its arm takes its cubes over
            group[np.isin(body.owner, list(body.subtree(bone)))] = g
        self.cubes = {bone: np.nonzero(group == g)[0] for g, bone in enumerate(self.movers)}
        a, b = group[body.ii], group[body.jj]
        held = {(self.movers.index(grips[side].hand), 0) for side in self.sides} if prop else set()
        wrists = {(self.movers.index(arms[side][-2].bone), self.movers.index(arms[side][-1].bone)) for side in self.sides}
        skip = np.zeros(len(a), dtype=bool)
        for p, q in held | wrists:
            skip |= ((a == p) & (b == q)) | ((a == q) & (b == p))
        bends = np.array(["elbow" in n for n in body.names])  # a cuff at the elbow folds into the arm above it
        for side in self.sides:
            p, q = (self.movers.index(arms[side][i].bone) for i in (0, 1))
            skip |= ((a == p) & (b == q) & bends[body.owner[body.jj]]) | ((a == q) & (b == p) & bends[body.owner[body.ii]])
        self.pairs = np.nonzero((a != b) & ~skip)[0]
        turning = int(sum(sum(1 for x in j.axes if x) for side in self.sides for j in arms[side]))
        loose = int(sum(sum(1 for x in j.axes if x) for j in self.free))
        self.scale = np.concatenate([np.full(3, 1), np.full(3, 2)] * bool(prop) + [np.full(turning, 3), np.full(loose, 4)])
        kind = {1: "move", 2: "turn", 3: "joint", 4: "free"}
        self.away = np.array([AWAY[kind[int(v)]] for v in self.scale])
        self.smooth = np.array([SMOOTH[kind[int(v)]] for v in self.scale])
        self.frames = [Frame(self, i) for i in range(len(self.poses))]

    def fists(self, f: Frame, side: str):
        return fist(self.rig, f.pose, self.grips[side])

    def haft_at(self, f: Frame, up: float):
        return haft(self.rig, f.pose, self.prop, up)

    def excess(self, c: np.ndarray, h: np.ndarray, pick: np.ndarray) -> np.ndarray:
        return self.body.depths(c, h, pick) - self.body.rest[pick] - self.body.allow[pick]

    def sunk(self, i: int, x: np.ndarray) -> float:
        return float(np.maximum(self.frames[i].residual(x, [], self.pairs)[-len(self.pairs):], 0.0).max(initial=0.0))

    def best(self, i: int, starts: list[np.ndarray], near: list[np.ndarray], rounds: int) -> np.ndarray:
        """The cheapest end of a solve from each start; from other folds of the arms too when all are left stuck."""
        cost = lambda x: float(np.square(self.frames[i].residual(x, near, self.pairs)).sum())
        ends = [self.solve(i, x.copy(), near, rounds) for x in starts]
        x = min(ends, key=cost)
        if self.sunk(i, x) <= STUCK * SINK:
            return x
        for fold in FOLDS:
            y, at = x.copy(), 6 if self.prop else 0
            for side in self.sides:
                y[at:at + 3] += np.array(fold) * (1 if side == "left" else (1, -1, -1))
                at += int(sum(sum(1 for v in j.axes if v) for j in self.arms[side]))
            ends.append(self.solve(i, y, near, rounds + 4))
        return min([x, *ends], key=cost)

    def solve(self, i: int, x: np.ndarray, near: list[np.ndarray], rounds: int) -> np.ndarray:
        f0, mu = self.frames[i], 0.1
        for _ in range(rounds):
            turns = f0.turns(x)
            c, h = f0.c.copy(), f0.h.copy()
            for bone, cubes in self.cubes.items():
                m = turns[bone]
                c[cubes], h[cubes] = f0.c[cubes] @ m[:3, :3].T + m[:3, 3], f0.h[cubes] @ m[:3, :3].T
            size = np.linalg.norm(h, axis=2).sum(1)
            ii, jj = self.body.ii[self.pairs], self.body.jj[self.pairs]
            close = np.linalg.norm(c[ii] - c[jj], axis=1) < size[ii] + size[jj]
            pick = self.pairs[close]
            pick = pick[self.excess(c, h, pick) > -self.body.allow[pick] - 0.5]  # touching, or all but
            f = f0.residual(x, near, pick)
            jac = np.empty((len(f), len(x)))
            for k in range(len(x)):
                step = np.zeros(len(x))
                step[k] = 0.4
                jac[:, k] = (f0.residual(x + step, near, pick) - f) / 0.4
            for _ in range(5):
                dx = np.linalg.solve(jac.T @ jac + mu * 0.05 * np.eye(len(x)), -jac.T @ f)
                dx *= min(1.0, 14.0 / max(float(np.abs(dx).max()), 1e-9))
                g = f0.residual(x + dx, near, pick)
                if g @ g < f @ f:
                    break
                mu *= 5
            else:
                break
            x, mu = x + dx, max(mu * 0.4, 1e-3)
            if f @ f - g @ g < 2e-3 * (f @ f):
                break
        return x


def clear(clip: dict, rig: Rig, body: Body, prop: Prop | None, grips: dict[str, Grip], arms: dict[str, list[Joint]],
          hands: dict[str, list[tuple[float, float | None]]], still: list[float] = (), passes: int = 4,
          free: list[Joint] = ()) -> tuple[dict, float, float]:
    """``clip`` (a key every frame, as ``geo_grip.held`` returns) cleared, with its deepest overlap before and after in
    pixels. ``prop`` None frees the ``arms`` alone, for a clip that holds nothing; ``free`` names other joints that may
    give way a little (a head drawn back from the haft)."""
    s = Clearer(rig, body, clip, prop, grips, arms, hands, still, free)
    n = len(s.poses)
    xs = [np.zeros(len(s.scale)) for _ in range(n)]
    before = max(s.sunk(i, x) for i, x in enumerate(xs))
    loop = clip.get("loop") is True and n > 2
    for turn in range(passes):
        for i in range(n) if turn % 2 == 0 else range(n - 1, -1, -1):
            near = [xs[j % (n - 1) if loop else j] for j in (i - 1, i + 1)
                    if (loop or 0 <= j < n) and (turn or j == i - 1 >= 0)]
            starts = [xs[i], *near] if turn else [xs[max(i - 1, 0)]]
            if turn and s.sunk(i, xs[i]) <= STUCK * SINK:
                starts = starts[:1]
            xs[i] = s.best(i, starts, near, 8 if turn == 0 else 4)
        if loop:
            xs[-1] = xs[0].copy()
    after = max(s.sunk(i, x) for i, x in enumerate(xs))
    keys = [{**k, "pose": f.posed(x)} for k, f, x in zip(clip["keys"], s.frames, xs)]
    return {**clip, "keys": keys}, before, after


def dense(clip: dict, fps: int = 20) -> dict:
    """A plain clip with a key every frame, linear between them."""
    bones = sorted({b for k in clip["keys"] for b in k.get("pose", {})})
    n = int(round(clip["length"] * fps))
    times = [min(clip["length"], i / fps) for i in range(n + 1)]
    return {**clip, "keys": [{"t": round(t, 4), "ease": "linear", "pose": sample(clip, bones, t)} for t in times]}


def _job(job: tuple) -> tuple[str, dict, float, float]:
    name, geo, hide, clip, prop, grips, arms, hands, free = job
    done, before, after = clear(clip, Rig(geo), Body(geo, hide, 1.0, 0.5), prop, grips, arms, hands,
                                [m["t"] for m in clip.get("marks", [])], free=free)
    return name, done, before / SINK, after / SINK


def clear_all(geo: dict, hide: set[str], clips: dict[str, tuple[dict, dict | None]], prop: Prop, grips: dict[str, Grip],
              arms: dict[str, list[Joint]], report=print, free: list[Joint] = ()) -> dict[str, dict]:
    """Every clip cleared, several at a time (``EXILE_CLEAR_JOBS``, 6). A clip comes with its ``hands`` on the prop
    (``geo_grip``'s), or None for one that holds nothing: then the arms it keys are freed alone."""
    jobs = []
    for name, (clip, hands) in clips.items():
        if hands is None:
            clip = dense(clip)
            keyed = {b for k in clip["keys"] for b in k["pose"]}
            mine = {side: joints for side, joints in arms.items() if joints[0].bone in keyed}
        else:
            mine = {side: arms[side] for side in hands}
        if mine:
            jobs.append((name, geo, hide, clip, prop if hands else None, grips, mine, hands or {}, free if hands else ()))
    out = {name: clip for name, (clip, _) in clips.items()}
    with ProcessPoolExecutor(int(os.environ.get("EXILE_CLEAR_JOBS", 6))) as pool:
        for name, done, before, after in pool.map(_job, jobs):
            report(f"{name}: overlap {before:.1f} px, cleared to {after:.1f}")
            out[name] = done
    return out
