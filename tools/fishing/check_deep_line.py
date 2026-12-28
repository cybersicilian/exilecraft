#!/usr/bin/env python3
"""Static integration checks and a bounded model of deep-line edge cases (not a game test)."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / 'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/block/sea'


def scan(start, end, read):
    last = start + 1
    for y in range(start, end - 1, -1):
        value = read(y)
        if value != 'water':
            return last, value
        last = y
    return last, 'water'


def main():
    source = (JAVA / 'DeepLineItem.java').read_text()
    trace = (JAVA / 'DeepLineTrace.java').read_text()
    assert 'for (int y = start; y >= end; y--)' in trace and 'last = y;' in trace
    assert 'if (cell != Cell.WATER) return new Result(last, cell);' in trace
    seam = int(re.search(r'CROSS_DOWN = (-?\d+)', (ROOT / 'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/sea/Fathom.java').read_text()).group(1))
    length = int(re.search(r'MAX_LENGTH = (\d+)', source).group(1))
    assert 63 - length <= -1087 + 64, 'deepest floor zone must be within reach'
    assert 'y < Fathom.CROSS_DOWN' in source and 'here.getServer().getLevel(Fathom.LEVEL)' in source
    assert 'getChunkNow(x >> 4, z >> 4) == null' in source and 'DeepLineTrace.Cell.UNLOADED' in source
    assert 'SeaDeeps.share(x, z) <= Seam.OPEN_ENOUGH' in source
    assert 'y == Fathom.CROSS_DOWN - 1' in source and '!here.getFluidState(pos).is(FluidTags.WATER)' in source
    visited = []
    assert scan(seam + 2, seam - 3, lambda y: (visited.append(y), 'water')[1]) == (seam - 3, 'water')
    assert visited == list(range(seam + 2, seam - 4, -1))
    assert scan(seam + 2, seam - 3, lambda y: 'unloaded' if y == seam - 1 else 'water') == (seam, 'unloaded')
    assert scan(0, -20, lambda y: 'solid' if y == -7 else 'water') == (-6, 'solid')
    collect = source.split('private static void collect(', 1)[1].split('private static void save(', 1)[0]
    assert collect.index('usablePath(') < collect.index('clear(line)') < collect.index('NightLines.roll(params)')
    assert collect.count('NightLines.roll(params)') == 1
    cancel = source.split('if (player.isShiftKeyDown() && hit.getType() != HitResult.Type.BLOCK)', 1)[1].split('BlockPos anchor', 1)[0]
    assert 'clear(line)' in cancel and 'NightLines.roll' not in cancel
    assert 'Fishing.recordCatch(player, catches)' in collect
    recipe = json.loads((ROOT / 'mods/exile-wilderness/src/main/resources/data/exile_wilderness/recipe/deep_line.json').read_text())
    assert recipe['result']['id'] == 'exile_wilderness:deep_line'
    ingredients = recipe['ingredients']
    assert {'item': 'tide:depth_meter'} in ingredients and {'item': 'tide:fishing_line'} in ingredients
    assert (ROOT / 'mods/tide/src/generated-1.21.1/resources/data/tide/recipe/depth_meter.json').is_file()
    assert (ROOT / 'mods/tide/src/generated-1.21.1/resources/data/tide/recipe/fishing_line.json').is_file()
    print('Static integration checks and seam, unloaded, obstruction, cancellation and one-roll model checks passed.')
    print('Java code and Minecraft lifecycle remain unexecuted; JUnit and in-game verification are still required.')


if __name__ == '__main__':
    main()
