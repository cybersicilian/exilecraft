#!/usr/bin/env python3
"""A boss's finisher clips strung from its own fight clips (docs/bosses/finishers.md, #2056), for bosses whose moves
scripts write their whole choreography (the Gleam Consort, the Escapement, the Crucible Wyrm, the Arc Tyrant).

Each boss gets its own ``finisher_mark``, ``finisher_seize``, ``finisher_kill`` and ``finisher_break`` in place of the
fight clips it borrowed, every beat starting on the pose the last one ended on, so nothing pops between them:

- **mark** (held while the grip ring stands): a stretch of the wind-up the finisher grows from;
- **seize** (its last frame is the grip, held through the hold): from the mark's last pose into the grip;
- **kill** (its impact meets the kill): from the hold into the killing blow, the ``grip`` bones pinned where the seize
  left them, so the held player is never let go before the blow;
- **break** (when a break frees the player): ``release`` thrown over the hold's pose, then rest.

    made, windows = chain(clips, mark=("tell", 0, 1.1), seize=("bite", 0.3, 0.7), kill=("chew", 0, 2.0), release={...})
    clips.update(made); fx = with_windows(fx, windows)

The seize lasts ``seize[2] - seize[1]`` seconds and the kill's impact sits ``impact - kill[1]`` into it: the boss's
``BossFinisher.Clips`` row names those ticks. Effects come from the same windows of the source clips (each boss's own
particles and sounds), moved with them.
"""
from __future__ import annotations

import copy
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_grip import sample  # noqa: E402

NAMES = ("finisher_mark", "finisher_seize", "finisher_kill", "finisher_break")
Span = tuple[str, float, float]


def bones(clip: dict) -> list[str]:
    return sorted({b for k in clip.get("keys", []) for b in k.get("pose", {})})


def at(clip: dict, t: float, only: list[str] | None = None) -> dict:
    """The clip's pose at ``t``, as channels per bone."""
    return sample(clip, only or bones(clip), t)


def merge(*poses: dict) -> dict:
    """Poses laid over one another, a later bone's channels over an earlier's."""
    out: dict = {}
    for p in poses:
        for bone, v in p.items():
            out.setdefault(bone, {}).update({"rotation": list(v)} if isinstance(v, list) else copy.deepcopy(v))
    return out


def cut(clip: dict, t0: float, t1: float, start: dict | None = None) -> list[dict]:
    """The clip's keys from ``t0`` to ``t1``, retimed to start at 0 and sampled at both ends; ``start`` replaces the
    first key's pose (the pose the last beat ended on)."""
    keys = [{"t": 0.0, "pose": start if start is not None else at(clip, t0)}]
    keys += [{**copy.deepcopy(k), "t": round(k["t"] - t0, 4)} for k in clip["keys"] if t0 + 1e-6 < k["t"] < t1 - 1e-6]
    on = [k for k in clip["keys"] if abs(k["t"] - t1) < 1e-6]
    later = [k for k in clip["keys"] if k["t"] > t1 + 1e-6]
    ease = on[0].get("ease", "in_out") if on else (later[0].get("ease", "in_out") if later else "in_out")
    keys.append({"t": round(t1 - t0, 4), "ease": ease, "pose": at(clip, t1)})
    return keys


def chain(clips: dict, mark: Span, seize: Span, kill: Span, release: dict, grip: tuple[str, ...] = (),
          broken: Span | None = None, labels: tuple[str, str] = ("the grip", "the blow"),
          kill_impact: float | None = None) -> tuple[dict[str, dict], dict[str, list[Span]]]:
    """The four finisher clips and, per clip, the source windows its effects come from (``(clip, t0, t1)``)."""
    m_clip, s_clip, k_clip = clips[mark[0]], clips[seize[0]], clips[kill[0]]
    m_len, s_len, k_len = mark[2] - mark[1], seize[2] - seize[1], kill[2] - kill[1]
    made = {"finisher_mark": {"length": round(m_len, 4), "loop": "hold", "keys": cut(m_clip, mark[1], mark[2])}}
    s_keys = cut(s_clip, seize[1], seize[2], start=at(m_clip, mark[2]))
    made["finisher_seize"] = {"length": round(s_len, 4), "loop": "hold", "keys": s_keys,
                              "marks": [{"t": round(s_len, 4), "label": f"Seized: {labels[0]}"}]}
    held = s_keys[-1]["pose"]  # a bone a key leaves out stands at rest, so the seize's last key is the whole hold
    pin = {b: held[b] for b in grip if b in held}
    k_keys = cut(k_clip, kill[1], kill[2], start=held)
    k_keys = [k_keys[0]] + [{**k, "pose": merge(k["pose"], pin)} for k in k_keys[1:]]
    made["finisher_kill"] = {"length": round(k_len, 4), "loop": False, "keys": k_keys}
    if kill_impact is not None:
        made["finisher_kill"]["marks"] = [{"t": round(kill_impact - kill[1], 4), "label": f"Killed: {labels[1]}"}]
    made["finisher_break"] = {"length": 0.9, "loop": False, "keys": [
        {"t": 0.0, "pose": held}, {"t": 0.2, "ease": "out", "pose": merge(held, release)},
        {"t": 0.9, "ease": "in_out", "pose": {}}],
        "marks": [{"t": 0.2, "label": "Broken: the grip opens and the player drops"}]}
    windows = {"finisher_mark": [mark], "finisher_seize": [seize], "finisher_kill": [kill]}
    if broken:  # the break clip is 0.9 s long: a longer window would set effects after it ends
        src, t0, t1 = broken
        windows["finisher_break"] = [(src, t0, min(t1, t0 + made["finisher_break"]["length"]))]
    return made, windows


def window(entries: list[dict], t0: float, t1: float) -> list[dict]:
    """A source clip's effects from ``t0`` to ``t1``, moved to start at 0 (a range is clipped to the window)."""
    out = []
    for e in entries:
        t = e["t"]
        if isinstance(t, list):
            a, b = max(t[0], t0), min(t[1], t1)
            if a <= b:
                out.append({**e, "t": [round(a - t0, 3), round(b - t0, 3)]})
        elif t0 - 1e-6 <= t <= t1 + 1e-6:
            out.append({**e, "t": round(t - t0, 3)})
    return out


def with_windows(fx: dict[str, list[dict]], windows: dict[str, list[Span]]) -> dict[str, list[dict]]:
    """``fx`` (an effects file's clips) with the finisher clips' effects added or replaced."""
    out = {k: v for k, v in fx.items() if k not in NAMES}
    for name, spans in windows.items():
        entries = [e for src, t0, t1 in spans for e in window(fx.get(src, []), t0, t1)]
        if entries:
            out[name] = sorted(entries, key=lambda e: e["t"][0] if isinstance(e["t"], list) else e["t"])
    return out
