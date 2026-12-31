"""Check the optional bindings against the exact pack pins without booting the game.

python3 -B tools/tests/test_portable_filters.py [path/to/mods]
"""
import hashlib
import json
from pathlib import Path
import re
import sys
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/worldgen/tests'))
from check_wayworks_bindings import members

MAIN = ROOT / 'mods/exile-compat/src/main'
JAVA = MAIN / 'java/com/cybersicilian/exile/compat'
PINS = {
    'create': 'com.simibubi.create',
    'ars-nouveau': 'com.hollingsworth.arsnouveau',
    'ae2': 'appeng',
    'ex-pattern-provider': 'com.glodblock.github.extendedae',
    'modular-golems': 'dev.xkmc.modulargolems',
    'sophisticated-backpacks': 'net.p3pp3rf1y.sophisticatedbackpacks',
    'sophisticated-core': 'net.p3pp3rf1y.sophisticatedcore',
    'minetorio': 'com.projectreddog.minetorio',
}


def check(mods):
    mixins = json.loads((MAIN / 'resources/exile_compat.mixins.json').read_text())['mixins']
    gates = (JAVA / 'CompatPatch.java').read_text()
    adapters = {p.stem: p.read_text() for p in (JAVA / 'mixin/filters').glob('*.java')}
    assert {'filters.' + k for k in adapters} == {m for m in mixins if m.startswith('filters.')}
    targets = {}
    for stem, source in adapters.items():
        assert gates.count('"' + stem + '"') == 1, stem
        annotation = source.split('@Mixin(', 1)[1].split(')', 1)[0]
        names = re.findall('"([^"]+)"', annotation)
        if not names:
            short = re.search(r'value = (\w+)\.class', annotation)[1]
            names = [re.search(r'import ([\w.]+\.' + short + r');', source)[1]]
        for name in names:
            targets.setdefault(name, []).append(source)

    for pin, prefix in PINS.items():
        spec = tomllib.loads((ROOT / 'pack/mods' / (pin + '.pw.toml')).read_text())
        jar = mods / spec['filename']
        download = spec['download']
        assert hashlib.new(download['hash-format'], jar.read_bytes()).hexdigest() == download['hash'], jar
        with ZipFile(jar) as z:
            for name in list(targets):
                if not name.startswith(prefix + '.'):
                    continue
                raw = z.read(name.replace('.', '/') + '.class')
                table = list(members(raw))
                methods = {member for kind, member, _ in table if kind == 'method'}
                fields = {member for kind, member, _ in table if kind == 'field'}
                for source in targets.pop(name):
                    for method in re.findall(r'method = "([^"]+)"', source):
                        if method.startswith('lambda$'):
                            # The shared reader omits synthetic members. Check their stable pinned names separately.
                            peer = b'tryRefillFilter' if 'refillItemFor' in method else b'stackMatchesFilter'
                            assert method.encode() in raw and peer in raw, (name, method)
                        else:
                            assert method.split('(')[0] in methods, (name, method)
                    for field in re.findall(r'@Accessor\("([^"]+)"\)', source):
                        assert field in fields, (name, field)
                    for field in re.findall(r'@Shadow [^;\n(]+ (\w+);', source):
                        assert field in fields, (name, field)
                    for owner, method, desc in re.findall(r'target = "L([^;]+);(\w+)(\([^"]+)"', source):
                        assert all(s.encode() in raw for s in (owner, method, desc)), (name, method, desc)
                print('Checked', name)
    assert not targets, targets
    print(f'{len(adapters)} adapters registered and gated, {len(PINS)} pinned jars verified')


if __name__ == '__main__':
    check(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'pack-run/client/mods')
