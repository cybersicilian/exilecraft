#!/usr/bin/env python3
"""Write the Selenarch into Exile Frontier and check it, through the boss pipeline, before its rows are in the shared
tables.

    python3 tools/textures/boss_drafts/selenarch_assets.py write      paint, bake and write (bosses.py --only selenarch)
    python3 tools/textures/boss_drafts/selenarch_assets.py check      boss_checks.py --only selenarch
    python3 tools/textures/boss_drafts/selenarch_assets.py particles  boss_particles.py draw selenarch, then check

and the grounding report runs on the written files as for any boss: ``python3 tools/textures/anim.py --ground
mods/exile-frontier/.../animations/entity/selenarch.animation.json .../geo/entity/selenarch.geo.json``.

The pipeline's shared tables don't name the Selenarch yet: ``palette.json`` lacks its four ramps, ``skin.py`` its
BASE/CALM/SWATCH rows, ``bosses.py`` its BOSSES and CRACKS rows, ``boss_checks.py`` its NOT_LIMBS row. This lends
them in memory (``lend``), each only where the table has no entry of its own, so once the rows below are added there
this script and ``bosses.py --only selenarch`` write the same files and it can be retired:

- palette.json ``ramps``: ``selenarch_rig.RAMPS`` (anorthosite, hide, impact_glass, mare_basalt)
- skin.py: ``BASE.update(selenarch_rig.BASE)``, ``CALM.update(selenarch_rig.CALM)``, ``SWATCH.update(selenarch_rig.SWATCH)``
- bosses.py: ``BOSSES["selenarch"] = ["selenarch"]`` and ``CRACKS["selenarch"] = CRACKS`` (below)
- boss_checks.py: ``NOT_LIMBS["selenarch"] = NOT_LIMBS`` (below)
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)

MODEL = "selenarch"
# Its eight fleece plates (a fall breaks one) and its two horns (they chip; the left snaps in phase 3) crack by their
# own hits; the hide from the barrel, the neck and two legs, wounded, bleeding the star's teal.
CRACKS = {"zones": [f"plate_{n}" for n in range(1, 9)] + ["horn_l", "horn_r"],
          "origins": ["body", "neck", "leg_fl", "leg_br"]}
LEGS_STAY = "its legs wound and limp but never break: a stump on a quadruped this size would end the charge, the verb's window"
NOT_LIMBS = {**{f"leg_{k}": LEGS_STAY for k in ("fl", "fr", "bl", "br")},
             "tail": "a stub of fleece, not a limb the fight breaks"}


def lend(pipeline: bool = True) -> None:
    """Lend the painter its ramps and rows; with ``pipeline``, bosses.py and boss_checks.py their rows too."""
    import skin
    from selenarch_rig import BASE, CALM, RAMPS, SWATCH
    own = skin.ramps

    def ramps() -> dict:
        out = own()
        for name, hexes in RAMPS.items():
            out.setdefault(name, [(int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), 255) for c in hexes])
        return out
    skin.ramps = ramps
    for table, rows in ((skin.BASE, BASE), (skin.CALM, CALM), (skin.SWATCH, SWATCH)):
        for k, v in rows.items():
            table.setdefault(k, v)
    if not pipeline:
        return
    import bosses
    bosses.BOSSES.setdefault(MODEL, [MODEL])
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
