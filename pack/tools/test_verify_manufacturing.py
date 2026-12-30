"""Exercise both sides of the pack, including shadowed JARs and loose overrides."""
from collections import Counter
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
import warnings
from zipfile import ZipFile

from verify_manufacturing import differences, resolved


def pack(entries):
    buf = BytesIO()
    with ZipFile(buf, "w") as archive:
        for name, raw in entries:
            archive.writestr(name, raw)
    return buf.getvalue()


class PackagedManufacturingTest(unittest.TestCase):
    def setUp(self):
        folder = TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.source = Path(folder.name) / "order.json"
        self.source.write_text('{"materials": [1, 2], "yield": 3}')
        self.match = b'{"yield": 3, "materials":[1, 2]}'
        self.changed = b'{"yield": 4, "materials":[1, 2]}'
        self.jar = "mods/craft.jar"
        self.path = "global/refund.json"
        self.shared = "overrides/" + self.path
        self.expected = {self.jar: {"Rules.class": None, "order.json": self.source}, "": {self.path: self.source}}
        self.classes = [("Rules.class", b"\xca\xfe\xba\xbe")]
        self.content = self.classes + [("order.json", self.match)]
        self.default = [("overrides/" + self.jar, pack(self.content)), (self.shared, self.match)]

    def results(self, entries):
        with ZipFile(BytesIO(pack(entries))) as archive:
            return differences(archive, self.expected)

    def test_common_files_match_both_sides_despite_key_order(self):
        self.assertEqual([], self.results(self.default))

    def test_client_jar_replaces_the_whole_jar(self):
        entry = "client-overrides/" + self.jar
        self.assertEqual([f"missing {entry}!/order.json"],
                         self.results(self.default + [(entry, pack(self.classes))]))

    def test_server_override_of_one_file_is_independent(self):
        entry = "server-" + self.shared
        self.assertEqual([f"changed {entry}"], self.results(self.default + [(entry, self.changed)]))
        self.assertEqual([f"invalid JSON {entry}"], self.results(self.default + [(entry, b"{")]))

    def test_both_sides_can_override_a_stale_shared_resource(self):
        entries = [("client-" + self.shared, self.match), ("server-" + self.shared, self.match)]
        self.assertEqual([], self.results(self.default[:1] + [(self.shared, self.changed)] + entries))
        self.assertEqual({k for k, _ in entries}, resolved(Counter(k for k, _ in entries), self.path))

    def test_array_order_and_boolean_values_matter(self):
        for raw in [b'{"materials":[2,1],"yield":3}', b'{"materials":[true,2],"yield":3}']:
            self.assertEqual([f"changed {self.shared}"], self.results(self.default[:1] + [(self.shared, raw)]))

    def test_duplicate_entries_are_never_silently_selected(self):
        with warnings.catch_warnings():
            warnings.filterwarnings("ignore", message="Duplicate name:", category=UserWarning)
            self.assertEqual([f"duplicate {self.shared}"], self.results(self.default + self.default[1:]))

    def test_missing_pack_and_invalid_class_are_reported(self):
        self.assertEqual([f"missing overrides/{self.jar}", f"missing {self.shared}"], self.results([]))
        jar = pack([("Rules.class", b"text"), ("order.json", self.match)])
        self.assertEqual([f"invalid class overrides/{self.jar}!/Rules.class"],
                         self.results([("overrides/" + self.jar, jar), *self.default[1:]]))


if __name__ == "__main__":
    unittest.main()
