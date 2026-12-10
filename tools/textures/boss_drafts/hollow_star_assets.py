#!/usr/bin/env python3
"""Write the Hollow Star into Exile Frontier and check it, through the boss pipeline.

    python3 tools/textures/boss_drafts/hollow_star_assets.py write      paint, bake and write (bosses.py --only hollow_star)
    python3 tools/textures/boss_drafts/hollow_star_assets.py check      boss_checks.py --only hollow_star
    python3 tools/textures/boss_drafts/hollow_star_assets.py particles  boss_particles.py draw hollow_star, then check

As ``selenarch_assets.py`` does, this lends the painter the Star's rows (``hollow_star_rig.BASE``, ``CALM``,
``SWATCH``) and ``bosses.py`` / ``boss_checks.py`` theirs where the shared tables don't carry them yet. Its ramps
(nullium, nullium_inner, hoard_light, force_*) are in ``palette.json``.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)

MODEL = "hollow_star"
MODELS = ["hollow_star", "hoard_star"]
FORCES = ("motion", "heat", "current", "light")
# Each face's four plates and its emblem crack by their own hits (a plate pops out and its star leaves; an emblem goes
# dark at three spills); the heart cracks in phase 3. The frame and caps crack with the body from two corners.
CRACKS = {"zones": [f"face_{f}_plate_{k}" for f in FORCES for k in range(4)] + [f"face_{f}_emblem" for f in FORCES]
          + ["heart"], "origins": ["beam_v_0", "beam_v_2", "cap_top_0"]}
NOT_LIMBS: dict[str, str] = {}


def lend(pipeline: bool = True) -> None:
    import skin
    from hollow_star_rig import BASE, CALM, SWATCH
    for table, rows in ((skin.BASE, BASE), (skin.CALM, CALM), (skin.SWATCH, SWATCH)):
        for k, v in rows.items():
            table.setdefault(k, v)
    if not pipeline:
        return
    import bosses
    bosses.BOSSES.setdefault(MODEL, MODELS)
    bosses.CRACKS.setdefault(MODEL, CRACKS)
    # The frame's beams turn about the heart, so the self-collision pass would swing a whole edge of the shell to clear
    # a face hinged on it or a plate seated in it (a one-frame jolt). The faces hinge on the frame's edge and the plates
    # sit in its window by design: the clips that open, seat or blow them out stay as drafted.
    bosses.UNCLIP_SKIP.setdefault(MODEL, set()).update(
        {"opening", "wake", "death"} | {f"plate_break_{f}_{k}" for f in ("motion", "heat", "current", "light")
                                         for k in range(4)})
    import boss_checks
    boss_checks.NOT_LIMBS.setdefault(MODEL, NOT_LIMBS)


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
        sys.argv = [sys.argv[0], "--only", MODEL, *sys.argv[2:]]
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
