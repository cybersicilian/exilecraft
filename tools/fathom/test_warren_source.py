"""Offline check of the Warren's guaranteed material source."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WILD = ROOT / 'mods/exile-wilderness/src/main'

def check(table):
    pools = table['pools']
    matches = [p for p in pools if any(e.get('name') == 'exile_wilderness:warren_chitin' for e in p['entries'])]
    assert len(matches) == 1
    pool = matches[0]
    assert pool['rolls'] == 1 and len(pool['entries']) == 1
    entry = pool['entries'][0]
    assert entry['type'] == 'minecraft:item' and not entry.get('conditions')
    count = entry['functions'][0]['count']
    assert count['min'] >= 4 and count['max'] >= count['min']

if __name__ == '__main__':
    table = json.loads((WILD / 'resources/data/exile_wilderness/loot_table/chests/biome_deep_one_warren.json').read_text())
    check(table)
    bad = json.loads(json.dumps(table)); bad['pools'][-1]['entries'][0]['conditions'] = [{'condition': 'minecraft:random_chance', 'chance': 0}]
    try:
        check(bad)
    except AssertionError:
        pass
    else:
        raise AssertionError('conditional source accepted')
    assert 'WarrenFinds.bootstrap()' in (WILD / 'java/com/cybersicilian/exile_wilderness/ExileWilderness.java').read_text()
    assert 'loot("deep_one_warren")' in (WILD / 'java/com/cybersicilian/exile_wilderness/world/landmark/FathomLandmarks.java').read_text()
    print('Warren source checks passed')
