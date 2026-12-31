"""Check effective client capability without building a game or publishing."""
from io import BytesIO
import unittest
from zipfile import ZipFile

from pack_version import archive_version, release_version
from test_inventory_release import CORE, zipped


class CompactRelease(unittest.TestCase):
    index = {"versionId": "0.1.0-alpha.20261227.10"}
    markers = {"META-INF/exilecraft/" + key: b"yes"
               for key in ("compact-v1", "optimizations-v1", "client-features-v1")}

    def check(self, layers):
        with ZipFile(BytesIO(zipped(layers))) as pack:
            return release_version(self.index, pack)

    def test_effective_layer(self):
        jar = zipped(self.markers)
        self.assertEqual(self.check({CORE: jar}), self.index["versionId"])
        self.check({CORE: b"old", "client-" + CORE: jar, "server-" + CORE: b"host"})
        for stale in (b"invalid", zipped({})):
            with self.assertRaisesRegex(ValueError, "client-overrides"):
                self.check({CORE: jar, "client-" + CORE: stale})

    def test_each_capability_and_missing_core(self):
        for marker in self.markers:
            with self.subTest(marker=marker), self.assertRaisesRegex(ValueError, marker.split("/")[-1]):
                self.check({CORE: zipped({k:v for k,v in self.markers.items() if k != marker})})
        with self.assertRaisesRegex(ValueError, "4 GiB"):
            self.check({"server-" + CORE: zipped(self.markers)})

    def test_stage_and_previous_label(self):
        with ZipFile(BytesIO(zipped({}))) as pack:
            self.assertEqual(archive_version(self.index, pack), self.index["versionId"])
            old = {"versionId": "0.1.0-alpha.20261227.8"}
            self.assertEqual(release_version(old, pack), old["versionId"])
