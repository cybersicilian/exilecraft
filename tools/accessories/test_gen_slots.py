import hashlib
import tempfile
import unittest
from pathlib import Path

from gen_slots import pinned


class PinnedServerJarsTest(unittest.TestCase):
    def test_rejects_an_empty_manifest_directory(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaisesRegex(ValueError, 'no server pins'):
                pinned(tmp, tmp)

    def test_requires_matching_server_jars_but_not_client_jars(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            manifests = root / 'manifest'
            mods = root / 'mods'
            manifests.mkdir()
            mods.mkdir()
            digest = hashlib.sha256(b'correct').hexdigest()
            (manifests / 'server.pw.toml').write_text(
                f'filename = "server.jar"\nside = "both"\n[download]\n'
                f'hash-format = "sha256"\nhash = "{digest}"\n')
            (manifests / 'client.pw.toml').write_text('filename = "client.jar"\nside = "client"\n')
            with self.assertRaisesRegex(ValueError, 'missing server.jar'):
                pinned(str(mods), str(manifests))
            (mods / 'server.jar').write_bytes(b'wrong')
            with self.assertRaisesRegex(ValueError, 'hash mismatch server.jar'):
                pinned(str(mods), str(manifests))
            (mods / 'server.jar').write_bytes(b'correct')
            self.assertEqual(pinned(str(mods), str(manifests)), [str(mods / 'server.jar')])


if __name__ == '__main__':
    unittest.main()
