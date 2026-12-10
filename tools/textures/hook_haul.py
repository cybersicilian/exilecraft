#!/usr/bin/env python3
"""A fallen biped that carries a pole arm too long to crawl over hauls itself by it (#2736): Vohr Ym Terat's scythe.

    python3 tools/textures/gait.py vohr_ym_terat

``gait.py`` crawls a fallen biped arm over arm. A six-block scythe in one fist can't do that: an arm swung forward for
its next haul drags the blade through her own body and the floor. So a :class:`gait.Faller` with a :class:`Hook` falls
forward onto the haft and crawls by it, both hands on it in every frame:

- ``topple``: the haft held upright at her side as she teeters, swung forward and down like a pick as she pitches over,
  its point biting into the floor ahead at the impact;
- ``downed``: flat on her face, both fists on the haft, which slopes up from them to the blade hooked in ahead;
- ``push_up``: she pushes herself up on the haft, works the point free and bites it in again nearer;
- ``prone`` and ``crawl``: propped on the haft, the blade's point bitten into the floor far ahead. The crawl hauls the
  body up to the hook (the point stays where it bit: the clip slides it back along the floor at the speed the body
  comes forward, and the Java moves the body by exactly that, ``travel``), then works the point free, swings the blade
  up and forward and bites again: one long lurch a hook;
- ``prone_strike``: the blade worked free and swung out to her right, raised, then swept across the floor before her,
  edge leading, through the front at ``gait.LANDS`` and on to her left;
- ``lie`` and ``trail``: ``gait.py``'s own (the legs don't know what the arms hold).

The haft's path is worked out in the fallen body's frame (``gait.Fall``: y up from the floor, forward -z), from where
the blade's lowest corner must be; each frame the carrying fist is solved onto the haft (``geo_grip.reach``), the haft
placed in that fist (its own key, ``geo_grip.place``: the haft may slide through the fist), and the other fist solved
onto it further up. ``check`` fails a key whose fist misses the haft by more than :data:`GRIP_MISS` px.
"""
from __future__ import annotations

import math
from dataclasses import dataclass

import numpy as np

import gait
from geo_grip import Prop, Rig, angles, fist, haft, place, reach, steady, with_angles

GRIP_MISS = 1.5  # px a fist may sit off its haft before check calls it a miss
BITE = -1.0  # px the blade's point sinks into the floor where it hooks
SKIM = 1.0  # px the blade's edge clears the floor as it sweeps
LIFT_BLADE = 10.0  # px the point clears the floor as it is swung forward for the next hook
TURN = 20.0  # px a radian a fist's grip may turn off the haft's line is worth: the haft may run a little across a fist
LYING = -10.0  # degrees the haft slopes up to the blade while she lies flat on her face, its point bitten in
REACH_FLAT = 20.0  # px further ahead the point bites as she falls than where she sets it once up on the haft
HAUL = 0.55  # the share of a crawl cycle spent hauling (the rest works the point free and swings it forward)


def unit(v) -> np.ndarray:
    v = np.asarray(v, dtype=float)
    return v / max(1e-9, float(np.linalg.norm(v)))


@dataclass(frozen=True)
class Place:
    """Where the haft is in the fallen body's frame: the carrying fist's grip (``at``), the haft's direction toward the
    head (``along``) and the way the blade curves out (``face``)."""
    at: np.ndarray
    along: np.ndarray
    face: np.ndarray

    def blend(self, other: "Place", u: float) -> "Place":
        along = unit(self.along * (1 - u) + other.along * u)
        face = self.face * (1 - u) + other.face * u
        face = unit(face - along * float(face @ along))
        return Place(self.at * (1 - u) + other.at * u, along, face)


class Haul:
    """One fallen biped's hook: its model, its fall, and the solve that puts both fists on the haft."""

    def __init__(self, geo: dict, f: gait.Faller):
        assert f.hook is not None
        self.f, self.h = f, f.hook
        self.m, self.rig = gait.Model(geo), Rig(geo)
        self.fall = gait.Fall(self.m, f)
        self.side = {"left": 0, "right": 1}
        carry = self.side[self.h.carrier]
        self.carry, self.other = carry, 1 - carry
        rest = self.m.pose({})
        prop_bones = self.m.under(self.h.prop.bone) - set(self.h.hidden)
        # The scythe's corners in its own (geo file) frame: what a placement puts where.
        inv = np.linalg.inv(rest[self.h.prop.bone])
        self.corners = np.hstack([inv @ rest[n] @ self.m.corners[n] for n in prop_bones if n in self.m.corners])
        bite = np.hstack([inv @ rest[n] @ self.m.corners[n] for n in self.h.bite if n in self.m.corners])
        self.tip = bite[:3, int(np.argmin(bite[1]))]  # the blade's point: its lowest corner at rest
        self.seeds: list[np.ndarray | None] = [None, None]
        self.last_prop: dict | None = None

    # -- frames ------------------------------------------------------------------------------------------------------

    def world(self, place: Place) -> np.ndarray:
        """The haft's rigid turn as ``place`` puts it: its geo frame into the fallen body's."""
        p = self.h.prop
        a0, f0 = unit(p.axis), unit(p.face)
        f0 = unit(f0 - a0 * float(f0 @ a0))
        src = np.stack([a0, f0, np.cross(a0, f0)], 1)
        dst = np.stack([place.along, place.face, np.cross(place.along, place.face)], 1)
        r = dst @ src.T
        grip = np.array(p.foot) + np.array(p.axis) * self.h.hold[self.carry]
        m = np.eye(4)
        m[:3, :3] = r
        m[:3, 3] = place.at - r @ grip
        return m

    def rested(self, place: Place, low: float) -> Place:
        """``place`` raised or lowered so the haft's lowest corner is at ``low``."""
        y = float((self.world(place) @ self.corners)[1].min())
        return Place(place.at + np.array([0.0, low - y, 0.0]), place.along, place.face)

    def hooked(self, tip_z: float, pitch: float, roll: float = 0.0, low: float = BITE) -> Place:
        """The haft along the body's line (``lateral``), pitched ``pitch`` degrees down from level toward its head, the
        blade turned ``roll`` degrees from point-down out to the carrying side, the point at ``tip_z`` and the lowest
        corner at ``low``."""
        a = math.radians(pitch)
        along = np.array([0.0, -math.sin(a), -math.cos(a)])
        down = np.array([0.0, -math.cos(a), math.sin(a)])
        out = np.array([-1.0 if self.h.carrier == "right" else 1.0, 0.0, 0.0])
        r = math.radians(roll)
        face = unit(down * math.cos(r) + out * math.sin(r))
        probe = Place(np.zeros(3), along, face)
        tip = (self.world(probe) @ np.array([*self.tip, 1.0]))[:3]
        at = np.array([self.h.lateral, 0.0, tip_z - tip[2]])
        return self.rested(Place(at, along, face), low)

    def swept(self, at_xz: tuple[float, float], yaw: float, pitch: float, low: float = SKIM) -> Place:
        """The haft swung ``yaw`` degrees across the front (+ toward the left), pitched ``pitch`` down, the blade flat
        and leading toward the left, the carrying fist over ``at_xz``; its lowest corner at ``low``."""
        b, a = math.radians(yaw), math.radians(pitch)
        along = np.array([math.sin(b) * math.cos(a), -math.sin(a), -math.cos(b) * math.cos(a)])
        face = np.array([math.cos(b), 0.0, math.sin(b)])
        face = unit(face - along * float(face @ along))
        return self.rested(Place(np.array([at_xz[0], 0.0, at_xz[1]]), along, face), low)

    def to_body(self, place: Place, phi: float) -> Place:
        """``place`` (the fallen body's frame) in the model's own, as the body lies at ``phi`` degrees."""
        lift, shift = self.fall.at(phi)
        back = gait.pitch(phi).T
        return Place(back @ (place.at - np.array([0.0, lift, shift])), back @ place.along, back @ place.face)

    def to_fallen(self, place: Place, phi: float) -> Place:
        lift, shift = self.fall.at(phi)
        turn = gait.pitch(phi)
        return Place(turn @ place.at + np.array([0.0, lift, shift]), turn @ place.along, turn @ place.face)

    # -- the solve ---------------------------------------------------------------------------------------------------

    def hold(self, base: dict, place: Place, phi: float) -> tuple[dict, float]:
        """``base`` (the body's own turns) with the carrying fist on the haft at ``place`` (the fallen body's frame, as
        it lies at ``phi``), the haft placed in it, and the other fist on the haft; and the worse fist's miss, px."""
        body = self.to_body(place, phi)
        pose = {b: ({"rotation": list(v)} if isinstance(v, list) else dict(v)) for b, v in base.items()}
        pose, miss_c = self._grip(pose, self.carry, body.at, body.along)
        key = place_key(self.rig, pose, self.h.prop, self.h.hold[self.carry], body, self.last_prop)
        pose[self.h.prop.bone] = key
        self.last_prop = key
        target, direction = haft(self.rig, pose, self.h.prop, self.h.hold[self.other])
        pose, miss_o = self._grip(pose, self.other, target, direction)
        return pose, max(miss_c, miss_o)

    def _grip(self, pose: dict, side: int, target: np.ndarray, direction: np.ndarray) -> tuple[dict, float]:
        joints = list(self.h.joints[side])
        grip = self.h.grips[side]
        seed = self.seeds[side]
        if seed is None:
            seed = self._aim(pose, joints, grip, target)
        solved, miss = reach(self.rig, pose, joints, grip, target, direction, seed, seed, soft=0.01, turn=TURN, iters=40)
        if miss > GRIP_MISS:  # a poor fold: try afresh from the arm pointed at the haft
            aim = self._aim(pose, joints, grip, target)
            again, other = reach(self.rig, pose, joints, grip, target, direction, aim, aim, soft=0.01, turn=TURN,
                                 iters=60)
            if other < miss:
                solved, miss = again, other
        self.seeds[side] = angles(solved, joints)
        return solved, miss

    def _aim(self, pose: dict, joints: list, grip, target: np.ndarray) -> np.ndarray:
        """A first guess for an arm: the shoulder and elbow (coarse steps) that bring the fist nearest ``target``."""
        best, best_d = None, math.inf
        base = angles(pose, joints)
        for ux in range(-200, 61, 10):
            for uz in range(-60, 61, 15):
                for fx in (-90, -60, -30, 0):
                    q = base.copy()
                    q[0], q[2], q[3] = ux, uz, fx  # shoulder x and z, elbow x
                    q[1] = 0.0
                    at, _, _ = fist(self.rig, with_angles(pose, joints, q), grip)
                    d = float(np.linalg.norm(at - target))
                    if d < best_d:
                        best, best_d = q, d
        return best

    def miss(self, pose: dict) -> float:
        """How far each fist sits off the haft in ``pose``, the worse of the two (px)."""
        worst = 0.0
        for side in (0, 1):
            at, _, _ = fist(self.rig, pose, self.h.grips[side])
            p, d = haft(self.rig, pose, self.h.prop, 0.0)
            rel = at - p
            worst = max(worst, float(np.linalg.norm(rel - d * float(rel @ d))))
        return worst


def place_key(rig: Rig, pose: dict, prop: Prop, s: float, body: Place, last: dict | None) -> dict:
    """The haft's own key putting the point ``s`` up it at ``body.at`` along ``body.along``, blade toward ``body.face``,
    read nearest the frame before."""
    ref = np.array(last["rotation"]) if last else None
    key = place(rig, pose, prop, s, body.at, body.along, body.face, ref)
    return steady(rig, prop, key, last) if last else key


def unwrapped(keys: list[dict]) -> list[dict]:
    """Each bone's turns moved by whole turns to the reading nearest the key before (GeckoLib lerps the numbers)."""
    last: dict[str, list[float]] = {}
    for k in keys:
        for bone, turn in k["pose"].items():
            r = turn["rotation"] if isinstance(turn, dict) else turn
            if bone in last:
                r[:] = [round(v + 360.0 * round((p - v) / 360.0), 3) for v, p in zip(r, last[bone])]
            last[bone] = r
    return keys


# -- the clips --------------------------------------------------------------------------------------------------------

def build(model_name: str, geo: dict) -> gait.Built:
    f = gait.FALLERS[model_name]
    hh = Haul(geo, f)
    look = {f.head: [-0.55 * f.propped, 0.0, 0.0]}  # the head turned back up to look where she crawls

    # The crawl's reach: how far ahead the point can bite with the arms near full stretch, and how near with them drawn
    # in under the shoulders; worked out from the shoulder's place as she lies propped.
    carrier = (f.left, f.right)[hh.carry]
    shoulder = hh.fall.place(hh.m.points(hh.m.pose({}), [carrier.upper]), f.propped)
    sz = float(shoulder[:, 2].min())
    far_pitch, near_pitch = 8.0, 28.0
    near = hh.hooked(0.0, near_pitch)
    near_tip = sz - 14.0 - float(near.at[2])  # the fist drawn in to a little ahead of the shoulder
    haul = f.haul  # px the body comes up a hook
    far_tip = near_tip - haul

    def crawl_place(u: float) -> tuple[Place, float]:
        """Where the haft is a share ``u`` through a crawl cycle, and how far the point has come back (px)."""
        if u < HAUL:  # hauling: the point bitten in, sliding back as the body comes up to it
            w = gait.smooth(u / HAUL)
            return hh.hooked(far_tip + haul * w, far_pitch + (near_pitch - far_pitch) * w), haul * w
        w = (u - HAUL) / (1.0 - HAUL)  # worked free, swung up and forward, bitten in again
        e = gait.smooth(w)
        lift = LIFT_BLADE * math.sin(math.pi * w)
        return hh.hooked(near_tip - haul * e, near_pitch + (far_pitch - near_pitch) * e, low=BITE + lift), haul

    cycle = max(40, 2 * round(haul / 16.0 / f.speed * 20 / 2))  # ticks, even: a hook a cycle at the speed asked
    rest_place, _ = crawl_place(HAUL * 0.5)

    def solved(base: dict, place: Place, phi: float) -> dict:
        pose, _ = hh.hold(base, place, phi)
        return pose

    # Propped on the haft: the point bitten in midway through a haul, breathing.
    prone_keys = []
    for i in range(0, 21):
        t = i * 0.2
        breath = -2.5 * math.sin(math.pi * t / 4.0) ** 2
        base = {**look, f.torso: [breath, 0.0, 0.0]}
        prone_keys.append({"t": round(t, 3), "pose": solved(base, rest_place, f.propped)})

    # The crawl: one hook a cycle.
    keys, back = [], []
    for tick in range(0, cycle + 1, 2):
        u = (tick / cycle) % 1.0 if tick < cycle else 0.0
        place, _ = crawl_place(u)
        heave = 3.0 * math.sin(math.pi * min(1.0, u / HAUL)) if u < HAUL else 0.0
        base = {**look, f.torso: [-heave, 0.0, 0.0]}
        keys.append({"t": round(tick * gait.TICK, 3), "pose": solved(base, place, f.propped)})
    for tick in range(cycle):
        u0, u1 = tick / cycle, (tick + 1) / cycle
        if u0 < HAUL:
            back.append(round(haul * (gait.smooth(min(1.0, u1 / HAUL)) - gait.smooth(u0 / HAUL)) / 16.0, 5))
        else:
            back.append(0.0)  # the point in the air: the body waits on the haft

    # She falls onto the haft: the point bites into the floor far ahead at the impact. Lying flat, her arms reach out
    # along the floor to the haft, which slopes up from her fists to the blade hooked in ahead.
    mid_tip, mid_pitch = far_tip + haul * 0.5, (far_pitch + near_pitch) / 2
    flat_look = {f.head: [-0.25 * f.flat, 18.0, 0.0]}
    lying = hh.hooked(mid_tip - REACH_FLAT, LYING)
    downed_keys = []
    for i in range(0, 16):
        t = i * 0.2
        heave = -2.0 * math.sin(math.pi * t / 3.0) ** 2
        base = {**flat_look, f.torso: [heave, 0.0, 0.0]}
        downed_keys.append({"t": round(t, 3), "pose": solved(base, lying, f.flat)})

    # The topple: the haft held upright before her as she teeters, swung forward and down like a pick as she pitches
    # over (worked out in her body's frame, so her fists move with her), the point biting in at the impact.
    upright = Place(np.array([-4.0, 52.0, -14.0]), unit([0.0, 1.0, -0.15]),
                    np.array([-1.0 if hh.h.carrier == "right" else 1.0, 0.0, 0.0]))
    upright = Place(upright.at, upright.along, unit(upright.face - upright.along * float(upright.face @ upright.along)))
    tuck = {f.head: [-0.4 * f.flat, 0.0, 0.0]}
    topple_keys = []
    swing_from = 9  # ticks: held before her till then, then swung forward
    for tick in range(0, int(round(gait.TOPPLE_LENGTH / gait.TICK)) + 1, 2):
        phi = gait.phi_at(tick, f)
        if tick <= swing_from:
            place = hh.to_fallen(upright, phi)
        elif tick < gait.IMPACT:
            landing = hh.to_body(lying, gait.phi_at(gait.IMPACT, f))  # where it bites, as her body will lie
            place = hh.to_fallen(upright.blend(landing, gait.smooth((tick - swing_from) / (gait.IMPACT - swing_from))), phi)
            place = hh.rested(place, max(BITE, float((hh.world(place) @ hh.corners)[1].min())))
        else:
            place = lying
        head = flat_look if tick >= gait.SETTLE else {f.head: [tuck[f.head][0] * gait.smooth(tick / gait.IMPACT), 0.0, 0.0]}
        topple_keys.append({"t": round(tick * gait.TICK, 3), "pose": solved(dict(head), place, phi)})

    # The push up: she pushes herself up on the haft, works the point free and sets it in again nearer, where she
    # props on it.
    push_keys = []
    rise = gait.RISEN - gait.RISE
    for tick in range(0, rise + 1, 2):
        u = tick / rise
        e = gait.smooth(u)
        phi = gait.phi_at(gait.RISE + tick, f)
        place = hh.hooked(mid_tip - REACH_FLAT * (1 - e), LYING + (mid_pitch - LYING) * e,
                          low=BITE + 0.6 * LIFT_BLADE * math.sin(math.pi * u))
        base = {f.head: [flat_look[f.head][0] * (1 - e) + look[f.head][0] * e, flat_look[f.head][1] * (1 - e), 0.0]}
        push_keys.append({"t": round(tick * gait.TICK, 3), "pose": solved(base, place, phi)})

    # The sweep from the floor: the point worked free, the haft swung out to her right and raised, then swept across
    # the floor before her, edge leading, through the front at LANDS and on to her left; then back to the hook.
    pivot = (hh.h.lateral * 0.35, sz - 22.0)
    wound = hh.swept(pivot, -55.0, -20.0, low=SKIM + 30.0)
    strike_keys = []
    for tick in range(0, int(round(gait.STRIKE_LENGTH / gait.TICK)) + 1, 2):
        t = tick * gait.TICK
        if t <= 0.6:
            place = rest_place.blend(wound, gait.smooth(t / 0.6))
            place = hh.rested(place, max(BITE, float((hh.world(place) @ hh.corners)[1].min())))
        elif t <= 0.85:
            place = wound
        elif t <= 1.45:
            u = (t - 0.85) / 0.6
            yaw = -55.0 + 105.0 * u  # through the front (0) at LANDS
            sweep = hh.swept(pivot, yaw, 12.0)
            place = wound.blend(sweep, min(1.0, gait.smooth(u / 0.25))) if u < 0.25 else sweep
            place = hh.rested(place, SKIM) if t > 0.9 else place
        else:
            u = gait.smooth((t - 1.45) / (gait.STRIKE_LENGTH - 1.45))
            end = hh.swept(pivot, 50.0, 12.0)
            place = end.blend(rest_place, u)
            place = hh.rested(place, max(BITE, min(SKIM, float((hh.world(place) @ hh.corners)[1].min()))))
        strike_keys.append({"t": round(t, 3), "pose": solved(dict(look), place, f.propped)})

    # The legs: straight out behind, the stumps swinging a little through each haul (gait.py's).
    still = {t: [0.0, 0.0, 0.0] for t in f.thighs}
    sway = [{"t": round(u * cycle * gait.TICK, 3), "ease": "in_out", "pose": {
        f.thighs[0]: [-2.0, 0.0, -4.0 * math.sin(2 * math.pi * u)],
        f.thighs[1]: [-2.0, 0.0, -4.0 * math.sin(2 * math.pi * u)]}} for u in (0.0, 0.25, 0.5, 0.75, 1.0)]

    clips = {
        gait.TOPPLE: {"length": gait.TOPPLE_LENGTH, "loop": False, "keys": unwrapped(topple_keys)},
        gait.DOWNED: {"length": 3.0, "loop": True, "keys": unwrapped(downed_keys)},
        gait.PUSH_UP: {"length": gait.PUSH_LENGTH, "loop": False, "keys": unwrapped(push_keys)},
        gait.PRONE: {"length": 4.0, "loop": True, "keys": unwrapped(prone_keys)},
        gait.CRAWL: {"length": round(cycle * gait.TICK, 3), "loop": True, "keys": unwrapped(keys)},
        gait.LIE: {"length": 1.0, "loop": True, "keys": [{"t": 0.0, "pose": still}, {"t": 1.0, "pose": still}]},
        gait.TRAIL: {"length": round(cycle * gait.TICK, 3), "loop": True, "keys": sway},
        gait.STRIKE: {"length": gait.STRIKE_LENGTH, "loop": False, "marks": {"ring": [gait.LANDS, 2.6]},
                      "keys": unwrapped(strike_keys)},
    }
    for clip in clips.values():
        for k in clip["keys"]:
            k.setdefault("ease", "linear")
    fall = hh.fall
    data = {"flat": f.flat, "propped": f.propped, "lift": fall.lift, "shift": fall.shift,
            "height": {"flat": fall.height[int(f.flat)], "propped": fall.height[int(f.propped)]},
            "length": fall.length, "crawl": {"ticks": cycle, "travel": back}, "haul": haul}
    return gait.Built(clips, data)
