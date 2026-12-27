"""Offline integration and adversarial checks for Warren chitin (#3685)."""
import copy
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'mods/exile-tinkers/src/main/resources/data/exile_tinkers'
def read(path): return json.loads((DATA / path).read_text())
def check(recipe, definition, traits, stats, modifier, prey):
    condition = {'type': 'neoforge:mod_loaded', 'modid': 'exile_wilderness'}
    assert recipe['neoforge:conditions'] == [condition] and definition['condition'] == condition
    assert recipe['type'] == 'tconstruct:material' and recipe['ingredient'] == {'item':'exile_wilderness:warren_chitin'}
    assert recipe['material'] == 'exile_tinkers:warren_chitin' and recipe['needed'] == recipe['value'] == 1
    assert traits['default'] == [{'level':1,'name':'exile_tinkers:trench_hunter'}]
    assert set(stats['stats']) == {'tconstruct:binding'}
    module, = modifier['modules']
    assert module['type'] == 'tconstruct:conditional_melee_damage' and module['each_level'] > 0 and not module['percent']
    assert module['target'] == {'type':'mantle:tag','tag':'exile_tinkers:trench_prey'}
    assert 'minecraft:drowned' in prey['values'] and 'minecraft:pig' not in prey['values']
    assert all(e.get('required') is False for e in prey['values'] if isinstance(e, dict))

def main():
    args = [read(p) for p in ('recipe/materials/warren_chitin.json','tinkering/materials/definition/warren_chitin.json','tinkering/materials/traits/warren_chitin.json','tinkering/materials/stats/warren_chitin.json','tinkering/modifiers/trench_hunter.json','tags/entity_type/trench_prey.json')]
    check(*args)
    for index, mutate in [(0, lambda v: v.pop('neoforge:conditions')), (4, lambda v: v['modules'][0].update(target={'type':'mantle:any'})), (5, lambda v: v['values'].append('minecraft:pig'))]:
        bad = copy.deepcopy(args); mutate(bad[index])
        try: check(*bad)
        except (AssertionError, KeyError): continue
        raise AssertionError(f'adversarial case {index} accepted')
    print('Warren material checks passed')
if __name__ == '__main__': main()
