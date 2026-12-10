#!/usr/bin/env python3
"""Write the three Echoes (and the Chord's notes) into Exile Frontier and check them, through the boss pipeline.

    python3 tools/textures/boss_drafts/echoes_assets.py write      paint, bake and write (bosses.py --only echoes)
    python3 tools/textures/boss_drafts/echoes_assets.py check      boss_checks.py --only echoes
    python3 tools/textures/boss_drafts/echoes_assets.py particles  boss_particles.py draw echoes, then check

As ``selenarch_assets.py`` does, this lends the painter the Echoes' rows and ``bosses.py`` / ``boss_checks.py``
theirs where the shared tables don't carry them yet. The four models share ``echoes.materials.json`` and
``echoes.animation.json`` (ChatGPT's idles); each has its own choreography and effects (``echoes_clips.py``).
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)

MODEL = "echoes"
MODELS = ["remembered_fall", "broken_chord", "chord_note", "first_voice"]
# Shell plates crack off; the core is each Echo's own box.
CRACKS = {
    "remembered_fall": {"zones": ["fall_shell_top", "fall_shell_bottom", "fall_shell_left", "fall_shell_right",
                                  "fall_core"], "origins": ["fall_shell_top", "fall_tail_0"]},
    "broken_chord": {"zones": ["chord_plate_n", "chord_plate_s", "chord_plate_e", "chord_plate_w", "chord_plate_up",
                               "chord_plate_down", "chord_heart"], "origins": ["chord_plate_n", "chord_plate_e"]},
    "first_voice": {"zones": ["voice_left_plate", "voice_right_plate", "voice_head"], "origins": ["voice_body"]},
    # A note of the Chord shatters when struck back at it (Hold the Chord, slice 2's ChordNoteEntity).
    "chord_note": {"zones": ["note_shaft"], "origins": ["note_shaft"]},
}
NOT_LIMBS: dict[str, str] = {}
# Nullium's light: the shell dark and calm, the stars bright.
BASE = {"starglass": 0.65, "chord_teal": 0.6, "bone_white": 0.6}
CALM = {"bone_white": 0.4}
SWATCH = {"starglass": "gilt_brass", "bone_white": "canvas", "chord_teal": "verdigris"}


def lend(pipeline: bool = True) -> None:
    import skin
    import hollow_star_rig
    for table, rows in ((skin.BASE, hollow_star_rig.BASE), (skin.CALM, hollow_star_rig.CALM),
                        (skin.SWATCH, hollow_star_rig.SWATCH)):
        for k, v in rows.items():
            table.setdefault(k, v)
    for table, rows in ((skin.BASE, BASE), (skin.CALM, CALM), (skin.SWATCH, SWATCH)):
        for k, v in rows.items():
            table.setdefault(k, v)
    if not pipeline:
        return
    import bosses
    bosses.BOSSES.setdefault(MODEL, MODELS)
    for model, spec in CRACKS.items():
        bosses.CRACKS.setdefault(model, spec)
    import boss_checks
    for model in MODELS:
        boss_checks.NOT_LIMBS.setdefault(model, NOT_LIMBS)


def main() -> int:
    what = sys.argv[1] if len(sys.argv) > 1 else "write"
    lend(what != "particles")
    if what == "write":
        import bosses
        from entity_sheet import main as run
        bosses.ONLY.append(MODEL)
        for sub in ("geo", "animations", "textures"):
            os.makedirs(os.path.join(bosses.ASSETS, sub, "entity"), exist_ok=True)
        sys.argv = sys.argv[:1] + sys.argv[2:]
        return run(bosses.__doc__, bosses.outputs)
    if what == "check":
        import boss_checks
        sys.argv = [sys.argv[0], *[a for m in MODELS for a in ("--only", m)], *sys.argv[2:]]
        return boss_checks.main()
    if what == "particles":
        import boss_particles
        boss_particles.draw([MODEL])
        spec = boss_particles.sets()[MODEL]
        found = boss_particles.problems(MODEL, spec)
        left = boss_particles.vanilla(MODEL)
        for line in found:
            print(line)
        for pid, n in left.items():
            print(f"{MODEL}: still throws {pid} ({n} entries)")
        return 1 if found or left else 0
    sys.exit(f"unknown step {what!r}: write, check or particles")


if __name__ == "__main__":
    sys.exit(main())
