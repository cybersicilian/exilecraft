"""Exercise the Nightly .9 inventory requirement without building or uploading a pack."""
from io import BytesIO
from pathlib import Path
import unittest
from zipfile import ZipFile

from pack_version import NIGHTLY_9, _INVENTORY_9, _INVENTORY_CLIENT_9, release_version

CORE = "overrides/mods/exile_core.jar"
PACK = Path(__file__).resolve().parents[2] / "pack"


def zipped(files):
    data = BytesIO()
    with ZipFile(data, "w") as z:
        for name, body in files.items():
            z.writestr(name, body)
    return data.getvalue()


def jar(classes, stale=None):
    # Synthetic class signatures for layer selection and missing-marker tests.
    return zipped({f"com/cybersicilian/exile_core/{name}.class":
                   b"\xca\xfe\xba\xbe" + b"\x00".join(markers[:-1] if name == stale else markers)
                   for name, markers in classes.items()})


class InventoryReleaseTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.assets = {"overrides/" + path: (PACK / path).read_bytes() for path in (
            "shaderpacks/ExileLantern.zip", "config/defaultoptions/extra/config/iris.properties")}
        cls.classes = _INVENTORY_9 | _INVENTORY_CLIENT_9
        cls.fixed = jar(cls.classes)

    def check(self, layers, version=NIGHTLY_9):
        with ZipFile(BytesIO(zipped(self.assets | layers))) as archive:
            return release_version({"versionId": version}, archive)

    def test_complete_shared_and_separate_layers(self):
        self.assertEqual(self.check({CORE: self.fixed}), NIGHTLY_9)
        layers = {CORE: b"superseded", "client-" + CORE: self.fixed, "server-" + CORE: jar(_INVENTORY_9)}
        self.assertEqual(self.check(layers), NIGHTLY_9)

    def test_stale_side_replaces_the_whole_jar(self):
        for side in ("client", "server"):
            with self.subTest(side=side), self.assertRaisesRegex(ValueError, "3787.*" + side + "-overrides"):
                self.check({CORE: self.fixed, side + "-" + CORE: jar(self.classes, "inventory/HandGrid")})

    def test_each_changed_class_is_required(self):
        self.assertEqual(len(self.classes), 10)
        for name in self.classes:
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "3787"):
                self.check({CORE: jar(self.classes, name)})

    def test_missing_broken_and_historical(self):
        for layers in ({}, {CORE: b"broken"}, {"client-" + CORE: self.fixed}, {CORE: jar(_INVENTORY_9)}):
            with self.assertRaisesRegex(ValueError, "3787"):
                self.check(layers)
        old = "0.1.0-alpha.20261227.8"
        self.assertEqual(self.check({CORE: b"old"}, old), old)


if __name__ == "__main__":
    unittest.main()
