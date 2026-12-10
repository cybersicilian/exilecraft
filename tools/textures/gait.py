#!/usr/bin/env python3
"""A biped boss that has lost both legs falls on its face and crawls on its arms (Ian, 2026-12-07: "damaging boss parts
and removing them really should affect how it moves ... destroying the slag regent's feet should cause it to fall over
and crawl").

    python3 tools/textures/gait.py [MODEL ...]

The fall itself is not a clip. A clip can't hold a body down under the moves it still makes, and the server poses the
hitboxes by adding clips, not stacking them, so the whole body is turned in Java (``boss/parts/Fall.java``), on the
client and on the server alike: pitched forward about the model's origin by an angle, raised by ``lift`` so its lowest
corner rests on the floor, and slid by ``shift`` so the body lying down stays centred over the entity. This script works
those out from the model itself and writes them, by whole degree, into ``assets/exile_frontier/gait/<model>.json``
(:func:`fall_tables`). The body measured is every bone but the arms (the clips pose them) and the shins and what hangs
from them (broken, they are gone).

The clips pose the limbs inside that turned body, solved against the floor so nothing sinks into it or floats over it
(:class:`Solver`):

- ``topple`` (1.8 s, one-shot on the "fall" controller): arms flung up for balance as it teeters, swung forward to
  catch the floor, planted far ahead at the impact (``Fall.IMPACT``), buckling out flat by the end;
- ``downed`` (loop): flat on its face, arms splayed on the floor, heaving, a hand twitching;
- ``push_up`` (1.0 s, one-shot): hands drawn in under the shoulders and the body pushed up off the floor;
- ``prone`` (loop) and ``crawl`` (loop, moving): propped on its arms; the crawl reaches one arm far ahead, plants it
  and hauls the body up to it, then the other. A planted hand stays where it was planted: the clip slides it back
  along the floor at the speed the body comes forward, and the Java moves the body by exactly that (``travel`` in the
  gait file, blocks a tick), so the boss lurches forward with each haul and stops between them;
- ``lie`` and ``trail`` (loops on the legs' controller): the thighs straight out behind, the stumps dragging side to
  side under the hauls;
- ``prone_strike`` (2.0 s, one-shot move): one arm (the striker) raised high off the floor and brought down far ahead
  at ``LANDS`` while the other props the weight.

A biped with a pole arm too long to crawl over (a :class:`Faller` with a :class:`Hook`, Vohr's scythe) writes the same
clips by ``hook_haul.py`` instead: it falls onto the haft and hauls itself by the blade hooked into the floor (#2736).

``apply(choreo, model)`` adds these clips (``kneel.apply`` calls it for a biped that falls) and writes the gait file.
"""
from __future__ import annotations

import json
import math
import os
import sys
from dataclasses import dataclass

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from geo_grip import Grip, Joint, Prop  # noqa: E402
from geo_preview import affine, rot  # noqa: E402

DRAFTS = os.path.join(HERE, "boss_drafts")
ASSETS = os.path.join(HERE, "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets", "exile_frontier")
TICK = 0.05

TOPPLE, DOWNED, PUSH_UP, PRONE, CRAWL, LIE, TRAIL, STRIKE = (
    "topple", "downed", "push_up", "prone", "crawl", "lie", "trail", "prone_strike")
CLIPS = (TOPPLE, DOWNED, PUSH_UP, PRONE, CRAWL, LIE, TRAIL, STRIKE)
# The fall's beats in ticks from the second leg's break, as Fall.java plays them: it sways on its stumps (TEETER), pitches
# forward faster and faster (gravity) till it hits the floor (IMPACT), rebounds (SETTLE), lies DOWNED till RISE, and
# pushes itself up onto its arms by RISEN.
TEETER, IMPACT, SETTLE, RISE, RISEN = 8, 24, 32, 92, 112
TOPPLE_LENGTH, PUSH_LENGTH = 1.8, (RISEN - RISE) * TICK
STRIKE_LENGTH, LANDS = 2.0, 1.0  # Gait.STRIKE_TELL is 20 ticks
LIFT_HAND = 6.0  # px a hand clears the floor as it reaches forward for its next haul


@dataclass(frozen=True)
class Arm:
    """An arm: its upper arm and forearm bones, how far it splays out from the body (GeckoLib z degrees, + on the
    right), and the bone whose bottom it plants (a fist, a maul, a ladle's cup)."""
    upper: str
    fore: str
    hand: str
    splay: float


@dataclass(frozen=True)
class Hook:
    """The pole arm a fallen biped hauls itself by (``hook_haul.py``): its haft (``prop``: the bone, its foot, its axis
    toward the head and the way the blade curves out from it, ``face``), the bones whose corners bite the floor
    (``bite``), the fists (``grips``, left then right; ``carrier`` holds it, the other is solved onto it), where along
    the haft each grips (``hold``, px from the foot, left then right), the line it runs along beside the body
    (``lateral``, model x, out on the carrying side clear of the head and shoulder), the joints each arm may turn
    (left then right), and bones never drawn while it lies (``hidden``: stumps, a prop held in another move)."""
    prop: Prop
    bite: tuple[str, ...]
    grips: tuple[Grip, Grip]
    carrier: str
    hold: tuple[float, float]
    lateral: float
    joints: tuple[tuple[Joint, ...], tuple[Joint, ...]]
    hidden: tuple[str, ...] = ()


def arm_joints(upper: str, fore: str, hand: str) -> tuple[Joint, ...]:
    """A shoulder turning freely (a little past straight overhead: lying flat, a body reaches out along the floor), an
    elbow that bends (and twists a little), a wrist."""
    return (Joint(upper, low=(-215.0, -180.0, -180.0)), Joint(fore, (1, 1, 0), (-150, -90, 0), (10, 90, 0)),
            Joint(hand, (1, 1, 1), (-90, -90, -120), (90, 90, 120)))


@dataclass(frozen=True)
class Faller:
    """A biped that falls: its legs (left, right), arms (left, right), the bones its head and torso are, how far it
    pitches lying flat and propped on its arms (degrees from upright), which arm strikes from the ground, and how fast
    it crawls (blocks a second, both arms whole). One with a ``hook`` (a pole arm too long to crawl over) hauls itself
    by it instead of arm over arm (``hook_haul.py``)."""
    thighs: tuple[str, str]
    shins: tuple[str, str]
    left: Arm
    right: Arm
    torso: str
    head: str
    flat: float
    propped: float
    striker: str
    speed: float
    haul: float = 28.0
    hook: Hook | None = None


FALLERS: dict[str, Faller] = {
    # It falls on the furnace's face and hauls itself on its fists: the maul's head and the ladle's cup on the floor.
    "slag_regent": Faller(("left_leg", "right_leg"), ("left_shin", "right_shin"),
                          Arm("left_arm", "left_forearm", "ladle", -8.0), Arm("right_arm", "right_forearm", "maul", 8.0),
                          "torso", "head", flat=82.0, propped=64.0, striker="right", speed=0.8, haul=28.0),
    # The Keeper goes down on its crucible and drags itself on the tongs and the torch arm's fist.
    "foundry_keeper": Faller(("left_leg", "right_leg"), ("left_shin", "right_shin"),
                             Arm("left_arm", "left_forearm", "left_tongs", -10.0),
                             Arm("right_arm", "right_forearm", "right_tongs", 10.0),
                             "torso", "head", flat=86.0, propped=66.0, striker="left", speed=0.9, haul=26.0),
    # Vohr goes down on the scythe's haft and hauls herself by its hook (#2736): both hands on the haft, the right
    # holding it near the foot, the left further up; it runs along her right side, clear of her pauldron and mask.
    "vohr_ym_terat": Faller(("left_leg", "right_leg"), ("left_shin", "right_shin"),
                            Arm("left_arm", "left_forearm", "left_hand", -8.0),
                            Arm("right_arm", "right_forearm", "right_hand", 8.0),
                            "chest", "shade", flat=84.0, propped=58.0, striker="right", speed=0.55, haul=30.0,
                            hook=Hook(Prop("scythe", (-9.5, 2.0, 0.0), (0.0, 1.0, 0.0), (-1.0, 0.0, 0.0)),
                                      ("blade", "blade_spine", "blade_edge"),
                                      (Grip("left_hand", (9.5, 28.0, 0.0), (0.139, 0.990, 0.0)),
                                       Grip("right_hand", (-9.5, 28.0, 0.0), (-0.139, 0.990, 0.0))),
                                      "right", (8.0, 22.0), -12.0,
                                      (arm_joints("left_arm", "left_forearm", "left_hand"),
                                       arm_joints("right_arm", "right_forearm", "right_hand")),
                                      ("held_spike", "blade_stump", "mask_stump", "spike_stump"))),
}


# -- the model -------------------------------------------------------------------------------------------------------

class Model:
    """A model's bones at rest: each bone's corners (homogeneous, model pixels) and its rest transform, so a pose can
    be laid out bone by bone."""

    def __init__(self, geo: dict):
        self.geo = geo
        self.bones = {b["name"]: b for b in geo["bones"]}
        self.children: dict[str, list[str]] = {}
        for b in geo["bones"]:
            self.children.setdefault(b.get("parent", ""), []).append(b["name"])
        self.corners: dict[str, np.ndarray] = {}
        for b in geo["bones"]:
            pts = []
            for cb in b.get("cubes", []):
                (x0, y0, z0), (w, h, d) = cb["origin"], cb["size"]
                c = np.array([[x, y, z, 1.0] for x in (x0, x0 + w) for y in (y0, y0 + h) for z in (z0, z0 + d)]).T
                if "rotation" in cb:
                    c = affine(cb["pivot"], rot(*cb["rotation"])) @ c
                pts.append(c)
            if pts:
                self.corners[b["name"]] = np.hstack(pts)

    def under(self, top: str) -> set[str]:
        out, todo = set(), [top]
        while todo:
            n = todo.pop()
            out.add(n)
            todo.extend(self.children.get(n, []))
        return out

    def local(self, name: str, turn) -> np.ndarray:
        """A bone's matrix turned by ``turn``: a rotation, or a key with ``rotation`` and ``position`` (a prop placed in
        a fist, ``hook_haul.py``)."""
        b = self.bones[name]
        r0 = b.get("rotation", [0, 0, 0])
        move = None
        if isinstance(turn, dict):
            move = np.array(turn.get("position", (0, 0, 0)), dtype=float)
            turn = turn.get("rotation")
        return affine(b.get("pivot", [0, 0, 0]), rot(*(a + d for a, d in zip(r0, turn or (0, 0, 0)))), move)

    def pose(self, pose: dict) -> dict[str, np.ndarray]:
        """Every bone's model matrix in ``pose`` (rotations by bone, rest-relative)."""
        done: dict[str, np.ndarray] = {}

        def of(name):
            if name not in done:
                parent = self.bones[name].get("parent")
                done[name] = (of(parent) if parent in self.bones else np.eye(4)) @ self.local(name, pose.get(name))
            return done[name]

        for n in self.bones:
            of(n)
        return done

    def points(self, mats: dict, names) -> np.ndarray:
        cols = [mats[n] @ self.corners[n] for n in names if n in self.corners]
        return np.hstack(cols)[:3].T if cols else np.zeros((0, 3))


def pitch(phi: float) -> np.ndarray:
    """The body pitched forward ``phi`` degrees (its top toward -z), about the x axis."""
    a = math.radians(-phi)
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


# -- the fall --------------------------------------------------------------------------------------------------------

class Fall:
    """The body's turn at each degree of pitch: ``lift`` (up) and ``shift`` (along z), model pixels."""

    def __init__(self, model: Model, f: Faller):
        gone = set().union(*(model.under(n) for n in (f.left.upper, f.right.upper, *f.shins)))
        self.body = [n for n in model.bones if n not in gone]
        pts = model.points(model.pose({}), self.body)
        self.lift, self.shift = [], []
        centre0 = None
        for deg in range(0, 91):
            q = pts @ pitch(deg).T
            centre = (q[:, 2].min() + q[:, 2].max()) / 2
            centre0 = centre if centre0 is None else centre0
            self.lift.append(round(float(-q[:, 1].min()), 3))
            self.shift.append(round(float(-(centre - centre0)), 3))
        self.height = {}
        for deg in (int(f.flat), int(f.propped)):
            q = pts @ pitch(deg).T
            self.height[deg] = round(float(q[:, 1].max() - q[:, 1].min()), 2)
        q = pts @ pitch(f.flat).T
        self.length = round(float(q[:, 2].max() - q[:, 2].min()), 2)

    def at(self, phi: float) -> tuple[float, float]:
        i = max(0.0, min(90.0, phi))
        a, b = int(math.floor(i)), min(90, int(math.floor(i)) + 1)
        u = i - a
        return self.lift[a] * (1 - u) + self.lift[b] * u, self.shift[a] * (1 - u) + self.shift[b] * u

    def place(self, pts: np.ndarray, phi: float) -> np.ndarray:
        lift, shift = self.at(phi)
        return pts @ pitch(phi).T + np.array([0.0, lift, shift])


def phi_at(tick: float, f: Faller) -> float:
    """The pitch ``tick`` ticks after the second leg broke, as Fall.java plays it."""
    if tick < TEETER:
        return -3.0 * math.sin(math.pi * tick / TEETER)
    if tick < IMPACT:
        u = (tick - TEETER) / (IMPACT - TEETER)
        return f.flat * u * u
    if tick < SETTLE:
        u = (tick - IMPACT) / (SETTLE - IMPACT)
        return f.flat - 5.0 * math.sin(math.pi * u) * (1 - u)
    if tick < RISE:
        return f.flat
    if tick < RISEN:
        u = (tick - RISE) / (RISEN - RISE)
        return f.flat + (f.propped - f.flat) * u * u * (3 - 2 * u)
    return f.propped


# -- solving an arm against the floor --------------------------------------------------------------------------------

class Solver:
    """Solves an arm's shoulder and elbow (GeckoLib x degrees, rest-relative) so the bottom of its hand rests on the
    floor at a given z, or stands at a given height, inside the fallen body."""

    def __init__(self, model: Model, fall: Fall):
        self.m, self.fall = model, fall
        self._rigs: dict = {}

    def _rig(self, base: dict, arm: Arm):
        """What an arm's solve needs, worked out once for a base pose: the matrix it hangs from, and its corners and
        planting point carried by the upper arm or the forearm, relative to that bone at rest."""
        key = (json.dumps(base, sort_keys=True), arm)
        if key not in self._rigs:
            m = self.m
            mats = m.pose({**base, arm.upper: [0, 0, arm.splay], arm.fore: [0, 0, 0]})
            fore_set = m.under(arm.fore)
            groups = {}
            for anchor, names in ((arm.upper, m.under(arm.upper) - fore_set), (arm.fore, fore_set)):
                inv = np.linalg.inv(mats[anchor])
                cols = [inv @ mats[n] @ m.corners[n] for n in names if n in m.corners]
                groups[anchor] = np.hstack(cols)
            hand = m.points(m.pose({}), m.under(arm.hand))
            point = np.array([(hand[:, 0].min() + hand[:, 0].max()) / 2, hand[:, 1].min(),
                              (hand[:, 2].min() + hand[:, 2].max()) / 2, 1.0])
            rest = m.pose({})
            point = np.linalg.inv(mats[arm.fore]) @ mats[arm.hand] @ np.linalg.inv(rest[arm.hand]) @ point
            parent = mats[m.bones[arm.upper]["parent"]]
            self._rigs[key] = (parent, groups, point)
        return self._rigs[key]

    def reach(self, base: dict, arm: Arm, phi: float, ux: float, fx: float):
        """Where the hand's planting point lands, the lowest corner of the arm, and the elbow's height."""
        parent, groups, point = self._rig(base, arm)
        upper = parent @ self.m.local(arm.upper, (ux, 0.0, arm.splay))
        fore = upper @ self.m.local(arm.fore, (fx, 0.0, 0.0))
        pts = np.hstack([upper @ groups[arm.upper], fore @ groups[arm.fore]])[:3].T
        elbow = fore @ np.array([*self.m.bones[arm.fore].get("pivot", [0, 0, 0]), 1.0])
        lifted = self.fall.place(np.vstack([(fore @ point)[:3], elbow[:3], pts]), phi)
        return lifted[0], float(lifted[2:, 1].min()), float(lifted[1][1])

    def solve(self, base: dict, arm: Arm, phi: float, z: float | None, y: float = 0.0, near=None, raise_=False,
              span=((-200.0, 60.0), (-150.0, 60.0))) -> tuple[float, float]:
        """Shoulder and elbow putting the arm's lowest corner at height ``y`` (the hand's point there, ``raise``d) and
        the hand's point at ``z`` (if given), nearest ``near`` (the last frame's answer) so the arm moves smoothly. The
        hand's point (the bottom middle of the hand at rest) is what slides back along the floor through a haul; the
        lowest corner is what touches it, so a tilted fist neither sinks in nor floats."""
        best, best_cost = (0.0, 0.0), math.inf

        def cost(ux, fx):
            hand, low, elbow = self.reach(base, arm, phi, ux, fx)
            c = 4.0 * abs((hand[1] if raise_ else low) - y) + (abs(hand[2] - z) if z is not None else 0.0)
            c += 40.0 * max(0.0, -0.5 - low) + 10.0 * max(0.0, 2.0 - elbow)
            if near is not None:
                c += 0.03 * (abs(ux - near[0]) + abs(fx - near[1]))
            return c

        for step in (10.0, 2.0, 0.5):
            ur, fr = span if step == 10.0 else ((best[0] - step * 5, best[0] + step * 5),
                                                (best[1] - step * 5, best[1] + step * 5))
            for ux in np.arange(ur[0], ur[1] + 1e-6, step):
                for fx in np.arange(fr[0], fr[1] + 1e-6, step):
                    c = cost(float(ux), float(fx))
                    if c < best_cost:
                        best, best_cost = (float(ux), float(fx)), c
        return round(best[0], 2), round(best[1], 2)

    def span(self, base: dict, arm: Arm, phi: float) -> tuple[float, float]:
        """How far ahead and how near the hand can plant on the floor (z, model pixels; forward is -z)."""
        zs = []
        for ux in np.arange(-200.0, 60.0, 5.0):
            for fx in np.arange(-150.0, 60.0, 5.0):
                hand, low, elbow = self.reach(base, arm, phi, float(ux), float(fx))
                if abs(low) < 0.75 and elbow > 2.0:
                    zs.append(hand[2])
        if not zs:
            raise SystemExit(f"gait: {arm.hand} can't reach the floor at {phi} degrees")
        return float(min(zs)), float(max(zs))


# -- the clips --------------------------------------------------------------------------------------------------------

def smooth(u: float) -> float:
    u = max(0.0, min(1.0, u))
    return u * u * (3 - 2 * u)


def carried(f: Faller) -> dict:
    """Both arms lifted clear of the floor, forearms raised: how a body down on its stumps holds a maul off the ground."""
    return {f.left.upper: [-25.0, 0.0, f.left.splay], f.right.upper: [-25.0, 0.0, f.right.splay],
            f.left.fore: [-55.0, 0.0, 0.0], f.right.fore: [-55.0, 0.0, 0.0]}


def _arm_pose(arm: Arm, sol) -> dict:
    return {arm.upper: [sol[0], 0.0, arm.splay], arm.fore: [sol[1], 0.0, 0.0]}


@dataclass
class Built:
    clips: dict
    gait: dict


def build(model_name: str, geo: dict) -> Built:
    f = FALLERS[model_name]
    if f.hook is not None:  # it hauls itself by its pole arm
        import hook_haul
        return hook_haul.build(model_name, geo)
    m = Model(geo)
    fall = Fall(m, f)
    s = Solver(m, fall)
    arms = {"left": f.left, "right": f.right}
    look = {f.head: [-0.55 * f.propped, 0.0, 0.0]}  # the head turned back up to look where it crawls

    # Propped on both arms: each hand planted midway through its haul.
    near_l, far_l = s.span(look, f.left, f.propped)[::-1]
    near_r, far_r = s.span(look, f.right, f.propped)[::-1]
    far, near = max(far_l, far_r), min(near_l, near_r)  # both hands plant within both arms' reach
    mid = (far + near) / 2 - 0.1 * (near - far)  # a little forward of the middle of what it can reach
    haul = min(f.haul, 0.6 * (near - far))  # px a hand pulls the body forward: a heave, not its whole reach
    far, near = mid - haul / 2, mid + haul / 2
    rest_z = (far + near) / 2
    props = {k: s.solve(look, a, f.propped, rest_z) for k, a in arms.items()}
    prone_pose = {**look, **_arm_pose(f.left, props["left"]), **_arm_pose(f.right, props["right"])}

    # The crawl: one haul per arm a cycle, each half a cycle long, at the speed asked for.
    cycle = max(20, 2 * round(2 * haul / 16.0 / f.speed * 20 / 2))  # ticks, even
    half = cycle // 2
    keys, travel = [], []
    last = dict(props)
    for tick in range(0, cycle + 1, 2):
        u = tick / cycle
        torso = {f.torso: [0.0, 0.0, 3.0 * math.sin(2 * math.pi * u)],
                 f.head: [look[f.head][0] + 4.0 * math.sin(4 * math.pi * u), 0.0, 0.0]}
        pose = dict(torso)
        for side, arm in arms.items():
            p = (u + (0.5 if side == "right" else 0.0)) % 1.0
            if p < 0.5:  # pulling: planted, sliding back as the body comes forward
                z, y = far + haul * smooth(p / 0.5), 0.0
            else:  # reaching: lifted and swung forward for the next haul
                w = (p - 0.5) / 0.5
                z, y = near - haul * smooth(w), LIFT_HAND * math.sin(math.pi * w)
            last[side] = s.solve(torso, arm, f.propped, z, y, near=last[side])
            pose.update(_arm_pose(arm, last[side]))
        keys.append({"t": round(tick * TICK, 3), "pose": pose})
    for tick in range(cycle):
        p = (tick / cycle) % 0.5 / 0.5
        q = ((tick + 1) / cycle) % 0.5 / 0.5 if (tick + 1) % half else 1.0
        travel.append(round(haul * (smooth(q) - smooth(p)) / 16.0, 5))

    # Lying flat: arms splayed out on the floor beside it, its head turned to rest on one cheek.
    flat_look = {f.head: [-0.25 * f.flat, 22.0, 0.0]}
    splay = {k: Arm(a.upper, a.fore, a.hand, a.splay * 6.5) for k, a in arms.items()}
    downs = {k: s.solve(flat_look, a, f.flat, None) for k, a in splay.items()}
    down_pose = {**flat_look, **{n: v for k, a in splay.items() for n, v in _arm_pose(a, downs[k]).items()}}
    heave = {f.torso: [-2.0, 0.0, 0.0], f.head: [flat_look[f.head][0] - 3, 20.0, 0.0]}
    twitch = dict(down_pose)
    twitch[splay[f.striker].fore] = [downs[f.striker][1] - 12.0, 0.0, 0.0]
    downed = {"length": 3.0, "loop": True, "keys": [
        {"t": 0.0, "pose": down_pose}, {"t": 1.2, "ease": "in_out", "pose": {**down_pose, **heave}},
        {"t": 1.9, "ease": "in_out", "pose": {**twitch, **heave}}, {"t": 2.1, "ease": "in_out", "pose": down_pose},
        {"t": 3.0, "ease": "in_out", "pose": down_pose}]}

    # The topple: arms up as it teeters, forward as it goes, planted far ahead as it lands, buckling out flat.
    up = {f.left.upper: [-150.0, 0.0, -25.0], f.right.upper: [-150.0, 0.0, 25.0],
          f.left.fore: [-20.0, 0.0, 0.0], f.right.fore: [-20.0, 0.0, 0.0], f.head: [-15.0, 0.0, 0.0]}
    forward = {f.left.upper: [-95.0, 0.0, f.left.splay], f.right.upper: [-95.0, 0.0, f.right.splay],
               f.left.fore: [-15.0, 0.0, 0.0], f.right.fore: [-15.0, 0.0, 0.0], f.head: [-25.0, 0.0, 0.0]}
    tuck = {f.head: [-0.4 * f.flat, 0.0, 0.0]}
    catch = {k: s.solve(tuck, a, phi_at(IMPACT, f), far) for k, a in arms.items()}
    catch_pose = {**tuck, **_arm_pose(f.left, catch["left"]), **_arm_pose(f.right, catch["right"])}
    reaching = {k: s.solve(tuck, a, phi_at(IMPACT - 3, f), far - 4, 3.0) for k, a in arms.items()}
    reach_pose = {**tuck, **_arm_pose(f.left, reaching["left"]), **_arm_pose(f.right, reaching["right"])}
    buckle = {k: s.solve(tuck, splay[k], phi_at(SETTLE, f), None, near=catch[k]) for k in arms}
    buckle_pose = {**tuck, **{n: v for k, a in splay.items() for n, v in _arm_pose(a, buckle[k]).items()}}
    clear = carried(f)
    topple = {"length": TOPPLE_LENGTH, "loop": False, "keys": [
        {"t": 0.0, "pose": clear}, {"t": 0.3, "ease": "out_cubic", "pose": up},
        {"t": 0.6, "ease": "in_out", "pose": forward}, {"t": (IMPACT - 3) * TICK, "ease": "in_cubic", "pose": reach_pose},
        {"t": IMPACT * TICK, "ease": "linear", "pose": catch_pose},
        {"t": SETTLE * TICK, "ease": "out_cubic", "pose": buckle_pose},
        {"t": TOPPLE_LENGTH, "ease": "in_out", "pose": down_pose}]}

    # The push up: hands drawn in under the shoulders, then the body pushed up onto them.
    tucked = {k: s.solve(look, a, f.flat, near, near=downs[k]) for k, a in arms.items()}
    mid = phi_at((RISE + RISEN) / 2, f)
    pushing = {k: s.solve(look, a, mid, (near + rest_z) / 2, near=tucked[k]) for k, a in arms.items()}
    push_up = {"length": PUSH_LENGTH, "loop": False, "keys": [
        {"t": 0.0, "pose": down_pose},
        {"t": 0.3, "ease": "in_out", "pose": {**look, **_arm_pose(f.left, tucked["left"]), **_arm_pose(f.right, tucked["right"])}},
        {"t": 0.65, "ease": "in_out", "pose": {**look, **_arm_pose(f.left, pushing["left"]), **_arm_pose(f.right, pushing["right"])}},
        {"t": PUSH_LENGTH, "ease": "out_cubic", "pose": prone_pose}]}

    # The strike from the ground: the striker's arm raised high, then brought down far ahead; the other props it.
    striker, prop = arms[f.striker], arms["left" if f.striker == "right" else "right"]
    lean = {f.torso: [0.0, 0.0, -6.0 if f.striker == "right" else 6.0]}
    braced = s.solve({**look, **lean}, prop, f.propped, rest_z, near=props["left" if f.striker == "right" else "right"])
    raised = s.solve({**look, **lean}, striker, f.propped, None, y=60.0, raise_=True)
    struck = s.solve({**look, **lean}, striker, f.propped, far - 0.35 * haul, near=raised)
    held = {**look, **lean, **_arm_pose(prop, braced)}
    strike = {"length": STRIKE_LENGTH, "loop": False, "marks": {"ring": [LANDS, 2.0]}, "keys": [
        {"t": 0.0, "pose": prone_pose}, {"t": 0.6, "ease": "out_cubic", "pose": {**held, **_arm_pose(striker, raised)}},
        {"t": 0.85, "ease": "in_out", "pose": {**held, **_arm_pose(striker, raised)}},
        {"t": LANDS, "ease": "in_cubic", "pose": {**held, **_arm_pose(striker, struck)}},
        {"t": 1.45, "ease": "linear", "pose": {**held, **_arm_pose(striker, struck)}},
        {"t": STRIKE_LENGTH, "ease": "in_out", "pose": prone_pose}]}

    # The legs: straight out behind (the turned body lays them down), the stumps swinging opposite the hauling arm.
    still = {t: [0.0, 0.0, 0.0] for t in f.thighs}
    sway = [{"t": round(u * cycle * TICK, 3), "ease": "in_out", "pose": {
        f.thighs[0]: [-2.0, 0.0, -5.0 * math.sin(2 * math.pi * u)],
        f.thighs[1]: [-2.0, 0.0, -5.0 * math.sin(2 * math.pi * u)]}} for u in (0.0, 0.25, 0.5, 0.75, 1.0)]

    clips = {
        TOPPLE: topple, DOWNED: downed, PUSH_UP: push_up,
        PRONE: {"length": 4.0, "loop": True, "keys": [
            {"t": 0.0, "pose": prone_pose},
            {"t": 2.0, "ease": "in_out", "pose": {**prone_pose, f.torso: [-2.5, 0.0, 0.0],
                                                   f.head: [look[f.head][0] - 4, 0.0, 0.0]}},
            {"t": 4.0, "ease": "in_out", "pose": prone_pose}]},
        CRAWL: {"length": round(cycle * TICK, 3), "loop": True, "keys": keys},
        LIE: {"length": 1.0, "loop": True, "keys": [{"t": 0.0, "pose": still}, {"t": 1.0, "pose": still}]},
        TRAIL: {"length": round(cycle * TICK, 3), "loop": True, "keys": sway},
        STRIKE: strike,
    }
    gait = {"flat": f.flat, "propped": f.propped, "lift": fall.lift, "shift": fall.shift,
            "height": {"flat": fall.height[int(f.flat)], "propped": fall.height[int(f.propped)]},
            "length": fall.length, "crawl": {"ticks": cycle, "travel": travel}, "haul": round(haul, 2)}
    return Built(clips, gait)


def check(model_name: str, geo: dict, clips: dict) -> list[str]:
    """Every key of the prone clips with no corner more than a pixel under the floor, at the pitch it plays at; and, for
    one that hauls by a hook, both fists on the haft in every key."""
    f, m = FALLERS[model_name], Model(geo)
    fall = Fall(m, f)
    hidden = set().union(*(m.under(n) for n in f.shins + (f.hook.hidden if f.hook else ())))
    names = [n for n in m.bones if n not in hidden]
    out = []
    if f.hook is not None:
        import hook_haul
        haul = hook_haul.Haul(geo, f)
        for clip in (PRONE, CRAWL, STRIKE, DOWNED, PUSH_UP, TOPPLE):
            for key in clips[clip]["keys"]:
                miss = haul.miss({b: (v if isinstance(v, dict) else {"rotation": v}) for b, v in key["pose"].items()})
                if miss > hook_haul.GRIP_MISS:
                    out.append(f"{model_name} {clip} at {key['t']}s: a fist {miss:.1f} px off the haft")
    for clip in (PRONE, CRAWL, STRIKE, DOWNED, PUSH_UP, TOPPLE):
        for key in clips[clip]["keys"]:
            t = key["t"] / TICK
            phi = {PRONE: f.propped, CRAWL: f.propped, STRIKE: f.propped, DOWNED: f.flat,
                   PUSH_UP: phi_at(RISE + t, f), TOPPLE: phi_at(t, f)}[clip]
            low = float(fall.place(m.points(m.pose(key["pose"]), names), phi)[:, 1].min())
            if low < -1.5:  # a tilted box's corner dips a little
                out.append(f"{model_name} {clip} at {key['t']}s: {-low:.1f} px under the floor")
    return out


def apply(choreo: dict, model: str) -> dict:
    """Adds the fallen biped's clips to its choreography (``kneel.apply`` calls it) and returns its gait file's fall
    and crawl, which ``kneel.py`` writes with the hobbles (:func:`write`)."""
    geo = load_geo(model)
    built = build(model, geo)
    choreo.setdefault("clips", {}).update(built.clips)
    leave_out(choreo, CLIPS)
    for line in check(model, geo, built.clips):
        print("gait:", line, file=sys.stderr)
    return built.gait


def leave_out(choreo: dict, clips) -> None:
    """Springs, hangs and steadied bones play in none of ``clips``: a wounded body's limbs are posed outright."""
    for kind in ("springs", "hangs", "steady"):
        for spec in choreo.get(kind, {}).values():
            if spec.get("only"):
                continue
            spec["except"] = list(spec.get("except", [])) + [c for c in clips if c not in spec.get("except", [])]


def write(model: str, data: dict) -> str:
    """Writes a model's gait file beside its other assets; returns its path."""
    os.makedirs(os.path.join(ASSETS, "gait"), exist_ok=True)
    path = os.path.join(ASSETS, "gait", model + ".json")
    with open(path, "w") as fh:
        fh.write(json.dumps({"_doc": "gait.py and kneel.py: the wounded body's turn (Fall.java) and strides; model px",
                             **data}, indent=1) + "\n")
    return path


def load_geo(model: str) -> dict:
    with open(os.path.join(DRAFTS, model + ".geo.json")) as fh:
        return json.load(fh)["minecraft:geometry"][0]


def main(models: list[str]) -> int:
    for model in models or list(FALLERS):
        built = build(model, load_geo(model))
        print(f"{model}: crawl {built.gait['crawl']['ticks']} ticks a cycle, hauls {built.gait['haul']} px, "
              f"{sum(built.gait['crawl']['travel']) * 20 / built.gait['crawl']['ticks']:.2f} blocks/s; "
              f"lying {built.gait['height']}")
        for line in check(model, load_geo(model), built.clips):
            print("  ", line)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
