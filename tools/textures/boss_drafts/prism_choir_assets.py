#!/usr/bin/env python3
"""Write the Prism Choir into Exile Frontier and check it, through the boss pipeline.

    python3 tools/textures/boss_drafts/prism_choir_assets.py write      paint, bake and write (bosses.py --only prism_choir)
    python3 tools/textures/boss_drafts/prism_choir_assets.py check      boss_checks.py --only prism_choir
    python3 tools/textures/boss_drafts/prism_choir_assets.py particles  boss_particles.py draw prism_choir, then check

As ``selenarch_assets.py`` does, this lends the painter the Choir's rows (``prism_choir_rig.BASE``, ``CALM``,
``SWATCH``) where ``skin.py`` has none of its own, and ``bosses.py`` / ``boss_checks.py`` theirs where the shared
tables don't carry them yet, so the shared tables can take them later with no change to what is written. Its ramps
(prism_glass, prism_deep, tint_*) are in ``palette.json``.
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)

MODEL = "prism_choir"
# The eight bells and the heart crack by their own hits (a bell shatters only to its own returned light); the hoop
# and spokes crack with the body, from two sides and a spoke.
CRACKS = {"zones": [f"bell_{n}" for n in range(8)] + ["heart"], "origins": ["hoop_seg_0", "hoop_seg_4", "spoke_0"]}
# Nothing it has is a limb; the bells' mounts are fixings on the hoop.
NOT_LIMBS: dict[str, str] = {}


def lend(pipeline: bool = True) -> None:
    """Lend the painter its rows; with ``pipeline``, bosses.py and boss_checks.py their rows too."""
    import skin
    from prism_choir_rig import BASE, CALM, SWATCH
    for table, rows in ((skin.BASE, BASE), (skin.CALM, CALM), (skin.SWATCH, SWATCH)):
        for k, v in rows.items():
            table.setdefault(k, v)
    if not pipeline:
        return
    import bosses
    bosses.BOSSES.setdefault(MODEL, [MODEL])
    bosses.CRACKS.setdefault(MODEL, CRACKS)
    # The shatter's hoop pieces tumble about the hoop's centre and land on the floor as drafted (prism_choir_clips.py
    # ``landed``); debris passing debris as it falls is left be, where a turn clear would drive a piece under the floor.
    bosses.UNCLIP_SKIP.setdefault(MODEL, set()).add("shatter")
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
