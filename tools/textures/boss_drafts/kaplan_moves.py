#!/usr/bin/env python3
"""Kaplan's fight clips past the Felling Stroke (docs/bosses/23-kaplan.md § Animations, #2202), for ``kaplan_rig.py``
through ``kaplan_clips.clips``.

**Three actors, three controllers** (``KaplanBody``): the Axe's clips (swath 75, hook 76, stamp 77, felling_run 78,
cleave 79, and the one-handed ``fell_one`` and ``swath_one`` from phase 2) play on "axe"; the Hand's (grab_reach to
ember_fan, 80 to 88, ``shed`` 95 and the resting fist ``hand_rest``) on "hand", after the axe; the Clamp's (vent to
charcoal_rain, 89 to 92) on "clamp", last. So the hand can close on a player while the axe draws back, each actor keys
only its own bones: the Hand's clips key his left arm, hand and fingers and nothing else, the Clamp's key the clamp,
its vents and their glow and nothing else, and the Axe's keep everything else. From phase 2 the hand controller always
holds his left arm (``hand_rest`` when it has nothing to do), so the Axe's left-arm keys only show in phase 1.

The two-handed holds are ``kaplan_clips``'s: the left fist at the haft's foot (``LOW``), the right above it. One-handed
(phase 2 on), the right fist holds near the foot (``ONE``) and the axe swings from it. Impact frames are the doc's tell
lengths (the Attacks tables): the Swath sweeps through 1.5 s in, the Hook bites at 1.25 s, the Stamp's foot comes down at
1.25 s, the Felling Run leaves its crouch at 1.5 s, the Cleave bites at 2.0 s; the Hand's Grab closes at 1.5 s, the
Palm lands at 1.25 s, the Rake's fingers land at 1.25 s, the Swat swings through at 1.0 s, the Cage's chain snaps at
0.75 s, the Ember Fan flings at 1.25 s; the Clamp's Vent smokes at 1.25 s, the Coal Lob coughs at 1.0 s, the Belch's
column goes up at 1.5 s and the Charcoal Rain's fire roars at 1.5 s. The server's moves, when they land (#1942), cue
each clip at its tell's start.

Feet: on his feet the stride poses his legs (``KaplanGeoModel``), so the Stamp's raised foot and the Felling Run's
strides are the server's; these clips carry the body over them.
"""
from __future__ import annotations

from typing import Callable

import numpy as np

from kaplan_clips import (AFTER_BODY, COIL, DIP, DOWN_ARMS, GRIPPED, HIGH, LIFT, LOW, PLANTED, READY, READY_BODY, STAND,
                          STRIKE_BODY, TOP, UP_ARMS, Clip, Params, Rig, arm, direction, fist, hips, hold, key, neck,
                          posed, ready_arms, struck, swung)

ONE = 52.0  # where his right fist holds the haft one-handed: near its foot, the axe swinging from it
RIGHT_ONLY = {**fist("right", 14, 38)}


# -- the Axe -------------------------------------------------------------------------------------------------------

REACH = 112.0  # how far from its shoulder a fitted hold puts a fist's grip on the haft (his arm reaches 134)


def fit(rig: Rig, body: dict, pitch: float, yaw: float, roll: float, hands: dict[str, float],
        prefer: tuple[float, float, float]) -> Params:
    """Swung parameters for a haft along (pitch, yaw), rolled ``roll``, held by ``hands`` (each hand's place up the
    haft), its first hand's grip as near ``prefer`` (from between his shoulders, his body posed ``body``) as keeps
    every gripping fist within ``REACH`` of its shoulder: alternating projections onto each arm's reach."""
    pose = posed(body)
    root = neck(rig, pose)
    shoulders = {side: rig.point(pose, f"{side}_upper_arm", rig.bones[f"{side}_upper_arm"]["pivot"]) - root
                 for side in hands}
    d = direction(pitch, yaw)
    lead = next(iter(hands.values()))
    o = np.array(prefer, dtype=float)
    for _ in range(200):
        moved = False
        for side, s in hands.items():
            p = o + d * (s - lead)
            v = p - shoulders[side]
            far = float(np.linalg.norm(v)) - REACH
            if far > 1e-3:
                o -= v / np.linalg.norm(v) * far
                moved = True
        if not moved:
            break
    return swung(tuple(o), pitch, yaw, roll, s=lead)


ONE_HAND = {"right": ONE}
CHOKE = 100.0  # a sweep's grip: choked up the haft so the head runs along the deck 9 to 28 blocks out, not 37
BOTH = {"left": CHOKE, "right": CHOKE + 14.0}  # the fists together, like a bat
SWEEP_ONE = {"right": CHOKE}

SWEEP_BODY = {"torso": [30, -10, 0], **hips(30, 0, 14), "hood": [-16, 0, 0]}  # crouched into the sweep, turned to it
DRAWN_BODY = {"torso": [18, 28, -4], **hips(16, -2, 4), "hood": [-12, -16, 0]}  # wound to his right, looking ahead
SWEPT_BODY = {"torso": [26, -34, 4], **hips(24, 2, 16), "hood": [-18, 12, 0]}  # carried round to his left after it
COCKED_BODY = {**DRAWN_BODY, "torso": [20, 32, -5]}
EASED_BODY = {**SWEPT_BODY, "torso": [18, -24, 2], **hips(14, 1, 8)}
# The Swath's arc: drawn back low to his right, the haft 20 degrees below level, then dipping through dead ahead with
# the head on the deck, and round to his left, the blade leading toward his left (roll -90). The draw and the
# follow-through were scanned for the grip (every fist within 3 px of the haft).
ARC = [(1.2, "in_out_cubic", DRAWN_BODY, 110.0, 95.0, (10.0, -70.0, -45.0)),
       (1.35, "out", COCKED_BODY, 110.0, 103.0, (10.0, -70.0, -40.0)),
       (1.43, "in_cubic", COCKED_BODY, 122.0, 55.0, (5.0, -70.0, -45.0)),
       (1.5, "linear", SWEEP_BODY, 134.0, 0.0, (0.0, -70.0, -50.0)),
       (1.6, "linear", SWEEP_BODY, 122.0, -40.0, (0.0, -70.0, -45.0)),
       (1.7, "out", SWEPT_BODY, 110.0, -80.0, (0.0, -70.0, -40.0)),
       (2.0, "in_out", EASED_BODY, 100.0, -70.0, (0.0, -60.0, -40.0))]


def swath_path(rig: Rig, hands: dict[str, float], start: Params, tilt: float = 0.0) -> list:
    """The Swath's path from ``start``, its haft raised ``tilt`` degrees (a one-handed hold sits lower)."""
    return [(0.0, None, start)] + [(t, ease, fit(rig, body, pitch - tilt, yaw, -90.0, hands, prefer))
                                   for t, ease, body, pitch, yaw, prefer in ARC]


def swath(rig: Rig) -> Clip:
    """The Swath (event 75, 30 + 10 ticks): the axe drawn back low to his right through the tell, his body wound
    round after it, a breath held, then swept across ahead in a quarter second along the deck and carried round to his
    left, his weight following it. The left fist slides up the haft to the right as he draws back, choking the sweep."""
    return {"length": 2.0, "loop": False, "keys": [
        key(0.0, None, READY_BODY, ready_arms(), GRIPPED),
        key(0.4, "in_out", {"torso": [14, 8, -2], **hips(10, -1), "hood": [-6, -4, 0]}, ready_arms(), GRIPPED)]
        + [key(t, ease, body, DOWN_ARMS, GRIPPED) for t, ease, body, *_ in ARC],
        "hold": hold([(0.0, None, READY), (0.4, "in_out", DIP)] + swath_path(rig, BOTH, DIP)[1:],
                     left=[(0.0, LOW), (0.5, LOW), (1.2, CHOKE)],
                     right=[(0.0, 124.0), (0.6, 120.0), (1.2, BOTH["right"])]),
        "marks": [{"t": 1.5, "label": "The Swath sweeps through: the half-circle 9 to 28 blocks out (30 + 10)"}]}


def one_ready(rig: Rig, body: dict = READY_BODY) -> Params:
    """One-handed at the ready: the axe up by his right shoulder, his right fist at its foot before his hip."""
    return fit(rig, body, 40.0, 90.0, -90.0, ONE_HAND, (-60.0, -90.0, -50.0))


RIGHT_READY = {**arm("right", -60, -40, 0, 20), **RIGHT_ONLY}


def swath_one(rig: Rig) -> Clip:
    """The Swath one-handed (phase 2 on): the same arc from his right fist alone, the left free for the Hand."""
    return {"length": 2.0, "loop": False, "keys": [key(0.0, None, READY_BODY, RIGHT_READY)]
        + [key(t, ease, body, RIGHT_ONLY) for t, ease, body, *_ in ARC],
        "hold": hold(swath_path(rig, SWEEP_ONE, one_ready(rig), 3.0), right=[(0.0, ONE), (0.3, ONE), (1.2, CHOKE)]),
        "marks": [{"t": 1.5, "label": "The Swath sweeps through (one-handed, phase 2 on)"}]}


def fell_one(rig: Rig) -> Clip:
    """The Felling Stroke one-handed (phase 2 on): the right fist alone near the haft's foot, the axe raised high over
    his hood, coiled, and brought down into the same bite (``kaplan_clips.STRIKE``), his body thrown after it to make
    up the missing hand."""
    b, bit = struck(rig)
    up_body = {"torso": [-9, 6, 2], **hips(0), "hood": [-10, 0, 0]}
    coil_body = {"torso": [-12, 8, 2], **hips(-1), "hood": [-12, 0, 0]}
    strike_body = {**STRIKE_BODY, "torso": [36, -4, 0]}
    return {"length": 2.05, "loop": "hold", "keys": [
        key(0.0, None, READY_BODY, RIGHT_READY),
        key(0.35, "in_out", {"torso": [16, 0, -4], **hips(10, -1), "hood": [-2, 0, 0]}, RIGHT_ONLY),
        key(1.3, "in_out_cubic", up_body, RIGHT_ONLY), key(1.47, "out", coil_body, RIGHT_ONLY),
        key(1.75, "in_cubic", strike_body, RIGHT_ONLY),
        key(2.05, "out_back", {**AFTER_BODY, "torso": [40, -4, 1]}, RIGHT_ONLY)],
        "hold": hold([(0.0, None, one_ready(rig)),
                      (0.35, "in_out", fit(rig, READY_BODY, 52.0, 90.0, -90.0, ONE_HAND, (-60.0, -95.0, -45.0))),
                      (0.85, "in_out", fit(rig, READY_BODY, 14.0, 45.0, -45.0, ONE_HAND, (-50.0, -40.0, -80.0))),
                      (1.3, "in_out", fit(rig, up_body, -28.0, 0.0, 0.0, ONE_HAND, (-40.0, 40.0, -60.0))),
                      (1.47, "out", fit(rig, coil_body, -48.0, 0.0, 0.0, ONE_HAND, (-40.0, 50.0, -50.0))),
                      (1.75, "in_cubic", b), (2.05, None, bit)],
                     right=[(0.0, ONE)]),
        "marks": [{"t": 1.75, "label": "The axe bites (one-handed; KaplanAxe.TELL 35)"}]}


CHOKED = {"right": 96.0}  # choked up the haft for the short hook, the head close under his fist
HOOK_BODY = {"torso": [26, 0, -4], **hips(18, 0, 18), "hood": [-16, 0, 0]}
HAUL_BODY = {"torso": [10, 0, -2], **hips(14, 0, -6), "hood": [-20, 0, 0]}
TURN_BODY = {"torso": [12, 10, -2], **hips(8), "hood": [-8, 0, 0]}


def hook(rig: Rig) -> Clip:
    """The Bearded Hook (event 76, 25 ticks): the axe turned beard-first (rolled half round, the beard toward him) and
    held out over the cone through the tell, then thrust down at its far end 1.25 s in and hauled in to his feet, the
    beard dragging whoever it caught."""
    return {"length": 1.75, "loop": False, "keys": [
        key(0.0, None, READY_BODY, RIGHT_READY), key(0.6, "in_out", TURN_BODY, RIGHT_ONLY),
        key(1.25, "in_cubic", HOOK_BODY, RIGHT_ONLY), key(1.75, "out_cubic", HAUL_BODY, RIGHT_ONLY)],
        "hold": hold([(0.0, None, one_ready(rig)),
                      (0.6, "in_out", fit(rig, TURN_BODY, 120.0, 10.0, 0.0, CHOKED, (-50.0, -40.0, -70.0))),
                      (1.25, "in_cubic", fit(rig, HOOK_BODY, 164.0, 0.0, 0.0, CHOKED, (-40.0, 4.0, -80.0))),
                      (1.75, "out_cubic", fit(rig, HAUL_BODY, 170.0, 0.0, 0.0, CHOKED, (-40.0, 10.0, -50.0)))],
                     right=[(0.0, ONE), (0.5, CHOKED["right"])]),
        "marks": [{"t": 1.25, "label": "The beard bites at the cone's end: the hook drags them in (25)"}]}


def stamp() -> Clip:
    """The Stamp (event 77, 25 ticks): his weight rolled onto one foot while the other comes up high (the stride lifts
    it), his free arm out for balance, the axe stood at his side under his fist; then down 1.25 s in, his whole body
    dropped onto it."""
    rest = {**GRIPPED, **arm("left", -4, -10), **fist("left", 6)}
    lift = {**rest, "torso": [-6, 0, -3], **hips(-4, -3), "hood": [-6, 0, 0], **arm("left", -30, -20, out=40),
            **fist("left", 40, 30)}
    top = {**lift, "torso": [-8, 0, -4], **hips(-6, -4)}
    down = {**rest, "torso": [16, 0, 0], **hips(18, 0, 4), "hood": [-20, 0, 0], **arm("left", -20, -30, out=20)}
    return {"length": 1.6, "loop": False, "keys": [
        key(0.0, None, rest), key(0.8, "in_out", lift), key(1.1, "out", top), key(1.25, "in_cubic", down),
        key(1.6, "out_back", {**down, "torso": [10, 0, 0], **hips(10)})],
        "hold": hold([(0.0, None, PLANTED)], right=[(0.0, STAND)]),
        "marks": [{"t": 1.25, "label": "The foot comes down: the bay is thrown (25)"}]}


CROUCH_BODY = {"torso": [34, 0, 0], **hips(30, 0, 8), "hood": [-30, 0, 0]}
RUN_BODY = {"torso": [30, 0, 0], **hips(12, 0, 20), "hood": [-20, 0, 0]}


def felling_run(rig: Rig) -> Clip:
    """The Felling Run (event 78, 30 ticks and the run): a crouch over the axe and a roar through the tell, his hood
    thrown back, then driven forward at 1.5 s, the axe trailed low at his right side through the three strides (the
    stride carries his feet), held there till the run ends."""
    free = {**arm("left", -20, -40, out=10), **fist("left", 50, 40), **RIGHT_ONLY}
    crouch = {**CROUCH_BODY, **free}
    roar = {**crouch, "torso": [18, 0, 0], "hood": [-44, 0, 0], **arm("left", -10, -10, out=50)}
    run = {**RUN_BODY, **arm("left", 30, -30, out=10), **fist("left", 50, 40), **RIGHT_ONLY}
    trail = fit(rig, RUN_BODY, 112.0, 160.0, -90.0, ONE_HAND, (-80.0, -100.0, -10.0))
    return {"length": 2.5, "loop": "hold", "keys": [
        key(0.0, None, READY_BODY, RIGHT_READY), key(0.6, "in_out", crouch), key(1.2, "out_back", roar),
        key(1.5, "in_cubic", run), key(2.0, "in_out", {**run, "torso": [32, 0, 3]}), key(2.5, "in_out", run)],
        "hold": hold([(0.0, None, one_ready(rig)),
                      (0.6, "in_out", fit(rig, CROUCH_BODY, 60.0, 90.0, -90.0, ONE_HAND, (-60.0, -100.0, -40.0))),
                      (1.5, "in_cubic", trail)],
                     right=[(0.0, ONE)]),
        "marks": [{"t": 1.5, "label": "He breaks from the crouch: the run begins (30)"}]}


def cleave(rig: Rig) -> Clip:
    """The Cleave (event 79, 40 ticks; phase 4): both hands back on the haft, the axe up over his hood slower and
    higher than the Fell, held long, then down at 2.0 s into the deck's middle planks, his whole weight after it."""
    b, bit = struck(rig)
    high = {**COIL, "phi": COIL["phi"] - 4.0, "pitch": COIL["pitch"] - 6.0}
    return {"length": 2.4, "loop": "hold", "keys": [
        key(0.0, None, READY_BODY, ready_arms(), GRIPPED),
        key(0.45, "in_out", {"torso": [20, 0, -4], **hips(14, -1), "hood": [-4, 0, 0]}, ready_arms(), GRIPPED),
        key(1.45, "in_out_cubic", {"torso": [-8, 0, 1], **hips(-1), "hood": [-14, 0, 0]}, UP_ARMS, GRIPPED),
        key(1.75, "out", {"torso": [-12, 0, 1], **hips(-2), "hood": [-16, 0, 0]}, UP_ARMS, GRIPPED),
        key(2.0, "in_cubic", {**STRIKE_BODY, "torso": [34, 0, 0]}, DOWN_ARMS, GRIPPED),
        key(2.4, "out_back", {**AFTER_BODY, "torso": [38, 0, 1]}, DOWN_ARMS, GRIPPED)],
        "hold": hold([(0.0, None, READY), (0.45, "in_out", DIP), (0.95, "in_out", LIFT), (1.45, "in_out", TOP),
                      (1.75, "out", high), (2.0, "in_cubic", b), (2.4, None, bit)],
                     left=[(0.0, LOW)], right=[(0.0, 124.0), (0.45, 120.0), (0.85, HIGH)]),
        "marks": [{"t": 2.0, "label": "The Cleave bites: the split runs down the Span (40)"}]}


# -- the Hand (his left arm, hand and fingers only) ----------------------------------------------------------------

def hand(up: float, elbow: float = 0.0, wrist: float = 0.0, inward: float = 0.0, out: float = 0.0,
         curl: float = 0.0, claw: float = 0.0) -> dict:
    return {**arm("left", up, elbow, wrist, inward, out), **fist("left", curl, claw)}


REST_FIST = hand(-14, -40, 0, 14, 4, 62, 38)  # closed into a fist before his hip, the arm bent


def hand_rest() -> Clip:
    """His left hand off the haft (phase 2 on), closed into a fist before his hip, flexing as he breathes."""
    flex = hand(-16, -44, 0, 14, 5, 70, 46)
    return {"length": 4.0, "loop": True, "keys": [key(0.0, None, REST_FIST), key(2.0, "in_out", flex),
                                                   key(4.0, "in_out", REST_FIST)]}


def shed() -> Clip:
    """The shed (event 95): in phase 2 his left fist torn off the haft's foot, the fingers thrown open, then closed
    into a fist at his hip. (The clamp's earth sloughing in phases 3 and 4 is the model's hiding, KaplanGeoModel.)"""
    on_haft = hand(-70, -15, 0, 25, 0, 62, 38)
    torn = hand(-30, -10, 20, -10, 40, -30, -20)
    return {"length": 1.0, "loop": False, "keys": [
        key(0.0, None, on_haft), key(0.3, "out_cubic", torn), key(0.6, "in_out", hand(-20, -30, 0, 0, 20, 20, 10)),
        key(1.0, "in_out", REST_FIST)]}


GRAB_OPEN = hand(-80, -10, -20, 20, 0, -30, -20)  # reached out and down, fingers spread over the shadow
GRAB_SHUT = hand(-70, -10, -10, 20, 0, 80, 50)  # closed round the player
HELD_UP = hand(-120, -80, 10, 50, 0, 80, 50)  # lifted to his mask


def grab_reach() -> Clip:
    """The Grab's reach (event 80, 30 ticks): the hand out and down over the player, fingers spread and creaking, the
    shadow darkening under it, then closing at 1.5 s."""
    return {"length": 1.6, "loop": "hold", "keys": [
        key(0.0, None, REST_FIST), key(0.9, "in_out", GRAB_OPEN),
        key(1.35, "in_out", hand(-86, -6, -24, 20, 0, -40, -30)), key(1.5, "in_cubic", GRAB_SHUT),
        key(1.6, "out", GRAB_SHUT)],
        "marks": [{"t": 1.5, "label": "The hand closes: seized (30)"}]}


def grab_hold() -> Clip:
    """Holding them (event 81, 60 ticks): lifted to his mask and held there, the fist tightening twice."""
    squeeze = hand(-122, -84, 12, 52, 0, 92, 60)
    return {"length": 3.0, "loop": "hold", "keys": [
        key(0.0, None, GRAB_SHUT), key(0.9, "in_out_cubic", HELD_UP), key(1.6, "in_out", squeeze),
        key(2.0, "in_out", HELD_UP), key(2.5, "in_out", squeeze), key(3.0, "in_out", HELD_UP)]}


def grab_throw() -> Clip:
    """The throw (event 82, 15 ticks): drawn back over his shoulder and flung down, the fingers opening at 0.45 s."""
    back = hand(-150, -60, 20, 30, 10, 80, 50)
    flung = hand(-40, -10, -30, 10, 0, -40, -30)
    return {"length": 1.0, "loop": False, "keys": [
        key(0.0, None, HELD_UP), key(0.3, "in_out", back), key(0.45, "in_cubic", flung),
        key(1.0, "in_out", REST_FIST)],
        "marks": [{"t": 0.45, "label": "Thrown onto a clear cell (15)"}]}


def palm() -> Clip:
    """The Palm (event 83, 25 ticks): the hand rises flat, palm down, high over its shadow, holds, then slams at
    1.25 s."""
    raised = hand(-130, -20, -40, 20, 0, -40, -30)
    slam = hand(-60, 0, -10, 20, 0, -40, -30)
    return {"length": 1.7, "loop": False, "keys": [
        key(0.0, None, REST_FIST), key(0.9, "in_out", raised), key(1.1, "out", hand(-136, -22, -44, 20, 0, -44, -30)),
        key(1.25, "in_cubic", slam), key(1.7, "in_out", REST_FIST)],
        "marks": [{"t": 1.25, "label": "The Palm lands (25)"}]}


def rake() -> Clip:
    """The Rake (event 84, 25 + 20 ticks): fingers splayed on the deck far ahead, then dragged in toward him over a
    second, the claws scoring the planks."""
    out = hand(-80, 0, -30, 10, 0, -50, -40)
    dragged = hand(-30, -70, -40, 10, 0, -20, 30)
    return {"length": 2.5, "loop": False, "keys": [
        key(0.0, None, REST_FIST), key(1.0, "in_out", hand(-100, -10, -20, 10, 0, -50, -40)),
        key(1.25, "in_cubic", out), key(2.25, "in_out", dragged), key(2.5, "in_out", REST_FIST)],
        "marks": [{"t": 1.25, "label": "The fingers land; the drag begins (25)"},
                  {"t": 2.25, "label": "The drag ends (20)"}]}


def swat() -> Clip:
    """The Swat (event 85, 20 ticks): the hand drawn back high to his left, then swung through the air before him."""
    back = hand(-120, -20, 0, -40, 40, -20, -10)
    through = hand(-100, -10, 0, 60, 0, -20, -10)
    return {"length": 1.4, "loop": False, "keys": [
        key(0.0, None, REST_FIST), key(0.85, "in_out", back), key(1.0, "in_cubic", through),
        key(1.4, "in_out", REST_FIST)],
        "marks": [{"t": 1.0, "label": "The Swat swings through (20)"}]}


CAGE = hand(-160, -50, 0, 40, 10, 70, 40)  # reached up to the fire cage by his hood, closed on it


def cage_wrench() -> Clip:
    """Reaching for a fire cage (event 86, 15 ticks): the hand up to it and closed, a wrench, the chain snapping at
    0.75 s."""
    return {"length": 0.9, "loop": "hold", "keys": [
        key(0.0, None, REST_FIST), key(0.5, "in_out", hand(-158, -48, 0, 40, 10, -10, -10)),
        key(0.6, "in_out", CAGE), key(0.75, "in_cubic", hand(-150, -60, 10, 40, 14, 74, 44)),
        key(0.9, "out", CAGE)],
        "marks": [{"t": 0.75, "label": "The chain snaps (15)"}]}


def cage_throw() -> Clip:
    """The cage thrown (event 87, 15 ticks): drawn back and hurled overhand, let go at 0.5 s."""
    return {"length": 1.0, "loop": False, "keys": [
        key(0.0, None, CAGE), key(0.35, "in_out", hand(-170, -80, 20, 20, 20, 74, 44)),
        key(0.5, "in_cubic", hand(-90, -10, -20, 10, 0, -30, -20)), key(1.0, "in_out", REST_FIST)],
        "marks": [{"t": 0.5, "label": "The cage leaves his hand (15)"}]}


def ember_fan() -> Clip:
    """The Ember Fan (event 88, 25 ticks; phase 4): the hand plunged over his shoulder into the fire on his back, then
    flung out ahead, fingers spread, at 1.25 s."""
    plunged = hand(-170, -120, 30, -10, 30, 40, 20)
    flung = hand(-90, -10, -10, 10, 20, -50, -40)
    return {"length": 1.8, "loop": False, "keys": [
        key(0.0, None, REST_FIST), key(0.6, "in_out", plunged), key(1.05, "in_out", hand(-176, -124, 30, -10, 32, 60, 30)),
        key(1.25, "in_cubic", flung), key(1.8, "in_out", REST_FIST)],
        "marks": [{"t": 1.25, "label": "The embers fan out (25)"}]}


# -- the Clamp (the clamp, its vents and their glow only) ----------------------------------------------------------

def vents(lift: float, flare: float, heave: float = 0.0) -> dict:
    """The clamp heaved ``heave`` degrees, its vents tipped up ``lift`` and their glow swollen to ``flare``."""
    out: dict = {"clamp": [heave, 0, 0]} if heave else {}
    for i in range(3):
        out[f"vent_{i}"] = [-lift, 0, 0]
        out[f"vent_{i}_glow"] = {"scale": [flare, flare, flare]}
    return out


CALM = vents(0.0, 1.0)


def vent() -> Clip:
    """The Vent (event 89, 25 ticks): the vents swelling and glowing through the tell, then the smoke rolling out at
    1.25 s."""
    return {"length": 2.0, "loop": False, "keys": [
        key(0.0, None, CALM), key(1.1, "in_out", vents(6, 1.5, -2)), key(1.25, "in_cubic", vents(-4, 1.2, 2)),
        key(2.0, "in_out", CALM)],
        "marks": [{"t": 1.25, "label": "The smoke rolls out (25)"}]}


def coal_lob() -> Clip:
    """The Coal Lob (event 90, 20 ticks): a vent swells and coughs at 1.0 s."""
    return {"length": 1.5, "loop": False, "keys": [
        key(0.0, None, CALM), key(0.85, "in_out", vents(8, 1.4)), key(1.0, "in_cubic", vents(-6, 1.1, 3)),
        key(1.5, "in_out", CALM)],
        "marks": [{"t": 1.0, "label": "The coal flies (20)"}]}


def belch() -> Clip:
    """The Belch (event 91, 30 ticks): the clamp heaving, the vents roaring brighter, then the column of fire at
    1.5 s."""
    return {"length": 2.4, "loop": False, "keys": [
        key(0.0, None, CALM), key(0.7, "in_out", vents(4, 1.3, -3)), key(1.3, "in_out", vents(10, 1.8, -5)),
        key(1.5, "in_cubic", vents(-8, 2.0, 4)), key(2.4, "in_out", CALM)],
        "marks": [{"t": 1.5, "label": "The column goes up (30)"}]}


def charcoal_rain() -> Clip:
    """The Charcoal Rain's fire (event 92, 30 ticks; phase 4): the open fire roaring up at 1.5 s while the axe goes
    into a pier (the Axe's own clip carries the axe)."""
    fire = lambda s: {"fire": {"scale": [s, s * 1.2, s]}, "fire_logs": {"scale": [1, 1, 1]}}
    return {"length": 2.4, "loop": False, "keys": [
        key(0.0, None, CALM, fire(1.0)), key(1.3, "in_out", vents(6, 1.6, -3), fire(1.15)),
        key(1.5, "in_cubic", vents(-6, 2.0, 3), fire(1.45)), key(2.4, "in_out", CALM, fire(1.0))],
        "marks": [{"t": 1.5, "label": "The fire roars up: the circles are marked (30)"}]}


HAND_CLIPS = ["hand_rest", "shed", "grab_reach", "grab_hold", "grab_throw", "palm", "rake", "swat", "cage_wrench",
              "cage_throw", "ember_fan"]
CLAMP_CLIPS = ["vent", "coal_lob", "belch", "charcoal_rain"]


def effects(fx: Callable[[str], str], smoke: Callable[..., dict], spit: Callable[..., dict],
            ash: Callable[..., dict]) -> dict:
    """What the new clips throw off (``kaplan_rig.effects``'s makers): the Clamp's smoke from the vents (white here,
    the phase's colour or Flared's brown in play, ``KaplanEntity.fxSwap``) and coal from them (``kaplan/coal``); the
    Axe's sawdust and cinders off the edge; the Hand's embers from the fire it plunges into. What lands is the
    server's."""
    coal = lambda t, n=1: {"t": t, "particle": fx("coal"), "from": "vents", "count": n, "spread": 0.3, "up": 0.25,
                           "speed": 0.1}
    edge = lambda t, n, what="cinder": {"t": t, "particle": fx(what), "from": "edge", "count": n, "spread": 0.6,
                                        "speed": 0.2, "up": 0.08}
    return {
        "swath": [edge(1.45, 3), edge(1.5, 14, "sawdust"), edge(1.6, 10, "sawdust"), ash(1.5, 4)],
        "swath_one": [edge(1.45, 3), edge(1.5, 14, "sawdust"), edge(1.6, 10, "sawdust"), ash(1.5, 4)],
        "fell_one": [{"t": [0.5, 1.3], "every": 0.1, "particle": fx("cinder"), "from": "edge", "count": 1,
                      "spread": 0.4, "speed": 0.02}, edge(1.76, 18, "sawdust"), ash(1.78, 6), smoke(1.8, 3, 0.1)],
        "hook": [edge(1.25, 10, "sawdust"), edge(1.5, 6, "sawdust")],
        "stamp": [smoke(1.25, 3, 0.04), ash(1.25, 6)],
        "felling_run": [smoke(1.2, 4, 0.1), spit(1.2, 4), ash(1.5, 4)],
        "cleave": [{"t": [0.6, 1.75], "every": 0.1, "particle": fx("cinder"), "from": "edge", "count": 1,
                    "spread": 0.4, "speed": 0.02}, edge(2.01, 24, "sawdust"), ash(2.02, 8), smoke(2.05, 4, 0.1)],
        "ember_fan": [{"t": [0.6, 1.05], "every": 0.15, "particle": fx("ember"), "from": "dome", "count": 2,
                       "spread": 1.0, "up": 0.1}, spit(1.25, 6)],
        "vent": [spit(1.0, 2), smoke(1.25, 6, 0.02), smoke(1.4, 6, 0.02), smoke(1.6, 4, 0.02)],
        "coal_lob": [smoke(0.9, 2), coal(1.0), smoke(1.05, 3, 0.1)],
        "belch": [spit(1.3, 3), {"t": [1.5, 2.1], "every": 0.05, "particle": fx("ember"), "from": "vents", "count": 3,
                                 "spread": 0.3, "up": 0.5, "speed": 0.05}, smoke(1.6, 6, 0.12)],
        "charcoal_rain": [{"t": [1.5, 2.3], "every": 0.1, "particle": fx("ember"), "from": "dome", "count": 3,
                           "spread": 2.0, "up": 0.4}, coal(1.55, 2), coal(1.8, 2), smoke(1.6, 4, 0.12)]}


def raw(rig: Rig) -> tuple[dict, dict]:
    """The axe's clips (each holds the axe: solved through ``geo_grip.held``) and the hand's and clamp's (plain keys)."""
    axe = {"swath": swath(rig), "swath_one": swath_one(rig), "fell_one": fell_one(rig), "hook": hook(rig),
           "stamp": stamp(), "felling_run": felling_run(rig), "cleave": cleave(rig)}
    plain = {"hand_rest": hand_rest(), "shed": shed(), "grab_reach": grab_reach(), "grab_hold": grab_hold(),
             "grab_throw": grab_throw(), "palm": palm(), "rake": rake(), "swat": swat(), "cage_wrench": cage_wrench(),
             "cage_throw": cage_throw(), "ember_fan": ember_fan(), "vent": vent(), "coal_lob": coal_lob(),
             "belch": belch(), "charcoal_rain": charcoal_rain()}
    return axe, plain
