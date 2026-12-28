"""Release regression tests with nested JARs, including a client-only override."""
import io
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from verify_sprites import verify


def jar_bytes(resources):
    data = io.BytesIO()
    with ZipFile(data, "w") as jar:
        for name, blob in resources.items():
            jar.writestr(name, blob)
    return data.getvalue()


class SpriteReleaseTest(unittest.TestCase):
    def check_pack(self, files):
        with tempfile.TemporaryDirectory() as tmp, ZipFile(io.BytesIO(jar_bytes(files))) as pack:
            source = Path(tmp) / "part.png"
            source.write_bytes(b"current")
            return verify(pack, {"test.jar": {"part.png": source}})

    def test_shared_jar(self):
        self.assertEqual(1, self.check_pack({"overrides/mods/test.jar": jar_bytes({"part.png": b"current"})}))

    def test_stale_client_override_wins(self):
        with self.assertRaisesRegex(ValueError, "client-overrides.*part.png"):
            self.check_pack({"overrides/mods/test.jar": jar_bytes({"part.png": b"current"}),
                             "client-overrides/mods/test.jar": jar_bytes({"part.png": b"old"})})

    def test_missing_layer(self):
        with self.assertRaisesRegex(ValueError, "part.png"):
            self.check_pack({"overrides/mods/test.jar": jar_bytes({})})

    def test_server_only_is_not_enough(self):
        with self.assertRaisesRegex(ValueError, "Missing client mod"):
            self.check_pack({"server-overrides/mods/test.jar": jar_bytes({"part.png": b"current"})})


if __name__ == "__main__":
    unittest.main()
