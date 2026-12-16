#!/usr/bin/env python3
"""Hands that act like hands: fingers that curl, fists that close round what they hold, and a free hand that rests,
claws, splays or points as the clip calls for it (Ian, 2026-12-09: "things like dread lich and vohr and kaplan need
attention paid to their hand posing").

Nothing here knows any boss. A model names its hands (``Hand``: the palm bone, each finger's bones from knuckle to
tip, the thumb's, and which way each closes and fans), and each clip names what each hand does over time
(``[(t, "rest"), (0.6, "splay"), ...]``, eased between). Three tools:

- ``split``: a finger drawn as one bone gets a second joint, its far cubes moved to a ``*_tip`` child (cubes that
  cross the joint are cut), so a fist can wrap instead of bending as a rigid bar.
- ``shaped``: the finger rotations for a named pose (``POSES``) or a blend of two.
- ``posed``: a pass over baked clips (``bosses.py``, ``bake_clips.py`` run it after ``unclip``): every frame each hand
  takes its track's pose, and a hand that holds a prop (``Hold``) is turned at the wrist so its fist's tube runs
  along the prop's baked line, then the prop is set back on that line through the fist's hollow
  (``geo_grip.place``). The prop keeps the path the clip gave it; the hand closes on it instead of the haft passing
  through an open palm.

Rotations are Bedrock degrees on the bone's axes as ``geo_preview.rot`` draws them; positions are model pixels.
"""
from __future__ import annotations

import copy
from dataclasses import dataclass, field, replace

import numpy as np

from anim import EASE, euler_near
from geo_grip import Prop, Rig, unit
from geo_preview import keyframe, rot

Vec = tuple[float, float, float]
FPS = 20
HOLD_EASE = 0.34  # the most a hold's weight on the wrist and the prop changes in a frame: three frames to take or let go
WRIST_STEP = 40.0  # degrees a frame the hold may turn the wrist; the audit calls 60 a frame a snap


# -- the shapes a hand takes -----------------------------------------------------------------------------------------

@dataclass(frozen=True)
class Shape:
    """Degrees each finger closes at the knuckle and at the tip joint (index to little), the thumb's two joints, and
    how far the fingers fan apart (the outer fingers turn this far, the inner ones a third of it)."""
    base: tuple[float, float, float, float]
    tip: tuple[float, float, float, float]
    thumb: tuple[float, float]
    spread: float = 0.0


POSES: dict[str, Shape] = {
    # A hand at rest is never flat: each finger a little more curled than the one before it, the thumb lying in.
    "rest": Shape((12, 16, 21, 26), (18, 22, 27, 32), (10, 12), 4),
    # Closed round a haft: the fingers wrap it, the thumb over them.
    "grip": Shape((78, 82, 86, 90), (88, 88, 88, 88), (38, 42), 0),
    "fist": Shape((96, 98, 100, 102), (104, 104, 104, 104), (48, 62), 0),
    # Hooked to rake or seize: knuckles nearly straight, tips bent hard, fingers apart.
    "claw": Shape((22, 24, 26, 28), (72, 74, 76, 78), (18, 40), 14),
    # Spread to cast or command: straight, fanned wide, the thumb out.
    "splay": Shape((-6, -3, -3, -6), (4, 4, 4, 4), (-22, 0), 22),
    # Beckoning, half closed, palm up: a hand offered or calling.
    "cup": Shape((34, 36, 38, 40), (30, 30, 30, 30), (22, 8), 6),
    # The index straight, the rest a fist.
    "point": Shape((0, 98, 100, 102), (4, 104, 104, 104), (48, 62), 0),
    # Clenched in anger or pain, harder than a fist round nothing.
    "clench": Shape((104, 106, 108, 110), (112, 112, 112, 112), (56, 70), 0),
}


def mix(a: Shape, b: Shape, x: float) -> Shape:
    def lerp(p, q):
        return tuple(float(u + (v - u) * x) for u, v in zip(p, q))
    return Shape(lerp(a.base, b.base), lerp(a.tip, b.tip), lerp(a.thumb, b.thumb), a.spread + (b.spread - a.spread) * x)


@dataclass(frozen=True)
class Hand:
    """A hand: its palm bone (the wrist turns it), its fingers index to little, each its bones knuckle to tip, its
    thumb's bones, and the turn (degrees a degree, on the bones' own axes) that closes a finger toward the palm, fans
    the fingers apart (index one way, little the other) and closes the thumb."""
    palm: str
    fingers: tuple[tuple[str, ...], ...]
    thumb: tuple[str, ...]
    curl: Vec
    spread: Vec
    thumb_curl: Vec


def shaped(hand: Hand, shape: Shape) -> dict[str, list[float]]:
    """Each finger and thumb bone's rotation for ``shape``."""
    out: dict[str, list[float]] = {}
    curl, fan = np.array(hand.curl, dtype=float), np.array(hand.spread, dtype=float)
    n = len(hand.fingers)
    for i, bones in enumerate(hand.fingers):
        k = min(i, 3)
        side = (i - (n - 1) / 2) / max(1.0, (n - 1) / 2)  # -1 index .. +1 little
        fanned = fan * shape.spread * (side if abs(side) > 0.5 else side / 3 * 2)
        for j, bone in enumerate(bones):
            angle = shape.base[k] if j == 0 else shape.tip[k]
            out[bone] = [round(float(v), 3) for v in curl * angle + (fanned if j == 0 else 0.0)]
    tc = np.array(hand.thumb_curl, dtype=float)
    for j, bone in enumerate(hand.thumb):
        out[bone] = [round(float(v), 3) for v in tc * shape.thumb[min(j, 1)]]
    return out


def at_time(track: list[tuple[float, str]], t: float) -> Shape:
    """The shape a track gives at ``t``: each key's pose, eased in and out toward the next."""
    keys = sorted(track)
    if t <= keys[0][0]:
        return POSES[keys[0][1]]
    for (t0, a), (t1, b) in zip(keys, keys[1:]):
        if t0 <= t <= t1:
            x = 0.0 if t1 <= t0 else (t - t0) / (t1 - t0)
            return mix(POSES[a], POSES[b], float(EASE["in_out"](np.array([x]))[0]))
    return POSES[keys[-1][1]]


# -- a second joint for a one-bone finger ----------------------------------------------------------------------------

def split(bones: list[dict], materials: dict, name: str, frac: float = 0.5, tip: str | None = None) -> str:
    """Give finger bone ``name`` a tip joint ``frac`` of the way from its knuckle (its pivot) to its far end: cubes
    past the joint move to a new child bone, cubes across it are cut in two, and the child wears the finger's material.
    Returns the tip bone's name (``tip``, or the finger's name with ``_tip`` before a side suffix)."""
    byname = {b["name"]: b for b in bones}
    b = byname[name]
    pivot = np.array(b["pivot"], dtype=float)
    corners = [np.array(c["origin"]) + np.array(c["size"]) * np.array(k)
               for c in b.get("cubes", []) for k in np.ndindex(2, 2, 2)]
    far = max(corners, key=lambda p: float(np.linalg.norm(p - pivot)))
    d = far - pivot
    ax = int(np.argmax(np.abs(d)))  # the finger runs along this axis
    cut = float(pivot[ax] + d[ax] * frac)
    sign = 1.0 if d[ax] > 0 else -1.0
    near, beyond = [], []
    for c in b.get("cubes", []):
        lo, hi = c["origin"][ax], c["origin"][ax] + c["size"][ax]
        mid = (lo + hi) / 2
        if c.get("rotation") or hi <= cut or lo >= cut:  # wholly one side (a turned cube goes by its middle)
            (beyond if (mid - cut) * sign > 0 else near).append(c)
            continue
        low, high = copy.deepcopy(c), copy.deepcopy(c)
        low["size"][ax] = round(cut - lo, 4)
        high["origin"][ax], high["size"][ax] = round(cut, 4), round(hi - cut, 4)
        near.append(low if sign > 0 else high)
        beyond.append(high if sign > 0 else low)
    if not beyond:
        raise SystemExit(f"split: nothing of {name} lies past its joint")
    b["cubes"] = near
    if tip is None:
        head, _, side = name.rpartition("_")
        tip = f"{head}_tip_{side}" if side in ("l", "r") else f"{name}_tip"
    joint = [float(v) for v in pivot]
    joint[ax] = cut
    # its other two axes: where the finger's shaft runs at the cut, so the tip bends about the finger's own line
    shaft = [c for c in near + beyond if not c.get("rotation")]
    for k in range(3):
        if k != ax and shaft:
            joint[k] = round(float(np.mean([c["origin"][k] + c["size"][k] / 2 for c in shaft])), 4)
    child = {"name": tip, "parent": name, "pivot": [round(v, 4) for v in joint], "cubes": beyond}
    bones.insert(bones.index(b) + 1, child)
    if name in materials:
        materials[tip] = copy.deepcopy(materials[name])
    return tip


# -- holding a prop ---------------------------------------------------------------------------------------------------

@dataclass(frozen=True)
class Hold:
    """A hand that carries a prop: the prop (its bone a child of the hand's chain), the fist's hollow and its tube's
    direction on the palm bone in the geo file's coordinates with the fingers in ``POSES["grip"]`` (``fist`` measures
    them when left out), and how
    far the wrist may bend from where the clip keys it, degrees."""
    prop: Prop
    hollow: Vec | None = None
    tube: Vec | None = None
    reach: float = 80.0
    only: tuple[str, ...] = ()  # the clips it is held in (a prop shown only in them); all when empty
    way: float | None = None  # which end of the haft the fist takes (+1 up the prop's axis); the nearer when left out


@dataclass(frozen=True)
class Link:
    """A joint that flexes with the one above it, as a finger's last joint does with its middle one (one tendon runs
    both): each frame ``bone`` turns ``offset`` plus ``gain`` times ``driver``'s keyed turn, on top of its own keys.
    For a model whose fingers the clips key already but whose tips they leave stiff."""
    driver: str
    gain: float = 0.7
    offset: Vec = (0.0, 0.0, 0.0)


@dataclass(frozen=True)
class Follow:
    """A hand whose shape follows an angle the clips already key, such as an old one-piece claw bone's curl, so a model
    given finger joints keeps what each clip meant: ``shut`` degrees on ``axis`` of ``bone`` is ``shut_pose``, 0 is
    ``rest`` and ``open`` degrees the other way ``open_pose``. Used where a clip has no track for the hand."""
    bone: str
    axis: int = 0
    shut: float = -60.0
    shut_pose: str = "claw"
    open: float = 20.0
    open_pose: str = "splay"

    def shape(self, angle: float) -> Shape:
        if angle * self.shut > 0:
            return mix(POSES["rest"], POSES[self.shut_pose], min(angle / self.shut, 1.0))
        return mix(POSES["rest"], POSES[self.open_pose], min(angle / self.open, 1.0))


def fist(rig: Rig, hand: Hand) -> tuple[Vec, Vec]:
    """The fist's hollow and tube, measured: with the fingers in ``POSES["grip"]``, the mean of every finger's knuckle,
    joints and tip end in the palm's own frame (the geo file's coordinates), and the line from the first knuckle to the
    last. A ``Hold`` that names neither takes these."""
    pose = {k: {"rotation": v} for k, v in shaped(hand, POSES["grip"]).items()}
    undo = np.linalg.inv(rig.matrix(pose, hand.palm))
    points = []
    for chain in hand.fingers:
        root = np.array(rig.bones[chain[0]]["pivot"], dtype=float)
        points.append(root)
        for bone in chain[1:]:
            points.append((undo @ rig.matrix(pose, bone) @ np.array([*rig.bones[bone]["pivot"], 1.0]))[:3])
        last = rig.bones[chain[-1]]
        corners = [np.array(c["origin"], dtype=float) + np.array(c["size"], dtype=float) * np.array(q)
                   for c in last.get("cubes", []) for q in np.ndindex(2, 2, 2)]
        if corners:
            m = undo @ rig.matrix(pose, chain[-1])
            points.append(max(((m @ np.array([*p, 1.0]))[:3] for p in corners), key=lambda p: np.linalg.norm(p - root)))
    hollow = np.mean(points, axis=0)
    first = np.array(rig.bones[hand.fingers[0][0]]["pivot"], dtype=float)
    last = np.array(rig.bones[hand.fingers[-1][0]]["pivot"], dtype=float)
    return tuple(map(float, hollow)), tuple(map(float, unit(last - first)))


@dataclass
class Spec:
    """A model's hands and what each clip does with them: ``tracks[clip][palm]`` is ``[(t, pose), ...]``; a hand a
    clip doesn't list takes ``default[palm]`` (a pose name), and a hand in ``holds`` holds its prop in every frame
    its pose is ``grip`` or ``fist`` (or a blend at least half way to one)."""
    hands: list[Hand]
    default: dict[str, str]
    tracks: dict[str, dict[str, list[tuple[float, str]]]] = field(default_factory=dict)
    holds: dict[str, Hold] = field(default_factory=dict)
    follow: dict[str, Follow] = field(default_factory=dict)
    links: dict[str, Link] = field(default_factory=dict)


def channel_at(ch, t: float) -> list[float] | None:
    v = keyframe(ch, t)
    return None if v is None else [float(x) for x in v]


def frame_pose(clip: dict, t: float) -> dict:
    out = {}
    for bone, ch in clip.get("bones", {}).items():
        out[bone] = {k: channel_at(ch.get(k), t) for k in ("rotation", "position") if ch.get(k) is not None}
    return out


def times_of(clip: dict) -> list[float]:
    length = float(clip.get("animation_length", 0.0))
    n = int(round(length * FPS))
    return [round(i / FPS, 4) for i in range(n + 1)] or [0.0]


def closed(shape: Shape) -> float:
    """How shut a shape is round a haft, 0 open to 1 a full grip."""
    return float(np.clip(np.mean(shape.base) / np.mean(POSES["grip"].base), 0.0, 1.0))


def turned_wrist(rig: Rig, pose: dict, hand: str, hold: Hold, along: np.ndarray, ref: np.ndarray,
                 way: float | None = None) -> tuple[list[float], float, float]:
    """The palm's rotation (on top of its rest) that turns the fist's tube onto ``along`` by the smallest turn, the
    roll about the tube left as the clip has it, no more than ``hold.reach`` degrees from the keyed wrist. Returns
    the rotation, the end of the haft the fist took (``way``: +1 along the prop's axis, -1 against it) and the turn
    the fit needed."""
    m = rig.matrix(pose, hand)
    tube = unit(m[:3, :3] @ np.array(hold.tube, dtype=float))
    # A fist holds a haft either way up, and keeps the end it took in the clip's first held frame. The end is kept
    # as a sign on the haft's own axis, not as a direction in the world: a body that spins half round in a frame (a
    # fouette, a long step) carries haft and fist with it, and a remembered world direction then read as the other
    # end, so the wrist threw the fist 120 degrees over and back in a frame (#3149).
    if way is None:
        way = 1.0 if float(tube @ along) >= 0 else -1.0
    target = way * along
    axis = np.cross(tube, target)
    s, c = float(np.linalg.norm(axis)), float(np.clip(tube @ target, -1.0, 1.0))
    need = float(np.degrees(np.arctan2(s, c)))
    angle = min(need, hold.reach)
    if s < 1e-9 or angle < 1e-3:
        return list(map(float, ref)), way, need
    k = axis / s
    a = np.radians(angle)
    kx = np.array([[0, -k[2], k[1]], [k[2], 0, -k[0]], [-k[1], k[0], 0]])
    turn = np.eye(3) + np.sin(a) * kx + (1 - np.cos(a)) * kx @ kx
    b = rig.bones[hand]
    parent = rig.matrix(pose, b["parent"])[:3, :3] if b.get("parent") in rig.bones else np.eye(3)
    world = turn @ m[:3, :3]
    rest = np.array(b.get("rotation", [0, 0, 0]), dtype=float)
    local = np.linalg.inv(parent) @ world
    return [float(v) for v in euler_near(local[None], ref + rest)[0] - rest], way, need


def thinned(frames: dict[str, list[float]], tol: float = 0.05) -> dict[str, list[float]]:
    """Per-frame keys less the ones the keys either side give by straight interpolation (within ``tol``): a held
    pose is two keys, not one a frame, and the motion between is unchanged."""
    keys = sorted(frames.items(), key=lambda kv: float(kv[0]))
    if len(keys) < 3:
        return dict(keys)
    out = [keys[0]]
    for (t, v), (t1, v1) in zip(keys[1:-1], keys[2:]):
        t0, v0 = float(out[-1][0]), out[-1][1]
        x = (float(t) - t0) / (float(t1) - t0)
        if any(abs(a + (c - a) * x - b) > tol for a, b, c in zip(v0, v, v1)):
            out.append((t, v))
    out.append(keys[-1])
    return dict(out)


def posed(geo: dict, clips: dict, spec: Spec) -> dict:
    """``clips`` (baked, ``{name: clip}``) with every hand posed frame by frame as ``spec`` says (see the module)."""
    from geo_grip import place  # noqa: PLC0415
    rig = Rig(geo)
    out = {}
    for name, clip in clips.items():
        tracks = spec.tracks.get(name.split(".")[-1], {})
        clip = copy.deepcopy(clip)
        bones = clip.setdefault("bones", {})
        ts = times_of(clip)
        written: dict[tuple[str, str], dict[str, list[float]]] = {}
        clip_name = name.split(".")[-1]
        for hand in spec.hands:
            # A clip that moves nothing of this arm (the legs' kneel, lie and trail, a shadow's wisps) plays on a
            # controller of its own; keyed here it would override the arm's own clip, its prop and grip with it (#2736).
            if hand.palm not in tracks and not any(b in bones for b in rig.chain(hand.palm)[-3:]):
                continue
            track = tracks.get(hand.palm) or [(0.0, spec.default.get(hand.palm, "rest"))]
            follow = None if hand.palm in tracks else spec.follow.get(hand.palm)
            if follow is not None and bones.get(follow.bone, {}).get("rotation") is None:
                follow = None
            hold = spec.holds.get(hand.palm)
            if hold is not None and hold.only and clip_name not in hold.only:
                hold = None
            if hold is not None and (hold.hollow is None or hold.tube is None):
                hollow, tube = fist(rig, hand)
                hold = replace(hold, hollow=hold.hollow or hollow, tube=hold.tube or tube)
            wrist_ref = prop_ref = held = lag = None
            way = hold.way if hold is not None else None
            for t in ts:
                key = f"{t:g}"
                shape = (follow.shape((channel_at(bones[follow.bone]["rotation"], t) or [0.0] * 3)[follow.axis])
                         if follow is not None else at_time(track, t))
                for bone, r in shaped(hand, shape).items():
                    base = channel_at(bones.get(bone, {}).get("rotation"), t) or [0.0, 0.0, 0.0]
                    written.setdefault((bone, "rotation"), {})[key] = [round(a + b, 3) for a, b in zip(base, r)]
                if hold is None:
                    continue
                pose = frame_pose(clip, t)
                keyed = np.array(pose.get(hand.palm, {}).get("rotation") or [0.0, 0.0, 0.0], dtype=float)
                prop_keyed = {k: pose.get(hold.prop.bone, {}).get(k) or [0.0, 0.0, 0.0] for k in ("rotation", "position")}
                w = float(np.clip((closed(shape) - 0.5) / 0.5, 0.0, 1.0))
                wrist = keyed
                if w > 0:
                    pm = rig.matrix(pose, hold.prop.bone)
                    along = unit(pm[:3, :3] @ np.array(hold.prop.axis, dtype=float))
                    face = unit(pm[:3, :3] @ np.array(hold.prop.face, dtype=float))
                    foot = (pm @ np.array([*hold.prop.foot, 1.0]))[:3]
                    turned, way, need = turned_wrist(rig, pose, hand.palm, hold, along,
                                                     wrist_ref if wrist_ref is not None else keyed, way)
                    solved = np.array(turned)
                    # A haft the clip swings end over end runs past what a wrist can follow: the hold lets go of the
                    # wrist smoothly as the turn it would need grows past reach (fully at 1.5 x reach), never capped.
                    w *= float(np.clip((1.5 * hold.reach - need) / (0.5 * hold.reach), 0.0, 1.0))
                    # The hold takes and gives up the wrist over three frames, never in one: where a clip snaps the
                    # body (a bow thrown upright, a long step's landing) the fit comes back into reach in a single
                    # frame, and a grip that closed with it threw the fist and the haft 70 to 120 degrees (#3149).
                    if held is not None:
                        w = float(np.clip(w, held - HOLD_EASE, held + HOLD_EASE))
                    held = w
                    turn = (solved - keyed) * w
                    # Nor does the wrist chase a haft the clip whips round faster than a wrist turns: what the hold
                    # adds to the keyed wrist moves at most WRIST_STEP degrees a frame, and catches up after.
                    if lag is not None and float(np.abs(turn - lag).max()) > WRIST_STEP:
                        turn = lag + (turn - lag) * (WRIST_STEP / float(np.abs(turn - lag).max()))
                    lag = turn
                    wrist = keyed + turn
                    pose.setdefault(hand.palm, {})["rotation"] = [float(v) for v in wrist]
                    hollow = (rig.matrix(pose, hand.palm) @ np.array([*hold.hollow, 1.0]))[:3]
                    s = float((hollow - foot) @ along)
                    put = place(rig, pose, hold.prop, s, foot + along * s + (hollow - foot - along * s) * w, along,
                                face, prop_ref)
                    prop_ref = np.array(put["rotation"], dtype=float)
                    prop_keyed = put
                else:
                    held, lag = 0.0, None
                wrist_ref = np.array(wrist, dtype=float)
                written.setdefault((hand.palm, "rotation"), {})[key] = [round(float(v), 3) for v in wrist]
                for kind in ("rotation", "position"):
                    written.setdefault((hold.prop.bone, kind), {})[key] = [round(float(v), 4) for v in prop_keyed[kind]]
        for bone, link in spec.links.items():
            if bone not in rig.bones:
                continue
            for t in ts:
                key = f"{t:g}"
                driver = written.get((link.driver, "rotation"), {}).get(key) \
                    or channel_at(bones.get(link.driver, {}).get("rotation"), t) or [0.0, 0.0, 0.0]
                own = channel_at(bones.get(bone, {}).get("rotation"), t) or [0.0, 0.0, 0.0]
                written.setdefault((bone, "rotation"), {})[key] = [
                    round(o + f + link.gain * d, 3) for o, f, d in zip(own, link.offset, driver)]
        for (bone, kind), frames in written.items():
            bones.setdefault(bone, {})[kind] = thinned(frames)
        out[name] = clip
    return out
