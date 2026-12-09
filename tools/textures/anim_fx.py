#!/usr/bin/env python3
"""Bake a model's clip-timed effects into GeckoLib's particle and sound keyframes.

Effects live beside the choreography, in ``boss_drafts/<model>.effects.json``, so the clip and what it throws off are
authored on the same clock::

    {"points": {"maul": {"maul_fissures": [0, 0, 0]},
                "flues": {"flue_1": [0, 18, 0], "flue_2": [0, 18, 0], "flue_centre": [0, 24, 0]}},
     "clips": {"maul_slam": [
        {"t": 0.82, "sound": "minecraft:entity.player.attack.sweep", "volume": 2.0, "pitch": 0.5},
        {"t": [0.1, 0.8], "every": 0.1, "particle": "minecraft:small_flame", "from": "maul", "count": 2, "spread": 0.3},
        {"t": 0.95, "particle": "minecraft:block{block_state:\\"minecraft:magma_block\\"}", "from": "maul",
         "ground": 1, "ring": 1.4, "count": 28, "speed": 0.25, "up": 0.12}]}}

``t`` is seconds into the clip, or beats when the choreography's clip gives ``"bpm"`` (as its keys are); a pair
``[start, end]`` with ``every`` repeats the effect along that span. A sound is GeckoLib's ``id|volume|pitch``, heard at
the boss. A particle is a ``/particle`` argument (any particle type, options in braces), spawned ``count`` times at
``bone``'s pivot (plus ``at``, model pixels in the bone's own frame, as the geo's axes), so it follows the bone through
the clip; ``from`` names one of the file's ``points`` instead (bones with their ``at``), one keyframe each. Then
``spread`` blocks of scatter, ``speed`` blocks a tick of random drift (or, with ``dir``, a direction in the bone's
own frame as the geo's axes, thrown that way: a jet out of a door), ``up`` blocks a tick upward,
``ring`` a ground circle of that radius thrown outward at ``speed`` (negative draws it in), ``ground`` 1 to drop it to
the boss's feet. GeckoLib carries these as the keyframe's ``pre_effect_script`` (``v.count = 28; ...``); the mod's
``BossFx`` reads them. Keyframes that share a time are spaced 0.1 ms apart, since GeckoLib keys them by time.
"""
from __future__ import annotations

import re

PARAMS = ("count", "spread", "speed", "up", "ring", "ground")
"""Particle settings, in the order the script lists them."""
FIELDS = {"t", "every", "particle", "bone", "at", "from", "dir", "sound", "volume", "pitch", "note", *PARAMS}
PARTICLE = re.compile(r"^[a-z0-9_.-]+:[a-z0-9_./-]+(\{.*\})?$")
SOUND = re.compile(r"^[a-z0-9_.-]+:[a-z0-9_./-]+$")


def _times(entry: dict, scale: float) -> list[float]:
    t = entry["t"]
    if isinstance(t, list):
        start, end = t
        step = entry.get("every")
        if not step or step <= 0:
            raise SystemExit(f"a span needs a positive 'every': {entry}")
        n = int((end - start) / step + 1e-6)
        return [(start + i * step) * scale for i in range(n + 1)]
    if "every" in entry:
        raise SystemExit(f"'every' needs a [from, to] span: {entry}")
    return [t * scale]


def _put(frames: dict[str, dict], t: float, frame: dict) -> None:
    key = f"{t:.4f}"
    while key in frames:  # GeckoLib keys keyframes by time: a second effect on the same tick goes 0.1 ms later
        t += 0.0001
        key = f"{t:.4f}"
    frames[key] = frame


def _num(v: float) -> str:
    return f"{v:g}"


def particle_frames(entry: dict, bones: set[str], points: dict[str, dict[str, list[float]]]) -> list[dict]:
    """An entry's particle keyframes, one a bone: the particle, the bone and its settings as GeckoLib's script."""
    effect = entry["particle"]
    if not PARTICLE.match(effect):
        raise SystemExit(f"not a /particle argument: {effect!r}")
    if "from" in entry:
        if "bone" in entry or "at" in entry or entry["from"] not in points:
            raise SystemExit(f"'from' names one of the file's points, alone: {entry}")
        where = points[entry["from"]]
    else:
        where = {entry.get("bone", ""): entry.get("at", [0, 0, 0])}
    frames = []
    for bone, at in where.items():
        if bone not in bones:
            raise SystemExit(f"effect on a bone the model hasn't: {bone!r}")
        script = [f"v.{p} = {_num(entry[p])};" for p in PARAMS if p in entry]
        script += [f"v.{axis} = {_num(v)};" for axis, v in zip(("ox", "oy", "oz"), at) if v]
        script += [f"v.{axis} = {_num(v)};" for axis, v in zip(("dx", "dy", "dz"), entry.get("dir", [])) if v]
        frames.append({"effect": effect, "locator": bone, "pre_effect_script": " ".join(script)})
    return frames


def sound_frame(entry: dict) -> dict:
    """One sound keyframe, as GeckoLib's id|volume|pitch."""
    sound = entry["sound"]
    if not SOUND.match(sound):
        raise SystemExit(f"not a sound id: {sound!r}")
    return {"effect": f"{sound}|{_num(entry.get('volume', 1.0))}|{_num(entry.get('pitch', 1.0))}"}


def bake_effects(clips: dict[str, dict], effects: dict, model: str, bones: set[str],
                 bpm: dict[str, float]) -> dict[str, dict]:
    """The baked clips with each one's effects as GeckoLib keyframes (``animation.<model>.<clip>`` keys)."""
    out = dict(clips)
    points = effects.get("points", {})
    for name, entries in effects.get("clips", {}).items():
        key = f"animation.{model}.{name}"
        if key not in out:
            raise SystemExit(f"effects for a clip {model} hasn't: {name}")
        clip = dict(out[key])
        scale = 60.0 / bpm[name] if name in bpm else 1.0
        particles: dict[str, dict] = {}
        sounds: dict[str, dict] = {}
        for entry in entries:
            if unknown := set(entry) - FIELDS:
                raise SystemExit(f"{name}: unknown effect fields {sorted(unknown)}")
            if ("particle" in entry) == ("sound" in entry):
                raise SystemExit(f"{name}: an effect is one particle or one sound: {entry}")
            frames = particle_frames(entry, bones, points) if "particle" in entry else [sound_frame(entry)]
            for t in _times(entry, scale):
                if t > clip["animation_length"] + 1e-6:
                    raise SystemExit(f"{name}: effect at {t:.2f} s, after the clip ends")
                for frame in frames:
                    _put(particles if "particle" in entry else sounds, t, frame)
        for field, frames in (("particle_effects", particles), ("sound_effects", sounds)):
            if frames:
                clip[field] = dict(sorted(frames.items(), key=lambda kv: float(kv[0])))
        out[key] = clip
    return out
