import tempfile
import unittest
from pathlib import Path

from consolidation import candidates, rank, reached, trial


class Consolidation(unittest.TestCase):
    table = dict(cut={"fixture": ["kept", "reached", "first", "second"], "other": ["id"],
                      "mysticalagriculture": ["seed"]}, keep=["fixture:kept"], enabled=[])

    def test_trial(self):
        original = candidates(self.table)
        new = trial(self.table, ["fixture:first"], {"fixture:reached"})
        self.assertEqual(new["enabled"], ["fixture"])
        self.assertEqual(candidates(new), {"fixture:first"})
        self.assertEqual(original, candidates(self.table))
        self.assertEqual(new["crops"], [])
        for invalid in ("fixture:kept", "fixture:reached", "fixture:missing", "fixture:*", "mysticalagriculture:seed"):
            with self.assertRaises(ValueError):
                trial(self.table, [invalid], {"fixture:reached"})
        for ids in ([], ["fixture:first", "other:id"], ["fixture:first"] * 2):
            with self.assertRaises(ValueError):
                trial(self.table, ids, set())

    def test_audit(self):
        with tempfile.TemporaryDirectory() as temp:
            paths = [Path(temp) / str(i) for i in range(3)]
            for i, path in enumerate(paths):
                path.write_text(f"fixture:part{i}\treader\n")
            self.assertEqual(reached(paths), {"fixture:part0", "fixture:part1", "fixture:part2"})
            with self.assertRaises(ValueError):
                reached([paths[0]] * 3)
            for bad in ("", "malformed", "bad id\treader"):
                paths[0].write_text(bad)
                with self.assertRaises(ValueError):
                    reached(paths)

    def test_census(self):
        text = "namespace\tblocks\tstates\titems\nfixture\t2\t7\t0\n\nblock\tstates\nfixture:kept\t5\nfixture:first\t2\n"
        self.assertEqual(rank(text, candidates(self.table)), [(2, "fixture:first")])
        with self.assertRaises(ValueError):
            rank(text + "fixture:first\t2\n", candidates(self.table))


if __name__ == "__main__":
    unittest.main()
