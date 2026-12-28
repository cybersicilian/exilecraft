"""Do not rank module totals using a truncated, stale or duplicated census."""
import contextlib
import io
import unittest

from furniture_census import reconcile

STOCK = ("namespace\tblocks\tstates\titems\n"
         "everycomp\t2\t10\t2\nitems_only\t0\t0\t1\n\n"
         "block\tstates\neverycomp:hc/first\t6\n")
FULL = "block\tstates\neverycomp:hc/second\t4\neverycomp:hc/first\t6\n"


class CensusTest(unittest.TestCase):
    def test_full_only(self):
        with contextlib.redirect_stdout(io.StringIO()) as output:
            self.assertIsNone(reconcile(STOCK, None))
            self.assertNotIn("everycomp:hc 2 10", output.getvalue())
            self.assertEqual(reconcile(STOCK, FULL), {"everycomp:hc/first", "everycomp:hc/second"})
            self.assertIn("everycomp:hc 2 10", output.getvalue())

    def test_reject_partial_duplicate_or_disagreement(self):
        for rows in (FULL.split("everycomp:hc/first")[0], FULL.replace("second", "first"),
                     FULL.replace("first", "third"), FULL.replace("4", "5"),
                     FULL.replace("6", "5").replace("4", "5"), FULL.replace("everycomp", "other")):
            with self.subTest(rows=rows), contextlib.redirect_stdout(io.StringIO()):
                with self.assertRaises(ValueError):
                    reconcile(STOCK, rows)


if __name__ == "__main__":
    unittest.main()
