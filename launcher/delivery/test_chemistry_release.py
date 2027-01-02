"""No network, credentials, tags or uploads."""
from hashlib import sha256
from io import BytesIO
import json
import unittest
from unittest.mock import patch
from zipfile import ZipFile
import pack_version as versions

LABEL = "0.1.0-alpha.20270101.10.2"


class Release(unittest.TestCase):
    def test_unapproved(self):
        raw = BytesIO()
        with ZipFile(raw, "w") as z:
            z.writestr("modrinth.index.json", json.dumps({"versionId": LABEL}))
        with ZipFile(raw) as z:
            for version in (LABEL, "0.10.2", LABEL + "-rc1"):
                with self.assertRaisesRegex(ValueError, "#3889"):
                    versions.release_version({"versionId": version}, z)
            versions.require_chemistry(LABEL[:-1] + "1", archive=z)

    def test_pinned_evidence(self):
        record = dict(version=LABEL, archive="a"*64, manifest="b"*64, evidence="c"*64, counts="d"*64,
                      registry=True, generated=True, components=True, tooltips=True,
                      recipes=True, providers=True, noSurplus=True)
        with patch.object(versions, "CHEMISTRY_APPROVALS", (record,)):
            with patch("subprocess.run") as replay:
                replay.return_value.returncode = 1
                with self.assertRaisesRegex(ValueError, "#3889"):
                    versions.require_chemistry(LABEL, checksum="a"*64, manifest="b"*64)
                replay.return_value.returncode = 0
                versions.require_chemistry(LABEL, checksum="a"*64, manifest="b"*64)
                self.assertEqual(replay.call_count, 2)
            for args in ({}, {"checksum": "d"*64}, {"manifest": "d"*64}):
                with self.assertRaisesRegex(ValueError, "#3889"):
                    versions.require_chemistry(LABEL, **args)
            record["noSurplus"] = False
            with self.assertRaisesRegex(ValueError, "#3889"):
                versions.require_chemistry(LABEL, checksum="a"*64)

    def test_promotion_before_write(self):
        from publish import Publisher
        raw = json.dumps({"versionId": LABEL}).encode()
        with patch.object(Publisher, "call", return_value=raw) as call:
            with self.assertRaisesRegex(ValueError, "#3889"):
                Publisher.__new__(Publisher).switch("nightly", sha256(raw).hexdigest(), None)
            self.assertEqual(call.call_count, 1)
            self.assertEqual(call.call_args.args[0], "GET")


if __name__ == "__main__":
    unittest.main()
