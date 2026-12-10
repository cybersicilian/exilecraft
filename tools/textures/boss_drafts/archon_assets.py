#!/usr/bin/env python3
"""Write the Archon into Exile Frontier and check him, through the boss pipeline.

    python3 tools/textures/boss_drafts/archon_assets.py write      paint, bake and write (bosses.py --only archon)
    python3 tools/textures/boss_drafts/archon_assets.py check      boss_checks.py --only archon
    python3 tools/textures/boss_drafts/archon_assets.py particles  boss_particles.py draw archon, then check

As ``selenarch_assets.py`` does, this lends the painter his rows and ``bosses.py`` / ``boss_checks.py`` theirs where
the shared tables don't carry them yet. ChatGPT's draft (``archon_build.py``: ``archon.geo.json``, its materials and
idle) stands as drawn; ``archon_clips.py`` writes his choreography and effects.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)

MODEL = "archon"
MODELS = ["archon"]
# The shell (the twelfth pod's inner casing) comes off in Iteration One; its glass wings crack under blows; the
# breather is his head's weak plate. His limbs go to Exile Core's limbs, not to breaks.
CRACKS = {"zones": ["shell", "left_wing", "right_wing", "head"], "origins": ["shell", "body"]}
NOT_LIMBS = {"left_arm": "his arms are Exile Core limbs: struck, never broken off",
             "right_arm": "his arms are Exile Core limbs: struck, never broken off",
             "left_leg": "a leg is a limb he walks on; it is struck, never broken off",
             "right_leg": "a leg is a limb he walks on; it is struck, never broken off"}
BASE = {"coat_black": 0.45, "coat_lining": 0.5, "rime": 0.75}
CALM = {"coat_black": 0.5}
SWATCH = {"coat_black": "soot_wool", "coat_lining": "felted_wool", "rime": "storm_glass"}


def lend(pipeline: bool = True) -> None:
    import skin
    for table, rows in ((skin.BASE, BASE), (skin.CALM, CALM), (skin.SWATCH, SWATCH)):
        for k, v in rows.items():
            table.setdefault(k, v)
    if not pipeline:
        return
    import bosses
    bosses.BOSSES.setdefault(MODEL, MODELS)
    bosses.CRACKS.setdefault(MODEL, CRACKS)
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
