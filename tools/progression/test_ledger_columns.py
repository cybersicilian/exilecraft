"""Catch broken fields before a spreadsheet import or a generated progression page drops them."""
import csv
import unittest
from pathlib import Path

LEDGER = Path(__file__).resolve().parents[2] / "docs/progression/ledger"


class LedgerColumns(unittest.TestCase):
    def test_every_field_has_a_column(self):
        paths = sorted(LEDGER.glob("*.csv"))
        self.assertTrue(paths, "no progression ledgers found")
        for path in paths:
            with self.subTest(ledger=path.stem), path.open(encoding="utf-8", newline="") as source:
                rows = csv.reader(source, strict=True)
                header = next(rows)
                self.assertEqual(len(header), len(set(header)))
                for row in rows:
                    self.assertEqual(len(row), len(header), f"{path.name} line {rows.line_num}")


if __name__ == "__main__":
    unittest.main()
