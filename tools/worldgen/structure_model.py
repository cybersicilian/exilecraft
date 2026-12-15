"""Inventory every data-driven structure and its placement from the same effective pack as structure_spread.

Run python3 tools/worldgen/structure_model.py [pack-run/server/mods] [--list]. The output
separates authored Wayworks plans, other Exile builders, and providers still needed for
their gameplay. Native structure IDs remain distinct even if a set contains alternatives.
Placement includes the original salt, spacing, exclusion zones and weights, so a replacement
can keep the same locations. Report the intended pack overrides separately from the source.
Only registered data is covered. Features that directly place blocks need their own audit.
"""
from collections import Counter, defaultdict
from pathlib import Path
import argparse
import json

from structure_spread import ROOT, Pack, World, analyse, library, vanilla_jar


def models(mods):
    run = str(mods.parent)
    pack = Pack(str(mods), vanilla_jar(run), library(run, "net/neoforged/neoforge/*/neoforge-*-universal.jar"))
    world = World(pack, [str(Path(ROOT) / 'pack/config'), str(mods.parent / 'config')])
    membership = defaultdict(list)
    for sid in sorted(pack.files['worldgen/structure_set']):
        entry = pack.entry('worldgen/structure_set', sid)
        if not entry:
            continue
        row, override = analyse(sid, entry, world)
        source = entry.obj.get('placement', {})
        placement = override[1]['placement'] if override else source
        for choice in entry.obj.get('structures', []):
            if isinstance(choice, dict) and 'structure' in choice:
                membership[choice['structure']].append({
                    'set': sid, 'weight': choice.get('weight', 1),
                    'placement': placement, 'decision': row['decision'],
                    'source': entry.source, 'source_placement': source,
                    'dimension': row.get('dimension'),
                    'disabled': placement.get('frequency', row.get('frequency')) == 0})
    for key in sorted(set(pack.files['worldgen/structure']) | membership.keys()):
        spec = pack.get('worldgen/structure', key)
        groups = membership[key]
        kind = (spec or {}).get('type', 'unresolved')
        if not spec:
            entries = pack.files['worldgen/structure'].get(key, [])
            # A compatibility pack can ship a definition gated on an absent
            # mod. An active set pointing to it still needs investigation.
            gated = entries and not any(not g['disabled'] for g in groups) and all(
                isinstance(e.obj,dict) and e.obj.get('neoforge:conditions') and not pack.present(e)
                for e in entries)
            provider = 'conditional (inactive)' if gated else 'unresolved'
        elif not groups:
            provider = 'no data set'
        elif all(g['disabled'] for g in groups):
            provider = 'disabled'
        elif kind in ('exile_wilderness:wayworks_site', 'exile_wilderness:wayworks_market') or spec.get('wayworks'):
            provider = 'Wayworks'
        elif kind.startswith('exile_'):
            provider = 'Exile builder'
        else:
            provider = 'external'
        # Ownership of the source definition is independent of who schedules
        # the set in terrace worlds. Other presets retain their own traversal.
        scheduled=provider in ('external','Wayworks','Exile builder')
        layout=('pool' if kind=='minecraft:jigsaw' else 'registered') if scheduled else None
        yield dict(id=key,type=kind,provider=provider,sets=groups,definition=spec,
                   wayworks_scheduled=scheduled,layout_family=layout)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mods', nargs='?', type=Path, default=Path(ROOT)/'pack-run/server/mods')
    parser.add_argument('--list', action='store_true')
    args = parser.parse_args()
    mods = args.mods.resolve()
    if not any(mods.glob('*.jar')):
        parser.error('Supply a staged pack mods directory')
    records = list(models(mods))
    if args.list:
        for record in records:
            print(json.dumps(record, sort_keys=True))
    else:
        print(len(records), 'structure IDs')
        print('Wayworks schedule by layout family',dict(Counter(
            r['layout_family'] for r in records if r['wayworks_scheduled'])))
        for owner, count in Counter(r['provider'] for r in records).most_common():
            kinds = {r['type'] for r in records if r['provider'] == owner}
            print(f'{owner}: {count} structures across {len(kinds)} types')
