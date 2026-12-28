"""Audit service definitions without loading Minecraft. Run with python3 -B tools/multiblocks/check_services.py."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
GLOB = 'mods/*/src/main/resources/data/*/exile/'
ORITECH = {
    'assembler_block', 'centrifuge_block', 'cooler_block', 'foundry_block', 'fragment_forge_block',
    'powered_furnace_block', 'pulverizer_block', 'refinery_block', 'refinery_module_block',
    'atomic_forge_block', 'laser_arm_block', 'pump_block', 'accelerator_controller', 'particle_collector_block',
    'deep_drill_block', 'reactor_controller', 'big_solar_panel_block', 'unstable_container', 'shrinker_block',
    *(f'machine_core_{n}' for n in range(1, 8)),
}


def audit(root, files):
    layouts, families, hand, stations = 0, set(), set(), set()
    hosts, caps, uses = set(), set(), {}
    for file in sorted(files):
        table = json.loads(file.read_text())
        groups = table['groups']
        for name, ids in groups.items():
            assert ids and len(ids) == len(set(ids)), name
            hosts.update(ids)
        for name, rule in table['assemblies'].items():
            assert rule['cap'] not in caps, name
            caps.add(rule['cap'])
            ids = {host for g in rule['groups'] for host in groups[g]}
            assert len(ids) >= 2, f'{name} needs multiple consumers'
            for host in ids:
                uses.setdefault(host, set()).add(rule['kind'])
                if host.startswith('oritech:'):
                    assert rule['kind'] in {'speed', 'efficiency'}, (name, host)
    for file in root.glob(GLOB+'multiblocks/*.json'):
        layouts += 1
        form = json.loads(file.read_text()).get('form', {})
        host = file.parents[2].name + ':' + form.get('group', file.stem)
        families.add(host)
        if form.get('process'):
            hand.add(host)
            assert uses.get(host) == {'speed'}, host
    for file in root.glob(GLOB+'station_ladders/*.json'):
        stations.update(t['station'] for t in json.loads(file.read_text())['tiers'] if t.get('station'))
    required = families | stations | {'oritech:'+block for block in ORITECH}
    assert layouts and hand and stations and caps
    assert not required - hosts, sorted(required - hosts)
    assert not families - uses.keys(), sorted(families - uses.keys())
    profiles = json.loads((root / 'mods/exile-core/src/main/resources/data/exile_core/exile/fittings/works.json').read_text())
    for host in families:
        accepts = profiles.get(host, {}).get('accepts')
        assert not accepts or uses[host] <= set(accepts), (host, uses[host], accepts)
    print(f'{layouts} layouts, {len(families)} families, {len(hand)} hand processes, '
          f'{len(stations)} ladder stations, {len(hosts)} hosts, {len(caps)} service caps')
    print('Native families with additional cap effects:', len(families & uses.keys()))
    print('All native families have an eligible assembly.')


if __name__ == '__main__':
    audit(ROOT, ROOT.glob(GLOB+'machine_services/*.json'))
