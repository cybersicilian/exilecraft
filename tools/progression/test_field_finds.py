import unittest
from types import SimpleNamespace

from field_finds import inspect


class Finds(unittest.TestCase):
    def setUp(self):
        self.pack = SimpleNamespace(retired_mobs=set(), last={'mod:coil': {'act': '3', 'change': 'keep'}}, item_models={'mod:coil'})
        self.rule = {'from': 'minecraft:copper_ingot', 'finds': [{'item': 'mod:coil', 'act': 3}]}
        self.table = {'pools': [{'entries': [{'type': 'minecraft:item', 'name': self.rule['from']}]}]}

    def verify(self):
        inspect('mod:construct', self.rule, self.table, self.pack)

    def test_plain_roll(self):
        self.verify()

    def test_must_still_drop_the_find_source(self):
        self.table.clear()
        self.assertRaisesRegex(ValueError, 'plain supply', self.verify)

    def test_skip_special_spoils(self):
        self.table['pools'].append({'entries': [{'type': 'minecraft:item', 'name': 'exile_commons:sapphire_bead'}]})
        self.assertRaisesRegex(ValueError, 'special spoils', self.verify)

    def test_player_date_cannot_precede_the_ledger(self):
        self.rule['finds'][0]['act'] = 2
        self.assertRaisesRegex(ValueError, 'at act', self.verify)

    def test_retired_species(self):
        self.pack.retired_mobs.add('mod:construct')
        self.assertRaisesRegex(ValueError, 'replaced species', self.verify)

    def test_missing_item_model(self):
        self.pack.item_models.clear()
        self.assertRaisesRegex(ValueError, 'live pack item', self.verify)

    def test_cut_choice(self):
        self.pack.last['mod:coil']['change'] = 'merge'
        self.assertRaisesRegex(ValueError, 'live pack item', self.verify)
