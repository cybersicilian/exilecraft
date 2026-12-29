"""Exercise the effective .9 shader selection without building a game client."""
from io import BytesIO
from pathlib import Path
import unittest
from zipfile import ZipFile

from pack_version import LANTERN_9, NIGHTLY_9, archive_version

ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / "pack"
SHADER = "shaderpacks/ExileLantern.zip"
DEFAULTS = "config/defaultoptions/extra/config/iris.properties"


def zipped(files):
    data = BytesIO()
    with ZipFile(data, "w") as archive:
        for name, content in files.items():
            archive.writestr(name, content)
    return data.getvalue()


class LanternTest(unittest.TestCase):
    def setUp(self):
        self.files = {"overrides/" + name: (PACK / name).read_bytes() for name in (SHADER, DEFAULTS)}

    def check(self, version=NIGHTLY_9):
        with ZipFile(BytesIO(zipped(self.files))) as pack:
            return archive_version({"versionId": version}, pack)

    def test_default_and_client_precedence(self):
        self.assertEqual(self.check(), NIGHTLY_9)
        self.files["client-overrides/" + SHADER] = self.files.pop("overrides/" + SHADER)
        self.files["overrides/" + SHADER] = b"superseded"
        self.assertEqual(self.check(), NIGHTLY_9)

    def test_either_old_program_fails_even_with_optional_fixed_pack(self):
        self.files["overrides/shaderpacks/Stable Textures.zip"] = self.files["overrides/" + SHADER]
        sources = {name: (ROOT / "shaders/exile-lantern" / name).read_bytes() for name in LANTERN_9}
        for name in sources:
            self.files["client-overrides/" + SHADER] = zipped({**sources, name: b"old"})
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, name):
                self.check()

    def test_missing_shader_and_historical_release(self):
        del self.files["overrides/" + SHADER]
        with self.assertRaisesRegex(ValueError, "3783"):
            self.check()
        old = "0.1.0-alpha.20261227.8"
        self.assertEqual(self.check(old), old)

    def test_wrong_choice_or_disabled_default(self):
        for path in (DEFAULTS, "config/iris.properties"):
            for change in (b"shaderPack=Other.zip", b"enableShaders=false"):
                self.files["client-overrides/" + path] = self.files["overrides/" + DEFAULTS] + b"\n" + change
                with self.subTest(path=path, change=change), self.assertRaisesRegex(ValueError, "3783"):
                    self.check()
                del self.files["client-overrides/" + path]


if __name__ == "__main__":
    unittest.main()
