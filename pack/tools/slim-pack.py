#!/usr/bin/env python3
"""pack/tools/slim-pack.py NAME [--game DIR] [--no-profile] [--check]: a few of the pack's mods on their own, as a
launcher instance with a profile of its own, for testing one part of the pack without the rest.

A slim pack is pack/slim/NAME.toml. It names our mods by mod id (mods/*/dist/<id>.jar) and pinned mods by their
packwiz file (pack/mods/<name>.pw.toml: the full pack's version, hash-checked). The instance's mods folder is made
to hold exactly those jars; its saves, config and options are left alone, except that options.txt is seeded once
from the instance named by `options_from`. The launcher profile points at the instance with the pack's NeoForge.

  --game DIR     the instance folder (default: fg27-build/instances/<instance>, beside the checkout)
  --no-profile   leave the launcher's launcher_profiles.json alone
  --check        say what would change and change nothing

Pinned jars are taken from a copy already on the machine (pack-run/slim-cache, the boot test's mods, the other
instances) when its hash matches, and downloaded into pack-run/slim-cache only when none does. Refuses while the
instance's Minecraft runs, and refuses a mods folder it did not make (so it never strips a real instance). Builds
nothing: build the mods first, through tools/game-slot/build.py.
"""
import argparse
import datetime
import hashlib
import json
import pathlib
import shutil
import subprocess
import sys
import tomllib
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
INSTANCES = ROOT.parent / 'fg27-build' / 'instances'
LAUNCHER = pathlib.Path.home() / 'Library' / 'Application Support' / 'minecraft'
CACHE = ROOT / 'pack-run' / 'slim-cache'
MARK = '.slim-pack'


def say(*lines):
    print(*lines, sep='\n')


def digest(path, algo):
    h = hashlib.new(algo)
    with open(path, 'rb') as f:
        for block in iter(lambda: f.read(1 << 20), b''):
            h.update(block)
    return h.hexdigest()


def our_jar(mod_id):
    """mods/*/dist/<id>.jar, and the first source file newer than it (a stale jar crashes where the source won't)."""
    jars = sorted(ROOT.glob(f'mods/*/dist/{mod_id}.jar'))
    if not jars:
        sys.exit(f'slim-pack: no mods/*/dist/{mod_id}.jar. Build it first: tools/game-slot/build.py :<mod>:build')
    jar = jars[0]
    built = jar.stat().st_mtime
    src = jar.parent.parent / 'src' / 'main'
    newer = next((p for p in src.rglob('*') if p.is_file() and p.stat().st_mtime > built), None)
    return jar, newer


def pinned_jar(name):
    """The pinned jar of pack/mods/<name>.pw.toml: a matching copy on the machine, else downloaded into the cache."""
    meta = tomllib.loads((ROOT / 'pack' / 'mods' / f'{name}.pw.toml').read_text())
    dl, filename = meta['download'], meta['filename']
    algo, want = dl['hash-format'], dl['hash']
    places = [CACHE, ROOT / 'pack-run' / 'client' / 'mods', *sorted(INSTANCES.glob('*/mods'))]
    for place in places:
        path = place / filename
        if path.is_file() and digest(path, algo) == want:
            return path
    CACHE.mkdir(parents=True, exist_ok=True)
    part = CACHE / (filename + '.part')
    say(f'  downloading {filename} from {dl["url"]}')
    with urllib.request.urlopen(dl['url'], timeout=120) as r, open(part, 'wb') as f:
        shutil.copyfileobj(r, f)
    if digest(part, algo) != want:
        part.unlink()
        sys.exit(f'slim-pack: {filename} does not match its {algo} in pack/mods/{name}.pw.toml')
    return part.replace(CACHE / filename)


def running(game):
    return subprocess.run(['pgrep', '-f', '--', f'--gameDir {game}( |$)'], capture_output=True).returncode == 0


def sync_mods(game, name, jars, check):
    """Make <game>/mods hold exactly these jars. Returns the changes, one line each."""
    mods = game / 'mods'
    mark = game / MARK
    if mods.is_dir() and any(mods.glob('*.jar')) and not mark.is_file():
        sys.exit(f'slim-pack: {mods} has jars this tool did not put there; pick an empty or slim instance (--game).')
    if mark.is_file() and mark.read_text().strip() != name:
        sys.exit(f'slim-pack: {game} holds the slim pack "{mark.read_text().strip()}", not "{name}".')
    changes = []
    have = {p.name: p for p in mods.glob('*.jar')} if mods.is_dir() else {}
    for jar_name, path in sorted(have.items()):
        if jar_name not in jars:
            changes.append(f'  - {jar_name}')
            if not check:
                path.unlink()
    for jar_name, src in sorted(jars.items()):
        dst = mods / jar_name
        same = dst.is_file() and dst.stat().st_size == src.stat().st_size and dst.stat().st_mtime >= src.stat().st_mtime
        if not same:
            changes.append(f'  {"~" if dst.is_file() else "+"} {jar_name}')
            if not check:
                mods.mkdir(parents=True, exist_ok=True)
                shutil.copy2(src, dst)
    if not check:
        mark.write_text(name + '\n')
    return changes


def seed_options(game, conf, check):
    src = INSTANCES / conf.get('options_from', '') / 'options.txt'
    dst = game / 'options.txt'
    if conf.get('options_from') and src.is_file() and not dst.exists():
        if not check:
            shutil.copy2(src, dst)
        return f'  options.txt from {conf["options_from"]}'
    return None


def sync_profile(name, conf, game, check):
    """Add or update the launcher profile exilecraft-<name>. Returns a line saying what happened."""
    path = LAUNCHER / 'launcher_profiles.json'
    if not path.is_file():
        return f'  no launcher at {LAUNCHER}; add a profile for {game} by hand'
    loader = tomllib.loads((ROOT / 'pack' / 'pack.toml').read_text())['versions']['neoforge']
    version = f'neoforge-{loader}'
    data = json.loads(path.read_text())
    key = f'exilecraft-{name}'
    old = data.setdefault('profiles', {}).get(key, {})
    now = datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%S.000Z')
    new = {**old, 'name': conf['title'], 'type': 'custom', 'gameDir': str(game), 'lastVersionId': version,
           'icon': conf.get('icon', 'Furnace'), 'javaArgs': conf.get('java_args', '-Xmx4G'),
           'created': old.get('created', now)}
    notes = []
    if not (LAUNCHER / 'versions' / version).is_dir():
        notes.append(f' (NeoForge {loader} is not installed in the launcher yet: run its installer first)')
    if subprocess.run(['pgrep', '-f', 'Minecraft Launcher'], capture_output=True).returncode == 0:
        notes.append(' (the launcher is open: restart it to see the profile)')
    if new == old:
        return f'  profile "{conf["title"]}" unchanged' + ''.join(notes)
    if not check:
        shutil.copy2(path, path.with_name('launcher_profiles.json.bak-slim'))
        data['profiles'][key] = new
        tmp = path.with_name('launcher_profiles.json.slim-tmp')
        tmp.write_text(json.dumps(data, indent=2, ensure_ascii=False))
        tmp.replace(path)
    return f'  profile "{conf["title"]}" {"updated" if old else "added"}' + ''.join(notes)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n\n')[0])
    ap.add_argument('name', help='pack/slim/<name>.toml')
    ap.add_argument('--game', type=pathlib.Path)
    ap.add_argument('--no-profile', action='store_true')
    ap.add_argument('--check', action='store_true')
    args = ap.parse_args()
    conf_path = ROOT / 'pack' / 'slim' / f'{args.name}.toml'
    if not conf_path.is_file():
        sys.exit(f'slim-pack: no {conf_path.relative_to(ROOT)}; the slim packs are '
                 + ', '.join(p.stem for p in sorted((ROOT / 'pack' / 'slim').glob('*.toml'))))
    conf = tomllib.loads(conf_path.read_text())
    game = (args.game or INSTANCES / conf['instance']).expanduser().resolve()
    if running(game):
        sys.exit(f'slim-pack: the Minecraft of {game} is running; close it first.')

    jars, stale = {}, []
    for mod_id in conf.get('ours', []):
        jar, newer = our_jar(mod_id)
        jars[jar.name] = jar
        if newer:
            stale.append(f'  {jar.name} is older than {newer.relative_to(ROOT)}')
    for name in conf.get('pinned', []):
        path = pinned_jar(name)
        jars[path.name] = path

    changes = sync_mods(game, args.name, jars, args.check)
    seeded = seed_options(game, conf, args.check)
    changes += [seeded] if seeded else []
    if not args.no_profile:
        changes.append(sync_profile(args.name, conf, game, args.check))
    if not args.check:
        sha = subprocess.run(['git', '-C', str(ROOT), 'rev-parse', '--short', 'HEAD'],
                             capture_output=True, text=True).stdout.strip()
        stamp = datetime.datetime.now().strftime('%Y-%m-%d %H:%M')
        (game / 'VERSION.txt').write_text(f'Slim pack "{args.name}" from {sha} (jars as built) on {stamp}\n'
                                          + ''.join(f'{n}\n' for n in sorted(jars)))
    say(f'{"Would change" if args.check else "Installed"} {conf["title"]} in {game}:', *(changes or ['  nothing']))
    if stale:
        say('Sources saved after these jars were built (a build includes them, or finds them unchanged):', *stale)


if __name__ == '__main__':
    main()
