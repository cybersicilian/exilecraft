"""Prove what a supply substitution may and may not touch. No game or generated outputs needed."""
import copy
import unittest

import field_goods as field


class FieldGoodsTest(unittest.TestCase):
    dates = {'early:fibre': 0, 'mill:wire': 2, 'stars:foil': 9}
    options = {'groups': {'supplies': {'limit': 3, 'choices': list(dates)}},
               'places': [], 'defaults': {'minecraft:bread': 'supplies'}}

    def test_picker_never_advances_an_act(self):
        for act in range(11):
            made = {field.pick(self.dates, act, self.dates, n) for n in range(32)}
            self.assertTrue(made)
            self.assertTrue(all(self.dates[i] <= act for i in made))
            self.assertIn(max(a for a in self.dates.values() if a <= act), {self.dates[i] for i in made})
        self.assertIsNone(field.pick(['absent:wire', 'stars:foil'], 8, self.dates, 42))

    def test_no_bogus_raft_matches_on_the_minecraft_namespace(self):
        book = field.catalog()
        self.assertEqual(field.role(book, 'minecraft:chests/stronghold_library', 'overworld', 'minecraft:paper'), 'archive')
        self.assertEqual(field.role(book, 'minecraft:chests/shipwreck_supply', 'overworld', 'minecraft:paper'), 'rigging')
        self.assertEqual(field.role(book, 'm:chests/factory', 'overworld', 'minecraft:iron_ingot'), 'workshop')
        self.assertEqual(field.role(book, 'm:chests/other', 'the Sift', 'minecraft:potato'), 'sift_food')

    def test_one_pass_preserves_money_and_repeated_roll_odds(self):
        entry = {'type': 'minecraft:item', 'name': 'minecraft:bread', 'weight': 5, 'quality': 1, 'functions': [
            {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 12}}]}
        money = {'type': 'exile_commons:coins', 'value': 123}
        pool = {'conditions': [{'condition': 'exile_wilderness:ring', 'rings': ['wake', 'hardlands']}],
                'rolls': 4, 'entries': [entry, money, dict(copy.deepcopy(entry), conditions=[{'condition': 'm:rare'}])]}
        for i in range(100):
            name = f'm:chests/house_{i}'
            table = {'pools': [copy.deepcopy(pool)]}
            changes = field.dress(name, table, self.dates, 'overworld', {'wake': 0, 'hardlands': 6}, self.options)
            if changes:
                expected = copy.deepcopy(pool)
                expected['entries'][0]['name'] = 'early:fibre'
                expected['entries'][0]['functions'][0]['count']['max'] = 3
                self.assertEqual(table, {'pools': [expected]})
                self.assertFalse(field.dress(name, table, self.dates, 'overworld', {'wake': 0, 'hardlands': 6}, self.options))
                return
        self.fail('the fixture never matched')

    def test_preserve_authored_and_unbounded_entries(self):
        plain = {'type': 'minecraft:item', 'name': 'minecraft:bread'}
        for extra in [{'conditions': [{}]}, {'type': 'minecraft:loot_table'}, {'type': 'minecraft:tag'},
                      {'functions': [{'function': 'minecraft:set_name'}]},
                      {'functions': [{'function': 'minecraft:set_count', 'count': 2, 'add': True}]},
                      {'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:score'}}]}]:
            self.assertFalse(field.allowed({**plain, **extra}))

    def test_reject_block_only_cut_undated_and_reserved(self):
        ledger = {k: {'act': str(a), 'change': 'keep'} for k, a in self.dates.items()}
        field.validate(self.options, ledger, self.dates)
        with self.assertRaises(ValueError):
            field.validate(self.options, ledger, {'early:fibre'})
        for bad in ({'act': '-'}, {'change': 'cut'}, {'change': 'hide'}, {'change': 'merge'}, {'gate': 'worldgen only'}):
            broken = copy.deepcopy(ledger)
            broken['mill:wire'].update(bad)
            with self.assertRaises(ValueError):
                field.validate(self.options, broken, self.dates)


if __name__ == '__main__':
    unittest.main()
