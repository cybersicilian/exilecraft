#!/usr/bin/env python3
"""The Arc Tyrant's clips and effects (docs/bosses/18-arc-tyrant.md § Animations, #3105).

    python3 tools/textures/boss_drafts/arc_tyrant_moves.py   # writes arc_tyrant.choreo.json and .effects.json

A copper-and-porcelain tyrant on a tail of lightning, perched on spire caps; it rides its own arcs between them (the
server hides it and draws the arc), lands, and is earthed when a player throws the spire's breaker. Its weight is in
the coil chest and the crown; the tail and the arms are light and lag. Nothing is grounded: it hangs over its perch, its tail down to the cap (the rig hangs the tail from the body, so a
tail bend swings the tail, not the tyrant).

Signs (``geo_preview.rot``): the chest tips its front (``-z``) down with ``+x``; an arm swings forward and up with
``-x`` and out to its side with ``-z`` on the left (``+z`` on the right); the tail segments bend with ``x`` and ``z``;
the crown turns with ``y``. A claw's prongs spread with ``z`` (``a`` out with ``+z`` on the left).
"""
from __future__ import annotations

import json
import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
MODEL = "arc_tyrant"
P = "exile_frontier:arc_tyrant/"
TAILS = ("tail_1", "tail_2", "tail_3")
SEGS = [f"crown_seg_{i}" for i in range(8)]


def s(ticks: float) -> float:
    return round(ticks / 20.0, 4)


def r(x: float = 0.0, y: float = 0.0, z: float = 0.0) -> list[float]:
    return [round(x, 3), round(y, 3), round(z, 3)]


def merge(*poses: dict) -> dict:
    out: dict = {}
    for p in poses:
        for name, v in p.items():
            v = v if isinstance(v, dict) else {"rotation": v}
            have = out.setdefault(name, {})
            for k, val in v.items():
                have[k] = [round(a + b, 3) for a, b in zip(have[k], val)] if k in have else val
    return out


def key(t: float, pose: dict, ease: str = "in_out") -> dict:
    return {"t": t, "ease": ease, "pose": pose}


def arm(side: str, lift: float = 0.0, out: float = 0.0, elbow: float = 0.0, spread: float = 0.0) -> dict:
    sign = 1 if side == "left" else -1
    return {f"{side}_arm": r(-lift, 0, -out * sign), f"{side}_forearm": r(-elbow),
            f"{side}_prong_a": r(0, 0, spread * sign), f"{side}_prong_b": r(0, 0, -spread * sign),
            # The outer halves hook in as the prongs open, as a claw does before it shuts.
            f"{side}_hook_a": r(0, 0, -0.9 * spread * sign), f"{side}_hook_b": r(0, 0, 0.9 * spread * sign)}


def arms(**kw) -> dict:
    return merge(arm("left", **kw), arm("right", **kw))


def chest(lean: float = 0.0, twist: float = 0.0) -> dict:
    return {"chest": r(lean, twist, 0)}


TAIL_SHARE = (0.3, 0.33, 0.37)  # each segment's share of a bend, a little more toward the tip, as a whip curls


def tail(bend: float = 0.0, side: float = 0.0) -> dict:
    """The tail (hanging from the skirt, tail_1 at the top) bent ``bend`` degrees in all, curling toward its tip."""
    return {t: r(bend * w, 0, side * w) for t, w in zip(TAILS, TAIL_SHARE)}


def crown(turn: float, tilt: float = 0.0) -> dict:
    """The crown tipped ``tilt`` degrees. Its spin (``turn``, the speed each clip means) is not keyed: the client turns
    it on the tyrant's synced spin rate (``ArcTyrantGeoModel``), so no clip ends wound up and nothing winds it back."""
    del turn
    return {"crown": r(tilt, 0, 0)}


def idle_perch() -> dict:
    """Perched (40 loop): the tail sways +-6 out of phase, the crown turns 2 degrees a tick (in code, on
    its spin rate), the claws breathe 4, and its chest heaves 1.2 px on the skirt as it breathes."""
    keys = []
    for i in range(9):
        a = math.pi / 4 * i
        keys.append(key(s(5 * i), merge({t: r(6 * math.sin(a - 0.8 * j), 0, 4 * math.cos(a - 0.8 * j)) for j, t in enumerate(TAILS)},
                                        crown(20 * math.sin(a)), arms(spread=2 + 2 * math.sin(a)), {"chest": {"rotation": r(1.5 * math.sin(a), 0, 0), "position": r(0, 1.2 * math.sin(a), 0)}}), "linear"))
    return {"length": s(40), "loop": True, "keys": keys}


# Earthed, its folded tail lies on the floor: the body comes down the 20 px the fold lifts the tip.
EARTHED = {"root": {"position": r(0, -20, 0)}}


def earthed_idle() -> dict:
    """Earthed (30 loop): slumped on the spire, its claws clamped where they lie; the current twitches through it every
    6 ticks (the head jerks 4 and the crown tips 6); the clamped claws and the folded tail stay where they lie."""
    base = merge(chest(lean=30), tail(bend=90), arms(lift=40, elbow=30), {"head": r(15)}, EARTHED)
    twitch = merge({"head": r(4, 3, 0)}, crown(0, tilt=6))
    keys = [key(s(6 * i), merge(base, twitch) if i % 2 else base, "out_cubic") for i in range(6)]
    keys.append(key(s(30), base, "in_out"))
    return {"length": s(30), "loop": True, "keys": keys}


def leader() -> dict:
    """The leader's tell (40, faster in later phases): the torso leans 15 at the target, both arms reach for it with the
    claws spread 20, the crown spins three times."""
    reach = merge(chest(lean=15), arms(lift=70, out=10, elbow=10, spread=20), tail(bend=-12))
    return {"length": s(40), "loop": "hold", "keys": [
        key(0, {}), key(s(30), merge(reach, crown(720)), "in_out_cubic"), key(s(40), merge(reach, crown(1080)), "out")]}


def ride() -> dict:
    """Riding the arc (6, the plan's STATE riding): the GeoModel hides it while the line carries it, so this is the
    leap's last pose the line takes over and landfall's first: crouched in, arms up and out, tail drawn back."""
    pose = merge(chest(lean=14), arms(lift=60, out=40), tail(bend=-20))
    return {"length": s(6), "loop": "hold", "keys": [key(0, {}), key(s(3), pose, "in_cubic"), key(s(6), pose, "linear")]}


def landfall() -> dict:
    """It lands (20): crouched, the arms slam onto the cap, the tail lashes 30."""
    return {"length": s(20), "loop": "hold", "keys": [
        key(0, merge(arms(lift=60, out=40), tail(bend=-20))),
        key(s(4), merge(chest(lean=22), arms(lift=30, out=30, elbow=40), tail(side=30), {"root": {"position": r(0, -6, 0)}}), "in_cubic"),
        key(s(10), merge(chest(lean=10), tail(side=-10)), "out"), key(s(20), {}, "in_out")]}


def earthed_fall() -> dict:
    """Earthed (20): the arms clamp the spire, the tail folds flat 90, the torso slumps 30 forward."""
    return {"length": s(20), "loop": "hold", "keys": [
        key(0, {}), key(s(6), merge(chest(lean=-12), arms(lift=60, out=30), {"head": r(-20)}), "out_cubic"),
        key(s(20), merge(chest(lean=30), tail(bend=90), arms(lift=40, elbow=30), {"head": r(15)}, EARTHED), "in_cubic")]}


def swat() -> dict:
    """A swat (15 + 6): one claw draws back 70 with sparks between its prongs, then slams forward."""
    return {"length": s(30), "loop": "hold", "keys": [
        key(0, {}), key(s(15), merge(arm("right", lift=-70, out=20, spread=25), chest(twist=-25)), "out_cubic"),
        key(s(21), merge(arm("right", lift=95, out=5, elbow=-10, spread=0), chest(lean=12, twist=20)), "in_cubic"),
        key(s(30), {}, "in_out")]}


def recoil() -> dict:
    """The recoil (20 + 5): the arms fling out 80, the tail snaps straight; the lamps relight (the glow's)."""
    return {"length": s(25), "loop": "hold", "keys": [
        key(0, merge(chest(lean=30), tail(bend=90), arms(lift=40, elbow=30), EARTHED)),
        key(s(8), merge(chest(lean=24), tail(bend=80), arms(lift=30, elbow=20), {"root": {"position": r(0, -10, 0)}}), "in_out"),
        key(s(20), merge(chest(lean=-6), arms(out=20)), "in_out"), key(s(22), merge(arms(out=80, spread=20), tail(bend=-8), chest(lean=-10)), "out_cubic"),
        key(s(25), merge(arms(out=60, spread=10)), "in_out")]}


def lash() -> dict:
    """A lash (25 + 10): the arms rise overhead, claws together, then fling down and forward."""
    return {"length": s(45), "loop": "hold", "keys": [
        key(0, {}), key(s(25), merge(arms(lift=170, out=-10, elbow=20), chest(lean=-14), tail(bend=10)), "out_cubic"),
        key(s(31), merge(arms(lift=60, elbow=-6, spread=15), chest(lean=22), tail(bend=-16)), "in_cubic"),
        key(s(35), merge(arms(lift=55, spread=15), chest(lean=18)), "out"), key(s(45), {}, "in_out")]}


def trip() -> dict:
    """Trip (30): one claw points at a breaker stand, its prongs spread, while a thin arc crawls to it (the server)."""
    point = merge(arm("left", lift=80, out=30, spread=18), chest(twist=20), {"head": r(5, 20, 0)})
    return {"length": s(30), "loop": "hold", "keys": [key(0, {}), key(s(8), point, "out_cubic"), key(s(30), point, "linear")]}


def charged_air() -> dict:
    """Charged air (40): the arms spread wide, every claw tip sparking."""
    wide = merge(arms(lift=30, out=85, spread=25), chest(lean=-6), crown(90))
    return {"length": s(40), "loop": "hold", "keys": [key(0, {}), key(s(12), wide, "out_cubic"), key(s(40), merge(wide, crown(360)), "linear")]}


def crown_charge() -> dict:
    """Crowning (400): both hands grip the crown overhead and it spins faster as each ring lights (the server's rings;
    here eight turns that quicken)."""
    hold = merge(arms(lift=160, out=-20, elbow=60, spread=10), chest(lean=-6))
    keys = [key(0, {}), key(s(20), hold, "in_out")]
    turn, t = 0.0, 20
    for i in range(1, 11):
        step = 36 * i
        turn += step * 2
        t += 38
        keys.append(key(s(min(t, 400)), merge(hold, crown(turn)), "linear"))
    return {"length": s(400), "loop": "hold", "keys": keys}


def grand_fall() -> dict:
    """The grand fall (60): it flails, the crown tilts, the tail whips; the server drops it 48 blocks and it slams."""
    keys = [key(0, {})]
    for i in range(1, 9):
        keys.append(key(s(5 * i), merge(arm("left", lift=60 + 40 * math.sin(i), out=50), arm("right", lift=60 - 40 * math.sin(i), out=50),
                                        tail(side=30 * (1 if i % 2 else -1)), crown(0, tilt=20 * math.sin(i * 0.7))), "in_out"))
    keys.append(key(s(44), merge(chest(lean=30), arms(lift=20, out=40, elbow=40), {"root": {"position": r(0, -8, 0)}}), "in_cubic"))
    keys.append(key(s(60), merge(chest(lean=10)), "in_out"))
    return {"length": s(60), "loop": "hold", "keys": keys}


def ground_fault() -> dict:
    """Dissonant (20): the tail folds flat and the body hugs the floor, arms forward like a runner."""
    return {"length": s(20), "loop": "hold", "keys": [
        key(0, {}), key(s(20), merge(tail(bend=85), chest(lean=50), arms(lift=100, elbow=20, spread=10), {"head": r(-30)},
                                {"root": {"position": r(0, -16, 0)}}), "out_cubic")]}


def summon() -> dict:
    """It comes down a real bolt onto the throne spire (60): dropped in, crouched, then it rises with the crown lit."""
    return {"length": s(60), "loop": "hold", "keys": [
        key(0, merge({"root": {"position": r(0, 40, 0)}}, arms(lift=150, out=20, elbow=20), tail(bend=-10))),
        key(s(10), merge(chest(lean=25), arms(lift=30, out=40, elbow=40), tail(side=25)), "in_cubic"),
        key(s(40), merge(chest(lean=18), arms(lift=20, out=30, elbow=30)), "in_out"),
        key(s(52), merge(chest(lean=-8), arms(out=70, elbow=15, spread=20), crown(360)), "out"), key(s(60), merge(crown(360), arms(elbow=12)), "in_out")]}


def death() -> dict:
    """It dies (80): the crown segments drop one by one, the arcs gutter, it slumps and the tail goes limp."""
    keys = [key(0, {})]
    dropped: dict = {}
    for i, seg in enumerate(SEGS):
        dropped = {**dropped, seg: {"rotation": r(40, 0, 30 if i % 2 else -30), "position": r(0, -60, 0)}}
        keys.append(key(s(8 + 6 * (i + 1)), merge(dropped, chest(lean=4 + 3 * i), arms(lift=-4, elbow=3 * i)), "in_quad"))
    keys.append(key(s(80), merge(dropped, chest(lean=40), tail(bend=60, side=20), arms(lift=-10, out=-6, elbow=30), {"head": r(30)}), "out_cubic"))
    return {"length": s(80), "loop": "hold", "keys": keys}


def stagger() -> dict:
    """A part broken or a heavy blow (16): the chest jolts back 14, the arms fling out, the crown tips and the tail
    whips the other way; it rights itself and settles."""
    return {"length": s(16), "loop": "hold", "keys": [
        key(0, {}), key(s(3), merge(chest(lean=-14, twist=6), arms(lift=25, out=40, spread=15), crown(0, tilt=-12),
                                    tail(bend=24, side=-10), {"head": r(-10)}), "out_cubic"),
        key(s(8), merge(chest(lean=5), arms(lift=-6, out=10), crown(0, tilt=5), tail(bend=-10, side=6)), "in_out"),
        key(s(16), {}, "in_out")]}


def lift() -> dict:
    """Earthed (the finisher), the seize (24, impact 12): both claws reach down open, clamp shut on the player and raise them
    overhead as its lightning rod; the crown leans back."""
    held = merge(arms(lift=165, out=-12, elbow=25, spread=0), chest(lean=-8), crown(0, tilt=-8), {"head": r(-15)})
    return {"length": s(24), "loop": "hold", "keys": [
        key(0, {}), key(s(8), merge(arms(lift=40, out=6, elbow=12, spread=26), chest(lean=20), tail(bend=-10)), "in_out"),
        key(s(12), merge(arms(lift=45, out=4, elbow=50, spread=0), chest(lean=22)), "in_cubic"),
        key(s(20), merge(held, chest(lean=-12)), "out_cubic"), key(s(24), held, "in_out")]}


def rod_stroke() -> dict:
    """Earthed (the finisher), the kill (40, impact 20): the crown spins up and the body braces under the raised rod;
    the stroke comes down through the player (the server's bolt) and the whole tyrant jolts, then holds."""
    held = merge(arms(lift=165, out=-12, elbow=25), chest(lean=-8), crown(0, tilt=-8), {"head": r(-15)})
    return {"length": s(40), "loop": "hold", "keys": [
        key(0, held), key(s(18), merge(held, crown(720), chest(lean=-4), tail(bend=-12)), "in_out"),
        key(s(20), merge(held, crown(780), chest(lean=6), tail(bend=20, side=10), {"root": {"position": r(0, -3, 0)}}), "in_cubic"),
        key(s(26), merge(held, crown(840), chest(lean=-2), tail(bend=-6)), "out"), key(s(40), merge(held, crown(1080)), "in_out")]}


CLIPS = {"idle": idle_perch, "earthed_idle": earthed_idle, "summon": summon, "leader": leader, "ride": ride,
         "landfall": landfall, "earthed_fall": earthed_fall, "swat": swat, "recoil": recoil, "lash": lash, "trip": trip,
         "charged_air": charged_air, "crown_charge": crown_charge, "grand_fall": grand_fall,
         "ground_fault": ground_fault, "death": death, "stagger": stagger,
         "lift": lift, "rod_stroke": rod_stroke}


def springs() -> dict:
    """The tail trails the chest; the claws trail the forearms."""
    out = {"tail_1": {"driver": "chest", "stiffness": 50, "damping": 5, "gain": 0.1, "limit": 16, "except": ["earthed_idle"]}}
    for side in ("left", "right"):
        out[f"{side}_claw"] = {"driver": f"{side}_forearm", "stiffness": 90, "damping": 7, "gain": 0.07, "limit": 12}
    return out


POINTS = {"claws": {"left_spark": [0, 0, 0], "right_spark": [0, 0, 0]}, "right_claw": {"right_spark": [0, 0, 0]},
          "left_claw": {"left_spark": [0, 0, 0]}, "crown": {"crown": [0, 2, 0]}, "coil": {"coil": [0, 0, -6]},
          "tail": {"tail_3": [0, 0, 0]}}
ZAP = "minecraft:entity.lightning_bolt.impact"


def fx(t, particle: str, where: str, **kw) -> dict:
    entry = {"t": t, "particle": P + particle}
    entry["from" if where in POINTS else "bone"] = where
    entry.update(kw)
    return entry


def snd(t, sound: str, volume: float = 1.5, pitch: float = 1.0) -> dict:
    return {"t": t, "sound": sound, "volume": volume, "pitch": pitch}


def effects() -> dict:
    t = s
    return {"_doc": "Written by arc_tyrant_moves.py; edit that, not this.", "points": POINTS, "clips": {
        "idle": [fx([0, 1.5], "arc_spark", "claws", every=0.5, count=1, spread=0.1),
                       fx([0, 1.5], "static_mote", "tail", every=0.5, count=1, spread=0.3)],
        "earthed_idle": [fx([0, 1.2], "arc_spark", "tail", every=0.3, ground=1, count=3, spread=0.4)],
        "stagger": [snd(0, ZAP, 2.0, 0.7), fx(t(2), "arc_spark", "coil", count=12, spread=0.5, speed=0.25)],
        "lift": [fx([0, t(12)], "arc_spark", "claws", every=0.1, count=2, spread=0.15), snd(t(12), ZAP, 2.5, 1.6),
                 fx(t(12), "arc_spark", "claws", count=16, spread=0.3, speed=0.25)],
        "rod_stroke": [snd(t(6), "minecraft:block.respawn_anchor.charge", 2.5, 1.2),
                       fx([t(6), t(20)], "static_mote", "crown", every=0.15, count=2, spread=0.6),
                       snd(t(20), "minecraft:entity.lightning_bolt.thunder", 3.0, 1.2), fx(t(20), "crown_flare", "crown", count=1),
                       fx(t(20), "arc_spark", "tail", ground=1, ring=2.0, count=40, speed=0.35)],
        "summon": [snd(0, "minecraft:entity.lightning_bolt.thunder", 4.0, 0.8), fx(t(10), "arc_spark", "tail", ground=1, ring=2.5, count=30, speed=0.3),
                   snd(t(52), ZAP, 3.0, 1.2), fx(t(52), "crown_flare", "crown", count=1)],
        "leader": [snd(0, "minecraft:block.beacon.power_select", 2.0, 1.6),
                   fx([0, t(38)], "arc_spark", "claws", every=0.1, count=2, spread=0.15),
                   fx([t(20), t(38)], "static_mote", "crown", every=0.2, count=2, spread=0.6)],
        "ride": [snd(0, ZAP, 2.5, 1.8), fx([0, t(6)], "arc_spark", "claws", every=0.05, count=3, spread=0.2)],
        "landfall": [snd(0, ZAP, 3.0, 0.8), fx(t(4), "arc_spark", "claws", ground=1, ring=2.0, count=24, speed=0.25)],
        "earthed_fall": [snd(0, "minecraft:block.beacon.deactivate", 3.0, 0.7), fx([t(6), t(20)], "arc_spark", "tail", every=0.1, ground=1, count=4, spread=0.5)],
        "swat": [fx([0, t(15)], "arc_spark", "right_claw", every=0.1, count=2, spread=0.1), snd(t(15), ZAP, 2.0, 1.4),
                 fx(t(21), "arc_spark", "right_claw", count=14, spread=0.3, speed=0.25)],
        "recoil": [snd(t(20), "minecraft:block.beacon.activate", 3.0, 1.2), fx(t(22), "crown_flare", "crown", count=1),
                   fx(t(22), "arc_spark", "claws", count=16, spread=0.4, speed=0.3)],
        "lash": [fx([0, t(25)], "arc_spark", "claws", every=0.1, count=2, spread=0.15), snd(t(31), ZAP, 3.0, 1.0),
                 fx(t(31), "arc_spark", "claws", count=20, spread=0.3, speed=0.3)],
        "trip": [fx([t(8), t(30)], "arc_spark", "left_claw", every=0.1, count=1, spread=0.05)],
        "charged_air": [snd(0, "minecraft:block.respawn_anchor.charge", 2.5, 1.4),
                        fx([t(12), t(40)], "arc_spark", "claws", every=0.1, count=3, spread=0.2),
                        fx([t(12), t(40)], "static_mote", "coil", every=0.2, count=3, spread=1.0)],
        "crown_charge": [fx([t(20), t(398)], "static_mote", "crown", every=0.5, count=2, spread=1.0),
                         fx([t(20), t(398)], "arc_spark", "claws", every=0.5, count=2, spread=0.2)],
        "grand_fall": [snd(0, "minecraft:entity.lightning_bolt.thunder", 3.0, 0.6), snd(t(44), "minecraft:entity.generic.explode", 3.0, 0.7),
                       fx(t(44), "arc_spark", "tail", ground=1, ring=4.0, count=60, speed=0.4, up=0.1)],
        "ground_fault": [fx([0, t(20)], "arc_spark", "tail", every=0.1, ground=1, count=4, spread=0.6)],
        "death": [snd(0, "minecraft:block.beacon.deactivate", 4.0, 0.5),
                  fx([t(14), t(56)], "crown_flare", "crown", every=0.3, count=1),
                  fx([0, t(70)], "arc_spark", "coil", every=0.25, count=2, spread=0.6),
                  snd(t(76), "minecraft:block.fire.extinguish", 3.0, 0.6)]}}


def finishers(clips: dict) -> tuple[dict, dict]:
    """Earthed, its finisher (TyrantFinisher: seize 12, kill 20): the air charges round it (the mark), its claws lift
    the player (the seize), and the rod stroke earths through them with the claws held shut (the kill); broken, it
    reels as in the stagger."""
    claws = ("left_prong_a", "left_prong_b", "right_prong_a", "right_prong_b")
    made, windows = fin.chain(clips, mark=("charged_air", 0.0, s(12)), seize=("lift", 0.0, s(12)),
                              kill=("rod_stroke", 0.0, s(40)), kill_impact=s(20), grip=claws,
                              release=fin.at(clips["stagger"], s(3)), broken=("stagger", 0.0, s(16)),
                              labels=("the claws lift them", "the stroke earths through them"))
    keys = made["finisher_seize"]["keys"]  # the arms flung back wider first, then swept in at the player
    keys.insert(1, {"t": s(3), "ease": "out", "pose": fin.merge(keys[0]["pose"], arms(lift=22, out=100, spread=32),
                                                                  chest(lean=-10))})
    keys[2]["ease"] = "in_cubic"
    return made, windows


def main() -> None:
    choreo = {"_doc": "Written by arc_tyrant_moves.py; edit that, not this.", "model": MODEL, "fps": 20,
              "springs": springs(), "clips": {name: fn() for name, fn in CLIPS.items()}}
    made, windows = finishers(choreo["clips"])
    choreo["clips"].update(made)
    fx = effects()
    fx["clips"] = fin.with_windows(fx["clips"], windows)
    for data, path in ((choreo, MODEL + ".choreo.json"), (fx, MODEL + ".effects.json")):
        with open(os.path.join(HERE, path), "w") as f:
            json.dump(data, f, indent=1)
            f.write("\n")
    print(f"{MODEL}: {len(choreo['clips'])} clips, effects for {len(fx['clips'])}")


if __name__ == "__main__":
    main()
