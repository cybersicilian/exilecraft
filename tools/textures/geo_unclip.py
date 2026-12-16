#!/usr/bin/env python3
"""Find and take out the places where a GeckoLib model's clips drive its parts through each other.

    python3 tools/textures/geo_unclip.py MODEL.geo.json ANIM.json [--materials M.json] [--clips a,b] [--hide bones]
        [--out ANIM.json]

Ian, 2026-12-03: bosses "don't collide into themselves in animations". ``Body`` poses a model as GeckoLib does (pivot,
rest rotation plus the clip's, scale, move), every cube an oriented box, and measures how deep each pair of bones
overlaps by separating axes. A bone and the nearest cube-carrying bone above it share a joint and are never measured.
What the model is built to overlap overlaps at rest, so a pair counts by how much deeper than at rest a clip drives it:
past ``tol`` model pixels, or, for two bones that meet at a joint (one's pivot on or in the other's cubes at rest, a
leg's top at the hips), past ``joint`` of the thicker cube's thickness, as a box model's joints dig in.

``unclip`` turns a clip the way an animator would. At each frame where a pair sinks in too far, the lighter of the two
limbs turns at its nearest joint (then the next ones up, three at most, ``MOST`` degrees at most) by the least that
clears it without driving anything else in. The heavier limb turns only where the lighter can't clear it. Each frame
starts from the turn the frame before needed and pays to leave it, so a fix carries on and lets go over a few frames,
never one frame's own. The turns are then eased over the frames around them (a dodge one way kept apart from a dodge the
other) and each frame is solved again from its eased turn, ``PASSES`` times or until every frame is clear. The last pass
has the final word, and a turn it holds for one frame alone is ramped into the frames either side where they stay clear.
So the limb slides round the body rather than jumping. ``bosses.py`` runs it on every clip it bakes, so a boss comes out
of the bake whole; ``boss_checks.py`` reports anything left.
"""
from __future__ import annotations

import argparse
import json
import multiprocessing
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np

from geo_paint import look
from geo_preview import keyframe, rot
from skin import GLOWING

# Materials with no body to collide: light and glow, cloud, gel, smoke, liquid, leaves, cloth.
SOFT = GLOWING | {"storm_cloud", "sky_slime", "earth_slime", "blood", "sulfuric_acid", "ink", "umbra", "foliage", "linen",
                  "soot_rag", "ender_gel"}
STEP = 0.05  # seconds a frame: the bake's 20 fps
MOST = 40.0  # degrees a joint may be turned off its clip at most
# Model pixels of overlap one squared degree of turn is worth: small, so clearing a pair outweighs the turn it takes
# (a full 40° turn is worth less than a pixel) and, of the turns that clear it, the smallest wins.
COST = 0.0005
HOLD = 4 * COST  # what moving off the eased turn costs when a frame is solved again: its fix stays near its neighbours'
PASSES = 4  # easing passes, each solving again the frames it left short, before the last
# Bones that meet as a joint without being parent and child: the two ends of a body that closes into a ring. They are
# left out of the pairs, as a bone and the bone it hangs from are (the Mossback's head on its tail, the seventh joint
# of its wheel, where the keels cross exactly as they do at the six joints the spine has, #3096).
CLOSES = {"mossback_engine": [("head", "tail")]}
CLEAR = 20.0  # in the whole-clip solve, what a pixel of sinking in costs against the turns' smoothness: clearing comes first
SMOOTH = 0.002  # model pixels one squared degree of a joint's added-turn second difference (its jerk) costs
WIDTHS = ((9, 4), (5, 2), (3, 1), (1, 1))  # the nudges of the whole-clip solve: frames a nudge spans, frames between
NUDGES = (8.0, 4.0, 2.0, 1.0, 0.5)  # degrees a nudge turns at its peak, coarse to fine
SWEEPS = 3  # times each nudge size goes over the clip at most
JERK = 8.0  # degrees of second difference a joint's added turn may have from frame to frame in the whole-clip solve
SMOOTHING = 2.0  # what a squared degree of second difference weighs against a squared degree off the solved turn, to start
ROUNDS = 4  # times the whole-clip solve goes round: frames solved, then smoothed


def still(geo: dict, materials: dict, hidden: list[str] = ()) -> set[str]:
    """The bones that never collide, with everything under them: hidden at rest (a zone's ``_stump``, ``_crack1`` and
    ``_crack2``, and ``hidden``: another look, a state drawn in one move), or made of something with no body (``SOFT``)."""
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}
    roots = {n for n in parents if n.endswith(("_stump", "_crack1", "_crack2"))} | set(hidden)
    out = set()
    for name in parents:
        b = name
        while b is not None and b not in roots:
            b = parents.get(b)
        try:
            made = look(name, parents, materials).get("material") if materials else None
        except ValueError:
            made = None
        if b is not None or made in SOFT:
            out.add(name)
    return out


def local(bone: dict, extra: dict) -> np.ndarray:
    """A bone's matrix in its parent's space in a pose: rotate and scale about its pivot, then move."""
    r = rot(*(a + d for a, d in zip(bone.get("rotation", [0, 0, 0]), extra.get("rotation") or [0, 0, 0])))
    rs = r @ np.diag(np.array(extra.get("scale") or [1, 1, 1], dtype=float))
    p = np.array(bone.get("pivot", [0, 0, 0]), dtype=float)
    m = np.eye(4)
    m[:3, :3] = rs
    m[:3, 3] = p - rs @ p + np.array(extra.get("position") or [0, 0, 0], dtype=float)
    return m


def pose_at(clip: dict, t: float) -> dict:
    return {bone: {k: keyframe(ch.get(k), t) for k in ("rotation", "position", "scale")}
            for bone, ch in clip.get("bones", {}).items()}


class Body:
    """A model's solid cubes as oriented boxes, and the pairs of them that may not sink into each other."""

    def __init__(self, geo: dict, hide: set[str], tol: float = 1.0, joint: float = 0.5):
        self.bones = {b["name"]: b for b in geo["bones"]}
        self._subtrees: dict[str, set[int]] = {}
        self.order = [b["name"] for b in geo["bones"]]
        self.parent = {n: b.get("parent") if b.get("parent") in self.bones else None for n, b in self.bones.items()}
        self.children: dict[str, list[str]] = {n: [] for n in self.order}
        for n, p in self.parent.items():
            if p is not None:
                self.children[p].append(n)
        kept = [n for n in self.order if n not in hide]
        self.names = kept
        index = {n: k for k, n in enumerate(kept)}
        owner, centres, halves = [], [], []
        for name in kept:
            for cube in self.bones[name].get("cubes", []):
                if min(cube["size"]) <= 1e-6:
                    continue
                grow = float(cube.get("inflate", 0.0))
                origin = np.array(cube["origin"], dtype=float) - grow
                size = np.array(cube["size"], dtype=float) + 2 * grow
                c = np.eye(4)
                if "rotation" in cube:
                    r = rot(*cube["rotation"])
                    p = np.array(cube.get("pivot", origin + size / 2), dtype=float)
                    c[:3, :3], c[:3, 3] = r, p - r @ p
                owner.append(index[name])
                centres.append(c @ np.append(origin + size / 2, 1.0))
                halves.append((c[:3, :3] @ np.diag(size / 2)).T)
        self.owner = np.array(owner, dtype=int)
        self.local_c = np.array(centres).reshape(-1, 4)
        self.local_h = np.array(halves).reshape(-1, 3, 3)
        self.ok = len(owner) >= 2
        if not self.ok:
            return
        carrier = {}
        for n in self.order:
            p = self.parent[n]
            while p is not None and not self.bones[p].get("cubes"):
                p = self.parent[p]
            carrier[n] = p
        joined = {frozenset((a, b)) for a, b in carrier.items() if b is not None}
        ident = str(geo.get("description", {}).get("identifier", "")).rsplit(".", 1)[-1]
        joined |= {frozenset(pair) for pair in CLOSES.get(ident, ())}
        rest = self.matrices({})
        c0, h0 = self.place(rest)
        meets = set()  # bone pairs meeting at a joint: one's pivot on or in the other's cubes at rest
        for k in range(len(owner)):
            half = np.linalg.norm(h0[k], axis=1)
            axes = h0[k] / np.where(half[:, None] < 1e-9, 1.0, half[:, None])
            for other in kept:
                o = index[other]
                if o == owner[k]:
                    continue
                p = (rest[other] @ np.append(np.array(self.bones[other].get("pivot", [0, 0, 0]), dtype=float), 1.0))[:3]
                if np.linalg.norm(np.maximum(np.abs(axes @ (p - c0[k])) - half, 0.0)) <= 1.0:
                    meets.add((min(owner[k], o), max(owner[k], o)))
        ii, jj = np.triu_indices(len(owner), 1)
        a, b = self.owner[ii], self.owner[jj]
        keep = (a != b) & np.array([frozenset((kept[x], kept[y])) not in joined for x, y in zip(a, b)], dtype=bool)
        self.ii, self.jj = ii[keep], jj[keep]
        thick = 2 * np.min(np.linalg.norm(h0, axis=2), axis=1)
        at_joint = np.array([(min(x, y), max(x, y)) in meets for x, y in zip(self.owner[self.ii], self.owner[self.jj])],
                            dtype=bool)
        self.allow = np.where(at_joint, np.maximum(tol, joint * np.maximum(thick[self.ii], thick[self.jj])), tol)
        self.rest = self.depths(c0, h0)

    def matrices(self, pose: dict, base: dict | None = None, only: str | None = None) -> dict[str, np.ndarray]:
        """Each bone's model-space matrix in ``pose``; with ``base`` and ``only``, just ``only``'s subtree is posed anew."""
        out = dict(base) if base is not None else {}

        def of(name: str, above: np.ndarray):
            out[name] = above @ local(self.bones[name], pose.get(name, {}))
            for child in self.children[name]:
                of(child, out[name])

        if only is not None and base is not None:
            p = self.parent[only]
            of(only, out[p] if p is not None else np.eye(4))
        else:
            for name in self.order:
                if self.parent[name] is None:
                    of(name, np.eye(4))
        return out

    def place(self, mats: dict[str, np.ndarray]) -> tuple[np.ndarray, np.ndarray]:
        m = np.array([mats[self.names[k]] for k in self.owner])
        centres = np.einsum("nij,nj->ni", m, self.local_c)[:, :3]
        halves = np.einsum("nij,nkj->nki", m[:, :3, :3], self.local_h)
        return centres, halves

    def depths(self, c: np.ndarray, h: np.ndarray, pick: np.ndarray | None = None) -> np.ndarray:
        """How deep each pair overlaps (0 when apart), by the 15 separating axes; ``pick`` limits it to some pairs."""
        ii, jj = (self.ii, self.jj) if pick is None else (self.ii[pick], self.jj[pick])
        out = np.zeros(len(ii))
        reach = np.linalg.norm(h, axis=2).sum(axis=1)
        near = np.nonzero(np.linalg.norm(c[jj] - c[ii], axis=1) < reach[ii] + reach[jj])[0]
        if len(near) == 0:
            return out
        i, j = ii[near], jj[near]
        d = c[j] - c[i]
        norm = np.linalg.norm(h, axis=2, keepdims=True)
        u = h / np.where(norm < 1e-9, 1.0, norm)
        ua, ub = u[i], u[j]
        axes = np.concatenate([ua, ub, np.cross(ua[:, :, None, :], ub[:, None, :, :]).reshape(len(i), 9, 3)], axis=1)
        length = np.linalg.norm(axes, axis=2, keepdims=True)
        valid = length[..., 0] > 1e-6
        axes = axes / np.where(length < 1e-6, 1.0, length)
        ra = np.abs(np.einsum("pkx,pax->pak", h[i], axes)).sum(axis=2)
        rb = np.abs(np.einsum("pkx,pax->pak", h[j], axes)).sum(axis=2)
        overlap = ra + rb - np.abs(np.einsum("px,pax->pa", d, axes))
        out[near] = np.maximum(np.where(valid, overlap, np.inf).min(axis=1), 0.0)
        gone = np.linalg.norm(h, axis=(1, 2)) < 1e-6  # scaled away to nothing in this pose: a point, not a part
        out[gone[ii] | gone[jj]] = 0.0
        return out

    def excess(self, mats: dict[str, np.ndarray], pick: np.ndarray | None = None) -> np.ndarray:
        """How far past what is allowed each pair sinks in (<= 0: fine)."""
        c, h = self.place(mats)
        rest, allow = (self.rest, self.allow) if pick is None else (self.rest[pick], self.allow[pick])
        return self.depths(c, h, pick) - rest - allow

    def subtree(self, name: str) -> set[int]:
        if name in self._subtrees:
            return self._subtrees[name]
        self._subtrees[name] = out = self._subtree(name)
        return out

    def _subtree(self, name: str) -> set[int]:
        out, todo = set(), [name]
        while todo:
            n = todo.pop()
            if n in self.names:
                out.add(self.names.index(n))
            todo.extend(self.children[n])
        return out

    def chain(self, bone: str, stop: set[str]) -> list[str]:
        out, b = [], bone
        while b is not None and b not in stop:
            out.append(b)
            b = self.parent[b]
        return out


def ancestors(body: Body, bone: str) -> set[str]:
    out, b = set(), bone
    while b is not None:
        out.add(b)
        b = body.parent[b]
    return out


def pinned(body: Body, planted: set[str]) -> set[str]:
    """The bones that would move a planted bone if turned: each planted bone that the model has, everything above it and
    everything under it (its bottom is what is planted, a fist with the maul it holds)."""
    out: set[str] = set()
    for bone in planted:
        if bone not in body.bones:
            continue
        out |= ancestors(body, bone)
        todo = [bone]
        while todo:
            n = todo.pop()
            out.add(n)
            todo.extend(body.children[n])
    return out


def turned(pose: dict, extra: dict[str, np.ndarray]) -> dict:
    """``pose`` with ``extra`` (bone: degrees) added to its bones' rotations."""
    out = {k: dict(v) for k, v in pose.items()}
    for bone, d in extra.items():
        ch = out.setdefault(bone, {})
        ch["rotation"] = list(np.array(ch.get("rotation") or [0, 0, 0], dtype=float) + d)
    return out


class Trial:
    """One joint of one frame, turned again and again: everything it carries keeps its place on it, so a trial turn
    is the joint's own matrix and one product for the cubes it moves, not the whole pose built anew."""

    def __init__(self, body: Body, pose: dict, joint: str, mats: dict, pick: np.ndarray):
        self.body, self.pick = body, pick
        self.bone = body.bones[joint]
        ch = pose.get(joint, {})
        self.rot = np.array(ch.get("rotation") or [0, 0, 0], dtype=float)
        self.rest = {k: ch.get(k) for k in ("scale", "position")}
        above = body.parent[joint]
        self.above = mats[above] if above is not None else np.eye(4)
        self.c, self.h = body.place(mats)
        self.moved = np.nonzero(np.isin(body.owner, list(body.subtree(joint))))[0]
        self.rel = None
        if abs(np.linalg.det(mats[joint][:3, :3])) > 1e-9:
            inv = np.linalg.inv(mats[joint])
            self.rel = np.array([inv @ mats[body.names[o]] for o in body.owner[self.moved]]).reshape(-1, 4, 4)

    def excess(self, d: np.ndarray) -> np.ndarray | None:
        """How far past allowed each picked pair sinks with the joint turned ``d`` off its clip; None where the
        joint has no size in this frame."""
        if self.rel is None:
            return None
        body = self.body
        m = (self.above @ local(self.bone, {"rotation": list(self.rot + d), **self.rest})) @ self.rel
        c, h = self.c.copy(), self.h.copy()
        c[self.moved] = np.einsum("nij,nj->ni", m, body.local_c[self.moved])[:, :3]
        h[self.moved] = np.einsum("nij,nkj->nki", m[:, :3, :3], body.local_h[self.moved])
        return body.depths(c, h, self.pick) - body.rest[self.pick] - body.allow[self.pick]


def solve(body: Body, pose: dict, warm: dict[str, np.ndarray], rounds: int = 4,
          fixed: set[str] = frozenset(), hold: float = 0.0) -> dict[str, np.ndarray]:
    """The turns (bone: degrees) that clear this frame's pairs, starting from ``warm``; empty when it is clear. Bones
    in ``fixed`` (turned by an expression, not keyframes) are never turned. ``hold`` (model pixels a squared degree)
    is what moving a joint off its ``warm`` turn costs, so a frame keeps to its neighbour's fix rather than finding one
    of its own, and a turn no longer needed eases off over a few frames rather than snapping back."""
    turns = {k: v.copy() for k, v in warm.items()}

    def posed(extra: dict[str, np.ndarray]) -> dict:
        return turned(pose, extra)

    def descend(joint: str, start: np.ndarray, pick: np.ndarray, mats: dict) -> tuple[float, np.ndarray, float]:
        """The least-cost turn of ``joint`` from ``start`` by coordinate descent, its cost, and how far past allowed
        the worst pair it moves is left."""
        anchor = warm.get(joint, np.zeros(3))
        fast = Trial(body, pose, joint, mats, pick)

        def score(d: np.ndarray) -> tuple[float, float]:
            ex = fast.excess(d)
            if ex is None:  # the joint is scaled away to nothing in this frame: pose its subtree the plain way
                ex = body.excess(body.matrices(posed({**turns, joint: d}), mats, joint), pick)
            off = d - anchor
            return (float(np.maximum(ex, 0.0).sum() + COST * np.dot(d, d) + hold * np.dot(off, off)),
                    float(ex.max(initial=0.0)))

        d = start.copy()
        here, left = score(d)
        for step in (16.0, 8.0, 4.0, 2.0, 1.0):
            better = True
            while better:
                better = False
                for axis in range(3):
                    for sign in (1.0, -1.0):
                        trial = d.copy()
                        trial[axis] = np.clip(trial[axis] + sign * step, -MOST, MOST)
                        c, l = score(trial)
                        if c < here - 1e-6:
                            d, here, left, better = trial, c, l, True
        return here, d, left

    mats = body.matrices(posed(turns))
    for _ in range(rounds):
        ex = body.excess(mats)
        if ex.max(initial=0.0) <= 0.0:
            break
        worst = int(np.argmax(ex))
        a, b = body.names[body.owner[body.ii[worst]]], body.names[body.owner[body.jj[worst]]]
        common = ancestors(body, a) & ancestors(body, b)
        sides = [body.chain(a, common), body.chain(b, common)]
        sides.sort(key=lambda s: len(body.subtree(s[-1])) if s else 1 << 30)  # the lighter limb turns first
        best = None
        for side in sides:
            for joint in [j for j in side if j not in fixed][:3]:
                moved = list(body.subtree(joint))
                pick = np.nonzero(np.isin(body.owner[body.ii], moved) ^ np.isin(body.owner[body.jj], moved))[0]
                if len(pick) == 0:
                    continue
                warm_d = turns.get(joint, np.zeros(3))
                for start in ([warm_d, np.zeros(3)] if np.abs(warm_d).max() > 1e-6 else [warm_d]):
                    here, d, left = descend(joint, start, pick, mats)  # from last frame's turn, and afresh
                    if best is None or here < best[0]:
                        best = (here, joint, d, left)
            if best is not None and best[3] <= 0.0:
                break  # the lighter limb clears it: the heavier one is left as the clip drew it
        if best is None or np.allclose(best[2], turns.get(best[1], np.zeros(3))):
            break
        turns[best[1]] = best[2]
        mats = body.matrices(posed(turns))
    return {k: v for k, v in turns.items() if np.abs(v).max() > 1e-6}


def spread(series: np.ndarray, loop: bool) -> np.ndarray:
    """Eases a joint's turns (frames, 3) in and out: each frame keeps the largest turn within two frames of it that
    turns the same way as its own (any way, where it has none), then the whole is softened, wrapping round for a
    looping clip. A limb dodging one way, then the other (an abdomen aimed at wall after wall) keeps each dodge apart."""
    n = len(series)
    pad = "wrap" if loop else "edge"
    padded = np.pad(series, ((2, 2), (0, 0)), mode=pad)
    windows = np.stack([padded[k:k + n] for k in range(5)])
    own = np.sign(series)[None]
    same = (np.sign(windows) == own) | (own == 0)
    pick = np.argmax(np.where(same, np.abs(windows), -1.0), axis=0)
    held = np.take_along_axis(windows, pick[None], axis=0)[0]
    for _ in range(2):
        p = np.pad(held, ((1, 1), (0, 0)), mode=pad)
        held = 0.25 * p[:-2] + 0.5 * p[1:-1] + 0.25 * p[2:]
    return held


def soften(body: Body, poses: list[dict], eased: dict[str, np.ndarray], before: dict[str, np.ndarray],
           loop: bool) -> None:
    """Ramps each turn the last pass held for one frame alone (``eased`` off ``before``) into the frames either side,
    two thirds then a third of it, wherever that leaves the frame clear, so a still part never twitches for a frame."""
    n = len(poses)
    for bone, series in eased.items():
        base = before.get(bone, np.zeros_like(series))
        for k in np.nonzero(np.abs(series - base).max(axis=1) > 1e-6)[0]:
            delta = series[k] - base[k]
            for off, share in ((1, 2 / 3), (-1, 2 / 3), (2, 1 / 3), (-2, 1 / 3)):
                nb = (k + off) % n if loop else k + off
                if not 0 <= nb < n or np.abs(series[nb] - base[nb]).max() > 1e-6:
                    continue
                want = series[nb] + share * delta
                if np.all(np.abs(want) <= np.abs(series[nb]) + 1e-6):
                    continue
                trial = {b: s[nb] for b, s in eased.items()}
                trial[bone] = want
                if body.excess(body.matrices(turned(poses[nb], trial))).max(initial=0.0) <= 0.0:
                    series[nb] = want


def offenders(body: Body, poses: list[dict], series: dict[str, np.ndarray], fixed: set[str]) -> list[str]:
    """The joints a whole-clip solve may turn: those already turned, and the three nearest each side of every pair
    left too deep in some frame (``solve``'s choice of joints, over the whole clip)."""
    out = list(series)
    for k, pose in enumerate(poses):
        ex = body.excess(body.matrices(turned(pose, {b: s[k] for b, s in series.items()})))
        for p in np.nonzero(ex > 0.0)[0]:
            a, b = body.names[body.owner[body.ii[p]]], body.names[body.owner[body.jj[p]]]
            common = ancestors(body, a) & ancestors(body, b)
            for side in (body.chain(a, common), body.chain(b, common)):
                out += [j for j in side if j not in fixed][:3]
    return list(dict.fromkeys(out))


def settle(body: Body, poses: list[dict], start: dict[str, np.ndarray], fixed: set[str], loop: bool
           ) -> dict[str, np.ndarray]:
    """The whole clip's turns (bone: frames x 3 degrees) solved as one: what every frame's pairs sink in too far, plus
    ``COST`` a squared degree of turn, plus ``SMOOTH`` a squared degree of each turn's second difference from frame to
    frame, made least by nudging one joint's turn about one axis over a few frames at a time (a smooth bump, wide and
    coarse first, then narrower and finer), wherever a pair sinks in or a turn is held. So neighbouring frames share one
    fix rather than each finding its own, and a turn rises and lets go smoothly (#2962).

    Not yet the default (``unclip(whole=True)``, ``--whole``). Trials on Vohr's death (2026-12-10; the frame passes
    leave 17 pairs, worst 1.3 px, jerk 36 degrees): ``CLEAR`` 1 left 5 pairs, worst 1.9 px, jerk 15 degrees; ``CLEAR``
    20 left 3 pairs, worst 0.7 px, jerk 36 degrees; each took some 15 minutes of a loaded machine for the one clip.
    Neither meets 0 pairs and 10 degrees: the hinge cost lets smoothness and clearing trade, so a hard clearance
    (sinking as a constraint, smoothness the only cost) and a faster pose (only the moved subtree's pairs) are next."""
    n = len(poses)
    series = {b: s.copy() for b, s in start.items()}
    joints = offenders(body, poses, series, fixed)
    for j in joints:
        series.setdefault(j, np.zeros((n, 3)))
    picks = {}
    for j in joints:
        moved = list(body.subtree(j))
        picks[j] = np.nonzero(np.isin(body.owner[body.ii], moved) ^ np.isin(body.owner[body.jj], moved))[0]
    joints = [j for j in joints if len(picks[j])]
    if not joints:
        return {}

    def frame(k: int) -> dict:
        return turned(poses[k], {b: s[k] for b, s in series.items()})

    mats = [body.matrices(frame(k)) for k in range(n)]
    seen: dict[tuple[str, int], float] = {}  # (joint, frame): its pairs' sinking in, as posed now

    def sink(j: str, m: dict) -> float:
        return CLEAR * float(np.maximum(body.excess(m, picks[j]), 0.0).sum())

    def held(j: str, k: int) -> float:
        if (j, k) not in seen:
            seen[(j, k)] = sink(j, mats[k])
        return seen[(j, k)]

    def smooth(x: np.ndarray) -> float:
        dd = (np.roll(x, 1) - 2 * x + np.roll(x, -1)) if loop else (x[:-2] - 2 * x[1:-1] + x[2:])
        return float(SMOOTH * np.dot(dd, dd) + COST * np.dot(x, x))

    for width, stride in WIDTHS:
        half = width // 2
        bump = 0.5 - 0.5 * np.cos(2 * np.pi * (np.arange(width) + 1) / (width + 1))
        for step in NUDGES:
            for _ in range(SWEEPS):
                better = False
                for j in joints:
                    s = series[j]
                    sunk = np.array([held(j, k) > 0.0 for k in range(n)])
                    for c in range(0, n, stride):
                        frames = np.arange(c - half, c + half + 1)
                        if loop:
                            frames %= n
                        inside = (frames >= 0) & (frames < n)
                        frames, w = frames[inside], bump[inside]
                        if not (sunk[frames].any() or np.abs(s[frames]).max() > 1e-6):
                            continue
                        for axis in range(3):
                            for sign in (1.0, -1.0):
                                trial = s[:, axis].copy()
                                trial[frames] = np.clip(trial[frames] + sign * step * w, -MOST, MOST)
                                gain = smooth(trial) - smooth(s[:, axis])
                                if gain >= 0.0 and not sunk[frames].any():
                                    continue
                                tried = {}
                                for k in frames:
                                    d = s[k].copy()
                                    d[axis] = trial[k]
                                    extra = {b: x[k] for b, x in series.items()}
                                    extra[j] = d
                                    m = body.matrices(turned(poses[k], extra), mats[k], j)
                                    tried[k] = m
                                    gain += sink(j, m) - held(j, k)
                                if gain < -1e-6:
                                    s[:, axis] = trial
                                    for k, m in tried.items():
                                        mats[k] = m
                                        for q in joints:
                                            seen.pop((q, k), None)
                                    sunk[frames] = [held(j, k) > 0.0 for k in frames]
                                    better = True
                if not better:
                    break
    return {b: s for b, s in series.items() if np.abs(s).max() > 1e-6}


def second(x: np.ndarray, loop: bool) -> np.ndarray:
    """A series' second difference from frame to frame (its jerk), round the loop for a looping clip."""
    if len(x) < 3:
        return np.zeros((0,) + x.shape[1:])
    return np.roll(x, 1, axis=0) - 2 * x + np.roll(x, -1, axis=0) if loop else x[:-2] - 2 * x[1:-1] + x[2:]


def jerk(series: dict[str, np.ndarray], loop: bool) -> float:
    """The worst second difference of any joint's added turn about any axis, in degrees."""
    return max((float(np.abs(second(s, loop)).max(initial=0.0)) for s in series.values()), default=0.0)


def smoothed(y: np.ndarray, weight: float, loop: bool) -> np.ndarray:
    """The series nearest ``y`` (frames, 3) with ``weight`` a squared degree of second difference against it: one
    linear solve (a Whittaker smoother), so a turn held for a frame spreads into a rise and a fall."""
    n = len(y)
    if n < 3:
        return y.copy()
    eye = np.eye(n)
    d = np.roll(eye, 1, axis=0) - 2 * eye + np.roll(eye, -1, axis=0)
    if not loop:
        d = d[1:-1]
    return np.linalg.solve(eye + weight * d.T @ d, y)


def sinking(body: Body, poses: list[dict], series: dict[str, np.ndarray]) -> tuple[int, float]:
    """How many frames still have a pair in too deep with these turns, and the pixels of it summed."""
    frames, total = 0, 0.0
    for k, pose in enumerate(poses):
        ex = body.excess(body.matrices(turned(pose, {b: s[k] for b, s in series.items()})))
        over = float(np.maximum(ex, 0.0).sum())
        frames += over > 0.0
        total += over
    return frames, total


def consensus(body: Body, poses: list[dict], start: dict[str, np.ndarray], fixed: set[str], loop: bool,
              say=None) -> dict[str, np.ndarray]:
    """The whole clip's turns (bone: frames x 3 degrees) solved as one (#2962): every frame clear, and each joint's
    added turn smooth from frame to frame (its second difference under ``JERK`` degrees).

    Two sets are met by turns: the clear ones, frame by frame (``solve``: the nearest clear turn to where it is
    asked to start, paying ``HOLD`` to leave it), and the smooth ones (``smoothed``). They are brought together the
    way ADMM does: each frame is solved from the smooth series less what it has been owed so far, the smooth series
    is drawn again through the solved frames plus what is owed, and what a frame is owed grows by how far its solved
    turn still stands off the smooth one. So neighbouring frames are pulled to one shared fix (the jerk is paid for
    inside each frame's solve, which starts from its neighbours' turn), and a frame that can't have the smooth turn
    moves the smooth series instead of spiking off it. The best round wins: one under the jerk cap before one over it,
    then the least sunk, then the least jerk.

    Trial on Vohr's death (2026-12-13, ``unclip_trial.py ... death --whole``): 24 pairs, worst 1.46 px, jerk 5.3
    degrees, against the frame passes' 17 pairs, 1.31 px and 34.7 degrees. So the smoothness target (10 degrees) is
    met and the clearance one is not: the leg against the waist and belt stays about 1.3 px in for some 25 frames,
    which no turn of the joints ``solve`` may use clears. Off by default until those are cleared another way."""
    n = len(poses)
    zero = np.zeros((n, 3))
    x = {b: s.copy() for b, s in start.items()}
    owed: dict[str, np.ndarray] = {}

    def smooth(series: dict[str, np.ndarray]) -> dict[str, np.ndarray]:
        out = {}
        for b, y in series.items():
            weight = SMOOTHING
            z = smoothed(y, weight, loop)
            while float(np.abs(second(z, loop)).max(initial=0.0)) > JERK and weight < 1e5:
                weight *= 2
                z = smoothed(y, weight, loop)
            out[b] = np.clip(z, -MOST, MOST)
        return out

    def score(series: dict[str, np.ndarray]) -> tuple[int, float, float]:
        frames, total = sinking(body, poses, series)
        return frames, round(total, 2), round(jerk(series, loop), 2)

    def rank(sc: tuple[int, float, float]) -> tuple[bool, float, float]:
        """Smooth first, then the least sunk (to a twentieth of the starting sinking: a hair more sinking is not
        worth a spike), then the least jerk."""
        grain = max(0.05 * first[1], 0.5)
        return sc[2] > JERK, round(sc[1] / grain), sc[2]

    z = smooth(x)
    first = score(x)
    best, best_score = x, first
    if say:
        say(f"start: {best_score}")
    for turn in range(ROUNDS):
        new: dict[str, np.ndarray] = {}
        for k, pose in enumerate(poses):
            want = {b: np.clip(z[b][k] - owed.get(b, zero)[k], -MOST, MOST) for b in z}
            want = {b: d for b, d in want.items() if np.abs(d).max() > 1e-6 and b not in fixed}
            for b, d in solve(body, pose, want, rounds=6, fixed=fixed, hold=HOLD).items():
                new.setdefault(b, np.zeros((n, 3)))[k] = d
        x = new
        for b in set(x) | set(z):
            x.setdefault(b, np.zeros((n, 3)))
        z = smooth({b: x[b] + owed.get(b, zero) for b in x})
        for b in x:
            owed[b] = owed.get(b, zero) + x[b] - z[b]
        here = score(x)
        there = score(z)
        if say:
            say(f"round {turn + 1}: solved {here}, smooth {there}")
        for series, sc in ((x, here), (z, there)):
            if rank(sc) < rank(best_score):
                best, best_score = {b: s.copy() for b, s in series.items()}, sc
        if best_score[0] == 0 and best_score[2] <= JERK:
            break
    if say:
        say(f"kept: {best_score}")
    return {b: s for b, s in best.items() if np.abs(s).max() > 1e-6}


# Clips are cleared one by one and none needs another's result, so they go out to this many processes at once
# (2026-12-16: Kaplan's took the best part of an hour in one). ``EXILE_UNCLIP_JOBS=1`` keeps it to one.
JOBS = int(os.environ.get("EXILE_UNCLIP_JOBS", "5"))


def _alone(job: tuple) -> tuple[dict, dict[str, int]]:
    geo, clip, hide, skip, args = job
    return unclip(geo, clip, hide, skip, jobs=1, **args)


def unclip(geo: dict, clips: dict, hide: set[str], skip: set[str] = frozenset(), tol: float = 1.0,
           joint: float = 0.5, keep: set[str] = frozenset(),
           pins: dict[str, set[str]] | None = None, whole: bool = False,
           jobs: int = JOBS) -> tuple[dict, dict[str, int]]:
    """The clips with their parts turned clear of each other, and how many frames of each clip were turned. Bones in
    ``keep`` are never turned (a hand closed on its prop by ``geo_hands``: the joints above it turn instead, carrying
    hand and prop together). ``pins`` (clip: bones it plants on the floor) pins a clip's planted hands and feet (#2961):
    nothing above or under a planted bone turns, so only a limb carrying none of them is turned clear (a plate, a cuff,
    a coat's tail) and a crutch hand or a pushing foot stays where its gait solved it. ``whole`` solves each clip's
    turns as one after the frame-by-frame pass (``consensus``, #2962) in place of the easing passes; off by default
    until it clears as well as they do (see ``consensus``). ``jobs`` clips are solved at once, a process each."""
    todo = [n for n in clips if n.split(".")[-1] not in skip]
    if jobs > 1 and len(todo) > 1 and getattr(sys.modules["__main__"], "__file__", None):
        args = {"tol": tol, "joint": joint, "keep": keep, "pins": pins, "whole": whole}
        with ProcessPoolExecutor(min(jobs, len(todo)), mp_context=multiprocessing.get_context("spawn")) as pool:
            done = list(pool.map(_alone, [(geo, {n: clips[n]}, hide, skip, args) for n in todo]))
        out, report = dict(clips), {}
        for part, turned in done:
            out.update(part)
            report.update(turned)
        return out, report
    body = Body(geo, hide, tol, joint)
    if not body.ok:
        return clips, {}
    out, report = dict(clips), {}
    for name, clip in clips.items():
        if name.split(".")[-1] in skip:
            continue
        length = float(clip.get("animation_length", 0.0))
        times = np.round(np.arange(0.0, length + 1e-6, STEP), 4)
        loop = clip.get("loop") is True
        fixed = set(keep) | pinned(body, (pins or {}).get(name.split(".")[-1], set())) | {
            bone for bone, ch in clip.get("bones", {}).items()
            if "math." in json.dumps(ch.get("rotation", "")) or "query." in json.dumps(ch.get("rotation", ""))}
        poses = [pose_at(clip, float(t)) for t in times]
        if all(body.excess(body.matrices(p)).max(initial=0.0) <= 0.0 for p in poses):
            continue
        raw: dict[str, np.ndarray] = {}
        warm: dict[str, np.ndarray] = {}
        turned = 0
        for k, pose in enumerate(poses):
            warm = solve(body, pose, warm, fixed=fixed, hold=COST)
            turned += bool(warm)
            for bone, d in warm.items():
                raw.setdefault(bone, np.zeros((len(times), 3)))[k] = d
        if whole:  # the frame-by-frame fixes, eased, are where the whole clip's solve starts (#2962)
            eased = consensus(body, poses, raw, fixed, loop, say=lambda m: print(f"  {name.split('.')[-1]}: {m}", flush=True))
            last_passes = ()
        else:
            last_passes = (False,) * PASSES + (True,)
        # Easing can leave a frame short of its turn: solve it again from there, and ease again, so a frame's fix
        # reaches its neighbours. The last pass has the final word: each frame as eased where that is clear, else as
        # solved from it (a turn the easing could not carry, held for that frame alone).
        for last in last_passes:
            eased = {bone: spread(series, loop) for bone, series in raw.items()}
            before = {bone: series.copy() for bone, series in eased.items()}
            short = False
            for k, pose in enumerate(poses):
                start = {bone: s[k] for bone, s in eased.items() if np.abs(s[k]).max() > 1e-6}
                more = solve(body, pose, start, rounds=8, fixed=fixed, hold=HOLD)
                if last:
                    for bone in set(eased) | set(more):
                        eased.setdefault(bone, np.zeros((len(times), 3)))[k] = more.get(bone, np.zeros(3))
                    continue
                for bone, d in more.items():
                    if not np.allclose(d, start.get(bone, np.zeros(3))):
                        raw.setdefault(bone, np.zeros((len(times), 3)))[k] = d
                        short = True
            if last:
                soften(body, poses, eased, before, loop)
            elif not short:
                eased = {bone: spread(series, loop) for bone, series in raw.items()}
                break
        new = json.loads(json.dumps(clip))
        for bone, series in eased.items():
            channels = new.setdefault("bones", {}).setdefault(bone, {})
            old = channels.get("rotation")
            channels["rotation"] = {f"{t:g}": [round(float(v), 3) for v in (np.array(keyframe(old, float(t)) or [0, 0, 0])
                                                                          + series[k])]
                                    for k, t in enumerate(times)}
        out[name] = new
        report[name.split(".")[-1]] = turned
    return out, report


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("model")
    ap.add_argument("anim")
    ap.add_argument("--clips", default="", help="clips to turn (default all)")
    ap.add_argument("--hide", default="", help="bones left out with their children, comma separated")
    ap.add_argument("--materials", help="the model's materials, so soft parts (glow, cloud, gel) are left out")
    ap.add_argument("--out", help="write the turned clips here (default: report only)")
    ap.add_argument("--whole", action="store_true", help="solve each clip's turns as one (consensus, #2962)")
    args = ap.parse_args()
    geo = json.load(open(args.model))["minecraft:geometry"][0]
    data = json.load(open(args.anim))
    wanted = {c for c in args.clips.split(",") if c}
    clips = {n: c for n, c in data["animations"].items() if not wanted or n.split(".")[-1] in wanted}
    materials = json.load(open(args.materials)) if args.materials else {}
    turned, report = unclip(geo, clips, still(geo, materials, [h for h in args.hide.split(",") if h]),
                            whole=args.whole)
    for clip, frames in report.items():
        print(f"{clip}: {frames} frames turned")
    if args.out:
        data["animations"].update(turned)
        with open(args.out, "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
