"""Reconcile packwiz pins with the managed release, then inventory every mod archive."""
import argparse
from collections import Counter, defaultdict
import csv
from datetime import datetime
import hashlib
from io import BytesIO
import json
from pathlib import Path
import struct
import subprocess
import tomllib
from zipfile import ZipFile

from jfr_hot import PASS_THROUGH


def inputs(game, pack, server):
    manifest = (game.parent / '.content.json').read_bytes()
    release = json.loads((game.parent / '.exilecraft-release.json').read_text())
    if hashlib.sha256(manifest).hexdigest() != release['sha256']:
        raise ValueError("Release manifest mismatch")
    print(release['title'], release['sha256'])
    data = json.loads(manifest)
    groups = json.loads(Path('launcher/feature-groups.json').read_text())
    options = {slug: group for group, slugs in groups.items() for slug in slugs}
    pins = {}
    for path in sorted(pack.glob('*.pw.toml')):
        pin = tomllib.loads(path.read_text())
        name = pin['filename']
        if name in pins:
            raise ValueError(f'Duplicate pin {name}')
        pin['option_key'] = options.get(path.name.removesuffix('.pw.toml'), '')
        pins[name] = pin
    files = {}
    for name, hashes in ([(f['path'], f['hashes']) for f in data['files']]
                         + [(p, {'sha256': digest}) for p, digest, _ in data['overrides']]):
        if name.startswith('mods/') and name.endswith('.jar'):
            filename = Path(name).name
            if filename in files:
                raise ValueError(f'Duplicate manifest entry {filename}')
            files[filename] = hashes
    extra = {p.name for p in (game / 'mods').glob('*.jar')} - files.keys()
    if extra:
        raise ValueError(f'Unmanaged jars {extra}')
    for name in sorted(pins.keys() | files.keys(), key=str.lower):
        pin = pins.get(name)
        side = pin['side'] if pin else 'bundled'
        if (side == 'server') == (name in files):
            raise ValueError(f'Pin side or release mismatch {name}')
        path = (server if side == 'server' else game / 'mods') / name
        if not path.exists() and side == 'client':
            path = game.parent / ('.exilecraft-compact-' + name + '.disabled')
            side = 'parked'
        hashes = list(files.get(name, {}).items())
        if pin:
            download = pin['download']
            hashes.append((download['hash-format'], download['hash']))
        blob = path.read_bytes()
        for algorithm, digest in set(hashes):
            if hashlib.new(algorithm, blob).hexdigest() != digest:
                raise ValueError(f'{algorithm} mismatch {name}')
        yield name, side, blob, pin['option_key'] if pin else ''


def nested_jars(jar):
    """Follow declared JarJar paths and retain the conventional directory inventory."""
    paths = {p for p in jar.NameToInfo if p.startswith('META-INF/jarjar/') and p.endswith('.jar')}
    metadata = 'META-INF/jarjar/metadata.json'
    if metadata in jar.NameToInfo:
        for entry in json.loads(jar.read(metadata))['jars']:
            path = entry['path']
            if path not in jar.NameToInfo:
                raise ValueError(f'Missing declared JarJar entry {path}')
            paths.add(path)
    return paths


def scan(blob, name, row, owners, depth=0):
    with ZipFile(BytesIO(blob)) as jar:
        nested = nested_jars(jar)
        meta = 'META-INF/neoforge.mods.toml'
        if meta in jar.NameToInfo:
            mods = tomllib.loads(jar.read(meta).decode('utf-8-sig'))['mods']
            row['ids'].extend(m['modId'] for m in mods)
            if not depth:
                row['primary'] = ','.join(m['modId'] for m in mods)
        for entry in jar.infolist():
            p = entry.filename
            if p.endswith('.class') and not p.startswith('META-INF/'):
                row['classes'] += 1
                owners[p[:-6].replace('/', '.')].add(name)
                if 'render' in p.lower():
                    row['render'] += 1
            elif p in nested:
                row['nested'] += 1
                scan(jar.read(entry), name, row, owners, depth + 1)
            elif p.startswith('assets/'):
                resource(p, lambda: jar.open(entry), row)
            elif p.startswith('data/') and p.endswith('.json'):
                row['data'] += 1


def resource(p, open_file, row):
    if p.endswith('.png') and '/textures/' in p:
        with open_file() as f:
            header = f.read(24)
        if header.startswith(b'\x89PNG\r\n\x1a\n'):
            w, h = struct.unpack('>II', header[16:24])
            row['rgba'] += w * h * 4
            row['png'] += 1
            if w * h * 4 > row['largest_bytes']:
                row['largest_bytes'] = w * h * 4
                row['largest'] = p
                row['dimensions'] = f'{w}x{h}'
        else:
            row['invalid'] += 1
    elif p.endswith('.json'):
        for folder in ('models', 'blockstates', 'geo', 'animations'):
            if '/' + folder + '/' in p:
                row[folder] += 1
                break
    elif p.endswith('.ogg'):
        row['ogg'] += 1


def allocations(lines, owners, windows, rows):
    sites = defaultdict(Counter)
    counts = Counter()
    for line in lines:
        at, weight, *frames = line.rstrip().split('\t')
        phase = next((label for label, start, end in windows if start <= int(at) < end), None)
        if phase is None:
            continue
        counts[phase] += 1
        for frame in frames:
            cls, method = frame.split('#')
            cls = cls.split('$$Lambda')[0]
            if cls.rsplit('.', 1)[-1] + '.' + method in PASS_THROUGH:
                continue
            names = owners.get(cls)
            if not names:
                continue
            if len(names) != 1:
                counts['ambiguous'] += 1
                break
            name, = names
            rows[name][phase] += int(weight)
            rows[name][phase + '_samples'] += 1
            sites[name, phase][cls + '.' + method] += int(weight)
            counts['assigned'] += 1
            break
    for label, _, _ in windows:
        if not counts[label]:
            raise ValueError(f'No samples for {label}, check recording and time zone')
    print(dict(counts))
    for (name, phase), cost in sites.items():
        rows[name][phase + '_site'] = cost.most_common(1)[0][0]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('game', type=Path)
    parser.add_argument('recording', type=Path)
    parser.add_argument('intervals', type=Path, help='JSON array of [label, start ISO with offset, end ISO with offset]')
    parser.add_argument('output', type=Path)
    parser.add_argument('--server', type=Path, default=Path('pack-run/server/mods'))
    parser.add_argument('--census', type=Path, default=Path('pack-run/server/logs/exile-blockstates.tsv'))
    args = parser.parse_args()
    def millis(value):
        time = datetime.fromisoformat(value)
        if time.tzinfo is None:
            raise ValueError('Include the recording time zone')
        return round(time.timestamp() * 1000)
    windows = [(label, millis(start), millis(end)) for label, start, end in json.loads(args.intervals.read_text())]
    if len({w[0] for w in windows}) != len(windows) or not windows:
        raise ValueError('Need distinct labels')
    if any(start >= end or (i and start < windows[i-1][2]) for i, (_, start, end) in enumerate(windows)):
        raise ValueError('Supply ordered non-overlapping windows')
    census = {}
    for line in args.census.read_text().splitlines()[1:]:
        if not line:
            break
        ns, _, states, _ = line.split('\t')
        census[ns] = int(states)
    owners = defaultdict(set)
    rows = {}
    for name, side, blob, option in inputs(args.game, Path('pack/mods'), args.server):
        row = rows[name] = Counter(jar=name, side=side, ids=[], feature=option, primary='', largest='', dimensions='')
        scan(blob, name, row, owners if side not in ('server', 'parked') else defaultdict(set))
        row['ids'] = ','.join(sorted(set(row['ids'])))
    namespaces = Counter(ns for row in rows.values() for ns in row['ids'].split(','))
    for row in rows.values():
        ids = [ns for ns in row['ids'].split(',') if namespaces[ns] == 1 and ns in census]
        row['states'] = sum(census[ns] for ns in ids) if ids else ''
    source = Path(__file__).with_name('AllocationSites.java')
    with subprocess.Popen(['java', '-Xmx256m', '-XX:ActiveProcessorCount=2', str(source), str(args.recording)],
                          stdout=subprocess.PIPE, text=True) as process:
        allocations(process.stdout, owners, windows, rows)
    if process.returncode:
        raise ValueError('JFR read failed')
    keys = ['jar', 'side', 'feature', 'primary', 'ids', 'largest', 'largest_bytes', 'dimensions', 'states', 'classes', 'render', 'nested', 'png', 'rgba', 'invalid',
            'models', 'blockstates', 'geo', 'animations', 'ogg', 'data']
    for label, _, _ in windows:
        keys.extend([label, label + '_samples', label + '_site'])
    with args.output.open('w') as out:
        writer = csv.DictWriter(out, keys, restval=0)
        writer.writeheader()
        writer.writerows(rows.values())
    print(len(rows), 'verified archives')


if __name__ == '__main__':
    main()
