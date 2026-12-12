"""Takes the torches off the eaves of the converted town houses (Ian, 2026-12-12: "This house is ugly").

Millénaire's plans light a house's outside with wall torches stuck high on its walls, under and beside the roof; in our
blocks they read as a ring of sticks poking out of the eaves. This drops every wall torch that is outside the house
(reached from the plan's edge through open cells on its own layer), at least EAVE blocks over the plan's floor and
with a roof's stair or slab beside or just over it, in every stage of every blueprint whose category is `houses`. Torches inside rooms, by doors at head height and on the
extras and on lights kept on purpose (KEEP_LIT: towers, wells, forts) stay. Lossless: tools/structures/nbt_patch.py.

    python3 tools/command/eave_torches.py          # patches the exile-world data pack's blueprints
    python3 tools/command/eave_torches.py --check  # fails when any house still has an eave torch
"""
from __future__ import annotations

import argparse
import json
import sys
from collections import deque
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "structures"))
import nbt_patch  # noqa: E402

RES = ROOT / "datapacks" / "exile-world" / "data" / "exile_command"
EAVE = 3
# lights on purpose: towers, wells, walls and forts keep theirs
KEEP_LIT = ("tower", "well", "fort", "wall", "gate", "cesme", "lighthouse")
TORCHES = {"minecraft:wall_torch", "minecraft:torch", "minecraft:soul_wall_torch"}


def _open(t: nbt_patch.Template, pos) -> bool:
    b = t.block_at(pos)
    if b is None:
        return True
    name = b[0]
    return name in TORCHES or name.endswith(":air") or name.endswith("grass") or name.endswith("_flower")


def eave_torches(t: nbt_patch.Template) -> list[tuple[int, int, int]]:
    sx, sy, sz = (int(v) for v in t.size())
    out = []
    by_layer: dict[int, list] = {}
    for pos, name, _ in t.where(["minecraft:wall_torch", "minecraft:soul_wall_torch"]):
        if pos[1] >= EAVE:
            by_layer.setdefault(pos[1], []).append(tuple(pos))
    for y, torches in by_layer.items():
        seen = set()
        q = deque()
        for x in range(sx):
            for z in range(sz):
                if (x in (0, sx - 1) or z in (0, sz - 1)) and _open(t, (x, y, z)):
                    seen.add((x, z))
                    q.append((x, z))
        while q:
            x, z = q.popleft()
            for nx, nz in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
                if 0 <= nx < sx and 0 <= nz < sz and (nx, nz) not in seen and _open(t, (nx, y, nz)):
                    seen.add((nx, nz))
                    q.append((nx, nz))
        out += [p for p in torches if (p[0], p[2]) in seen and _under_roof(t, p)]
    return sorted(out)


def _under_roof(t: nbt_patch.Template, pos) -> bool:
    """A roof's stair or slab beside it or just over it: the torch is tucked into the eaves."""
    x, y, z = pos
    for dy in (0, 1):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                b = t.block_at((x + dx, y + dy, z + dz))
                if b and (b[0].endswith("_stairs") or b[0].endswith("_slab")):
                    return True
    return False


def structures():
    for bp in sorted(RES.glob("command_blueprints/*/*.json")):
        data = json.loads(bp.read_text())
        if data.get("category") != "houses" or any(w in data.get("id", bp.stem) for w in KEEP_LIT):
            continue
        for v in data.get("variants", []):
            for s in v.get("stages", []):
                ns, path = s["structure"].split(":", 1)
                f = ROOT / "datapacks" / "exile-world" / "data" / ns / "structure" / f"{path}.nbt"
                if f.exists():
                    yield f


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args(argv)
    total, files = 0, 0
    for f in structures():
        t = nbt_patch.Template.load(f)
        found = eave_torches(t)
        if not found:
            continue
        total += len(found)
        files += 1
        if args.check:
            print(f"{f.relative_to(ROOT)}: {len(found)} eave torch(es)")
            continue
        for p in found:
            t.clear(p)
        t.save(f)
    print(f"{'found' if args.check else 'took'} {total} eave torches off {files} house stage(s)")
    return 1 if args.check and total else 0


if __name__ == "__main__":
    raise SystemExit(main())
