#!/usr/bin/env python3
"""Offline contract check for the three Tide fish extended into the Fathom (#3686)."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'mods/exile-wilderness/src/main/resources/data'
TIDE = ROOT / 'mods/tide/src/generated-1.21.1/resources/data/tide/fishing/fish/underground'
TAGS = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/tags/item/fishing'
RULES = ROOT / 'libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/FishingRules.java'
FISH = {'deep_grouper': ('fathom', 10), 'abyss_angler': ('abyssal_plain', 10),
        'lapis_lanternfish': ('hadal_trench', 20)}
LEVELS = {'river': 1, 'cave': 10, 'sky': 20, 'sea': 30, 'lava': 60,
          'night_storm': 75, 'void': 90, 'legendary': 99}


def read(path):
    return json.loads(path.read_text())


def matches(condition, *, dimension, biome, y, water=True):
    kind = condition['type']
    if kind == 'tide:either':
        return matches(condition['a'], dimension=dimension, biome=biome, y=y, water=water) or matches(
            condition['b'], dimension=dimension, biome=biome, y=y, water=water)
    if kind == 'tide:exact_biome':
        return biome in condition['biomes']
    if kind == 'tide:dimension':
        return dimension in condition['dimensions']
    if kind == 'tide:fluid':
        return water and condition['fluid'] == 'water'
    if kind == 'tide:below':
        return y < condition['y']
    raise AssertionError(f'Unsupported condition {kind}')


def reachable(conditions, dimension, biome, y, water=True):
    return all(matches(c, dimension=dimension, biome=biome, y=y, water=water) for c in conditions)


def main():
    registry = (ROOT / 'mods/tide/src/main/java/com/li64/tide/registries/TideFish.java').read_text()
    rules = RULES.read_text()
    for tag, level in LEVELS.items():
        assert f'{tag.upper()}("{tag}", {level},' in rules, (tag, level)
    for name, (zone, expected_level) in FISH.items():
        path = DATA / 'tide/fishing/fish/underground' / (name + '.json')
        entry, original = read(path), read(TIDE / (name + '.json'))
        assert entry['fish'] == original['fish'] == 'tide:' + name
        assert f'new Builder("{name}")' in registry, name
        assert entry['selection_weight'] > 0
        tags = [tag for tag in LEVELS if (TAGS / (tag + '.json')).exists() and any(
            (v if isinstance(v, str) else v['id']) == entry['fish'] for v in read(TAGS / (tag + '.json'))['values'])]
        assert max((LEVELS[tag] for tag in tags), default=1) == expected_level, (name, tags)
        conditions = entry['conditions']
        for other in ('fathom', 'abyssal_plain', 'hadal_trench'):
            # Below every original overworld threshold: only exact biome can admit the Fathom dimension.
            got = reachable(conditions, 'exile_wilderness:fathom', 'exile_wilderness:' + other, -500)
            assert got == (other == zone), (name, other, got)
        assert not reachable(conditions, 'exile_wilderness:fathom', 'exile_wilderness:' + zone, -500, False)
        assert not reachable(conditions, 'minecraft:the_nether', 'exile_wilderness:' + zone, -500)
        for biome in ('fathom', 'abyssal_plain', 'hadal_trench'):
            assert (DATA / 'exile_wilderness/worldgen/biome' / (biome + '.json')).is_file()
        # Overworld conditions remain equivalent to the original for representative heights.
        for y in (-100, -20, 0, 40, 80):
            args = ('minecraft:overworld', 'minecraft:ocean', y)
            assert reachable(conditions, *args) == reachable(original['conditions'], *args), (name, y)
        print(f'{zone}: {entry["fish"]}, Fishing {expected_level}+')
    print('Exact-zone, wrong dimension/fluid and overworld preservation checks passed.')


if __name__ == '__main__':
    main()
