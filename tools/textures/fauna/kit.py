"""The kit the mobs are modelled with (``tools/textures/mobs.py``): bones, boxes, tapered limbs, looks and clips.

A family is a function ``build(m, form)`` that stands one form up: it adds bones and boxes to the ``Mob`` it is given,
so two forms of a family may differ in build and not only in colour. Boxes name a *role* ("hide", "belly", "claw")
and the form's ``Look`` table says what each role is made of. Positions are in model pixels, 16 a block, feet at 0,
-z ahead; a box is placed by the middle of its width (``x``), so a pair is the same call with ``x`` and ``-x``.

Every bone the Java side names (the zones of ``*Parts.java`` and their ``_stump``s) must be there under that name;
anything finer hangs from it as bones of its own (``legs`` carries ``leg_l1`` and the rest), so a broken zone takes its
whole limb with it and a clip can move one leg.
"""
from __future__ import annotations

import colorsys
import math
from typing import NamedTuple

Vec = tuple[float, float, float]


class Look(NamedTuple):
    """What a role is made of: its colour (the middle of a ramp made for it), the swatch its grain is taken from (None:
    plain soft mottling), whether it glows, how strong the grain is, and finishes of ``skin.py``."""
    colour: str
    grain: str | None = None
    glow: bool = False
    calm: float = 1.0
    finish: tuple[str, ...] = ()
    tone: float = 0.0


def ramp(colour: str, glow: bool = False) -> list[str]:
    """Seven shades round a colour, dark to light: shadows lean to blue and gain strength, lights lean to yellow, as
    vanilla's do. A glow stays bright down to its darkest."""
    r, g, b = (int(colour.lstrip("#")[i:i + 2], 16) / 255 for i in (0, 2, 4))
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    out = []
    for step in range(-3, 4):
        f = step / 3
        if glow:
            vv, ss = v * (1 + 0.28 * f) if f < 0 else v + (1 - v) * f * 0.9, s * (1 - 0.45 * max(f, 0))
        else:
            vv = v * (1 + 0.62 * f) if f < 0 else v + (1 - v) * 0.42 * f + v * 0.10 * f
            ss = s * (1 + 0.22 * -f) if f < 0 else s * (1 - 0.30 * f)
        target = 0.66 if f < 0 else 0.13
        turn = ((target - h + 0.5) % 1.0) - 0.5
        hh = (h + max(-0.035, min(0.035, turn * 0.12)) * abs(f)) % 1.0 if s > 0.06 else h
        rr, gg, bb = colorsys.hsv_to_rgb(hh, min(ss, 1.0), min(vv, 1.0))
        out.append("%02x%02x%02x" % tuple(int(round(c * 255)) for c in (rr, gg, bb)))
    return out


def _r(v: float) -> float:
    v = round(float(v), 3)
    return int(v) if v == int(v) else v


class Mob:
    """One form's model as it is being built."""

    def __init__(self) -> None:
        self.bones: dict[str, dict] = {}
        self.roles: dict[str, str] = {}
        self.bone("root", None, (0, 0, 0))

    def bone(self, name: str, parent: str | None, pivot: Vec, role: str | None = None, rot: Vec | None = None) -> str:
        bone = {"name": name, "pivot": [_r(v) for v in pivot], "cubes": []}
        if parent:
            bone["parent"] = parent
        if rot:
            bone["rotation"] = [_r(v) for v in rot]
        self.bones[name] = bone
        if role:
            self.roles[name] = role
        return name

    def home(self, bone: str, role: str | None) -> dict:
        """The bone a box of this role goes on: the bone itself, or a child beside it that wears the other role."""
        own = self.roles.get(bone)
        if role is None or role == own:
            return self.bones[bone]
        if own is None and not self.bones[bone]["cubes"]:
            self.roles[bone] = role
            return self.bones[bone]
        child = f"{bone}__{role}"
        if child not in self.bones:
            self.bone(child, bone, self.bones[bone]["pivot"], role)
        return self.bones[child]

    def box(self, bone: str, x: float, y: float, z: float, w: float, h: float, d: float, role: str | None = None,
            rot: Vec | None = None, about: Vec | None = None) -> None:
        """A box ``w`` wide about ``x``, standing on ``y``, its front at ``z``, turned ``rot`` about ``about`` (its middle)."""
        cube = {"origin": [_r(x - w / 2), _r(y), _r(z)], "size": [_r(w), _r(h), _r(d)], "uv": [0, 0]}
        if rot and any(rot):
            cube["pivot"] = [_r(v) for v in (about or (x, y + h / 2, z + d / 2))]
            cube["rotation"] = [_r(v) for v in rot]
        self.home(bone, role)["cubes"].append(cube)

    def rod(self, bone: str, a: Vec, b: Vec, w: float, h: float | None = None, role: str | None = None,
            past: float = 0.0) -> None:
        """A bar from ``a`` to ``b``, ``w`` across and ``h`` thick, running ``past`` both ends so joints close."""
        h = w if h is None else h
        d = [q - p for p, q in zip(a, b)]
        length = math.sqrt(sum(c * c for c in d))
        long = max(1, round(length + 2 * past))
        yaw = math.degrees(math.atan2(d[0], d[2]))
        pitch = math.degrees(math.atan2(-d[1], math.hypot(d[0], d[2])))
        mid = [(p + q) / 2 for p, q in zip(a, b)]
        self.box(bone, mid[0], mid[1] - h / 2, mid[2] - long / 2, w, h, long, role, (-pitch, yaw, 0.0), tuple(mid))

    def limb(self, bone: str, points: list[Vec], widths: list[float], role: str | None = None, past: float = 0.5,
             flat: float = 1.0) -> None:
        """Bars through ``points``, one width a bar; ``flat`` is how thick each is for its width."""
        for a, b, w in zip(points, points[1:], widths):
            self.rod(bone, a, b, w, max(1, round(w * flat)), role, past)

    def done(self) -> tuple[list[dict], dict[str, str]]:
        """The bones in order, and each bone's role (its own, or its nearest parent's)."""
        bones, roles = [], {}
        for name, bone in self.bones.items():
            at: str | None = name
            while at and at not in self.roles:
                at = self.bones[at].get("parent")
            roles[name] = self.roles[at] if at else next(iter(self.roles.values()))
            out = {k: v for k, v in bone.items() if k != "cubes" or v}
            bones.append(out)
        return bones, roles


# -- clips -------------------------------------------------------------------------------------------------------------
def key(*frames: tuple[float, list[float]]) -> dict:
    return {f"{t:g}": v for t, v in frames}


def loop(length: float, **bones: dict) -> dict:
    return {"animation_length": length, "bones": bones, "loop": True}


def once(length: float, **bones: dict) -> dict:
    return {"animation_length": length, "bones": bones}


def turn(*frames: tuple[float, list[float]]) -> dict:
    return {"rotation": key(*frames)}


def move(*frames: tuple[float, list[float]]) -> dict:
    return {"position": key(*frames)}


def scale(*frames: tuple[float, list[float]]) -> dict:
    return {"scale": key(*frames)}


def wave(length: float, axis: int, amount: float, phase: float = 0.0, rest: float = 0.0, channel: str = "rotation",
         steps: int = 8) -> dict:
    """A smooth swing about ``rest``, ``phase`` of a turn late, so a tail or a wing follows the bone before it."""
    out = []
    for i in range(steps + 1):
        v = [0.0, 0.0, 0.0]
        v[axis] = _r(rest + amount * math.sin(2 * math.pi * (i / steps - phase)))
        out.append((_r(length * i / steps), v))
    return {channel: key(*out)}


def step(length: float, swing: float, lift: float, phase: float, lower: str, upper: str, bend: float = 1.0) -> dict[str, dict]:
    """One leg's walk: it swings back on the ground, then bends at the joint and comes forward. ``phase`` 0 to 1."""
    up, low = [], []
    for i in range(9):
        a = (i / 8 + phase) % 1.0
        up.append((_r(length * i / 8), [_r(swing * math.cos(2 * math.pi * a)), 0, 0]))
        low.append((_r(length * i / 8), [_r(lift * bend * max(0.0, -math.sin(2 * math.pi * a))), 0, 0]))
    return {upper: turn(*up), lower: turn(*low)}


def both(*parts: dict[str, dict]) -> dict[str, dict]:
    """Several parts of a clip as one; a bone named twice keeps both channels."""
    out: dict[str, dict] = {}
    for part in parts:
        for bone, channels in part.items():
            out[bone] = {**out.get(bone, {}), **channels}
    return out


# -- four legs ---------------------------------------------------------------------------------------------------------
QUAD = (("leg_fl", -1, 0.0), ("leg_fr", 1, 0.5), ("leg_bl", -1, 0.5), ("leg_br", 1, 0.0))


def quad_walk(length: float, swing: float, bend: float = 1.0, lift: float = 30) -> dict[str, dict]:
    """A trot: the corners swing in pairs, forelegs folding back at the knee and hind legs forward at the hock."""
    return both(*(step(length, swing, lift, phase, leg + "_low", leg, bend if leg[4] == "f" else -bend * 0.8)
                  for leg, _, phase in QUAD))


def quad_legs(m: Mob, fore: Vec, hind: Vec, wide: tuple[int, int], role: str, foot: str, claw: str | None = None,
              hock: float = 3.0, pad: tuple[int, int] = (4, 2), low: str | None = None) -> None:
    """Four jointed legs. ``fore`` and ``hind`` are each pair's (half its spread, height of the hip, z); ``wide`` the
    thigh's and the shin's width; ``hock`` how far back a hind leg bends; ``pad`` the foot's width and height."""
    for leg, s, _ in QUAD:
        front = leg[4] == "f"
        x, top, z = fore if front else hind
        x *= s
        knee = top * (0.48 if front else 0.58)
        bend = 1.0 if front else -hock * 0.7
        m.bone(leg, "body", (x, top, z), role)
        m.limb(leg, [(x, top + 1, z), (x, knee, z + bend)], [wide[0]], flat=1.0 if front else 1.25)
        shin = m.bone(leg + "_low", leg, (x, knee, z + bend), low or role)
        ankle = z if front else z + hock * 0.5
        if front:
            m.limb(shin, [(x, knee, z + bend), (x, 1, ankle)], [wide[1]])
        else:
            m.limb(shin, [(x, knee, z + bend), (x, knee * 0.55, z + hock), (x, 1, ankle)], [wide[1], wide[1]])
        w, h = pad
        m.box(shin, x, 0, ankle - w / 2 - 0.5, w, h, w, foot)
        if claw:
            for t in (-1, 0, 1):
                m.box(shin, x + w / 3 * t, 0, ankle - w / 2 - 1.5, 1, 1, 1, claw)


# -- sprawled legs (lizards, toads, crabs, insects) --------------------------------------------------------------------
def sprawl(m: Mob, zone: str, name: str, hip: Vec, knee: Vec, foot: Vec, w: tuple[int, int], role: str, claw: str | None = None,
           toes: int = 3, low: str | None = None) -> None:
    """A leg that goes out to the side and down: ``name`` from hip to knee and ``name_low`` from knee to foot."""
    m.bone(name, zone, hip, role)
    m.limb(name, [hip, knee], [w[0]])
    shin = m.bone(name + "_low", name, knee, low or role)
    m.limb(shin, [knee, (foot[0], foot[1] + 0.5, foot[2])], [w[1]])
    if claw:
        s = 1 if foot[0] > 0 else -1
        for t in range(toes):
            spread = (t - (toes - 1) / 2)
            m.box(shin, foot[0] + 0.5 * s, 0, foot[2] - 2 + abs(spread) * 0.5, 1, 1, 3, claw, (0, -26 * spread, 0), (foot[0], 0, foot[2]))


def sprawl_walk(length: float, swing: float, lift: float, legs: list[tuple[str, float]]) -> dict[str, dict]:
    """Each leg sweeps forward lifted and back on the ground; ``legs`` are (bone, phase), left ones named ``..._l..``."""
    out = {}
    for name, phase in legs:
        s = -1 if "_l" in name else 1
        frames = []
        for i in range(9):
            a = 2 * math.pi * (i / 8 + phase)
            frames.append((_r(length * i / 8), [0, _r(swing * math.cos(a) * s), _r(lift * max(0.0, math.sin(a)) * s)]))
        out[name] = turn(*frames)
    return out


FOUR = [("leg_l1", 0.0), ("leg_r1", 0.5), ("leg_l2", 0.5), ("leg_r2", 0.0)]


# -- wings -------------------------------------------------------------------------------------------------------------
def wing(m: Mob, zone: str, name: str, s: int, at: Vec, arm: int, chord: int, hand: int, role: str, tip: str, feathers: int = 4,
         under: str | None = None) -> None:
    """A feathered wing out from ``at`` on side ``s``: ``name`` is the arm with its coverts and secondaries, ``name_tip`` the
    hand with ``feathers`` fingers fanned out of it."""
    x, y, z = at
    m.bone(name, zone, at, role)
    m.box(name, x + s * arm / 2, y, z, arm, 1, round(chord * 0.5))
    m.box(name, x + s * arm / 2, y - 0.3, z + round(chord * 0.5) - 1, arm, 1, chord - round(chord * 0.5) + 1, tip)
    m.box(name, x + s * arm / 2, y - 0.4, z - 0.4, arm, 1, 1, under or role)
    hx = x + s * arm
    m.bone(name + "_tip", name, (hx, y, z), role)
    m.box(name + "_tip", hx + s * hand * 0.28, y, z, round(hand * 0.56), 1, round(chord * 0.5))
    for i in range(feathers):
        f = i / max(feathers - 1, 1)
        long = round(hand * (0.95 - 0.22 * f))
        m.box(name + "_tip", hx + s * (long / 2 - 0.3), y - 0.3 + 0.12 * i, z + 0.6 + f * chord * 0.62, long, 1, 2, tip,
              (0, -(6 + 40 * f) * s, 0), (hx, y, z + 1 + f * chord * 0.5))


def flap(length: float, amount: float, rest: float = 0.0, names: tuple[str, str] = ("wing_l", "wing_r")) -> dict[str, dict]:
    """Both wings beat together, the tips a beat behind."""
    left, right = names
    return {left: wave(length, 2, amount, 0, rest), right: wave(length, 2, -amount, 0, -rest),
            left + "_tip": wave(length, 2, amount * 0.7, 0.16, rest * 0.5), right + "_tip": wave(length, 2, -amount * 0.7, 0.16, -rest * 0.5)}


def wings(*frames: tuple[float, float, float], yaw: float = 0.0) -> dict[str, dict]:
    """Both wings held: (time, lift of the arm, lift of the hand) in degrees, swept back ``yaw``."""
    return {"wing_l": turn(*[(t, [0, yaw if a or b else 0, a]) for t, a, b in frames]), "wing_r": turn(*[(t, [0, -yaw if a or b else 0, -a]) for t, a, b in frames]),
            "wing_l_tip": turn(*[(t, [0, 0, b]) for t, a, b in frames]), "wing_r_tip": turn(*[(t, [0, 0, -b]) for t, a, b in frames])}


# -- two legs ----------------------------------------------------------------------------------------------------------
def legs2(m: Mob, zone: str, hip: Vec, w: tuple[int, int], role: str, low: str, foot: str, pad: tuple[int, int, int] = (3, 2, 5),
          bow: float = 0.0, flat: float = 1.0) -> None:
    """Two jointed legs, ``leg_l``/``leg_r`` and their ``_low``, with feet. ``bow`` throws the knees out and forward."""
    for s, n in ((-1, "l"), (1, "r")):
        x, y, z = hip[0] * s, hip[1], hip[2]
        knee = (x + bow * s, y * 0.52, z - abs(bow) * 0.6)
        m.bone(f"leg_{n}", zone, (x, y, z), role)
        m.limb(f"leg_{n}", [(x, y, z), knee], [w[0]], flat=flat)
        shin = m.bone(f"leg_{n}_low", f"leg_{n}", knee, low)
        m.limb(shin, [knee, (x + bow * 0.4 * s, 1, z)], [w[1]], flat=flat)
        m.box(shin, x + bow * 0.4 * s, 0, z - pad[2] + w[1] / 2 + 0.5, pad[0], pad[1], pad[2], foot)


def arms2(m: Mob, zone: str, shoulder: Vec, elbow: Vec, hand: Vec, w: tuple[int, int], role: str, low: str, palm: str,
          grip: tuple[int, int, int] = (2, 3, 3), fingers: int = 0, nail: str | None = None, long: int = 3) -> None:
    """Two jointed arms, ``arm_l``/``arm_r`` and their ``_low``, with hands and, if asked, fingers."""
    for s, n in ((-1, "l"), (1, "r")):
        a, b, c = ((p[0] * s, p[1], p[2]) for p in (shoulder, elbow, hand))
        m.bone(f"arm_{n}", zone, a, role)
        m.limb(f"arm_{n}", [a, b], [w[0]])
        fore = m.bone(f"arm_{n}_low", f"arm_{n}", b, low)
        m.limb(fore, [b, c], [w[1]])
        m.box(fore, c[0], c[1] - grip[1] + 0.5, c[2] - grip[2] / 2, grip[0], grip[1], grip[2], palm)
        for i in range(fingers):
            z = c[2] + (i - (fingers - 1) / 2) * 1.2 - 0.5
            m.box(fore, c[0] - 0.4 * s, c[1] - grip[1] - long + 1, z, 1, long, 1, nail or palm, (0, 0, 10 * s), (c[0], c[1] - grip[1] + 0.5, z))


def biped_walk(length: float, swing: float, arm: float, lift: float = 34, sway: float = 2.0) -> dict[str, dict]:
    """A walk: legs bending at the knee, arms against them and bent a little, the body rolling over each foot."""
    return both(step(length, swing, lift, 0.0, "leg_l_low", "leg_l"), step(length, swing, lift, 0.5, "leg_r_low", "leg_r"), {
        "arm_l": wave(length, 0, arm, 0.25), "arm_r": wave(length, 0, arm, 0.75), "arm_l_low": wave(length, 0, arm * 0.4, 0.3, -arm * 0.4),
        "arm_r_low": wave(length, 0, arm * 0.4, 0.8, -arm * 0.4), "body": wave(length, 2, sway)})
