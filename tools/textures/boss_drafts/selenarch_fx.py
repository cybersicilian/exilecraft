#!/usr/bin/env python3
"""The Selenarch's clip effects (written by ``selenarch_rig.py`` as ``selenarch.effects.json``, baked by ``anim_fx.py``):
its own particles (``boss_particles/selenarch.json``, sprites in ``selenarch.particles.txt``) and sounds on each clip's
clock, at a bone. There is no air on the Moon: dust is thrown in clean arcs and falls where it was thrown
(``regolith_arc``), nothing billows, and every sound is what a suit carries through the ground, low and muffled
(vanilla stand-ins pitched down until its own ``selenarch.*`` sounds are registered). What a blow does where it lands
(the lane, the circle, the slab, the ring of regolith) stays on the server.
"""
from __future__ import annotations

from selenarch_rig import HORN_RINGS, horn_path

OWN = "exile_frontier:selenarch/"
ARC, SPARK, RING, FROST, SHARD = (OWN + n for n in ("regolith_arc", "glass_spark", "horn_ring", "frost_breath",
                                                    "plate_shard"))
STEP_S, THUD = "minecraft:entity.goat.step", "minecraft:item.mace.smash_ground_heavy"
STONE, CHIME = "minecraft:block.basalt.fall", "minecraft:block.amethyst_block.resonate"
RAM, BLEAT = "minecraft:entity.goat.ram_impact", "minecraft:entity.goat.screaming.ambient"


def sound(t, sid: str, volume: float = 1.0, pitch: float = 0.5, note: str | None = None) -> dict:
    out = {"t": t, "sound": sid, "volume": volume, "pitch": pitch}
    if note:
        out["note"] = note
    return out


def fx(t, particle: str, src: str, **kw) -> dict:
    return {"t": t, "particle": particle, "from": src, **kw}


def thud(t, src: str = "hooves", ring: float = 2.0, count: int = 24, volume: float = 2.5) -> list[dict]:
    """A heavy landing: the airless thud and a ring of regolith thrown out in arcs."""
    return [sound(t, THUD, volume, 0.45), sound(t, STONE, volume * 0.8, 0.5),
            fx(t, ARC, src, ground=1, ring=ring, count=count, speed=0.25, up=0.28)]


def points() -> dict:
    tip_l = [round(a - b, 2) for a, b in zip(horn_path(1)[-1], horn_path(1)[0])]
    tip_r = [round(a - b, 2) for a, b in zip(horn_path(-1)[-1], horn_path(-1)[0])]
    hoof = [0, -9.5, -1]
    out = {"hooves": {f"hoof_{k}": hoof for k in ("fl", "fr", "bl", "br")},
           "fore": {"hoof_fl": hoof, "hoof_fr": hoof}, "mouth": {"jaw": [0, -1, -23]}, "nose": {"head": [0, -13, -46.5]},
           "brow": {"brow": [0, 6, -33]}, "back": {"body": [0, 34, 0]}, "horn_tips": {"horn_l": tip_l, "horn_r": tip_r},
           "tip_l": {"horn_l": tip_l}, "cracked": {"plate_3": [0, 8, 0]},
           "plates": {f"plate_{n}": [0, 8, 0] for n in range(1, 9)}}
    for k in ("fl", "fr", "bl", "br"):
        out[f"hoof_{k}"] = {f"hoof_{k}": hoof}
    for j in range(1, len(HORN_RINGS) + 1):
        out[f"ring_{j}"] = {f"horn_l_ring_{j}": [0, 0, 0], f"horn_r_ring_{j}": [0, 0, 0]}
    return out


def clips() -> dict:
    flare = [fx(1.15 + 0.04 * j, RING, f"ring_{j}", count=1) for j in range(1, len(HORN_RINGS) + 1)]
    blaze = [x for j in range(1, len(HORN_RINGS) + 1) for x in (
        fx(2.2 + 0.08 * j, RING, f"ring_{j}", count=1), sound(2.2 + 0.08 * j, CHIME, 1.2, 0.5 + 0.1 * j))]
    rings_out = [x for i, j in enumerate(range(len(HORN_RINGS), 0, -1)) for x in (
        fx(2.0 + 0.5 * i, RING, f"ring_{j}", count=1),
        sound(2.0 + 0.5 * i, "minecraft:block.amethyst_cluster.break", 1.6, 1.2 - 0.17 * i, "a ring goes out"))]
    return {
        "rise": [sound(0.6, "minecraft:block.basalt.break", 2.0, 0.5, "horn on the Lip's stone"),
                 fx([0.6, 1.6], ARC, "horn_tips", every=0.25, count=2, speed=0.08, up=0.12),
                 *thud(2.4, "fore", 1.0, 10, 2.0),
                 sound(2.8, "minecraft:block.grindstone.use", 2.0, 0.4, "it hauls itself up"),
                 fx([2.8, 3.8], ARC, "hooves", every=0.2, count=3, speed=0.1, up=0.15),
                 *thud(4.0, "hooves", 1.6, 18, 2.2),
                 fx([4.2, 5.6], ARC, "plates", every=0.1, count=1, speed=0.14, up=0.24, note="the dust shaken off"),
                 sound(5.6, BLEAT, 2.5, 0.5, "a bleat two octaves down"),
                 fx(5.6, FROST, "mouth", count=4, speed=0.04, dir=[0, 0.1, -1])],
        "idle_braced": [fx(1.9, FROST, "mouth", count=3, speed=0.04, dir=[0, 0.05, -1], note="breath on the cold"),
                        fx(1.95, FROST, "cracked", count=2, up=0.02, spread=0.3, note="and out of a cracked plate"),
                        sound(1.9, "minecraft:block.powder_snow.step", 0.6, 0.5)],
        "walk": [x for leg, at in (("fl", 1.0), ("br", 1.0), ("fr", 0.0), ("bl", 0.0)) for x in (
            sound(at, STEP_S, 1.4, 0.4), fx(at, ARC, f"hoof_{leg}", ground=1, ring=0.6, count=4, speed=0.08, up=0.12))],
        "charge_windup": [sound(0.0, "minecraft:entity.goat.prepare_ram", 2.4, 0.5, "it rears"),
                          *[x for at in (0.78, 1.0) for x in (
                              sound(at, "minecraft:block.basalt.step", 2.0, 0.45, "a paw"),
                              fx(at, ARC, "hoof_fl", count=6, speed=0.2, dir=[0, 0.6, 1]))],
                          *flare, sound(1.15, CHIME, 1.6, 0.6, "the horns flare"),
                          fx(1.3, FROST, "mouth", count=4, speed=0.06, dir=[0, -0.2, -1])],
        "charge": [sound(0.0, STEP_S, 2.0, 0.35, "the fore hooves land"), sound(0.12, STEP_S, 2.0, 0.32),
                   fx(0.0, ARC, "fore", ground=1, count=3, speed=0.12, up=0.18),
                   fx(0.12, ARC, "hoof_bl", ground=1, count=3, speed=0.12, up=0.2),
                   fx(0.12, ARC, "hoof_br", ground=1, count=3, speed=0.12, up=0.2)],
        "skid": [sound(0.0, "minecraft:block.grindstone.use", 2.4, 0.7, "a glassy scrape"),
                 sound(0.1, "minecraft:block.amethyst_block.chime", 2.0, 0.6),
                 sound(0.35, "minecraft:block.amethyst_block.chime", 1.6, 0.5),
                 fx([0.0, 0.8], SPARK, "hooves", every=0.05, count=2, speed=0.18, up=0.1),
                 fx([0.0, 0.6], ARC, "fore", every=0.1, count=3, speed=0.2, dir=[0, 0.5, -1])],
        "bound_windup": [fx([1.2, 1.7], ARC, "hooves", every=0.1, count=1, speed=0.04, up=0.05),
                         sound(1.2, "minecraft:block.basalt.step", 1.6, 0.4),
                         sound(1.9, "minecraft:entity.goat.long_jump", 2.6, 0.5, "it springs"),
                         fx(2.0, ARC, "hooves", ground=1, ring=1.5, count=24, speed=0.2, up=0.3)],
        "bound": [fx([0.0, 1.6], ARC, "back", every=0.4, count=1, spread=1.2, up=0.02)],
        "land": [*thud(0.0, "hooves", 3.0, 48, 3.0), fx(0.02, SHARD, "plates", count=1, speed=0.12, up=0.2)],
        "hook": [sound(0.0, "minecraft:entity.goat.screaming.prepare_ram", 1.6, 0.5),
                 fx([0.8, 1.0], SPARK, "tip_l", every=0.04, count=2, speed=0.05, note="the horn's arc"),
                 sound(0.9, RAM, 2.4, 0.6, "the horn passes"),
                 fx(0.9, ARC, "tip_l", count=10, speed=0.2, up=0.2)],
        "toss": [sound(0.55, "minecraft:block.basalt.break", 2.4, 0.6, "horns into the regolith"),
                 fx(0.55, ARC, "brow", ground=1, ring=1.0, count=16, speed=0.15, up=0.2),
                 fx([0.6, 0.85], ARC, "horn_tips", every=0.08, count=3, speed=0.1, up=0.15),
                 sound(1.3, RAM, 2.4, 0.5, "the fling"),
                 fx(1.3, ARC, "brow", count=22, speed=0.35, dir=[0, 0.8, -1])],
        "fall": [sound(0.0, "minecraft:entity.ravager.roar", 1.6, 0.5, "a long fading groan"),
                 fx([0.4, 5.2], FROST, "mouth", every=1.2, count=2, speed=0.03),
                 fx([0.2, 5.8], SHARD, "plates", every=0.8, count=1, speed=0.05)],
        "fallen": [*thud(0.0, "back", 4.0, 60, 3.5), sound(0.0, "minecraft:block.calcite.break", 3.0, 0.5,
                                                            "a plate bursts"),
                   fx(0.02, SHARD, "back", count=14, speed=0.3, up=0.25),
                   fx(0.95, ARC, "back", count=8, speed=0.1, up=0.15)],
        "return_windup": [fx([0.3, 1.1], ARC, "hooves", every=0.2, count=2, speed=0.12, up=0.15),
                          sound(0.3, "minecraft:block.basalt.step", 2.0, 0.4, "it scrambles up"),
                          *thud(1.2, "hooves", 1.2, 12, 2.0), *blaze,
                          sound(2.4, "minecraft:block.beacon.power_select", 2.0, 0.5, "the horns blaze"),
                          fx(3.0, ARC, "hooves", ground=1, ring=1.8, count=30, speed=0.22, up=0.32),
                          sound(2.9, "minecraft:entity.goat.long_jump", 2.8, 0.45)],
        "death": [sound(0.4, "minecraft:entity.sheep.ambient", 2.0, 0.5, "the last bleat"),
                  *thud(1.6, "fore", 1.4, 16, 2.4), *rings_out, *thud(3.4, "back", 2.4, 30, 3.0),
                  fx(4.6, FROST, "mouth", count=5, speed=0.03, note="its last breath, onto the star"),
                  sound(4.8, "minecraft:block.beacon.deactivate", 2.0, 0.5)],
        "hoof_pin": [sound(0.0, "minecraft:entity.goat.screaming.prepare_ram", 2.0, 0.5, "it rears"),
                     *thud(1.1, "hoof_fl", 1.2, 24, 2.6),
                     fx([1.3, 2.9], ARC, "hoof_fl", every=0.2, count=2, speed=0.1, up=0.12, note="it grinds"),
                     {**sound([1.3, 2.7], "minecraft:block.basalt.step", 1.4, 0.4), "every": 0.35},
                     fx([1.2, 2.8], FROST, "mouth", every=0.5, count=2, speed=0.04, dir=[0, -0.3, -1]),
                     *thud(3.0, "hoof_fl", 1.4, 20, 2.8)],
    }


def effects() -> dict:
    return {"_doc": "What each Selenarch clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it). Its own particles, exile_frontier:selenarch/<name> (boss_particles/selenarch.json). "
                    "The server keeps what lands. Written by selenarch_rig.py from selenarch_fx.py. Seconds; points "
                    "are model pixels from each bone's pivot, in the bone's frame.",
            "points": points(), "clips": clips()}
