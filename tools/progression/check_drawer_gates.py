#!/usr/bin/env python3
"""Reject regressions in the explicit Storage Drawers Resonium recipe overrides (#76).

This checks the committed overrides, not recipes supplied by other mods or runtime rewrites.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RECIPES = ROOT / 'datapacks/exile-progression/data/storagedrawers/recipe'
WOODS = ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'bamboo', 'crimson', 'warped')
NAMES = [f'{wood}_{kind}_drawers_{count}' for wood in WOODS for kind in ('full', 'half') for count in (1, 2, 4)]
NAMES += [f'compacting_{half}drawers_{count}' for half in ('', 'half_') for count in (2, 3)]
NAMES += ['controller', 'controller_io', 'obsidian_storage_upgrade', 'copper_storage_upgrade', 'iron_storage_upgrade']


def gated(recipe):
    """A required shaped slot must use the Resonium tag, not merely declare it unused."""
    if recipe.get('type') not in ('minecraft:crafting_shaped', 'exile_core:shaped'):
        return False
    used = set(''.join(recipe.get('pattern', [])))
    return any(symbol in used and ingredient == {'tag': 'c:dusts/resonium'}
               for symbol, ingredient in recipe.get('key', {}).items())


def main():
    failures = []
    for name in NAMES:
        path = RECIPES / f'{name}.json'
        try:
            recipe = json.loads(path.read_text())
            if not gated(recipe):
                failures.append(f'{path}: missing required Resonium slot')
        except (OSError, ValueError) as exc:
            failures.append(f'{path}: {exc}')
    if failures:
        print('\n'.join(failures))
        return 1
    print(f'{len(NAMES)} Storage Drawers overrides require Resonium')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
