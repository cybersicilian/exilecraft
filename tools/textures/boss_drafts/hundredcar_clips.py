#!/usr/bin/env python3
"""The Hundredcar head's clips (docs/bosses/30-hundredcar.md § Animations) and what each throws off, for
``hundredcar_rig.py``.

    python3 tools/textures/boss_drafts/hundredcar_clips.py      writes hundredcar.choreo.json, hundredcar.effects.json and the car's two

Only the head has clips. Its cars share one model whose hopper lid, lens, lamp and drawbar are driven states, not
clips (the plan's path buffer draws each car); ``turn_out``, ``stall`` and ``burnout`` play on the cars in code.

The crown turns about the drill's axis (z) in every clip; ``crown_open`` spreads the six petals and spins it up (the
Breach tell, 20 ticks), ``bite`` snaps them shut (its mark at 9 ticks), ``rear`` lifts the head six blocks (24) and ``slam`` brings it
down (10). Axes are GeckoLib's degrees as ``geo_preview.rot`` draws them.
"""
from __future__ import annotations

import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
PETALS = [f"petal_{i}" for i in range(6)]


def key(t: float, ease: str | None = None, **pose) -> dict:
    k: dict = {"t": t, "pose": pose}
    if ease:
        k["ease"] = ease
    return k


def at(rotation=None, position=None) -> dict:
    out: dict = {}
    if rotation is not None:
        out["rotation"] = rotation
    if position is not None:
        out["position"] = position
    return out


def petals(spread: float) -> dict:
    """Every petal tipped out (negative) or in (positive) from its rest splay by ``spread`` degrees."""
    return {p: [spread, 0, 0] for p in PETALS}


def crown(turn: float) -> dict:
    return {"crown": [0, 0, turn]}


CLIPS: dict[str, dict] = {
    "idle": {"length": 2.0, "loop": True, "keys": [
        key(0.0, **crown(0), vent_l=[0, 0, 0], vent_r=[0, 0, 0]),
        key(1.0, "linear", **crown(30), vent_l=[0, -4, 0], vent_r=[0, 4, 0]),
        key(2.0, "linear", **crown(60), vent_l=[0, 0, 0], vent_r=[0, 0, 0])]},  # the crown turns one petal's step a loop, so it is seamless
    "rise": {"length": 5.0, "loop": False, "keys": [
        key(0.0, root={"rotation": [-50, 0, 0], "position": [0, -70, 30]}, **crown(0), **petals(0)),
        key(1.6, "out", root={"rotation": [-30, 0, 0], "position": [0, 30, 0]}, **crown(240), **petals(-20)),
        key(2.6, "in_out", root={"rotation": [10, 0, 0], "position": [0, 50, -30]}, **crown(480), **petals(-20)),
        key(4.2, "in_out", root={"rotation": [50, 0, 0], "position": [0, -60, -70]}, **crown(720), **petals(0)),
        key(5.0, "out", root={"rotation": [0, 0, 0], "position": [0, 0, 0]}, **crown(780))],
        # it ends at rest where it stands: the dive's last beat is under the ground, so the idle swim takes over unseen
        "marks": [{"t": 2.6, "note": "the crest of its arc over the charge"}]},
    "crown_open": {"length": 1.0, "loop": False, "keys": [
        key(0.0, **crown(0), **petals(0)),
        key(0.6, "out", **crown(120), **petals(-26)),
        key(1.0, "in", **crown(300), **petals(-28))],
        "marks": [{"t": 1.0, "note": "the Breach"}]},
    "bite": {"length": 0.9, "loop": False, "keys": [
        key(0.0, **crown(0), **petals(-28)),
        key(0.35, "in_out", **crown(30), **petals(-32), jaw_lower=[-6, 0, 0]),
        key(0.45, "in_cubic", **crown(50), **petals(14), jaw_lower=[12, 0, 0]),
        key(0.6, "out", **crown(60), **petals(8), jaw_lower=[8, 0, 0]),
        key(0.9, "in_out", **crown(60), **petals(0))],
        "marks": [{"t": 0.45, "note": "the petals shut"}]},
    "rear": {"length": 1.2, "loop": False, "keys": [
        key(0.0),
        key(1.2, "in_out", head={"rotation": [-28, 0, 0], "position": [0, 96, 0]}, **crown(180), **petals(-16))],
        "marks": [{"t": 1.2, "note": "six blocks up"}]},
    "slam": {"length": 0.8, "loop": False, "keys": [
        key(0.0, head={"rotation": [-28, 0, 0], "position": [0, 96, 0]}, **crown(0), **petals(-16)),
        key(0.5, "in_cubic", head={"rotation": [14, 0, 0], "position": [0, 0, 0]}, **crown(120), **petals(4)),
        key(0.8, "out", head={"rotation": [0, 0, 0], "position": [0, 0, 0]}, **crown(140))],
        "marks": [{"t": 0.5, "note": "the head lands"}]},
    # Struck hard (a coupling broken under it, a petal off): the head lurches (its stagger) down short and grinds round again; also
    # Overrun's break.
    "stagger": {"length": 1.2, "loop": False, "keys": [
        key(0.0, **crown(0)),
        key(0.2, "out", head={"rotation": [14, 0, 8], "position": [0, -10, -4]}, **crown(10), **petals(6)),
        key(0.5, "in_out", head={"rotation": [8, 0, -4], "position": [0, -6, -2]}, **crown(14), **petals(4)),
        key(1.2, "in_out", **crown(60), **petals(0))]},
    # Overrun, its finisher (finishers.md): it rears over a spent player with its crown spinning (the mark and the
    # seize, held), then the slam brings it down on them.
    "overrun": {"length": 1.4, "loop": False, "keys": [
        key(0.0, **crown(0), **petals(0)),
        key(0.4, "in_out", head={"rotation": [6, 0, 0], "position": [0, -4, 4]}, **crown(60), **petals(4)),
        key(1.4, "in_out", head={"rotation": [-34, 0, 0], "position": [0, 104, 6]}, **crown(540), **petals(-24))],
        "marks": [{"t": 1.4, "note": "reared over them"}]},
    "death": {"length": 10.0, "loop": "hold", "keys": [
        key(0.0, **crown(0)),
        key(6.0, "out", **crown(360), **petals(-10)),
        key(8.0, "out", **crown(400), **petals(6), head={"rotation": [8, 0, 4], "position": [0, -6, 0]}),
        key(10.0, "out", **crown(405), **petals(8), head={"rotation": [10, 0, 6], "position": [0, -8, 0]})],
        "marks": [{"t": 8.0, "note": "the head grinds to a stop"}]},
}

from dread_lich_clips import follow_through  # noqa: E402  (this lane's shared pass)

follow_through(CLIPS)
# Each car's own clips, on one shared model (hundredcar_car): the hopper lid tips its spoil out and shuts; the folded
# cutter swings out into a small crown when a cut piece's lead car turns out a new head; a stall lurches it, the lid
# banging; a burnout splits its flanks along their seams and holds there. Lens and lamp light are driven states.
CAR_CLIPS: dict[str, dict] = {
    "idle": {"length": 2.0, "loop": True, "keys": [
        key(0.0, car_hopper_lid=[0, 0, 0]), key(1.0, "in_out", car_hopper_lid=[-2, 0, 0], car_drawbar=[0, 2, 0]),
        key(2.0, "in_out", car_hopper_lid=[0, 0, 0])]},
    "lid_tip": {"length": 1.6, "loop": False, "keys": [
        key(0.0),
        key(0.2, "in_out", car_hopper_lid=[4, 0, 0]),
        key(0.6, "out", car_hopper_lid=[-75, 0, 0]),
        key(1.1, None, car_hopper_lid=[-70, 0, 0]),
        key(1.4, "in_cubic", car_hopper_lid=[3, 0, 0]),
        key(1.6, "out", car_hopper_lid=[0, 0, 0])],
        "marks": [{"t": 0.6, "note": "the spoil pours out"}]},
    "turn_out": {"length": 1.5, "loop": "hold", "keys": [
        key(0.0),
        key(0.3, "in_out", car_cutter_folded=at([-8, 0, 0], [0, 0, 0]), car_body=at([4, 0, 0])),
        key(1.1, "out", car_cutter_folded=at([96, 0, 0], [0, 8, -3]), car_body=at([-6, 0, 0])),
        key(1.5, "in_out", car_cutter_folded=at([90, 0, 0], [0, 8, -3]), car_body=at([0, 0, 0]))],
        "marks": [{"t": 1.1, "note": "the cutter is out: a new head"}]},
    "stall": {"length": 1.2, "loop": False, "keys": [
        key(0.0),
        key(0.15, "out", car_body=at([6, 0, 5], [0, 1, -2]), car_hopper_lid=[-40, 0, 0], car_drawbar=[0, 8, 0]),
        key(0.35, "in_cubic", car_body=at([-3, 0, -3], [0, 0, 1]), car_hopper_lid=[2, 0, 0], car_drawbar=[0, -4, 0]),
        key(0.6, "out", car_body=at([1, 0, 1], [0, 0, 0]), car_hopper_lid=[-10, 0, 0]),
        key(1.2, "in_out")]},
    "burnout": {"length": 2.0, "loop": "hold", "keys": [
        key(0.0),
        key(0.4, "in_out", car_body=at([2, 0, 0], [0, -1, 0])),
        key(1.2, "out", car_flank_l=at([0, 0, -24], [2, -2, 0]), car_flank_r=at([0, 0, 24], [-2, -2, 0]),
            car_band_l=at([0, 0, -24], [2, -2, 0]), car_band_r=at([0, 0, 24], [-2, -2, 0]),
            car_hopper_lid=[-110, 0, 0], car_body=at([4, 0, 0], [0, -3, 0])),
        key(2.0, "in_out", car_flank_l=at([0, 0, -28], [3, -3, 0]), car_flank_r=at([0, 0, 28], [-3, -3, 0]),
            car_band_l=at([0, 0, -28], [3, -3, 0]), car_band_r=at([0, 0, 28], [-3, -3, 0]),
            car_hopper_lid=[-118, 0, 0], car_body=at([5, 0, 0], [0, -4, 0]))]},
}
CAR_CHOREO = {"model": "hundredcar_car", "fps": 20, "clips": CAR_CLIPS,
              "_doc": "Each Hundredcar car's clips (docs/bosses/30-hundredcar.md). Written by hundredcar_clips.py."}

CHOREO = {"model": "hundredcar", "fps": 20, "clips": CLIPS,
          "_doc": "The Hundredcar head's clips (docs/bosses/30-hundredcar.md). Written by hundredcar_clips.py."}

P = "exile_frontier:hundredcar/"
EFFECTS = {
    "_doc": "What the Hundredcar head's clips throw off (anim_fx.py bakes it in; BossFx plays it). Its own particles, "
            "exile_frontier:hundredcar/<name>. Written by hundredcar_clips.py.",
    "points": {"crown": {"cutter": [0, 0, -4]}, "eye": {"lens_eye": [0, 0, -3]},
               "vents": {"vent_l": [1, 0, -6], "vent_r": [-1, 0, -6]}},
    "clips": {
        "idle": [{"t": [0.0, 1.8], "every": 0.2, "particle": P + "spoil", "from": "crown", "count": 2, "spread": 0.8,
                  "speed": 0.05}],
        "rise": [{"t": 0.2, "sound": "minecraft:block.gravel.break", "volume": 4.0, "pitch": 0.4},
                 {"t": [0.4, 2.6], "every": 0.1, "particle": P + "crest_dust", "from": "crown", "count": 4,
                  "spread": 1.0, "speed": 0.08},
                 {"t": 4.2, "sound": "minecraft:entity.ravager.roar", "volume": 3.0, "pitch": 0.5}],
        "crown_open": [{"t": 0.0, "sound": "minecraft:block.piston.extend", "volume": 2.5, "pitch": 0.5},
                       {"t": [0.2, 1.0], "every": 0.1, "particle": P + "lens_beam", "from": "eye", "count": 1,
                        "spread": 0.05},
                       {"t": [0.4, 1.0], "every": 0.1, "particle": P + "coupling_spark", "from": "vents",
                        "count": 2, "spread": 0.2}],
        "bite": [{"t": 0.45, "sound": "minecraft:block.anvil.land", "volume": 2.5, "pitch": 0.6},
                 {"t": 0.45, "particle": P + "spoil", "from": "crown", "count": 16, "spread": 0.6, "speed": 0.2}],
        "rear": [{"t": 0.1, "sound": "minecraft:block.piston.contract", "volume": 2.5, "pitch": 0.4}],
        "slam": [{"t": 0.5, "sound": "minecraft:entity.generic.explode", "volume": 2.0, "pitch": 0.6},
                 {"t": 0.5, "particle": P + "crest_dust", "bone": "root", "ground": 1, "ring": 2.5, "count": 40,
                  "speed": 0.2, "up": 0.1}],
        "death": [{"t": [0.0, 8.0], "every": 0.5, "particle": P + "coupling_spark", "from": "vents", "count": 3,
                   "spread": 0.3},
                  {"t": 8.0, "sound": "minecraft:block.anvil.destroy", "volume": 3.0, "pitch": 0.5}],
    },
}

CAR_EFFECTS = {
    "_doc": "What a Hundredcar car's clips throw off (anim_fx.py bakes it in; BossFx plays it on the car's controller "
            "once the cars are drawn, #3078). Its own particles, exile_frontier:hundredcar/<name>. The lid's clank and "
            "the spoil it tips, the cutter unfolding into a crown, the stall's lurch and the burnout's seams. Written "
            "by hundredcar_clips.py.",
    "points": {"lenses": {"car_lens_l": [0, 0, 0], "car_lens_r": [0, 0, 0]},
               "flanks": {"car_flank_l": [0, 0, 0], "car_flank_r": [0, 0, 0]},
               "spoil": {"car_spoil_l": [0, 0, 0], "car_spoil_r": [0, 0, 0]}},
    "clips": {
        "lid_tip": [{"t": 0.2, "sound": "minecraft:block.iron_trapdoor.open", "volume": 1.5, "pitch": 0.6,
                     "note": "the lid tips with a clank"},
                    {"t": [0.3, 1.0], "every": 0.1, "particle": P + "spoil", "from": "spoil", "count": 2,
                     "spread": 0.3, "speed": 0.06, "up": 0.08},
                    {"t": 1.4, "sound": "minecraft:block.iron_trapdoor.close", "volume": 1.5, "pitch": 0.6}],
        "turn_out": [{"t": 0.3, "sound": "minecraft:block.piston.extend", "volume": 2.0, "pitch": 0.6,
                      "note": "the cutter unfolds"},
                     {"t": [0.3, 1.1], "every": 0.1, "particle": P + "coupling_spark", "bone": "car_cutter_folded",
                      "count": 2, "spread": 0.3, "speed": 0.08},
                     {"t": 1.1, "sound": "minecraft:block.grindstone.use", "volume": 2.0, "pitch": 0.5,
                      "note": "the new crown spins up"},
                     {"t": [1.1, 1.5], "every": 0.1, "particle": P + "spoil", "bone": "car_cutter_folded", "count": 3,
                      "spread": 0.5, "speed": 0.1}],
        "stall": [{"t": 0.15, "sound": "minecraft:block.chain.break", "volume": 2.0, "pitch": 0.5,
                   "note": "the piece lurches on its drawbar"},
                  {"t": 0.15, "particle": P + "coupling_spark", "bone": "car_drawbar", "count": 8, "spread": 0.3,
                   "speed": 0.15},
                  {"t": 0.35, "sound": "minecraft:block.iron_trapdoor.open", "volume": 1.5, "pitch": 0.5,
                   "note": "the lid bangs open"},
                  {"t": [0.35, 0.9], "every": 0.1, "particle": P + "spoil", "from": "spoil", "count": 3,
                   "spread": 0.4, "speed": 0.12, "up": 0.1},
                  {"t": 0.6, "sound": "minecraft:block.beacon.deactivate", "volume": 1.0, "pitch": 1.4,
                   "note": "the lenses go dark"}],
        "burnout": [{"t": 0.4, "sound": "minecraft:block.anvil.destroy", "volume": 1.5, "pitch": 0.6,
                     "note": "the seams split"},
                    {"t": [0.4, 1.2], "every": 0.1, "particle": P + "coupling_spark", "from": "flanks", "count": 3,
                     "spread": 0.4, "speed": 0.12},
                    {"t": [0.6, 1.9], "every": 0.15, "particle": P + "spoil", "bone": "car_body", "count": 3,
                     "spread": 0.6, "speed": 0.05, "up": 0.06},
                    {"t": 1.2, "sound": "minecraft:block.fire.extinguish", "volume": 1.5, "pitch": 0.6},
                    {"t": 1.2, "particle": P + "lens_beam", "from": "lenses", "count": 2, "spread": 0.1,
                     "speed": 0.02}],
    },
}

import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)


def finishers(clips: dict) -> tuple[dict, dict]:
    """The Overrun as its own four beats (no Java finisher yet, #3078; #3157): rearing (the mark), the cars coming over
    them (the seize, held), the crash down (the kill) and, broken, the stagger's recoil."""
    return fin.chain(clips, mark=("overrun", 0.0, 0.4), seize=("overrun", 0.4, 0.9), kill=("overrun", 0.9, 1.4),
                     kill_impact=1.3, release=fin.at(clips["stagger"], 0.3), broken=("stagger", 0.0, 1.0),
                     labels=("reared over them", "the cars come down"))


def main() -> None:
    made, windows = finishers(CHOREO["clips"])
    CHOREO["clips"].update(made)
    EFFECTS["clips"] = fin.with_windows(EFFECTS["clips"], windows)
    for name, data in (("hundredcar.choreo.json", CHOREO), ("hundredcar.effects.json", EFFECTS),
                       ("hundredcar_car.choreo.json", CAR_CHOREO), ("hundredcar_car.effects.json", CAR_EFFECTS)):
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
