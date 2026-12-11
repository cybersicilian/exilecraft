#!/usr/bin/env python3
"""Aggregate a local Legends export and compare it with seeded realm histories."""
import argparse
from collections import Counter
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
# Deliberately conservative: approximate equivalence is not proof of identical semantics.
MAPPING = {
    'hf died': 'PersonDied', 'hf born': 'PersonBorn', 'add hf spouse': 'Married',
    'war peace accepted': 'PeaceMade', 'site conquered': 'SiegeSettled',
    'created site': 'SiteMade', 'destroyed site': 'SiteFell',
    'artifact created': 'ArtifactMade', 'artifact stolen': 'ArtifactMoved',
    'change hf state': None, 'hf abducted': None, 'hf cursed': None,
    'hf does interaction': None, 'created world construction': None,
}

def read_export(path):
    figures, sites, events = set(), set(), {}
    for _, elem in ET.iterparse(path, events=('end',)):
        if elem.tag in ('historical_figure', 'site'):
            ident = elem.findtext('id')
            if ident is not None:
                (figures if elem.tag == 'historical_figure' else sites).add(ident)
            elem.clear()
        elif elem.tag == 'historical_event':
            ident = elem.findtext('id')
            if ident is not None:
                events[ident] = [(child.tag, child.text or '') for child in elem]
            elem.clear()
    return figures, sites, events

def df_data(path, plus):
    figures, sites, events = read_export(path)
    if plus:
        pf, ps, pe = read_export(plus)
        figures |= pf
        sites |= ps
        # Plus supplements the same event IDs; do not double count them.
        for ident, fields in pe.items():
            events.setdefault(ident, []).extend(fields)
    counts, told_figures, told_sites, years = Counter(), set(), set(), []
    for fields in events.values():
        kind = next((v for k, v in fields if k == 'type'), None)
        if not kind:
            continue
        counts[kind] += 1
        for key, value in fields:
            if key == 'year':
                try:
                    year = int(value)
                    if year >= 0: years.append(year)
                except ValueError: pass
            if (key == 'hfid' or key.endswith('_hfid') or key.endswith('_histfig_id')) and value in figures:
                told_figures.add(value)
            if (key == 'site_id' or key.endswith('_site_id')) and value in sites:
                told_sites.add(value)
    if not years:
        raise ValueError('no dated historical events found in export')
    return counts, len(figures), len(told_figures), len(sites), len(told_sites), max(years) + 1

def realm_data(years, seeds):
    src = ROOT / 'libs/exile-rules/src'
    with tempfile.TemporaryDirectory(prefix='df-yardstick-') as tmp:
        subprocess.run(['javac', '-d', tmp, '-sourcepath', str(src / 'main/java') + ':' + str(src / 'test/java'),
                        str(Path(__file__).with_name('RealmBatch.java')),
                        str(src / 'test/java/com/cybersicilian/exile/rules/realm/RealmFixture.java')], check=True)
        result = subprocess.run(['java', '-cp', tmp, 'com.cybersicilian.exile.rules.realm.RealmBatch', str(years),
                                 *map(str, seeds)], check=True, text=True, capture_output=True)
    counts = Counter()
    people = told_people = sites = told_sites = 0
    for line in result.stdout.splitlines():
        parts = line.split('\t')
        if parts[0] == 'run':
            _, _, _, p, tp, s, ts = parts
            people += int(p); told_people += int(tp); sites += int(s); told_sites += int(ts)
        elif parts[0] == 'event': counts[parts[1]] += int(parts[2])
    return counts, people, told_people, sites, told_sites, years * len(seeds)

def ratio(n, d):
    return f'{n / d:.3f}' if d else 'n/a'

def report(df, realm):
    dc, dp, dtp, ds, dts, dy = df
    rc, rp, rtp, rs, rts, ry = realm
    print('\nDF event types without a mapped realm kind (review, not confirmed gaps)')
    print('DF type | count | classification\n--- | ---: | ---')
    for kind, count in sorted(dc.items()):
        if not MAPPING.get(kind):
            print(f'{kind} | {count} | {"candidate gap" if kind in MAPPING else "unmapped"}')
    print('\nRates (all DF events; told realm events)')
    print('source | events | per century | per figure\n--- | ---: | ---: | ---:')
    for name, counts, years, people in [('DF', dc, dy, dp), ('Realm batch', rc, ry, rp)]:
        print(f'{name} | {sum(counts.values())} | {ratio(sum(counts.values()) * 100, years)} | {ratio(sum(counts.values()), people)}')
    print('\nShare with at least one event')
    print('source | figures | sites\n--- | ---: | ---:')
    print(f'DF | {ratio(dtp, dp)} ({dtp}/{dp}) | {ratio(dts, ds)} ({dts}/{ds})')
    print(f'Realm batch | {ratio(rtp, rp)} ({rtp}/{rp}) | {ratio(rts, rs)} ({rts}/{rs})')
    print('\nMapped DF event types | DF count | realm kind | realm told count\n--- | ---: | --- | ---:')
    for kind, target in sorted(MAPPING.items()):
        if target and dc[kind]: print(f'{kind} | {dc[kind]} | {target} | {rc[target]}')

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('legends', type=Path)
    parser.add_argument('--plus', type=Path, help='DFHack legends_plus.xml (same world)')
    parser.add_argument('--years', type=int, default=300)
    parser.add_argument('--seeds', type=int, nargs='+', default=[7, 11, 42])
    args = parser.parse_args()
    if args.years <= 0: parser.error('--years must be positive')
    try:
        report(df_data(args.legends, args.plus), realm_data(args.years, args.seeds))
    except (OSError, ET.ParseError, ValueError, subprocess.CalledProcessError) as exc:
        parser.exit(1, f'yardstick: {exc}\n')

if __name__ == '__main__': main()
