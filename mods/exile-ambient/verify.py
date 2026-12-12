#!/usr/bin/env python3
"""Check an optional jar against a game checkout and, optionally, an installed client."""
import argparse
import json
import re
from pathlib import Path
from zipfile import ZipFile

from package import ALIASES, ALTERNATES, BASE, HERE, SCORE


def verify(path, client=None):
    assets = 'assets/exile_core/'
    with ZipFile(path) as jar:
        assert jar.testzip() is None
        names = set(jar.namelist())
        assert len(names) == len(jar.namelist())
        assert all(n.startswith('assets/') or n in ('pack.mcmeta', 'META-INF/neoforge.mods.toml') for n in names)
        descriptor = jar.read('META-INF/neoforge.mods.toml').decode()
        for prop in ('modLoader="lowcodefml"', 'modId="exile_ambient"', 'displayName="exile/ambient"'):
            assert prop in descriptor
        assert json.loads(jar.read('pack.mcmeta'))['pack']['pack_format'] == 34
        events = json.loads(jar.read(assets + 'sounds.json'))
        base = json.loads(BASE.read_text())
        if client:
            with ZipFile(client / 'mods/exile_core.jar') as installed:
                base = json.loads(installed.read(assets + 'sounds.json'))
            with ZipFile(client / 'mods/exile_frontier.jar') as frontier:
                original = json.loads(frontier.read('assets/exile_frontier/sounds.json'))
                assert ALIASES.keys() <= original.keys()
                for key, entry in base.items():
                    if key.startswith('music.'):
                        for sound in entry['sounds']:
                            ns, file = sound['name'].split(':')
                            assert f'assets/{ns}/sounds/{file}.ogg' in frontier.namelist(), key
        assert not base.keys() & events.keys()
        available = base | events
        assert all('music.' + id + '.edition' in events for id in ALTERNATES)
        expected = {f'music.{family}{i:02}' for family, count in SCORE.items() for i in range(1, count+1)}
        assert expected <= available.keys(), expected - available.keys()
        for i in range(1, 25):
            if i == 6:
                continue
            for phase in range(1, 5 if i in (20, 24) else 4):
                assert f'music.b{i:02}.phase{phase}' in events
        for cue in ('f04', 'o05.vista', 'f07.scene', 'f05.scene', 'f09.reveal', 'f08.scene'):
            assert 'music.' + cue in events
        referenced = set()
        for key, event in events.items():
            for ref in event['sounds']:
                if key.startswith('music.'):
                    assert ref['stream'], key
                sound = ref if isinstance(ref, str) else ref['name']
                ns, file = sound.split(':')
                referenced.add(f'assets/{ns}/sounds/{file}.ogg')
        assert referenced == {n for n in names if n.endswith('.ogg')}
        for name in names:
            assert re.fullmatch('[a-z0-9_./-]+', name) or name.startswith('META-INF/')
            if name.startswith(assets + 'exile_music/'):
                data = json.loads(jar.read(name))
                for mix in [data['master'], *data.get('variants', {}).values(), *data['master']['cuts'].values()]:
                    assert assets + 'sounds/music/' + mix['file'] in referenced, (name, mix['file'])
        aliases = json.loads(jar.read('assets/exile_frontier/sounds.json'))
        assert aliases.keys() == ALIASES.keys()
        for event in aliases.values():
            assert event['replace'] and event['sounds'][0]['name'].split(':')[1] in events
        print(f'{len(expected)} score IDs, {len(referenced)} Ogg files, {len(events)} added events, {len(aliases)} overrides')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('jar', type=Path, nargs='?', default=HERE / 'dist/exile_ambient.jar')
    parser.add_argument('--client', type=Path)
    args = parser.parse_args()
    verify(args.jar, args.client)
