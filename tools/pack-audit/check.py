#!/usr/bin/env python3
"""Offline source audit. Runtime registries and recipes require the game test/export audit."""
import argparse
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MANIFEST = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/exile/families/pack.json'

# The redundancy audit (design doc, 01-how-to-use-this-bible.md#redundancy-audit) as data: per job, the packwiz
# identities (file stems, not always NeoForge mod ids) of the systems the pack does not keep beside its one choice.
# Kept on purpose, so not here: JEI (the Ledger's hidden plugin source, #1758), Ars Nouveau (brought back on
# Iron's schools, 2026-11-29, #382), Sophisticated Backpacks and Chipped (approved later decisions).
FORBIDDEN = {
    'recipe viewer': ['rei', 'roughly-enough-items', 'emi'], 'block variety': ['rechiseled'],
    'power and ore processing': ['mekanism'], 'item transport': ['pipez', 'mekanism-generators'],
    'seasons': ['primal-winter', 'fabric-seasons'], 'health': ['body-health'],
    'movement': ['smart-moving'], 'maps': ['journeymap', 'xaeros-minimap', 'xaeros-world-map', 'ftb-chunks-forge'],
    'quests': ['ftb-quests', 'ftb-quests-forge'], 'chunk loading': ['ftb-chunks'],
    'settlements': ['minecolonies'], 'storage': ['sophisticated-storage', 'functional-storage'],
    'client rendering': ['embeddium', 'rubidium', 'optifine', 'sodium-options-api'],
    'dynamic light': ['lambdynamiclights'], 'server speed-ups': ['c2me'],
    'sound': ['ambient-environment', 'dynamic-surroundings'],
}

def family_gaps(data):
    gaps = []
    if data.get('version') != 1 or not data.get('families'):
        return ['invalid or empty family manifest']
    for family, spec in data['families'].items():
        required = spec.get('required', [])
        if not required or len(required) != len(set(required)):
            gaps.append(f'{family}: invalid required members')
        if not spec.get('variants'):
            gaps.append(f'{family}: no variants inventoried')
        for variant, value in spec.get('variants', {}).items():
            members = value.get('members', {})
            # A variant's own `required` (a pack wood that has only some of the family's members) replaces the family's;
            # it may name only the family's members.
            own = value.get('required', required)
            for member in own:
                if member not in required:
                    gaps.append(f'{family}/{variant}: required {member} is not a {family} member')
                elif not isinstance(members.get(member), dict) or not members[member].get('item'):
                    gaps.append(f'{family}/{variant}: unlisted {member}')
            for member in members:
                if member not in own:
                    gaps.append(f'{family}/{variant}: unexpected {member}')
    return gaps

def local_tag_gaps(data, root=ROOT):
    """Resolve source-defined item tags recursively for locally declared items."""
    tags = {}
    for path in root.glob('mods/*/src/main/resources/data/*/tags/item/**/*.json'):
        parts = path.parts[path.parts.index('data') + 1:]  # <ns>/tags/item/<path...>.json; tag paths may nest
        namespace = parts[0]
        tag = namespace + ':' + '/'.join(parts[3:]).removesuffix('.json')
        tags.setdefault(tag, []).extend(json.loads(path.read_text()).get('values', []))

    def contains(tag, item, seen):
        if tag in seen:
            return False
        seen = seen | {tag}
        return any((v == item if not v.startswith('#') else contains(v[1:], item, seen))
                   for v in tags.get(tag, []) if isinstance(v, str))

    gaps = []
    for family, spec in data['families'].items():
        for variant, value in spec.get('variants', {}).items():
            for name, member in value.get('members', {}).items():
                item = member.get('item', '')
                if item.startswith('exile_'):
                    for tag in member.get('tags', []):
                        if not contains(tag, item, set()):
                            gaps.append(f'{family}/{variant}/{name}: missing local tag {tag}')
    return gaps

def mod_gaps(mods):
    return [f'{job}: forbidden system {mod}' for job, names in FORBIDDEN.items() for mod in names if mod in mods]

def source_gaps(root=ROOT):
    pairs = {
        'townsperson': ('mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/resident/ResidentEntity.java',
                       'mods/exile-commons/src/main/java/com/cybersicilian/exile_commons/town/Townsperson.java'),
    }
    return [f'{job}: competing source implementations ({a}, {b})'
            for job, (a, b) in pairs.items() if (root / a).exists() and (root / b).exists()]

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--families', type=Path, default=MANIFEST)
    parser.add_argument('--mods', type=Path, default=ROOT / 'pack/mods', help='packwiz mod metadata directory')
    parser.add_argument('--redundancy', action='store_true',
                        help='only the one-mod-per-job checks (#31), not the family inventory (#90)')
    args = parser.parse_args()
    try:
        data = json.loads(args.families.read_text())
        mods = {p.name.removesuffix('.pw.toml') for p in args.mods.glob('*.pw.toml')}
        if not mods:
            raise ValueError('no packwiz metadata found')
        gaps = mod_gaps(mods) + source_gaps()
        if not args.redundancy:
            gaps = family_gaps(data) + local_tag_gaps(data) + gaps
    except (OSError, ValueError, KeyError, TypeError) as exc:
        print(f'audit error: {exc}', file=sys.stderr)
        return 2
    for gap in gaps:
        print(gap)
    print(f'{len(gaps)} gaps')
    return int(bool(gaps))

if __name__ == '__main__':
    sys.exit(main())
