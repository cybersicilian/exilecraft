import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('first_days_check', Path(__file__).with_name('check.py'))
assert spec and spec.loader
check = importlib.util.module_from_spec(spec)
spec.loader.exec_module(check)


class ContractTest(unittest.TestCase):
    def test_missing_guidance_and_fixture_are_reported(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            lang = root / check.LANG.relative_to(check.ROOT)
            lang.parent.mkdir(parents=True)
            lang.write_text(json.dumps({key: ' '.join(words) for key, words in check.GUIDANCE.items()}))
            for path, names in check.FIXTURES.items():
                fixture = root / path
                fixture.parent.mkdir(parents=True, exist_ok=True)
                fixture.write_text('\n'.join(f'void {name}(' for name in names))
            self.assertEqual([], check.check(root))
            lang.write_text('{}')
            (root / next(iter(check.FIXTURES))).unlink()
            failures = check.check(root)
            self.assertTrue(any('missing text' in failure for failure in failures))
            self.assertTrue(any('CrucibleGameTest' in failure for failure in failures))


if __name__ == '__main__':
    unittest.main()
