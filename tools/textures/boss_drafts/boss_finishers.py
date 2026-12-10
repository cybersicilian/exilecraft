#!/usr/bin/env python3
"""The built four bosses' finisher clips (docs/bosses/finishers.md, #2056): each its own ``finisher_mark``,
``finisher_seize``, ``finisher_kill`` and ``finisher_break``, in place of the fight clips they borrowed, so the grip
holds through the hold (the Foundry Keeper's tongs no longer open while the player hangs in them).

    python3 tools/textures/boss_drafts/boss_finishers.py            # report what it would write
    python3 tools/textures/boss_drafts/boss_finishers.py --write    # into the four bosses' choreo and effects files
    python3 tools/textures/bosses.py --only tolling_ring,foundry_keeper,slag_regent,gale_orrery

Each finisher is composed from its boss's own key poses, joined end to start so the beats run as one move:

- **mark** (played as the grip ring appears, held): the wind-up of the move the finisher grows from;
- **seize** (cued so its last frame is the grip, then held through the hold): from the mark's end to the grip, its
  gripping bones then still;
- **kill** (cued so its impact meets the kill): from the hold's pose into the killing blow, the gripping bones pinned
  where the seize left them, so the held player is never let go before the blow;
- **break** (when a break frees the player): the grip thrown open and the body jolted back, then rest.

Their effects are the source clips' own (each boss's particles, never vanilla stand-ins), copied over the same window.
``BossFinishers.java`` names the clips and their impact ticks (``IMPACTS`` here, checked by ``--write``);
``BossFinisher`` registers them on each boss's "action" controller as it first plays one, so the bosses' own classes
are untouched. The three bosses whose choreographies a rig script writes whole (``tolling_ring_rig.py``,
``foundry_keeper_rig.py``, ``gale_orrery_choreo.py``) call ``add`` so a rerun keeps them; the Slag Regent's choreography
is edited in place by its scripts, as here.
"""
from __future__ import annotations

import copy
import json
import os
import sys
from typing import Callable

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
from geo_grip import sample  # noqa: E402

FPS = 20
Pose = dict
Clip = dict
NAMES = ("finisher_mark", "finisher_seize", "finisher_kill", "finisher_break")


# -- composing clips from key poses --------------------------------------------------------------------------------

def bones(clip: Clip) -> list[str]:
    return sorted({b for k in clip.get("keys", []) for b in k.get("pose", {})})


def at(clip: Clip, t: float, only: list[str] | None = None) -> Pose:
    """The clip's pose at ``t``, as key-pose channels."""
    return sample(clip, only or bones(clip), t)


def cut(clip: Clip, t0: float, t1: float) -> list[dict]:
    """The clip's keys from ``t0`` to ``t1``, retimed to start at 0, with keys sampled at both ends."""
    keys = [{"t": 0.0, "pose": at(clip, t0)}]
    later = [k for k in clip["keys"] if k["t"] > t1 + 1e-6]
    for k in clip["keys"]:
        if t0 + 1e-6 < k["t"] < t1 - 1e-6:
            keys.append({**copy.deepcopy(k), "t": round(k["t"] - t0, 4)})
    end = {"t": round(t1 - t0, 4), "pose": at(clip, t1)}
    if later and later[0].get("ease"):
        end["ease"] = later[0]["ease"]
    elif any(abs(k["t"] - t1) < 1e-6 for k in clip["keys"]):
        end["ease"] = next(k for k in clip["keys"] if abs(k["t"] - t1) < 1e-6).get("ease", "in_out")
    keys.append(end)
    return keys


def merge(*poses: Pose) -> Pose:
    """Poses laid over one another, a later bone's channels over an earlier's."""
    out: Pose = {}
    for p in poses:
        for bone, v in p.items():
            ch = {"rotation": list(v)} if isinstance(v, list) else copy.deepcopy(v)
            out.setdefault(bone, {}).update(ch)
    return out


def shifted(keys: list[dict], by: float) -> list[dict]:
    return [{**k, "t": round(k["t"] + by, 4)} for k in keys]


def pinned(keys: list[dict], pin: Pose) -> list[dict]:
    """Every key with ``pin``'s bones held at its channels."""
    return [{**k, "pose": merge(k.get("pose", {}), pin)} for k in keys]


def nudged(keys: list[dict], bone: str, kind: str, by: list[float]) -> list[dict]:
    """Every key with ``by`` added to ``bone``'s ``kind`` channel (a root carried lower through a whole move)."""
    out = []
    for k in keys:
        pose = merge(k.get("pose", {}))
        ch = pose.setdefault(bone, {})
        ch[kind] = [a + b for a, b in zip(ch.get(kind, [0.0, 0.0, 0.0]), by)]
        out.append({**k, "pose": pose})
    return out


def clip(keys: list[dict], length: float, loop: bool | str = False, mark: tuple[float, str] | None = None,
         **extra: object) -> Clip:
    out: Clip = {"length": round(length, 4), "loop": loop, "keys": keys, **extra}
    if mark:
        out["marks"] = [{"t": mark[0], "label": mark[1]}]
    return out


def flinch(end: Pose, release: Pose, length: float = 0.9) -> Clip:
    """The break: from the hold's pose, the grip thrown open and the body jolted back, then rest."""
    return clip([{"t": 0.0, "pose": end}, {"t": 0.2, "ease": "out", "pose": merge(end, release)},
                 {"t": length, "ease": "in_out", "pose": {}}], length,
                mark=(0.2, "Broken: the grip opens and the player drops"))


def effects_window(entries: list[dict], t0: float, t1: float, by: float) -> list[dict]:
    """A source clip's effects from ``t0`` to ``t1``, moved ``by`` (a range is clipped to the window)."""
    out = []
    for e in entries:
        t = e["t"]
        if isinstance(t, list):
            a, b = max(t[0], t0), min(t[1], t1)
            if a <= b:
                out.append({**e, "t": [round(a - t0 + by, 3), round(b - t0 + by, 3)]})
        elif t0 - 1e-6 <= t <= t1 + 1e-6:
            out.append({**e, "t": round(t - t0 + by, 3)})
    return out


# -- the four --------------------------------------------------------------------------------------------------------

Recipe = Callable[[dict], tuple[dict[str, Clip], dict[str, list[tuple[str, float, float, float]]]]]


def foundry_keeper(src: dict) -> tuple[dict, dict]:
    """Cast in Place: the tongs swung wide (the mark), clapped shut on the player (the seize) and held shut, the
    crucible tipped over them with the left tongs still closed (the kill); broken, the jaws spring open."""
    clap, pour = src["tong_clap"], src["pour"]
    wide, shut = 0.55, 0.8
    mark = clip(cut(clap, 0.0, wide), wide, "hold")
    seize = clip(cut(clap, wide, shut), shut - wide, "hold", (shut - wide, "The jaws clap shut: the grip"))
    end = at(clap, shut)
    grip = {b: end[b] for b in ("left_arm", "left_forearm", "left_tongs", "left_jaw_in", "left_jaw_out") if b in end}
    kill_keys = [{"t": 0.0, "pose": end}] + pinned([k for k in pour["keys"] if k["t"] > 0], grip)
    kill = clip(kill_keys, pour["length"], False, (1.2, "The metal pours over the held player (POUR_TELEGRAPH 24)"))
    wide_jaws = at(clap, wide, ["left_jaw_in", "left_jaw_out", "right_jaw_in", "right_jaw_out"])
    brk = flinch(end, merge(wide_jaws, {"torso": [-10, 0, 0], "head": [-12, 0, 0], "left_arm": [-30, -60, 0]}))
    fx = {"finisher_mark": [("tong_clap", 0.0, wide, 0.0)], "finisher_seize": [("tong_clap", wide, shut, 0.0)],
          "finisher_kill": [("pour", 0.0, pour["length"], 0.0)], "finisher_break": [("quenched", 0.0, 0.4, 0.0)]}
    return {"finisher_mark": mark, "finisher_seize": seize, "finisher_kill": kill, "finisher_break": brk}, fx


def tolling_ring(src: dict) -> tuple[dict, dict]:
    """Rung Out: the bells drawn back (the mark); the ring sinks over the player and tolls once as it takes them, so
    they hang in its hoop under the rung bells (the seize, its toll the grip); then it tolls once more, a toll only
    they are under (the kill); broken, it jerks up and its bells fly out."""
    toll = src["toll"]
    drawn, rung = 0.5, 1.0
    mark = clip(cut(toll, 0.0, drawn), drawn, "hold")
    low = [0, -5, 0]
    start = at(toll, drawn)
    bells = [f"bell_{i}" for i in range(8)]
    sunk = merge(start, {"root": {"position": [0, -4, 0]}})
    struck = nudged([{"t": rung, "ease": "in_cubic", "pose": at(toll, rung)}], "root", "position", low)[0]
    seize = clip([{"t": 0.0, "pose": start}, {"t": 0.55, "ease": "in_out", "pose": sunk}, struck], rung, "hold",
                 (rung, "Sunk over them, it tolls: they hang in the hoop under the bells (seize 20)"))
    held = struck["pose"]
    kill_keys = [{"t": 0.0, "pose": held}] + nudged([k for k in toll["keys"] if k["t"] > 0], "root", "position", low)
    kill = clip(kill_keys, toll["length"], False, (rung, "The second toll, only they are under it (kill 20)"))
    brk = flinch(held, merge({b: [-40, 0, 0] for b in bells}, {"root": {"position": [0, 3, 0]}}))
    fx = {"finisher_mark": [("toll", 0.0, drawn, 0.0)], "finisher_seize": [("toll", drawn, rung, drawn)],
          "finisher_kill": [("toll", 0.0, toll["length"], 0.0)], "finisher_break": [("toll", 1.0, 1.3, 0.0)]}
    return {"finisher_mark": mark, "finisher_seize": seize, "finisher_kill": kill, "finisher_break": brk}, fx


def slag_regent(src: dict) -> tuple[dict, dict]:
    """Hammered: it rears and its chest door swings open on the fire (the mark), its left hand slams the player flat
    against the open door (the seize), the door roaring, then the maul comes down on them with the hand still pinning
    (the kill); broken, the hand springs off and the door bangs shut."""
    stoke, slam = src["stoke_call"], src["maul_slam"]
    rear = 0.8
    mark = clip(cut(stoke, 0.0, rear), rear, "hold")
    start = at(stoke, rear)
    pin = {"left_arm": [-88, 0, -14], "left_forearm": [-18, 0, 0], "door": [0, 70, 0], "torso": [4, 0, 0],
           "head": [-6, 0, 0]}
    seize = clip([{"t": 0.0, "pose": start},
                  {"t": 0.35, "ease": "in_out", "pose": merge(start, {"left_arm": [-70, 0, -30], "door": [0, 60, 0]})},
                  {"t": 0.5, "ease": "in_cubic", "pose": merge(start, pin)}], 0.5, "hold",
                 (0.5, "The hand slams them against the open door: the grip (seize 10)"))
    end = merge(start, pin)
    grip = {b: end[b] for b in ("left_arm", "left_forearm", "door")}
    kill_keys = [{"t": 0.0, "pose": end}] + pinned([k for k in slam["keys"] if k["t"] > 0], grip)
    kill = clip(kill_keys, slam["length"], False, (0.95, "The maul lands on the pinned player (SLAM_IMPACT 19)"),
                ground=True)
    brk = flinch(end, {"left_arm": [-30, 0, -40], "left_forearm": [-40, 0, 0], "door": [0, 0, 0], "torso": [-10, 0, 0]})
    fx = {"finisher_mark": [("stoke_call", 0.0, rear, 0.0)],
          "finisher_seize": [("stoke_call", rear, rear + 0.5, 0.0)],
          "finisher_kill": [("maul_slam", 0.0, slam["length"], 0.0)], "finisher_break": [("stoke_call", 0.0, 0.3, 0.0)]}
    return {"finisher_mark": mark, "finisher_seize": seize, "finisher_kill": kill, "finisher_break": brk}, fx


def gale_orrery(src: dict) -> tuple[dict, dict]:
    """Apogee: its sails spread as it draws the air in (the mark), the gust's pull snatches the player up into the
    eye over its rings (the seize, the rings held drawn in), then the storm glass calls the bolt down through them (the
    kill); broken, the rings fly out and it lurches."""
    wind, gust, call = src["gust_windup"], src["gust"], src["lightning_call"]
    mark = clip(cut(wind, 0.0, wind["length"]), wind["length"], "hold")
    start = at(wind, wind["length"])
    pull = at(gust, 0.1)
    up = merge(pull, {"core": {"rotation": [-4, 0, 0], "position": [0, 2, 0]}})
    seize = clip([{"t": 0.0, "pose": start}, {"t": 0.15, "ease": "in_cubic", "pose": up}], 0.15, "hold",
                 (0.15, "The pull snatches them up into the eye: the grip (seize 3)"))
    held_rings = {b: v for b, v in up.items() if b.startswith(("segment_", "edge_"))}
    kill_keys = [{"t": 0.0, "pose": up}] + pinned([k for k in call["keys"] if k["t"] > 0 and k["t"] < 1.45], held_rings) \
        + [k for k in call["keys"] if k["t"] >= 1.45]
    kill = clip(kill_keys, call["length"], False, (1.5, "The bolt comes down through the eye"))
    spread = at(wind, 1.0, [b for b in bones(wind) if b.startswith(("segment_", "edge_"))])
    brk = flinch(up, merge(spread, {"core": {"rotation": [8, 0, 6], "position": [0, -1, 0]}}))
    fx = {"finisher_mark": [("gust_windup", 0.0, wind["length"], 0.0)], "finisher_seize": [("gust", 0.0, 0.15, 0.0)],
          "finisher_kill": [("lightning_call", 0.0, call["length"], 0.0)], "finisher_break": [("gust", 0.0, 0.3, 0.0)]}
    return {"finisher_mark": mark, "finisher_seize": seize, "finisher_kill": kill, "finisher_break": brk}, fx


RECIPES: dict[str, Recipe] = {"tolling_ring": tolling_ring, "foundry_keeper": foundry_keeper,
                              "slag_regent": slag_regent, "gale_orrery": gale_orrery}
# Each finisher's seize and kill impact, in ticks from its clip's start: BossFinishers.java's Clips rows.
IMPACTS = {"tolling_ring": (20, 20), "foundry_keeper": (5, 24), "slag_regent": (10, 19), "gale_orrery": (3, None)}


def add(model: str, clips: dict[str, Clip]) -> dict[str, Clip]:
    """``clips`` (a choreography's) with ``model``'s finisher clips added or replaced; a rig script calls it."""
    made, _ = RECIPES[model](clips)
    return {**{k: v for k, v in clips.items() if k not in NAMES}, **made}


def effects(model: str, clips: dict[str, Clip], fx: dict[str, list[dict]]) -> dict[str, list[dict]]:
    """``fx`` (an effects file's clips) with the finisher clips' effects added or replaced."""
    _, windows = RECIPES[model](clips)
    out = {k: v for k, v in fx.items() if k not in NAMES}
    for name, spans in windows.items():
        entries = [e for src, t0, t1, by in spans for e in effects_window(fx.get(src, []), t0, t1, by)]
        if entries:
            out[name] = sorted(entries, key=lambda e: e["t"][0] if isinstance(e["t"], list) else e["t"])
    return out


def check(model: str, clips: dict[str, Clip]) -> list[str]:
    """Each clip's keys in order and inside its length, every beat present, and the seize ending on its impact."""
    made, _ = RECIPES[model](clips)
    errs = []
    for name in NAMES:
        c = made.get(name)
        if c is None:
            errs.append(f"{model}: no {name}")
            continue
        ts = [k["t"] for k in c["keys"]]
        if ts != sorted(ts) or ts[-1] > c["length"] + 1e-6 or ts[0] != 0.0:
            errs.append(f"{model} {name}: keys out of order or past its end {ts} / {c['length']}")
    seize = made["finisher_seize"]
    if round(seize["length"] * FPS) != IMPACTS[model][0]:
        errs.append(f"{model}: seize lasts {seize['length'] * FPS:.1f} ticks, BossFinishers says {IMPACTS[model][0]}")
    return errs


def main() -> None:
    write = "--write" in sys.argv
    errs = []
    for model in RECIPES:
        paths = {kind: os.path.join(HERE, f"{model}.{kind}.json") for kind in ("choreo", "effects")}
        with open(paths["choreo"]) as f:
            choreo = json.load(f)
        with open(paths["effects"]) as f:
            fx = json.load(f)
        errs += check(model, choreo["clips"])
        new_fx = effects(model, choreo["clips"], fx.get("clips", {}))
        choreo["clips"] = add(model, choreo["clips"])
        fx["clips"] = new_fx
        print(model, {n: (choreo["clips"][n]["length"], len(choreo["clips"][n]["keys"]), len(new_fx.get(n, [])))
                      for n in NAMES})
        if write and not errs:
            for kind, data in (("choreo", choreo), ("effects", fx)):
                with open(paths[kind], "w") as f:
                    f.write(json.dumps(data, indent=1) + "\n")
    for e in errs:
        print("!", e)
    if errs:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
