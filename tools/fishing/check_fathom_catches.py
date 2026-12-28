#!/usr/bin/env python3
"""Validate shipped Fathom fish conditions, item evidence and Fishing gates without a game."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WILD = ROOT / 'mods/exile-wilderness/src/main/resources/data'
CORE = ROOT / 'mods/exile-core/src/main/resources/data'
TIDE = ROOT / 'mods/tide/src/generated-1.21.1/resources/data/tide/fishing/fish/underground'
TAGS = CORE / 'exile_core/tags/item/fishing'
LEVELS = {'river': 1, 'cave': 10, 'sky': 20, 'sea': 30, 'lava': 60,
          'night_storm': 75, 'void': 90, 'legendary': 99}
FISH = [
    (WILD / 'tide/fishing/fish/underground/deep_grouper.json', 'tide:deep_grouper', 'fathom', 10),
    (WILD / 'tide/fishing/fish/underground/abyss_angler.json', 'tide:abyss_angler', 'abyssal_plain', 10),
    (CORE / 'alexscaves/fishing/fish/saltwater/tripodfish.json', 'alexscaves:tripodfish', 'hadal_trench', 30),
]


def read(path):
    return json.loads(path.read_text())


def matches(condition, *, dimension, biome, nearby, y, water=True):
    kind = condition['type']
    args = dict(dimension=dimension, biome=biome, nearby=nearby, y=y, water=water)
    if kind == 'tide:either':
        return matches(condition['a'], **args) or matches(condition['b'], **args)
    if kind == 'tide:exact_biome':
        return biome in condition['biomes']
    if kind == 'tide:found_in':
        return any(b in condition['biomes'] for b in (biome, nearby))
    if kind == 'tide:saltwater':
        return biome in {'alexscaves:abyssal_chasm', 'exile_wilderness:hadal_trench'}
    if kind == 'tide:dimension':
        return dimension in condition['dimensions']
    if kind == 'tide:fluid':
        return water and condition['fluid'] == 'water'
    if kind == 'tide:below':
        return y < condition['y']
    raise AssertionError(f'Unsupported condition {kind}')


def reachable(conditions, dimension, biome, y, water=True, nearby='minecraft:ocean'):
    return all(matches(c, dimension=dimension, biome=biome, nearby=nearby, y=y, water=water) for c in conditions)


def main():
    registry = (ROOT / 'mods/tide/src/main/java/com/li64/tide/registries/TideFish.java').read_text()
    rules = (ROOT / 'libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/FishingRules.java').read_text()
    for tag, level in LEVELS.items():
        assert f'{tag.upper()}("{tag}", {level},' in rules, (tag, level)
    for path, item, zone, expected_level in FISH:
        entry = read(path)
        assert entry['fish'] == item and entry['selection_weight'] > 0
        progression_file = 'fishing.json' if item.startswith('tide:') else 'depths.json'
        progression = read(CORE / 'exile_core/exile/progression' / progression_file)['entries']
        row = next(e for e in progression if e['id'] == item)
        assert row['change'] in {'keep', 'gate', 'recipe', 'retag', 'config', 'loot'} and row['act'] >= 0, (item, row)
        if item.startswith('tide:'):
            name = item.split(':')[1]
            original = read(TIDE / (name + '.json'))
            assert f'new Builder("{name}")' in registry
            assert entry['bucket'] == original['bucket']
        else:
            assert entry['associated_mods'] == ['alexscaves']
            assert (ROOT / 'pack/mods/alexs-caves-continued.pw.toml').is_file()
        tags = [tag for tag in LEVELS if (TAGS / (tag + '.json')).exists() and any(
            (v if isinstance(v, str) else v['id']) == item for v in read(TAGS / (tag + '.json'))['values'])]
        assert max((LEVELS[tag] for tag in tags), default=1) == expected_level, (item, tags)
        conditions = entry['conditions']
        original_conditions = [c['a'] if c['type'] == 'tide:either' else c for c in conditions[:-1]]
        if item.startswith('tide:'):
            assert original_conditions == original['conditions'], item
        for other in ('fathom', 'abyssal_plain', 'hadal_trench'):
            assert (WILD / 'exile_wilderness/worldgen/biome' / (other + '.json')).is_file()
            for y in (-20, -100, -500, -1020):
                # Even a nearby target biome must not stand in for the exact one.
                got = reachable(conditions, 'exile_wilderness:fathom', 'exile_wilderness:' + other, y,
                                nearby='exile_wilderness:' + zone)
                assert got == (other == zone), (item, other, y, got)
        assert not reachable(conditions, 'exile_wilderness:fathom', 'exile_wilderness:' + zone, -500, False)
        assert not reachable(conditions, 'minecraft:the_nether', 'exile_wilderness:' + zone, -500)
        for y in (-100, -20, 0, 40, 80):
            for biome in ('minecraft:ocean', 'alexscaves:abyssal_chasm'):
                args = ('minecraft:overworld', biome, y)
                assert reachable(conditions, *args) == reachable(original_conditions, *args), (item, y, biome)
        print(f'{zone}: {item}, Fishing {expected_level}+')
    assert 'EXACT_BIOME = register("exact_biome", ExactBiomeCondition.CODEC)' in (
        ROOT / 'mods/tide/src/main/java/com/li64/tide/data/fishing/conditions/FishingConditionType.java').read_text()
    exact = (ROOT / 'mods/tide/src/main/java/com/li64/tide/data/fishing/conditions/types/ExactBiomeCondition.java').read_text()
    assert 'nearestBiome()' not in exact and exact.count('exactBiome()') == 2
    # Model real line lengths against representative generated floors. Floor zones extend 64 blocks above each floor.
    for floor, zone in [(-300, 'abyssal_plain'), (-1020, 'hadal_trench')]:
        end = 63
        reached = set()
        while end > floor + 1:
            end = max(floor + 1, end - 64)
            reached.add(zone if end <= floor + 64 else 'fathom')
        assert {'fathom', zone} <= reached
    print('Exact-zone, nearby-biome, wrong dimension/fluid and overworld preservation checks passed.')


if __name__ == '__main__':
    main()
