#!/usr/bin/env python3
"""Vohr Ym Terat's clips as key poses (docs/bosses/24-vohr-ym-terat.md § Animations), for ``vohr_ym_terat_rig.py``.

How she moves is her trait (Ian, 2026-12-03: "moves in stretching, unnatural, haunting ways"; then of the first cut:
"don't feel nearly elegant or eerily uncanny valley enough"; then "she should feel like a lethal ballerina"). Two
things at once, each making the other worse:

- **A ballerina.** She stands, moves and fights en pointe and turned out (``TURN``), in a ballet's vocabulary, with
  long lines through the scythe: rounded arms whose wrists lead and fingers trail (``flow``, a wave down the arm, each
  joint a little after the one above it), a body that sways in an S over its toes (``sway``), a bourrée for her walk,
  a fouetté in every sweep, an arabesque, a grand jeté, a port de bras, pirouettes and fouettés en dehors with the
  head spotting, a révérence to bow and to die on. Moves glide on long eases (``in_out_quint``, ``in_out_cubic``) and
  finish on a held line.
- **Something wearing one.** Her head is steadied (``choreo()``): it holds where it looks while the body sways, winds,
  folds and spins under it, so the mask floats. Her head moves on its own clock (``gaze``) and in dropped frames: a
  ``step`` key is simply somewhere else, as on film with frames missing. She holds still too long, creeping, then
  snaps (``in_expo``, ``out_expo``). Joints go past where a body stops, slowly and calmly (the head 120 degrees round,
  the torso 140, the elbow backwards, the shins stretched half again). She never anticipates and never lands heavily.

Every impact frame is the server's (VohrAttacks, BossCombo): the reap lands at 1.5 s (REAP_TELL 30), the sweep at 0.9 s
(SWEEP_TELL 18) and its phase-two pair at 0.8 s and 1.4 s, the turning hook at 1.0 s (TURN_TELL 20), the long step lands
at 1.2 s (STEP_TELL 24) after the stride from 0.9 s, Pierce lets go at 1.3 s (PIERCE_TELL 26), is back in her hand at
2.6 s and driven home at 3.0 s, the lights die at 2.0 s and the Great Reap spins at 5.0 s (LIGHTS_SNUFF 40, GREAT_REAP
100), the stagger lasts 3 s (UNPAID_TICKS 60). The combo links: the backhand lands at 0.6 s, the held sweep at 1.3 s,
the pirouette's ring at 0.75 s, the fouetté's three at 0.75, 1.4 and 2.05 s; the feint is read at 0.7 s; the bow
holds 0.4 to 1.3 s with the mask at sword height.

Pose helpers use GeckoLib's degrees (tools/textures/geo_preview.rot): +X swings a hanging limb back (and leans the torso
forward), -X swings it forward and up; a left limb swings out with -Z, a right one with +Z; +Y turns the front toward
her right (-x). The head's (``gaze``) are read in the model's own frame, since it is steadied.
"""
from __future__ import annotations

SUMMON_BPM = 90.0  # her reveal's clock: twelve beats, a slow waltz of four bars
UP = [180, 0, 0]  # the scythe held up: flipped end over end in her fist, so the blade is over her hand


def merge(*parts: dict, **bones) -> dict:
    """Poses merged bone by bone and channel by channel: a later rotation, move or scale of a bone wins only that
    channel, so a stretch and a turn of the same bone combine."""
    out: dict[str, dict] = {}
    for p in (*parts, bones):
        for b, v in p.items():
            chans = {"rotation": v} if isinstance(v, list) else v
            out.setdefault(b, {}).update(chans)
    return {b: (c["rotation"] if set(c) == {"rotation"} else c) for b, c in out.items()}


def turn_of(pose: dict, bone: str) -> list[float]:
    v = pose.get(bone)
    return list((v if isinstance(v, list) else (v or {}).get("rotation")) or [0.0, 0.0, 0.0])


def dressed(pose: dict) -> dict:
    """Her clothes kept clear of her limbs wherever a pose leaves them be: a coat panel opens with a leg raised to its
    side (at the leg's angle, since their pivots sit together), and so does the peplum's side tab over that hip; the
    peplum's front lifts ahead of a leg raised in front, and a pauldron keeps its seat on the shoulder as the arm
    opens under it, so its spike never swings in at the mask."""
    lx, _, lz = turn_of(pose, "left_leg")
    rx, _, rz = turn_of(pose, "right_leg")
    cloth = {}
    if lz < -8:
        cloth["coat_left"] = [0, 0, lz]
    if rz > 8:
        cloth["coat_right"] = [0, 0, rz]
    # The peplum's side tab hangs over the hip joint: it opens with the thigh from the first degree, and a little for
    # a thigh swung far forward or back and for hips sunk onto the thighs (the body lowered), whose roots it brushes.
    body = pose.get("body")
    sink = max(0.0, -((body or {}).get("position") or [0, 0, 0])[1]) if isinstance(body, dict) else 0.0
    lopen = min(lz, -(4.0 * sink + 0.15 * abs(lx)))
    ropen = max(rz, 4.0 * sink + 0.15 * abs(rx))
    if lopen < 0:  # sunk, the tab's hinge itself comes down beside the thigh's root: it stands out from it as well
        cloth["peplum_left"] = {"rotation": [0, 0, lopen], "position": [0.5 * sink, 0, 0]}
    if ropen > 0:
        cloth["peplum_right"] = {"rotation": [0, 0, ropen], "position": [-0.5 * sink, 0, 0]}
    if min(lx, rx) < -15:
        cloth["peplum"] = [0.6 * min(lx, rx), 0, 0]
    for side, s in (("left", -1), ("right", 1)):
        ax, _, az = turn_of(pose, f"{side}_arm")
        if az * s > 25 and ax > -120:
            cloth[f"{side}_pauldron"] = [0, 0, -az]  # level: at 0.7 the spike still tipped in at her cocked head
    return {**{b: v for b, v in cloth.items() if b not in pose}, **pose}


def key(t: float, ease: str | None, *parts: dict, **bones) -> dict:
    k = {"t": t, "pose": dressed(merge(*parts, **bones))}
    if ease:
        k["ease"] = ease
    return k


def gaze(*keys: tuple) -> dict:
    """The head on its own clock: ``(t, ease, [x, y, z])`` keys for the shade's turn, read in the model's frame (it is
    steadied), so it holds where it looks while the body moves under it. A ``step`` key is a dropped frame."""
    return {"shade": {"keys": [{"t": t, "ease": e or "linear", "pose": {"rotation": list(r)}} for t, e, r in keys]}}


def waves(*parts: dict) -> dict:
    """Wave specs (anim.py "waves") gathered bone by bone into lists."""
    out: dict[str, list] = {}
    for p in parts:
        for b, w in p.items():
            out.setdefault(b, []).extend(w if isinstance(w, list) else [w])
    return out


def flow(side: str, period: float, amp: float = 1.0, phase: float = 0.0, **window) -> dict:
    """A port de bras: one slow wave down the arm, each joint a little after the one above it (shoulder, elbow, wrist,
    fingers), so the arm unfurls instead of swinging."""
    s = 1 if side == "left" else -1

    def w(rot: list[float], i: int) -> dict:
        return {"rotation": [r * amp for r in rot], "period": period, "phase": phase + 0.08 * i, **window}
    return {f"{side}_arm": w([4, 0, -3 * s], 0), f"{side}_forearm": w([7, 0, 0], 1), f"{side}_hand": w([0, 0, 12 * s], 2),
            f"{side}_claws": w([16, 0, 0], 3)}


def sway(period: float, amp: float = 1.0, **window) -> dict:
    """Balanced on her toes: the whole figure circles slowly over them, hips and chest leaning against each other in
    an S, the chest turning a little; the steadied head floats level over it all."""
    def w(rot: list[float], phase: float) -> dict:
        return {"rotation": [r * amp for r in rot], "period": period, "phase": phase, **window}
    return {"root": [w([0, 0, 1.4], 0.0), w([0.9, 0, 0], 0.25)], "hips": w([0, 0, 2.4], 0.5),
            "chest": [w([0, 0, 3.0], 0.06), w([0, 6, 0], 0.3)], "waist": w([0, 2.5, 0], 0.3)}


def arms(x: float, out: float = 0.0, y: float = 0.0) -> dict:
    return {"left_arm": [x, y, -out], "right_arm": [x, -y, out]}


TURN = 12.0  # her turnout: each leg turned out from the hip (a left leg's front toward her left)


def legs(left: float, right: float, spread: float = 0.0) -> dict:
    """Both thighs, swung forward (-) or back (+), opened ``spread`` to the sides, and turned out."""
    return {"left_leg": [left, -TURN, -spread], "right_leg": [right, TURN, spread]}


def torso(f: float, rot=None) -> dict:
    """The waist stretched to ``f`` its height, the chest (and all on it) carried up by as much."""
    chest = {"position": [0, 8.0 * (f - 1.0), 0]}
    if rot is not None:
        chest["rotation"] = rot
    return {"waist": {"scale": [1, f, 1]}, "chest": chest}


def neck(f: float, rot=None) -> dict:
    """The neck's shadow stretched to ``f`` its height, the shadow mass and mask lifted on it."""
    shade = {"position": [0, 7.0 * (f - 1.0), 0]}
    if rot is not None:
        shade["rotation"] = rot
    return {"neck": {"scale": [1, f, 1]}, "shade": shade}


def reach(side: str, f: float, rot=(0, 0, 0)) -> dict:
    """A forearm, and the hand on it, lengthened to ``f``."""
    return {f"{side}_forearm": {"scale": [1, f, 1], "rotation": list(rot)}}


def shin(side: str, f: float, rot=(0, 0, 0)) -> dict:
    return {f"{side}_shin": {"scale": [1, f, 1], "rotation": list(rot)}}


def rise(dy: float) -> dict:
    """The body (hips up) lifted off the legs."""
    return {"body": {"position": [0, dy, 0]}}


def drop(dy: float) -> dict:
    """All of her lowered toward the boards (knees bent under her)."""
    return {"root": {"position": [0, dy, 0]}}


def tails(back: float) -> dict:
    """The coat's back panel swung clear of a leg reaching ``back`` degrees behind her (the panel hangs at 7)."""
    return {"coat_back": [max(0.0, back - 2.0), 0, 0]}


# Her rest between moves: on her toes, the weight in the left leg and the right knee eased; the left arm rounded low,
# wrist broken and fingers curled; the right hand loose on the scythe she stands like a staff; the chest lifted.
STANCE = merge(legs(0, -4), shin("right", 1.0, (7, 0, 0)), right_foot=[-3, 0, 0], chest=[-3, 0, 0], hips=[0, 0, -1.5],
               left_arm=[-6, 8, -2], left_forearm=[-22, 0, 8], left_hand=[0, 0, 10], left_claws=[-18, 0, 0],
               right_arm=[-8, 0, 0], right_forearm=[-12, 0, 0], scythe=[20, 0, 0], right_claws=[-10, 0, 0])


def stance(*parts: dict, **bones) -> dict:
    return merge(STANCE, *parts, **bones)


# How far all of her comes down in the death's bow (the front knee bent 50 degrees over its planted foot, the back leg
# reaching to its toe) and in the heap after it (on her knees, the shins folded under the thighs).
BOW, KNELT, HEAP = 4.5, 19.0, 40.0
BOWED = 28.0  # her head's nod in that bow


def idle() -> dict:
    """Never quite still: she circles slowly over her toes while her head floats level above it, and her left arm
    rises through second and falls, wrist leading and fingers last. Twice a loop the wrongness shows: her head skips
    sideways in dropped frames and hangs there too long, creeping; then it turns slowly after the falling hand, far
    past where a neck goes, holds, and is back in one frame."""
    second = stance(left_arm=[-14, 12, -64], left_forearm=[-24, 0, 14], left_hand=[0, 0, 26], left_claws=[-6, 0, 0])
    falling = stance(left_arm=[-10, 6, -34], left_forearm=[-30, 0, 0], left_hand=[0, 0, -16], left_claws=[-28, 0, 0])
    return {"length": 8.0, "loop": True, "keys": [
        key(0.0, None, stance()), key(0.7, "linear", stance()), key(2.5, "in_out_quint", second),
        key(3.7, "linear", second), key(4.7, "in_out_cubic", falling), key(5.8, "in_out_cubic", stance()),
        key(8.0, "linear", stance())],
        "tracks": gaze((0.0, None, [4, 0, 7]), (2.25, None, [4, 0, 7]), (2.3, "step", [6, -6, 20]),
                       (2.42, None, [6, -7, 21]), (2.45, "step", [8, -12, 33]), (2.57, None, [8, -13, 34]),
                       (2.6, "step", [10, -16, 46]), (3.9, None, [11, -19, 50]), (5.5, "in_out_quint", [2, -122, 8]),
                       (6.35, None, [2, -128, 8]), (6.4, "step", [5, 6, 3]), (6.9, "out_quint", [4, 0, 7]),
                       (8.0, None, [4, 0, 7])),
        "waves": waves(sway(8.0), flow("left", 4.0), {"right_claws": {"rotation": [10, 0, 0], "period": 2.0}})}


def walk() -> dict:
    """Pas de bourrée couru: she glides on pointe in tiny quick steps, the feet close in fifth and shimmering, the
    body above them dead still and level, so she seems to slide over the boards toward you; the left arm floats in a
    low second, rippling; the head rides perfectly still."""
    carry = merge(chest=[-4, 0, 0], left_arm=[-10, 6, -30], left_forearm=[-22, 0, 14], left_hand=[0, 0, -8],
                  left_claws=[-12, 0, 0], right_arm=[-18, 0, 4], right_forearm=[-12, 0, 0], scythe=[30, 0, 0])

    def step(up: str, down: str) -> dict:  # one foot lifted a hair off its pointe, the other stretched under her
        s_up, s_down = (-1 if up == "left" else 1), (-1 if down == "left" else 1)
        return merge({f"{up}_leg": [-6, TURN * s_up, -2 * s_up], f"{down}_leg": [1, TURN * s_down, -2 * s_down],
                      f"{up}_foot": [0, 0, 0], f"{down}_foot": [0, 0, 0]}, shin(up, 1.0, (12, 0, 0)), shin(down, 1.08))
    keys = [key(0.1 * i, "in_out", carry, step(*(("left", "right") if i % 2 else ("right", "left"))))
            for i in range(17)]
    return {"length": 1.6, "loop": True, "keys": keys, "tracks": gaze((0.0, None, [2, 0, 4]), (1.6, None, [2, 0, 4])),
            "waves": waves(flow("left", 1.6, 0.6))}


def shade_loop() -> dict:
    """Ambient, on its own controller: wisps peel off the shadow, swell and fade; the ruff breathes."""
    drift = {"wisp_1": [2, 3, 0], "wisp_2": [-2, 2.5, 1], "wisp_3": [0, 3.5, 0.5], "wisp_4": [-1, 3, -1],
             "wisp_5": [1.5, -2, 1]}
    tracks = {}
    for i, (w, d) in enumerate(drift.items()):
        tracks[w] = {"period": 4.0, "offset": 0.8 * i, "keys": [
            {"t": 0.0, "ease": "linear", "pose": {"position": [0, 0, 0], "scale": [0.2, 0.2, 0.2]}},
            {"t": 0.6, "ease": "out", "pose": {"position": [d[0] * 0.3, d[1] * 0.3, d[2] * 0.3], "scale": [1, 1, 1]}},
            {"t": 3.2, "ease": "in_out", "pose": {"position": d, "scale": [1.3, 1.3, 1.3]}},
            {"t": 3.9, "ease": "in", "pose": {"position": [d[0] * 1.2, d[1] * 1.2, d[2] * 1.2], "scale": [0, 0, 0]}},
            {"t": 3.99, "ease": "step", "pose": {"position": [0, 0, 0], "scale": [0, 0, 0]}}]}
    tracks["ruff"] = {"period": 4.0, "keys": [
        {"t": 0.0, "pose": {"scale": [1, 1, 1]}}, {"t": 2.0, "ease": "in_out", "pose": {"scale": [1.04, 1.06, 1.04]}},
        {"t": 4.0, "ease": "in_out", "pose": {"scale": [1, 1, 1]}}]}
    return {"length": 4.0, "loop": True, "tracks": tracks}


def shadow_reap() -> dict:
    """She rises out of herself, slowly, into a fifth overhead with the scythe straight up, still growing while the
    mask bows to look down her shadow from seven blocks up; the line set, the head ticks; the whole height folds down
    in a tenth of a second onto the cut; she holds the fold dead still; then unfolds in the wrong order, head first."""
    tall = stance(torso(1.28, [-10, 0, 0]), neck(1.75), rise(4), shin("left", 1.06), shin("right", 1.06),
                  legs(0, 0), right_foot=[0, 0, 0], right_arm=[-176, 0, -12], right_forearm=[-8, 0, 0], scythe=UP,
                  left_arm=[-160, 0, 16], left_forearm=[-34, 0, 0], left_hand=[0, 0, -20], left_claws=[-25, 0, 0])
    top = merge(tall, torso(1.34, [-14, 0, 0]), neck(1.85), rise(5), right_arm=[-188, 0, -12], left_arm=[-166, 0, 18])
    chop = stance(torso(0.86, [50, 0, 0]), neck(1.5), rise(-5), legs(-14, 16, 4), tails(16), right_foot=[0, 0, 0],
                  right_arm=[-100, 0, 6], right_forearm=[-6, 0, 0], scythe=UP, left_arm=[-40, 0, -50],
                  left_forearm=[-10, 0, 0], left_hand=[0, 0, 30], left_claws=[0, 0, 0], **shin("right", 1.0))
    held = merge(chop, torso(0.84, [54, 0, 0]))
    return {"length": 2.4, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.15, "linear", stance()), key(0.85, "in_out_quint", tall),
        key(1.3, "linear", top), key(1.5, "in_expo", chop), key(1.62, "out", held), key(2.0, "linear", held),
        key(2.25, "in_out_quint", stance(torso(1.0, [8, 0, 0]), neck(1.15), left_arm=[-30, 0, -30])),
        key(2.4, "in_out", stance())],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.4, None, [0, 0, 0]), (0.85, "in_out_cubic", [38, 0, 0]),
                       (0.98, None, [39, 0, 2]), (1.0, "step", [44, 0, 14]), (1.3, None, [45, 0, 15]),
                       (1.5, "in_expo", [60, 0, 6]), (1.98, None, [60, 0, 6]), (2.0, "step", [10, 0, -10]),
                       (2.4, "in_out", [0, 0, 0])),
        "marks": [{"t": 1.5, "label": "The scythe comes down: everyone standing in her shadow is reaped (REAP_TELL 30)"},
                  {"t": 1.0, "label": "Its line is set (REAP_LOCK 10 before it lands)"}]}


LEG = {"passe": ([-48, 0, -18], (70, 0, 0), 1.0, [18, 0, 0]), "seconde": ([-12, 0, -70], (0, 0, 0), 1.12, [-10, 0, 0]),
       "falling": ([-10, 0, -52], (10, 0, 0), 1.08, [-6, 0, 0])}


def swing(turn: float, leg: str = "passe", arm: float = -70) -> dict:
    """A sweep's pose on her right toe: the torso wound ``turn`` degrees (+ to her right) over hips that hardly follow,
    the scythe out at full reach, the left arm open in second, the left leg drawn up in passé, flung out to the side
    (à la seconde) or falling from it: the fouetté every sweep is."""
    thigh, knee, f, foot = LEG[leg]
    return stance(torso(1.06, [0, turn, 0]), reach("right", 1.3, (-10, 0, 0)), shin("left", f, knee), shin("right", 1.05),
                  waist=[0, turn * 0.25, 0], hips=[0, turn * 0.1, 0], right_arm=[-15, 0, 60], scythe=[180, 90, 0],
                  left_arm=[-20, 0, arm], left_forearm=[-30, 0, 18], left_hand=[0, 0, -18], left_claws=[-8, 0, 0],
                  left_leg=thigh, left_foot=foot, right_leg=[2, 0, 0], right_foot=[0, 0, 0])


def sweep() -> dict:
    """She winds round past where a body turns, the mask staring on ahead while the torso unscrews under it, creeps a
    little further, and whips through as the left leg is flung out; spins on past and unwinds slowly."""
    return {"length": 1.8, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.55, "in_out_cubic", swing(120)), key(0.75, "linear", swing(140, arm=-74)),
        key(0.9, "in_cubic", swing(-95, "seconde", -82)), key(1.1, "out", swing(-150, "falling", -60)),
        key(1.8, "in_out_quint", stance())],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.05, "step", [2, 0, 9]), (0.75, None, [3, 0, 10]),
                       (0.9, "in_cubic", [10, 0, 0]), (1.1, "out", [8, 0, -4]), (1.8, "in_out_quint", [0, 0, 0])),
        "marks": [{"t": 0.9, "label": "The blade passes: a 200 degree arc 2 to 5.5 blocks ahead (SWEEP_TELL 18)"}]}


def sweep2() -> dict:
    return {"length": 2.4, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.5, "in_out_cubic", swing(120)), key(0.8, "in_cubic", swing(-95, "seconde", -82)),
        key(0.95, "out", swing(-140, "seconde", -70)), key(1.2, "in_out", swing(-100, "seconde", -76)),
        key(1.4, "in_cubic", swing(100, "seconde", -70)), key(1.6, "out", swing(150, "falling", -60)),
        key(2.4, "in_out_quint", stance())],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.05, "step", [2, 0, 9]), (0.8, "in_cubic", [10, 0, 0]),
                       (1.2, None, [6, 0, -6]), (1.4, "in_cubic", [10, 0, 4]), (2.4, "in_out_quint", [0, 0, 0])),
        "marks": [{"t": 0.8, "label": "The first pass (SWEEP2_TELL 16)"},
                  {"t": 1.4, "label": "The return pass (SWEEP2_RETURN 28)"}]}


def sweep_back() -> dict:
    """The backhand, cut in from a sweep's follow-through: she coils a little further left, the head glancing back
    after the body, and whips back round to her right through the same arc, the leg drawn in; spins on and unwinds."""
    return {"length": 1.3, "loop": False, "keys": [
        key(0.0, None, swing(-150, "falling", -60)), key(0.35, "out_cubic", swing(-175, "falling", -56)),
        key(0.6, "in_cubic", swing(100, "passe", -80)), key(0.8, "out", swing(150, "passe", -64)),
        key(1.3, "in_out_quint", stance())],
        "tracks": gaze((0.0, None, [8, 0, -4]), (0.35, "in_out", [4, -24, -8]), (0.6, "in_cubic", [10, 0, 2]),
                       (0.8, "out", [8, 0, 4]), (1.3, "in_out_quint", [0, 0, 0])),
        "marks": [{"t": 0.6, "label": "The backhand passes: the same 200 degree arc, the other way"}]}


def sweep_held() -> dict:
    """The sweep held back as an arabesque: by 0.5 s she has risen on the right pointe and turned away into it, the
    left leg lifted behind higher than her hips and the scythe laid out along it, the left arm reaching ahead, while
    her mask stays on you over her shoulder; then nothing moves at all, only a creak and one finger's twitch at 0.9 s;
    at 1.3 s the leg whips round into second and the blade with it, in a frame."""
    arab = stance(torso(1.08, [26, 0, 0]), rise(1), shin("right", 1.12), shin("left", 1.1), tails(84),
                  reach("right", 1.25), root=[0, 100, 0], left_leg=[84, 0, -4], left_foot=[0, 0, 0],
                  right_leg=[0, TURN, 0], right_foot=[0, 0, 0], right_arm=[60, 0, 16], right_forearm=[-4, 0, 0],
                  scythe=UP, left_arm=[-150, 0, 10], left_forearm=[-10, 0, 0], left_hand=[0, 0, 10],
                  left_claws=[-12, 0, 0])
    still = merge(arab, root=[0, 102, 0])
    twitch = merge(still, left_claws=[-55, 0, 0], left_hand=[0, 0, 40])
    return {"length": 2.2, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.5, "in_out_quint", arab), key(0.88, "linear", still),
        key(0.9, "step", twitch), key(1.0, "linear", twitch), key(1.02, "step", still),
        key(1.25, "linear", arab, torso(1.1, [28, 0, 0]), root=[0, 104, 0], left_leg=[88, 0, -4]),
        key(1.3, "in_expo", swing(-95, "seconde", -82)), key(1.5, "out", swing(-150, "falling", -60)),
        key(2.2, "in_out_quint", stance())],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.5, "in_out", [2, 0, 6]), (0.88, None, [2, 0, 7]),
                       (0.9, "step", [4, 0, 20]), (1.25, None, [4, 0, 21]), (1.3, "in_expo", [10, 0, 0]),
                       (1.5, "out", [8, 0, -4]), (2.2, "in_out_quint", [0, 0, 0])),
        "marks": [{"t": 1.3, "label": "The held sweep passes (26 ticks)"}]}


def feint() -> dict:
    """A port de bras that promises the cut: the arms rise through first into fifth overhead, the scythe lifted high
    as if to bring it down, and hold there, creeping; at 0.7 s they are open wide in second in a frame and the head
    is cocked hard: the blow that never comes."""
    first = stance(torso(1.04, [-4, 0, 0]), rise(1), left_arm=[-55, 0, 6], right_arm=[-55, 0, -6], scythe=UP,
                   left_forearm=[-30, 0, 24], right_forearm=[-30, 0, -24], left_hand=[0, 0, 10], right_hand=[0, 0, -10])
    fifth = stance(torso(1.1, [-8, 16, 0]), rise(2), shin("right", 1.06), left_arm=[-172, 0, 18],
                   right_arm=[-170, 0, -12], left_forearm=[-24, 0, 0], right_forearm=[-10, 0, 0], left_hand=[0, 0, 16],
                   scythe=UP)
    second = stance(torso(1.04, [-6, 0, 0]), rise(1), arms(-20, 80), left_forearm=[-10, 0, 16],
                    right_forearm=[-10, 0, -16], left_hand=[0, 0, -12], right_hand=[0, 0, 12], left_claws=[12, 0, 0],
                    scythe=[0, 0, -78])
    return {"length": 1.0, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.22, "in_out_cubic", first), key(0.45, "in_out_cubic", fifth),
        key(0.68, "linear", fifth, torso(1.12, [-10, 20, 0])), key(0.78, "out_expo", second),
        key(1.0, "linear", second, chest=[-8, 0, 0])],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.45, "in_out", [-6, 0, 4]), (0.68, None, [-6, 0, 5]),
                       (0.7, "step", [8, 0, 34]), (1.0, None, [8, 0, 36])),  # cocked short of the pauldron's spike
        "marks": [{"t": 0.7, "label": "Open: the feint is read (14 ticks)"}]}


def whirl() -> dict:
    """On her right pointe, the shin stretched, the left leg in passé, the scythe out at full reach and the coat
    flaring: a turn's pose (pirouette, fouetté)."""
    return stance(torso(1.08, [-4, 0, 0]), rise(1), shin("right", 1.12), shin("left", 1.0, (72, 0, 0)),
                  reach("right", 1.5, (-6, 0, 0)), left_leg=[-50, 0, -20], right_leg=[0, TURN, 0], left_foot=[16, 0, 0],
                  right_foot=[0, 0, 0], right_arm=[-15, 0, 80], scythe=[180, 90, 0], left_arm=[-60, 0, -20],
                  left_forearm=[-50, 0, 0], left_hand=[0, 0, 20], coat_right=[0, 0, 20], coat_back=[25, 0, 0])


def pirouette() -> dict:
    """A clean pirouette en dehors, turning away from the standing leg toward the raised one: one turn, the blade
    level all round, the head spotting (held on you, then whipped round ahead of the body); a half turn more, slowing;
    then her body turns back the other way under her still head."""
    up = whirl()
    spin = merge(up, coat_right=[0, 0, 38], coat_back=[45, 0, 0])
    return {"length": 1.6, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.3, "in_out_cubic", up), key(0.75, "in", spin, root=[0, -360, 0]),
        key(1.15, "out_cubic", up, root=[0, -540, 0]), key(1.55, "in_out_cubic", stance(), root=[0, -360, 0]),
        key(1.6, "linear", stance(), root=[0, -360, 0])],  # a whole turn round is rest: a step back to 0 spins
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.45, None, [0, 0, 0]), (0.62, "in_out", [0, -360, 0]),
                       (1.55, None, [0, -360, 0]), (1.6, None, [0, -360, 0])),
        "marks": [{"t": 0.75, "label": "The blade has passed all round: a ring 2 to 5 blocks (15 ticks)"}]}


FOUETTE_PASSES = (0.75, 1.4, 2.05)  # 15, 28 and 41 ticks: each a ring 2 to 5 blocks


def fouette() -> dict:
    """Fouetté turns: three whipping turns en dehors on the right pointe. Between them the standing knee sinks and the
    left leg unfolds in front and whips out to second; it snaps into passé as she rises and goes round, the scythe at
    full reach, so the blade passes all round at 0.75, 1.4 and 2.05 s. Her mask holds on you through the first half
    of each turn and whips round ahead of her body. Out of the third she closes into fifth, arms high, scythe up."""
    plie = stance(torso(1.04, [-2, 0, 0]), drop(-3), shin("right", 1.02, (16, 0, 0)), reach("right", 1.45, (-6, 0, 0)),
                  right_leg=[-6, TURN, 0], right_foot=[0, 0, 0], right_arm=[-15, 0, 80], scythe=[180, 90, 0],
                  left_arm=[-20, 0, -70], left_forearm=[-24, 0, 14], left_hand=[0, 0, 20], coat_right=[0, 0, 20],
                  coat_back=[20, 0, 0])
    front = merge(plie, shin("left", 1.08), left_leg=[-70, 0, -8], left_foot=[0, 0, 0])
    second = merge(plie, shin("left", 1.12), left_leg=[-12, 0, -70], left_foot=[0, 0, 0])
    spin = merge(whirl(), coat_right=[0, 0, 38], coat_back=[45, 0, 0])
    fifth = stance(torso(1.08, [-6, 0, 0]), rise(1), shin("left", 1.08), shin("right", 1.08), left_leg=[0, -TURN, 2],
                   right_leg=[0, TURN, -2], left_foot=[0, 0, 0], right_foot=[0, 0, 0], left_arm=[-172, 0, 18],
                   right_arm=[-170, 0, -12], left_forearm=[-24, 0, 0], left_hand=[0, 0, 16], right_forearm=[-10, 0, 0],
                   scythe=UP)
    keys = [key(0.0, None, stance()), key(0.3, "in_out_cubic", front)]
    looks = [(0.0, None, [0, 0, 0])]
    for k, c in enumerate(FOUETTE_PASSES):
        r = -360.0 * k
        keys += [key(c - 0.3, "in_out", second, root=[0, r, 0]), key(c - 0.15, "in_cubic", spin, root=[0, r - 180, 0]),
                 key(c, "out_cubic", spin, root=[0, r - 360, 0])]
        if k < len(FOUETTE_PASSES) - 1:
            keys.append(key(c + 0.17, "in_out", front, root=[0, r - 360, 0]))
        looks += [(c - 0.2, None, [0, r, 0]), (c - 0.08, "in_out", [0, r - 360, 0])]
    end = -360.0 * len(FOUETTE_PASSES)
    keys += [key(2.4, "in_out_cubic", fifth, root=[0, end, 0]), key(2.55, "linear", fifth, root=[0, end, 0]),
             key(2.6, "linear", fifth, root=[0, end, 0])]  # held whole turns round: a step back to 0 spins
    looks += [(2.55, None, [0, end, 0]), (2.6, None, [0, end, 0])]
    return {"length": 2.6, "loop": False, "keys": keys, "tracks": gaze(*looks),
            "marks": [{"t": t, "label": f"Pass {i + 1}: a ring 2 to 5 blocks ({round(t * 20)} ticks)"}
                      for i, t in enumerate(FOUETTE_PASSES)]}


def turning() -> dict:
    """Her body dead still, her head goes round to face behind her in dropped frames, creeping between them; the
    right elbow bends the wrong way and the scythe hooks behind her at 1.0 s while the left arm and leg stretch out the
    other way in a long held line; the head is back in a frame."""
    prep = stance(right_arm=[30, 0, 25], right_forearm=[40, 0, 0], scythe=[-60, 0, 0], chest=[-6, 20, 0],
                  left_arm=[-50, 0, -26], left_forearm=[-20, 0, 0])
    hook = stance(shin("left", 1.1), reach("left", 1.2, (-8, 0, 0)), tails(32), right_arm=[72, 0, 10],
                  right_forearm=[100, 0, 0], scythe=[-60, 0, -24], chest=[-12, -15, 0], left_arm=[-95, 0, -20],
                  left_hand=[0, 0, -12], left_claws=[-4, 0, 0], left_leg=[32, 0, 0], left_foot=[20, 0, 0])
    return {"length": 1.6, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.72, "linear", stance()), key(0.8, "in_out", prep), key(1.0, "in_cubic", hook),
        key(1.3, "out", hook, right_arm=[64, 0, 10]), key(1.6, "in_out_cubic", stance())],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.1, "step", [0, 48, 6]), (0.3, None, [0, 52, 7]),
                       (0.33, "step", [-4, 104, 12]), (0.52, None, [-4, 108, 13]), (0.56, "step", [-6, 152, 16]),
                       (0.68, None, [-6, 156, 17]), (0.72, "step", [-8, 180, 18]), (1.38, None, [-8, 183, 20]),
                       (1.42, "step", [0, -6, -4]), (1.6, "out_quint", [0, 0, 0])),
        "marks": [{"t": 1.0, "label": "The hook behind her: a 140 degree arc, 1.5 to 5 blocks (TURN_TELL 20)"}]}


def long_step() -> dict:
    """A grand jeté with no run and no plié: she simply rises, the right leg unfolding forward and the left reaching
    back until they pass a split, the scythe held out along the front leg and the left arm high, and floats the
    distance with her head level and staring; coming down she lifts the blade and lands on the right toe sinking into
    a deep plié as it comes down with her, the left leg stretched behind; the long shins reel back in with a snap."""
    unfold = stance(torso(1.06, [14, 0, 0]), rise(3), shin("right", 1.2, (10, 0, 0)), shin("left", 1.1), tails(18),
                    reach("right", 1.2), right_leg=[-70, 0, 4], left_leg=[16, 0, -2], right_foot=[0, 0, 0],
                    left_foot=[0, 0, 0], left_arm=[-160, 0, 16], left_forearm=[-12, 0, 0], left_hand=[0, 0, 10],
                    right_arm=[-80, 0, 8], right_forearm=[-6, 0, 0], scythe=UP)
    split = merge(unfold, torso(1.04, [6, 0, 0]), drop(16), shin("right", 1.3), shin("left", 1.25), tails(88),
                  right_leg=[-100, 0, 4], left_leg=[86, 0, -4], left_arm=[-165, 0, 18], right_arm=[-95, 0, 6])
    lifted = merge(split, drop(8), tails(72), right_leg=[-80, 0, 4], left_leg=[70, 0, -4], right_arm=[-140, 0, -6])
    land = stance(torso(1.0, [34, 0, 0]), drop(-14), shin("right", 1.15, (92, 0, 0)), shin("left", 1.15), tails(64),
                  reach("right", 1.2), right_leg=[-58, 0, 4], left_leg=[62, 0, -4], right_foot=[0, 0, 0],
                  left_foot=[0, 0, 0], left_arm=[-120, 0, 10], left_forearm=[-10, 0, 0], right_arm=[-108, 0, 8],
                  right_forearm=[-4, 0, 0], scythe=UP)
    reel = stance(torso(1.0, [14, 0, 0]), legs(10, -10), shin("right", 1.0), left_arm=[-40, 0, -14])
    return {"length": 1.8, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.25, "linear", stance()), key(0.8, "in_out_cubic", unfold),
        key(0.9, "linear", unfold, drop(4), right_leg=[-86, 0, 4], left_leg=[36, 0, -2]),
        key(1.02, "out_cubic", split), key(1.12, "in_out", lifted), key(1.2, "in_cubic", land),
        key(1.4, "out_expo", reel), key(1.8, "in_out_quint", stance())],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.25, None, [0, 0, 0]), (0.8, "in_out_cubic", [-6, 0, 6]),
                       (1.2, None, [-6, 0, 6]), (1.22, "step", [4, 0, -10]), (1.8, "in_out_quint", [0, 0, 0])),
        "marks": [{"t": 0.9, "label": "She leaps (STEP_MOVE starts)"},
                  {"t": 1.2, "label": "She lands on the ring (STEP_TELL 24)"}]}


def pierce() -> dict:
    """She rises with her left hand up to the spire and draws the spike up out of her shadow like a sword from its
    scabbard (0.6 s), and the mask, its clasp holding nothing, sags; she winds away from the lane while the mask stares
    down it, throws at 1.3 s and holds the long line; waiting, head tilted, her fingers beckon it back one by one; the
    hand snaps shut on it at 2.6 s and drives it down home through the shadow at 3.0 s."""
    def mask(x: float, z: float, y: float = -1.5) -> dict:
        return {"mask": {"rotation": [x, 0, z], "position": [0, y, -0.5]}}
    draw = stance(torso(1.1, [-6, 0, 0]), rise(2), left_arm=[-178, 0, 18], left_forearm=[-6, 0, 0], left_hand=[0, 0, 10],
                  left_claws=[-30, 0, 0])
    pulled = stance(torso(1.14, [-8, 0, 0]), rise(3), mask(8, -22), left_arm=[-150, 0, 30], left_forearm=[-4, 0, 0],
                    left_hand=[0, 0, 0], left_claws=[-40, 0, 0])
    wound = stance(torso(1.04, [-8, -40, 0]), mask(10, -26), legs(10, -12, 3), left_arm=[-170, 0, 20],
                   left_forearm=[-40, 0, 0], left_claws=[-40, 0, 0], waist=[0, -10, 0])
    thrown = stance(torso(1.06, [14, 30, 0]), reach("left", 1.35, (-4, 0, 0)), shin("left", 1.1), tails(30),
                    mask(12, -28, -2), legs(30, -6), left_arm=[-62, 0, -6], left_hand=[0, 0, -8], left_claws=[10, 0, 0],
                    left_foot=[20, 0, 0], waist=[0, 8, 0])
    waiting = stance(left_arm=[-100, 0, -14], left_forearm=[-26, 0, 0], left_hand=[0, 0, -30], left_claws=[-10, 0, 0],
                     chest=[2, 10, 0])
    catch = stance(mask(10, -24, -2), left_arm=[-120, 0, 12], left_forearm=[-10, 0, 0], left_hand=[0, 0, 10],
                   left_claws=[-60, 0, 0])
    keys = [key(0.0, None, stance()), key(0.45, "in_out_cubic", draw), key(0.6, "out_expo", pulled),
            key(1.05, "in_out_cubic", wound), key(1.3, "in_expo", thrown),
            key(1.75, "linear", thrown, left_arm=[-64, 0, -6]), key(1.95, "in_out_cubic", waiting, mask(10, -32, -2))]
    for i, t in enumerate((2.15, 2.35)):
        keys.append(key(t, "in_out", waiting, mask(10, -26 + (8 if i % 2 else -6), -2)))
    keys += [key(2.6, "out_expo", catch), key(2.85, "in_out", draw, mask(8, -20)),
             key(3.0, "in_expo", stance(torso(0.96, [6, 0, 0]), left_arm=[-176, 0, 18], left_forearm=[-30, 0, 0],
                                        left_claws=[-60, 0, 0])),
             key(3.1, "out", stance(left_arm=[-168, 0, 18], left_forearm=[-40, 0, 0], left_claws=[-60, 0, 0])),
             key(3.4, "in_out_cubic", stance())]
    return {"length": 3.4, "loop": False, "keys": keys,
            "tracks": gaze((0.0, None, [0, 0, 0]), (0.45, "in_out", [-14, 0, 0]), (0.6, None, [-14, 0, 0]),
                           (1.05, "in_out_cubic", [0, 0, 6]), (1.3, None, [2, 0, 0]), (1.8, None, [2, 0, 0]),
                           (2.2, "in_out_quint", [4, 0, -22]), (2.55, None, [4, 0, -24]), (2.6, "step", [2, 0, 0]),
                           (2.85, "in_out", [-14, 0, 0]), (3.0, None, [-10, 0, 0]), (3.4, "in_out_cubic", [0, 0, 0])),
            "waves": {"left_claws": {"rotation": [30, 0, 0], "period": 0.32, "from": 1.9, "to": 2.55, "fade": 0.1},
                      "left_hand": {"rotation": [0, 0, 12], "period": 0.32, "phase": -0.08, "from": 1.9, "to": 2.55,
                                    "fade": 0.1}},
            "marks": [{"t": 1.3, "label": "The spike leaves her hand down the marked lane (PIERCE_TELL 26)"},
                      {"t": 2.6, "label": "It is back in her hand (PIERCE_BACK 52)"},
                      {"t": 3.0, "label": "Driven home through the mask"}]}


def lights_out() -> dict:
    """Her arms rise through a slow port de bras, wrists first, to a wide second, the coat lifting and the head tipping
    back; the left sweeps up and closes overhead (the lights die); she freezes. Then she turns like a figure on a music
    box, smooth and constant, the scythe level overhead, while her head stays where it looked and snaps on ahead of
    her body each quarter, an owl's; she winds against the turn and the Great Reap goes round."""
    lift = merge(arms(-28, 40), torso(1.08, [-8, 0, 0]), neck(1.15), rise(1), left_forearm=[-34, 0, 0],
                 right_forearm=[-34, 0, 0], left_hand=[0, 0, 26], right_hand=[0, 0, -26], left_claws=[-24, 0, 0],
                 right_claws=[-24, 0, 0], scythe=[0, 0, -34], coat_left=[0, 0, -14], coat_right=[0, 0, 14],
                 coat_back=[16, 0, 0])
    spread = merge(arms(-25, 82), torso(1.15, [-12, 0, 0]), neck(1.35), rise(3), left_forearm=[-10, 0, 16],
                   right_forearm=[-10, 0, -16], left_hand=[0, 0, -12], right_hand=[0, 0, 12], left_claws=[12, 0, 0],
                   right_claws=[8, 0, 0], scythe=[0, 0, -78], coat_left=[0, 0, -30], coat_right=[0, 0, 30],
                   coat_back=[35, 0, 0])
    fist = merge(spread, left_arm=[-178, 0, 24], left_forearm=[-10, 0, 0], left_hand=[0, 0, 40], left_claws=[-70, 0, 0])
    level = merge(torso(1.1, [-4, 0, 0]), neck(1.25), rise(2), right_arm=[-170, 0, -26], right_forearm=[0, 0, 0],
                  scythe=[90, 0, 90], left_arm=[-170, 0, 26], coat_left=[0, 0, -8], coat_right=[0, 0, 8])

    def turned(t: float) -> float:  # constant speed from 40 at 2.95 s to 300 at 4.75 s
        return 40.0 + (t - 2.95) * 260.0 / 1.8
    keys = [key(0.0, None, stance()), key(0.8, "in_out_cubic", lift), key(1.5, "in_out_quint", spread),
            key(1.85, "in_out", spread, left_arm=[-165, 0, 10], left_forearm=[-20, 0, 0]), key(2.0, "in_expo", fist),
            key(2.45, "linear", fist), key(2.95, "in", level, root=[0, 40, 0])]
    keys += [key(t, "linear", level, root=[0, turned(t), 0]) for t in (3.55, 4.15)]
    keys += [key(4.75, "linear", level, root=[0, 300, 0], chest={"rotation": [-4, 110, 0], "position": [0, 0.8, 0]}),
             key(5.0, "in_cubic", level, root=[0, 330, 0], chest={"rotation": [6, -250, 0], "position": [0, 0.8, 0]},
                 coat_left=[0, 0, -40], coat_right=[0, 0, 40], coat_back=[45, 0, 0]),
             key(5.3, "out", level, root=[0, 360, 0], chest={"rotation": [8, -300, 0], "position": [0, 0.8, 0]},
                 coat_left=[0, 0, -20], coat_right=[0, 0, 20]),
             key(5.95, "in_out_cubic", stance(), root=[0, 360, 0], chest=[-3, -360, 0]),
             key(6.0, "linear", stance(), root=[0, 360, 0], chest=[-3, -360, 0])]  # a whole turn: no snap back
    return {"length": 6.0, "loop": False, "keys": keys,
            "tracks": gaze((0.0, None, [0, 0, 0]), (1.5, "in_out_quint", [-34, 0, 0]), (2.45, None, [-30, 0, 0]),
                           (2.95, "in_out", [-10, 0, 0]), (3.2, None, [-10, 2, 0]), (3.25, "step", [-10, 120, 8]),
                           (3.8, None, [-10, 122, 8]), (3.85, "step", [-10, 210, -8]), (4.4, None, [-10, 212, -8]),
                           (4.45, "step", [-10, 300, 6]), (4.75, None, [-8, 300, 0]), (5.0, "in_cubic", [0, 330, 0]),
                           (5.3, "out", [0, 360, 0]), (5.95, None, [0, 360, 0]), (6.0, None, [0, 360, 0])),
            "waves": waves(flow("left", 1.5, 0.8, 0.0, to=1.5, fade=0.4), flow("right", 1.5, 0.5, 0.5, to=1.5, fade=0.4)),
            "marks": [{"t": 2.0, "label": "Her hand closes: every light within 14 blocks dies (LIGHTS_SNUFF 40)"},
                      {"t": 5.0, "label": "The Great Reap: anyone unlit within 12 blocks (GREAT_REAP 100)"}]}


def unpaid() -> dict:
    """A reap that took no one: her strings are cut one at a time (left arm, head, then body and knees), she drops,
    bobs on the slack and hangs swaying; then she is hauled up as a marionette is, in jerks and in the wrong order:
    the head on its string first, then the wrists with the hands dangling, the body hanging under them, and last the
    legs, snapped straight."""
    limp = stance(left_arm=[12, 0, 4], left_forearm=[0, 0, 0], left_hand=[24, 0, 0], left_claws=[20, 0, 0])
    lolled = merge(limp, shade=[30, 0, 64])
    slump = merge(lolled, torso(0.92, [46, 0, 8]), drop(-8), shin("left", 1.0, (64, 0, 0)), shin("right", 1.0, (58, 0, 0)),
                  waist=[16, 0, 0], right_arm=[12, 0, 6], right_forearm=[0, 0, 0], right_hand=[20, 0, 0], scythe=[0, 0, 0],
                  left_leg=[-36, 0, -4], right_leg=[-30, 0, 6])
    bounce = merge(slump, torso(0.92, [52, 0, 10]), drop(-10), shade=[34, 0, 70])
    hang = merge(slump, torso(0.92, [48, 0, 8]), drop(-9))
    head_up = merge(hang, neck(1.45, [-5, 0, 20]))
    wrists = merge(head_up, left_arm=[-30, 0, -70], left_forearm=[-20, 0, -30], left_hand=[0, 0, 95], left_claws=[30, 0, 0],
                   right_arm=[-24, 0, 50], right_forearm=[-10, 0, 0], right_hand=[30, 0, 0])
    hauled = merge(wrists, torso(1.12, [18, 0, 4]), drop(-1), shin("left", 1.0, (24, 0, 0)), shin("right", 1.0, (20, 0, 0)),
                   left_leg=[-14, 0, -2], right_leg=[-10, 0, 3])
    straight = merge(hauled, torso(1.04, [4, 0, 0]), drop(0), legs(0, 0), shin("left", 1.0), shin("right", 1.0))
    window = {"from": 0.45, "to": 1.9, "fade": 0.3, "period": 1.4}
    return {"length": 3.0, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.07, "in_quad", limp), key(0.13, "in_quad", lolled), key(0.2, "in_quad", slump),
        key(0.32, "out_back", bounce), key(0.5, "in_out", hang), key(1.88, "linear", hang),
        key(1.9, "step", head_up), key(2.08, "linear", head_up, neck(1.5, [-7, 0, 18])), key(2.1, "step", wrists),
        key(2.28, "linear", wrists), key(2.3, "step", hauled), key(2.43, "linear", hauled), key(2.45, "step", straight),
        key(2.65, "in_out_cubic", stance(neck(1.1, [0, 0, 6]))), key(3.0, "in_out", stance())],
        "waves": {"chest": {"rotation": [0, 0, 4], **window}, "shade": {"rotation": [6, 0, 0], "phase": 0.3, **window},
                  "left_arm": {"rotation": [6, 0, 0], "phase": 0.15, **window},
                  "right_arm": {"rotation": [5, 0, 0], "phase": 0.2, **window}},
        "marks": [{"t": 0.0, "label": "Unpaid: x1.5 damage taken for 3 s (UNPAID_TICKS 60)"}]}


def stamp() -> dict:
    """A phase starts: a grand battement, the right leg kicked straight up to over her waist and held a beat; it comes
    down like a dropped blade and the scythe's foot rings on the boards."""
    kick = stance(shin("right", 1.08), right_leg=[-105, 0, 4], right_foot=[-12, 0, 0], chest=[-10, 0, 0],
                  right_arm=[-30, 0, 6], scythe=[34, 0, 0], left_arm=[-15, 0, -70], left_forearm=[-20, 0, 0],
                  left_hand=[0, 0, 22])
    down = stance(torso(0.95, [12, 0, 0]), rise(-2), shin("right", 1.0), right_leg=[0, 0, 0], right_foot=[0, 0, 0],
                  right_arm=[8, 0, 4], right_forearm=[-4, 0, 0], scythe=[-6, 0, 0])
    return {"length": 1.2, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.42, "out_quint", kick), key(0.5, "linear", kick, right_leg=[-108, 0, 4]),
        key(0.6, "in_expo", down), key(0.72, "out", down, rise(-1)), key(1.2, "in_out_cubic", stance())],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.42, "in_out", [-6, 0, 0]), (0.6, "step", [10, 0, 0]),
                       (1.2, "in_out_cubic", [0, 0, 0])),
        "marks": [{"t": 0.6, "label": "Her foot comes down: the next act starts"}]}


def bow() -> dict:
    """A révérence, the ballerina's curtsey at the curtain, after a string the players dodged clean: the right leg
    drawn back and crossed behind on its toe, the left knee deep, the whole torso folded down over it until the mask
    hangs at sword height (its hitbox follows), the left arm swept out wide and the scythe laid back along the right;
    held, creeping lower; then upright in a frame."""
    bowed = stance(drop(-20), shin("left", 1.0, (95, 0, 0)), shin("right", 1.1), tails(58), chest=[120, 0, 0],
                   left_leg=[-75, -TURN, 0], left_foot=[-10, 0, 0], right_leg=[58, 0, -10], right_foot=[30, 0, 0],
                   left_arm=[-10, 0, -85], left_forearm=[-20, 0, 0], left_hand=[0, 0, 25], left_claws=[-10, 0, 0],
                   right_arm=[-60, 0, 20], right_forearm=[-4, 0, 0], scythe=[-30, 0, 0])
    return {"length": 1.8, "loop": False, "keys": [
        key(0.0, None, stance()), key(0.4, "in_out_cubic", bowed), key(1.3, "linear", bowed, chest=[122, 0, 0]),
        key(1.4, "out_expo", stance(chest=[-6, 0, 0])), key(1.8, "in_out", stance())],
        "tracks": gaze((0.0, None, [0, 0, 0]), (0.4, "in_out_cubic", [70, 0, 8]), (1.3, None, [72, 0, 10]),
                       (1.4, "out_expo", [-4, 0, -6]), (1.8, "in_out", [0, 0, 0])),
        "marks": [{"t": 0.4, "label": "Bowed: the mask at sword height until 1.3 s"},
                  {"t": 1.4, "label": "Upright"}]}


def summon() -> dict:
    """Her back to you, bowed and still. Her head turns round to you in dropped frames before her body does; then her
    body turns under the head, which never moves, while her arms unfold to their full length, wrists leading; she
    draws the scythe up. Twelve beats at 90 bpm."""
    back = stance(torso(0.97, [12, 0, 0]), root=[0, 180, 0], left_arm=[4, 0, -2], right_arm=[4, 0, 2],
                  left_forearm=[-6, 0, 0], right_forearm=[-6, 0, 0], scythe=[6, 0, -8])
    unfurl = stance(torso(1.06, [-2, 0, 0]), arms(-20, 30), reach("left", 1.15, (-30, 0, 0)),
                    reach("right", 1.15, (-30, 0, 0)), root=[0, 270, 0], left_hand=[0, 0, 30], right_hand=[0, 0, -30],
                    scythe=[30, 0, -20])
    turned = stance(arms(-30, 62), reach("left", 1.35), reach("right", 1.35), torso(1.15, [-8, 0, 0]), rise(3),
                    root=[0, 360, 0], left_hand=[0, 0, 10], right_hand=[0, 0, -10], scythe=[0, 0, -20])
    return {"bpm": SUMMON_BPM, "beats": 12, "loop": False, "keys": [
        key(0, None, back), key(6.0, "linear", back), key(7.0, "in_out_cubic", unfurl), key(8.0, "in_out_quint", turned),
        key(9.0, "in_out", turned, left_hand=[0, 0, -30], right_hand=[0, 0, 30], scythe=[0, 0, -50]),
        # The scythe comes up outside her right arm, the haft swung out and over, never across the ruff or the mask.
        key(9.5, "in_out", turned, torso(1.18, [-9, 0, 0]), rise(3), root=[0, 360, 0], right_arm=[-60, 0, 100],
            right_forearm=[0, 0, 0], right_hand=[0, 0, 0], scythe=[90, 0, -60], left_hand=[0, 0, -10]),
        key(10.0, "in_out", stance(torso(1.2, [-10, 0, 0]), rise(3)), root=[0, 360, 0], right_arm=[-165, 0, -12],
            right_forearm=[0, 0, 0], scythe=UP, left_arm=[-40, 0, -50], left_forearm=[-20, 0, 0], left_hand=[0, 0, 24]),
        key(11.0, "out", stance(torso(1.1, [-4, 0, 0]), rise(1)), root=[0, 360, 0], right_arm=[-60, 0, 8],
            right_forearm=[0, 0, 0], scythe=[60, 0, 0], left_arm=[-10, 0, -15]),
        key(11.9, "in_out", stance(), root=[0, 360, 0]),
        key(12, "linear", stance(), root=[0, 360, 0])],  # 360 is rest, but a step back to 0 spins in the last frame
        "tracks": gaze((0, None, [20, 180, 0]), (3.75, None, [20, 180, 0]), (3.8, "step", [16, 228, 10]),
                       (4.75, None, [15, 232, 11]), (4.8, "step", [8, 292, 16]), (5.65, None, [7, 296, 17]),
                       (5.7, "step", [0, 360, 12]), (8.0, None, [0, 360, 10]), (10.0, "in_out", [-12, 360, 0]),
                       (11.0, "out", [-4, 360, 0]), (11.9, "in_out", [0, 360, 0]), (12, None, [0, 360, 0])),
        "waves": waves(flow("left", 2.0, 0.9, 0.0, **{"from": 7.5, "to": 10.0, "fade": 0.6}),
                       flow("right", 2.0, 0.5, 0.5, **{"from": 7.5, "to": 10.0, "fade": 0.6})),
        "marks": [{"t": 3.8, "label": "Her head starts to turn (beat 4)"},
                  {"t": 6.0, "label": "Her body turns under it (beat 6)"},
                  {"t": 10.0, "label": "The scythe is up for her name card (beat 10)"}]}


def death() -> dict:
    """A révérence: the right foot drawn back on its toe, a deep bend of the front knee, the left arm swept out and
    down, the head bowed; the spike slides up out of her and the mask falls and rings on the floor; the shadow thins
    away; the empty costume sinks onto its knees and folds down over them.

    All of her comes down (``drop``), the legs with the hips, the knees taking it up over feet that stay on the
    boards: lowering the body alone (``rise``) drove the waist and belt down into thighs that stayed where they
    stood, which no turn of a joint could clear (#2962, #2161)."""
    bow_ = stance(torso(1.0, [55, 0, 0]), drop(-BOW), arms(-30, 40), legs(-30, 12), shin("left", 1.0, (50, 0, 0)),
                  shin("right", 1.0, (25, 0, 0)), tails(40), right_arm=[-15, 0, 10], shade=[BOWED, 0, 0],
                  left_arm=[-20, 0, -70], left_forearm=[-20, 0, 0], left_hand=[0, 0, 20], left_foot=[-20, 0, 0],
                  right_foot=[20, 0, 0])
    # The mask and the spike fall clear of her, forward and down from the bowed head, and lie flat on the boards before
    # her (their moves are read in the bowed head's frame, where forward is +y and down is -z; found with the model
    # posed, #2962). Once drawn they fell back along her body, through her bodice, and hung at her waist.
    loose = merge(bow_, spike={"position": [0, 7, 0]}, mask={"rotation": [8, 0, -30], "position": [0, 3, -4]})
    fallen = merge(bow_, spike={"rotation": [-6, 0, 30], "position": [-29.7, 17.7, -107.3]},
                   mask={"rotation": [-6, 0, -20], "position": [11.1, 42.8, -97.0]},
                   shade={"rotation": [BOWED, 0, 0], "scale": [0.6, 0.6, 0.6]}, neck={"scale": [1, 0.5, 1]})
    settled = merge(fallen, mask={"rotation": [-6, 0, -26]})
    # They thin away where they lie, before the costume comes down: the shadow's own shrinking would drag them back in.
    # Her coat's panels spread as they go, so the hems are clear of the boards before the hips come down on them.
    gone = merge(settled, mask={"scale": [0, 0, 0]}, spike={"scale": [0, 0, 0]}, coat_back=[60, 0, 0],
                 coat_left=[0, 0, -55], coat_right=[0, 0, 55])
    # Down onto her knees first (the feet stay on the boards as the knees come forward), then the fold over them.
    knelt = merge(gone, drop(-KNELT), legs(-45, -45, 14), shin("left", 1.0, (110, 0, 0)), shin("right", 1.0, (110, 0, 0)),
                  left_foot=[20, 0, 0], right_foot=[20, 0, 0], coat_back=[75, 0, 0], coat_left=[0, 0, -60],
                  coat_right=[0, 0, 70])
    heap = merge(gone, drop(-HEAP), torso(0.3, [85, 0, 0]), arms(10, 70), coat_back=[85, 0, 0], peplum=[-44, 0, 0],
                 right_arm=[10, 0, 80],
                 coat_left=[0, 0, -80], coat_right=[0, 0, 80], shade={"rotation": [BOWED, 0, 0], "scale": [0, 0, 0]},
                 neck={"scale": [1, 0, 1]}, left_leg=[-80, -TURN, -30], right_leg=[-80, TURN, 30],
                 left_shin=[165, 0, 0], right_shin=[165, 0, 0], left_foot=[15, 0, 0], right_foot=[15, 0, 0], scythe=[15, 0, 0])  # the scythe laid level on the boards
    return {"length": 3.0, "loop": "hold", "keys": [
        key(0.0, None, stance()), key(1.0, "in_out_quint", bow_), key(1.35, "in_out", loose), key(1.6, "in_quad", fallen),
        key(1.7, "out", settled), key(2.0, "in_out", gone), key(2.35, "in", knelt), key(2.75, "out", heap), key(3.0, "out", heap)],
        "marks": [{"t": 1.6, "label": "The mask rings on the floor"},
                  {"t": 3.0, "label": "The body is removed (deathTicks 60)", "end": True}]}


def clips() -> dict:
    return {"idle": idle(), "walk": walk(), "shade": shade_loop(), "shadow_reap": shadow_reap(), "sweep": sweep(),
            "sweep2": sweep2(), "turning": turning(), "long_step": long_step(), "pierce": pierce(),
            "lights_out": lights_out(), "unpaid": unpaid(), "stamp": stamp(), "summon": summon(), "death": death(),
            "sweep_back": sweep_back(), "sweep_held": sweep_held(), "pirouette": pirouette(), "feint": feint(),
            "bow": bow(), "fouette": fouette()}
