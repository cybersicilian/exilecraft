import hashlib
from io import BytesIO
import json
from pathlib import Path
import tempfile
import unittest
from collections import Counter, defaultdict
from zipfile import ZipFile

from mod_costs import allocations, inputs, scan


def archive(entries):
    out = BytesIO()
    with ZipFile(out, 'w') as jar:
        for path, data in entries.items():
            jar.writestr(path, data)
    return out.getvalue()


class ModCostsTest(unittest.TestCase):
    def test_nested_ownership_and_boundaries(self):
        owners = defaultdict(set)
        nested = archive({'lib/Shared.class': b'', 'lib/Unique.class': b''})
        blob = archive({'a/A.class': b'', 'META-INF/jarjar/lib.jar': nested})
        rows = {'a': Counter(ids=[]), 'b': Counter(ids=[])}
        scan(blob, 'a', rows['a'], owners)
        scan(archive({'lib/Shared.class': b''}), 'b', rows['b'], owners)
        self.assertEqual(rows['a']['classes'], 3)
        self.assertEqual(rows['a']['nested'], 1)
        self.assertEqual(owners['lib.Shared'], {'a', 'b'})
        lines = ['0\t40\ta.A#early', '1\t8\tjava.util.Map#get\ta.A$$Lambda.123#apply',
                 '2\t6\tlib.Shared#work\ta.A#pass', '3\t15\tlib.Unique#read', '4\t90\ta.A#late']
        allocations(lines, owners, [('load', 1, 3), ('play', 3, 4)], rows)
        self.assertEqual(rows['a']['load'], 8)
        self.assertEqual(rows['a']['load_site'], 'a.A.apply')
        self.assertEqual(rows['a']['play'], 15)
        self.assertEqual(rows['b']['load_samples'], 0)

    def test_declared_paths_and_nested_ownership(self):
        def declared(*paths):
            return json.dumps({'jars': [{'path': path} for path in paths]})

        index = 'META-INF/jarjar/metadata.json'
        library = 'META-INF/jars/mortaar.jar'
        common = 'META-INF/jarjar/shared.jar'
        payload = 'lib/extra.jar'
        inner = archive({'util/Shared.class': b''})
        nested = archive({index: declared(payload), payload: inner,
                          'META-INF/neoforge.mods.toml': '[[mods]]\nmodId="mortaar"',
                          'event/Subscriber.class': b'', 'assets/test/models/block/test.json': b'{}'})
        blob = archive({index: declared(library, common, common), library: nested, common: inner,
                        'META-INF/neoforge.mods.toml': '[[mods]]\nmodId="chalk"',
                        'META-INF/jars/unlisted.jar': archive({'unused/Example.class': b''})})
        row, owners = Counter(ids=[]), defaultdict(set)
        scan(blob, 'chalk.jar', row, owners)
        self.assertEqual(row['primary'], 'chalk')
        self.assertEqual(row['ids'], ['chalk', 'mortaar'])
        self.assertEqual((row['nested'], row['classes'], row['models']), (3, 3, 1))
        self.assertEqual(owners, {'event.Subscriber': {'chalk.jar'}, 'util.Shared': {'chalk.jar'}})

    def test_missing_declared_library(self):
        meta = json.dumps({'jars': [{'path': 'lib/missing.jar'}]})
        with self.assertRaisesRegex(ValueError, 'Missing declared JarJar entry lib/missing.jar'):
            scan(archive({'META-INF/jarjar/metadata.json': meta}), 'a', Counter(ids=[]), defaultdict(set))

    def test_manifest_pins_and_parked(self):
        with tempfile.TemporaryDirectory() as temp:
            base = Path(temp)
            game = base / '.minecraft'
            mods = game / 'mods'
            pins = base / 'pins'
            server = base / 'server'
            for path in (pins, server, mods):
                path.mkdir(parents=True)
            sha = hashlib.sha256(b'file').hexdigest()
            for name, side in [('distance.jar', 'client'), ('server.jar', 'server')]:
                (pins / (name + '.pw.toml')).write_text(
                    f'filename="{name}"\nside="{side}"\n[download]\nhash-format="sha256"\nhash="{sha}"')
            (server / 'server.jar').write_bytes(b'file')
            parked = base / '.exilecraft-compact-distance.jar.disabled'
            parked.write_bytes(b'file')
            (mods / 'core.jar').write_bytes(b'file')
            data = json.dumps(dict(files=[dict(path='mods/distance.jar', hashes=dict(sha256=sha))],
                                   overrides=[['mods/core.jar', sha, 4]])).encode()
            (base / '.content.json').write_bytes(data)
            (base / '.exilecraft-release.json').write_text(json.dumps(
                dict(title='test', sha256=hashlib.sha256(data).hexdigest())))
            def inventory():
                return [entry[1] for entry in inputs(game, pins, server)]
            self.assertEqual(inventory(), ['bundled', 'parked', 'server'])
            parked.write_bytes(b'changed')
            with self.assertRaisesRegex(ValueError, 'sha256 mismatch'):
                inventory()
            (mods / 'extra.jar').write_bytes(b'extra')
            with self.assertRaisesRegex(ValueError, 'Unmanaged'):
                inventory()


if __name__ == '__main__':
    unittest.main()
