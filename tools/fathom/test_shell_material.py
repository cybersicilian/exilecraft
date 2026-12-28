"""Offline contracts for the optional living-shell Tinkers material (#3685)."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / 'mods/exile-tinkers/src/main/resources'
DATA = RES / 'data/exile_tinkers'


def read(path):
    return json.loads(path.read_text())


def test_shell_contract():
    definition = read(DATA / 'tinkering/materials/definition/hold_shell.json')
    recipe = read(DATA / 'recipe/materials/hold_shell.json')
    traits = read(DATA / 'tinkering/materials/traits/hold_shell.json')
    stats = read(DATA / 'tinkering/materials/stats/hold_shell.json')
    modifier = read(DATA / 'tinkering/modifiers/shellward.json')
    condition = {'type': 'neoforge:mod_loaded', 'modid': 'exile_wilderness'}
    assert definition['condition'] == condition
    assert recipe['neoforge:conditions'] == [condition]
    assert recipe['ingredient'] == {'item': 'exile_wilderness:hold_shell'}
    assert recipe['material'] == 'exile_tinkers:hold_shell'
    assert traits['default'] == [{'level': 1, 'name': 'exile_tinkers:shellward'}]
    assert set(stats['stats']) == {'tconstruct:plating_shield'}
    predicates = modifier['modules'][0]['damage_source']['predicates']
    assert predicates == ['mantle:can_protect', {'type': 'mantle:tag', 'tag': 'minecraft:is_projectile'}]
    registration = (ROOT / 'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/block/hold/HoldBlocks.java').read_text()
    assert 'register("hold_shell"' in registration and 'registerSimpleBlockItem(SHELL)' in registration
    lang = read(RES / 'assets/exile_tinkers/lang/en_us.json')
    for key in ('material.exile_tinkers.hold_shell', 'modifier.exile_tinkers.shellward', 'modifier.exile_tinkers.shellward.description'):
        assert key in lang


if __name__ == '__main__':
    test_shell_contract()
    print('shell material contract passed')
