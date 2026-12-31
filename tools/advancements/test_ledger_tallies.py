"""A counter already saved in a world keeps its original name across broader matches."""
import unittest

from gen import check_tally, criterion


class LedgerTallies(unittest.TestCase):
    def test_preserves_partial_count(self):
        for kind in [{"kind": "hint", "trigger": "place"}, {"kind": "kill"}]:
            record = {**kind, "match": "a|b|#c:others", "tally": "a|b", "count": 2}
            problems, tallies = [], {}
            check_tally("one", record, tallies, problems)
            check_tally("two", dict(record, count=4), tallies, problems)
            self.assertEqual([], problems)
            self.assertEqual("a|b", criterion(record)["conditions"]["tally"])
            check_tally("unrelated", dict(record, match="a|b|d"), tallies, problems)
            self.assertIn("different events", problems[0])

    def test_rejects_no_old_route_or_untracked_count(self):
        record = {"kind": "kill", "match": "a|b", "count": 3, "tally": "a"}
        for override in [dict(tally="z"), dict(tally=""), dict(match="ab|c"), dict(count=1), dict(kind="have")]:
            problems = []
            check_tally("bad match", dict(record, **override), {}, problems)
            self.assertTrue(problems)
