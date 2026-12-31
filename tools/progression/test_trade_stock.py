"""Invariant checks for actual, optional and missing suppliers."""
from types import SimpleNamespace
import unittest

import trade_stock as stock


class RetailTest(unittest.TestCase):
    @staticmethod
    def pack():
        ledger = {f'mod:part_{a}': {'act': str(a), 'change': 'keep'} for a in range(11)}
        ledger.update({f'mod:{change}': {'act': '0', 'change': change} for change in stock.RETIRED})
        return SimpleNamespace(items=set(ledger), item_models=set(ledger), last=ledger)

    def test_all_boundaries_and_unique_optional_tags(self):
        import json
        pack = self.pack()
        items = {f'mod:part_{a}' for a in range(11)}
        dates = stock.dates(pack, items, set(), {'mod:part_0'})
        for act, (path, text) in enumerate(stock.render(dates), 1):
            self.assertEqual(path.stem, f'act_{act}')
            self.assertEqual(json.loads(text)['values'], [{'id': f'mod:part_{act}', 'required': False}])

    def test_no_retired_or_unknown_direct_goods(self):
        pack = self.pack()
        for i in ('mod:removed', 'mod:merge', 'mod:hide', 'mod:cut'):
            with self.assertRaises(ValueError):
                stock.dates(pack, {i}, {i}, set())
        self.assertEqual(stock.dates(pack, set(), {'mod:hide', 'mod:cut', 'mod:merge'}, set()), {})

    def test_a_blockstate_does_not_prove_an_item_exists(self):
        pack = self.pack()
        pack.item_models.remove('mod:part_0')
        with self.assertRaisesRegex(ValueError, 'item model'):
            stock.dates(pack, {'mod:part_0'}, set(), set())

    def test_no_permission_from_ledger_alone(self):
        pack = self.pack()
        pack.items.remove('mod:part_0')
        with self.assertRaises(ValueError):
            stock.dates(pack, {'mod:part_0'}, set(), set())

    def test_no_late_stock_in_a_shared_or_unconditional_payment(self):
        for act in range(1, 11):
            with self.assertRaises(ValueError):
                stock.dates(self.pack(), set(), set(), {f'mod:part_{act}'})

    def test_no_unknown_date(self):
        for date in ('', '-', '11'):
            pack = self.pack()
            pack.last['mod:part_1']['act'] = date
            with self.assertRaises(ValueError):
                stock.dates(pack, set(), {'mod:part_1'}, set())


if __name__ == '__main__':
    unittest.main()
