#!/usr/bin/env python3
"""Staggered models for rugs wider than their block, so two side by side never z-fight.

A rug drawn as one flat plane two blocks wide (centred on its block) lies on the same plane as its neighbour's where
they overlap, and flickers. Split it into its four quarters and lift each by DELTA times a number that depends on the
quarter's side in the world (east +1, south +2): wherever two neighbours overlap, one's east or south quarter meets the
other's west or north quarter, so their heights always differ. The blockstate turns the model with `y`, so each facing
gets its own model whose quarters are lifted by where they land once turned. `tools/pack-audit/zfight.py` checks the
result (a copy of the block one over along x or z must meet no face on its plane).

Writes overrides into Exile Core (which loads after the rug's mod) for each RUGS entry: a turned template per facing
and a child per texture, and the blockstate pointing at them.

    python3 tools/decor/stagger_rug.py [--run INSTANCE]
"""
from __future__ import annotations

import argparse
import json
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'mods/exile-core/src/main/resources/assets'
DEFAULT_RUN = ROOT.parent / 'fg27-build/instances/fg27-test-all'
DELTA = 0.1  # px between quarter heights: 0.00625 of a block, held by the depth buffer well past play range
TURNS = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
# namespace, blockstate, template (its single flat element is staggered), texture count
RUGS = [('dustydecorations', 'cowhide_rug', 'template_cowhide_rug', 3),
        ('dustydecorations', 'mooshroom_cowhide_rug', 'template_cowhide_rug', 2)]


def world_side(dx: float, dz: float, turn: int) -> tuple[int, int]:
    """Where a quarter whose centre lies (dx, dz) from the block's centre ends up after the blockstate's `y` turn:
    (1 if east, 1 if south). Minecraft's y=90 takes north to east: (dx, dz) -> (-dz, dx)."""
    for _ in range(turn // 90):
        dx, dz = -dz, dx
    return int(dx > 0), int(dz > 0)


def stagger(el: dict, turn: int) -> list[dict]:
    """The flat element's four quarters, each its own element lifted by where it lands in the world."""
    lo, hi = el['from'], el['to']
    assert lo[1] == hi[1], 'a flat (horizontal) element'
    mid_x, mid_z = (lo[0] + hi[0]) / 2, (lo[2] + hi[2]) / 2
    out = []
    for qx in (0, 1):
        for qz in (0, 1):
            x0, x1 = (lo[0], mid_x) if qx == 0 else (mid_x, hi[0])
            z0, z1 = (lo[2], mid_z) if qz == 0 else (mid_z, hi[2])
            east, south = world_side((x0 + x1) / 2 - 8, (z0 + z1) / 2 - 8, turn)
            y = round(lo[1] + DELTA * (east + 2 * south), 4)
            faces = {}
            for d, f in el['faces'].items():
                u0, v0, u1, v1 = f['uv']
                um, vm = (u0 + u1) / 2, (v0 + v1) / 2
                uv = [u0 if qx == 0 else um, v0 if qz == 0 else vm, um if qx == 0 else u1, vm if qz == 0 else v1]
                faces[d] = {**f, 'uv': uv}
            out.append({'from': [x0, y, z0], 'to': [x1, y, z1], 'faces': faces})
    return out


def write(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n')


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--run', type=Path, default=DEFAULT_RUN, help='instance whose mods/ hold the rugs\' jars')
    a = ap.parse_args(argv)
    jars = sorted((a.run / 'mods').glob('*.jar'))
    for ns, block, template, textures in RUGS:
        src = f'assets/{ns}/models/block/{template}.json'
        jar = next(j for j in jars if src in zipfile.ZipFile(j).namelist())
        z = zipfile.ZipFile(jar)
        (el,) = json.loads(z.read(src))['elements']
        state = json.loads(z.read(f'assets/{ns}/blockstates/{block}.json'))
        base = OUT / ns / 'models/block/staggered'
        for facing, turn in TURNS.items():
            write(base / f'{template}_{facing}.json', {'parent': f'{ns}:block/{template}', 'elements': stagger(el, turn)})
            for t in range(textures):
                write(base / f'{block}_{t}_{facing}.json', {
                    'parent': f'{ns}:block/staggered/{template}_{facing}',
                    'textures': {'0': f'{ns}:block/{block}/{t}'}})
        variants = {}
        for key, v in state['variants'].items():
            props = dict(p.split('=') for p in key.split(','))
            variants[key] = {**v, 'model': f"{ns}:block/staggered/{block}_{props['texture']}_{props['facing']}"}
        write(OUT / ns / f'blockstates/{block}.json', {'variants': variants})
        print(f'{ns}:{block}: {len(variants)} variants, {len(TURNS)} turned templates')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
