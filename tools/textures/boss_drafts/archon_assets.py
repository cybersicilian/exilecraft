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
# The shell (the twelfth pod's inner casing) comes off in Iteration One; its glass wings crack off under blows; the
# breather is his head's weak plate. His left forearm breaks to a stump, the Long Fork snaps in his fist, and each shin
# breaks at the knee (kneel.py's clips take him down on it). His upper arms, thighs and fork arm are struck, never
# broken off: what breaks below them is the limb.
CRACKS = {"zones": ["shell", "left_wing", "right_wing", "head", "left_forearm", "fork", "left_shin", "right_shin"],
          "origins": ["shell", "body"]}
NOT_LIMBS = {"left_arm": "his upper arm is struck, never broken off: his left forearm breaks below it",
             "right_arm": "his fork arm is struck, never broken off: the Long Fork it holds breaks instead",
             "right_forearm": "his fork arm is struck, never broken off: the Long Fork it holds breaks instead",
             "right_hand": "his fork hand holds the Long Fork, which breaks instead",
             "left_leg": "a thigh is struck, never broken off: the shin below breaks at the knee",
             "right_leg": "a thigh is struck, never broken off: the shin below breaks at the knee"}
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
    # His coat tail is cloth cut from the coat's own wool: it hangs behind his calves and brushes them in every
    # stride and kneel. Counted as a body, it made the unclip pass turn both legs off their planted feet (#3151).
    bosses.CLOTH.setdefault(MODEL, ["coat_tail"])
    # His knee clips are solved onto the floor (kneel.py), as the other bipeds' are: a limb turned clear would lift a
    # crutch hand or slide a planted one.
    bosses.UNCLIP_SKIP.setdefault(MODEL, set()).update(
        f"{c}_{s}" for c in ("kneel", "hobble", "brace", "crutch") for s in ("left", "right"))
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
