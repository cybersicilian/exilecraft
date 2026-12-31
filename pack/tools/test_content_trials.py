"""Check omission guards, including errors that should stop a comparison before writing."""
import io
from pathlib import Path
import sys
import unittest
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parent))
import content_trials as trials


def fixture():
    pins = {slug: (Path(slug), "both", []) for slug in ("create", "create-railways-navigator", "dungeons-and-taverns")}
    pins["extended-wrenches"] = (Path("extra.jar"), "both", [("extra.jar", {"extendedwrenches"}, {})])
    return pins


class ContentTrials(unittest.TestCase):
    def test_cut_rejects_retired_pins_and_hidden_dependencies(self):
        pins = fixture()
        with self.assertRaisesRegex(ValueError, "retired pin"):
            trials.check_cut(pins, "client")
        del pins["extended-wrenches"]
        self.assertEqual(trials.check_cut(pins, "client"), 3)
        for target, *_ in trials.TRIALS.values():
            with self.subTest(target=target):
                with self.assertRaisesRegex(ValueError, "also provides"):
                    trials.check_cut(pins, "client", [("duplicate.jar", {target}, {})])
                rule = {"modId": target, "type": "required", "side": "SERVER"}
                addon = [("addon.jar", {"addon"}, {"addon": [rule]})]
                self.assertEqual(trials.check_cut(pins, "client", addon), 3)
                with self.assertRaisesRegex(ValueError, "requires"):
                    trials.check_cut(pins, "server", addon)
                rule["type"] = "optional"
                self.assertEqual(trials.check_cut(pins, "server", addon), 3)

    def test_factory_routes(self):
        trials.check_factory()

    def test_vanilla_and_rebuilt_sites(self):
        trials.check_sites()

    def test_side_specific_optional_and_required(self):
        pins = fixture()
        rule = {"modId": "extendedwrenches", "side": "SERVER", "type": "optional"}
        extras = [("sample.jar", {"sample"}, {"sample": [rule]})]
        files, optional = trials.compare(pins, "server", "extended-wrenches", extras)
        self.assertEqual(optional, ["sample.jar"])
        self.assertEqual(len(files), 3)
        rule["type"] = "required"
        self.assertEqual(trials.compare(pins, "client", "extended-wrenches", extras)[1], [])
        with self.assertRaisesRegex(ValueError, "requires extendedwrenches"):
            trials.compare(pins, "server", "extended-wrenches", extras)
        self.assertEqual(len(pins), 4)

    def test_client_only_trial_keeps_the_server_and_checks_its_dependencies(self):
        pins = fixture()
        key = "colorful-hearts"
        pins[key] = (Path("hearts.jar"), "client", [("hearts.jar", {"colorfulhearts"}, {})])
        expected = [pin[0] for pin in fixture().values()]
        for side in trials.SIDES:
            self.assertEqual(trials.compare(pins, side, key)[0], expected)
        needs = {"modId": "colorfulhearts", "side": "SERVER", "type": "required"}
        with self.assertRaisesRegex(ValueError, "requires colorfulhearts"):
            trials.compare(pins, "server", key, [("addon.jar", {"addon"}, {"addon": [needs]})])
        with self.assertRaisesRegex(ValueError, "lacks pin"):
            trials.compare(fixture(), "server", key)
        pins[key] = (Path("hearts.jar"), "typo", pins[key][2])
        with self.assertRaisesRegex(ValueError, "unknown side"):
            trials.compare(pins, "client", key)

    def test_nested_provider_cannot_survive_a_cut(self):
        inner, outer = io.BytesIO(), io.BytesIO()
        with ZipFile(inner, "w") as z:
            z.writestr("META-INF/neoforge.mods.toml", 'mods = [{modId="extendedwrenches"}]')
        with ZipFile(outer, "w") as z:
            z.writestr("META-INF/jarjar/duplicate.jar", inner.getvalue())
        with ZipFile(outer) as z:
            with self.assertRaisesRegex(ValueError, "also provides"):
                trials.compare(fixture(), "client", "extended-wrenches", list(trials.metadata(z, "host.jar")))

    def test_dropping_the_base_pack_is_rejected(self):
        pins = fixture()
        del pins["dungeons-and-taverns"]
        with self.assertRaisesRegex(ValueError, "lost a base mod"):
            trials.compare(pins, "client", "extended-wrenches")
