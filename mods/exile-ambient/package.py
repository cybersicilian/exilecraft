#!/usr/bin/env python3
"""Assemble the optional client mod from the local, private mastering workspace."""
import argparse
import json
import re
from pathlib import Path
from tempfile import NamedTemporaryFile
from zipfile import ZipFile, ZipInfo

HERE = Path(__file__).resolve().parent
BASE = HERE.parent / 'exile-core/src/main/resources/assets/exile_core/sounds.json'
FRONTIER = HERE.parent / 'exile-frontier/src/main/resources/assets/exile_frontier/sounds.json'
# These recordings already ship in Frontier. Retain alternate takes for audition only.
ALTERNATES = {'f02', 's03', 'b06'}
SCORE = {'f': 10, 'o': 19, 'u': 5, 't': 7, 's': 9, 'd': 12, 'b': 24, 'a': 16}
ALIASES = {
    'ambient.dissonance.draw': ('draw', .7),
    'block.cryopod.hiss': ('foley.pod_hiss', 1),
    'block.cryopod.unseal': ('foley.pod_door', 1),
    'boss.tolling_ring.star_fall': ('foley.star_whistle', 1),
    'boss.tolling_ring.drop_iron': ('foley.ring_drop', 1),
    'boss.tolling_ring.hoop_crack': ('foley.shard_crack', 1),
}


def encode(obj):
    return (json.dumps(obj, indent=2, ensure_ascii=False) + '\n').encode()


def collect(workspace, base=BASE, frontier=FRONTIER):
    core = json.loads(base.read_text())
    originals = json.loads(frontier.read_text())
    entries, events, overrides = {}, {}, {}
    for folder in ('edition', 'encounters'):
        root = workspace / folder / 'assets/exile_core'
        for key, event in json.loads((root / 'sounds.json').read_text()).items():
            parts = key.split('.')
            if parts[0] == 'music' and parts[1] in ALTERNATES:
                parts.insert(2, 'edition')
            name = '.'.join(parts)
            if name in core or name in events:
                raise ValueError(f'duplicate event {name}')
            if not event['sounds']:
                raise ValueError(f'empty event {name}')
            for sound in event['sounds']:
                path = sound if isinstance(sound, str) else sound['name']
                if not re.fullmatch(r'exile_core:[a-z0-9_/-]+', path):
                    raise ValueError(f'invalid sound path {path}')
                if parts[0] == 'music' and (isinstance(sound, str) or not sound.get('stream')):
                    raise ValueError(f'unstreamed music {path}')
                rel = 'sounds/' + path.split(':')[1] + '.ogg'
                src = root / rel
                dest = 'assets/exile_core/' + rel
                with src.open('rb') as stream:
                    if b'\x01vorbis' not in stream.read(128):
                        raise ValueError(f'expected Ogg Vorbis {src}')
                if entries.setdefault(dest, src) != src:
                    raise ValueError(f'conflicting recordings for {dest}')
            events[name] = event
        for file in sorted((root / 'exile_music').glob('*.json')):
            sheet = json.loads(file.read_text())
            cue = file.stem + ('.edition' if file.stem in ALTERNATES else '')
            if 'music.' + cue not in events:
                raise ValueError(f'no master for {cue}')
            # Keep production notes, capture paths and take URLs local.
            data = {k: sheet[k] for k in ('title', 'bpm', 'beats_per_bar', 'sections', 'master', 'variants', 'tempo_changes') if k in sheet}
            if cue == 'f09':
                data['variants']['reveal'] = json.loads((workspace / 'encounters/f09_reveal.json').read_text())
            entries['assets/exile_core/exile_music/' + cue + '.json'] = encode(dict(data, id=cue))
    for family, count in SCORE.items():
        for i in range(1, count + 1):
            cue = f'{family}{i:02}'
            if 'music.' + cue not in core and 'music.' + cue not in events:
                raise ValueError(f'missing score {cue}')
            if 'music.' + cue not in core and f'assets/exile_core/exile_music/{cue}.json' not in entries:
                raise ValueError(f'missing cue sheet {cue}')
    for key, (ref, gain) in ALIASES.items():
        old = originals[key]
        replacement = {'replace': True, 'sounds': [{'name': f'exile_core:{ref}', 'type': 'event', 'volume': gain}]}
        if 'subtitle' in old:
            replacement['subtitle'] = old['subtitle']
        if ref not in events:
            raise ValueError(f'missing sound {ref}')
        overrides[key] = replacement
    entries['assets/exile_core/sounds.json'] = encode(events)
    entries['assets/exile_frontier/sounds.json'] = encode(overrides)
    for path in ('META-INF/neoforge.mods.toml', 'pack.mcmeta'):
        entries[path] = HERE / path
    return entries


def package(entries, output):
    output.parent.mkdir(parents=True, exist_ok=True)
    with NamedTemporaryFile(dir=output.parent, delete=False) as tmp:
        path = Path(tmp.name)
    try:
        with ZipFile(path, 'w') as jar:
            for name, source in sorted(entries.items()):
                jar.writestr(ZipInfo(name), source.read_bytes() if isinstance(source, Path) else source)
        with ZipFile(path) as jar:
            bad = jar.testzip()
            if bad:
                raise ValueError(f'bad CRC {bad}')
        path.replace(output)
    finally:
        path.unlink(missing_ok=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('workspace', type=Path)
    parser.add_argument('--output', type=Path, default=HERE / 'dist/exile_ambient.jar')
    args = parser.parse_args()
    files = collect(args.workspace)
    package(files, args.output)
    print(args.output, sum(n.endswith('.ogg') for n in files), 'recordings,', args.output.stat().st_size, 'bytes')
