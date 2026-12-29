"""Checks against the generated criteria read by the server, including the alternate solutions."""
import json
import unittest
from pathlib import Path

from walk import EARNED, load

ROOT = Path(__file__).resolve().parents[2]
LAND = 'exile_core:landfall/'
RING = 'exile_frontier:tolling_ring/'
STEAM = 'exile_frontier:shards_and_steam/'
SPARK = 'exile_frontier:first_spark/'


class WorkTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()

    def test_possession_and_placement_cannot_award_work(self):
        for prefix, nodes in (
            (LAND, {'turning': 'mill', 'flour': 'flour', 'quarry_rocker': 'wash_ore'}),
            (RING, {'cart': 'haul', 'horse_crank': 'horse_mill', 'brass': 'brass'}),
            (STEAM, {'steam': 'steam', 'deed': 'outpost'}),
            (SPARK, {'overhead': 'transmit', 'vault': 'vault', 'drawer_controller': 'drawers',
                     'storehouse': 'storehouse'}),
        ):
            for name, work in nodes.items():
                adv = self.advs[prefix + name]
                (key, rule), = [(k, r) for k, r in adv['criteria'].items() if r['trigger'] != EARNED]
                self.assertEqual('exile_core:hint', rule['trigger'])
                self.assertEqual({'trigger': 'exile_core:work', 'match': work, 'count': 1}, rule['conditions'])
                self.assertIn([key], adv['requirements'])

    def test_ways_solve_the_same_problem(self):
        for step, choices in (
            (RING + 'road', [RING + 'cart', RING + 'horse_crank']),
            (RING + 'market', [RING + 'market', 'exile_commons:commons/calling']),
            (STEAM + 'feast', [STEAM + 'feast', STEAM + 'deed']),
            (SPARK + 'vault', [SPARK + 'drawer_controller', SPARK + 'vault', SPARK + 'storehouse']),
        ):
            tab, name = step.split('/')
            rule = self.advs[tab + '/route_' + name]['criteria']['c0']
            self.assertEqual(EARNED, rule['trigger'])
            self.assertTrue(rule['conditions']['any'])
            self.assertCountEqual(choices, rule['conditions']['advancements'])
        for step, event in [(RING + 'market', 'exile_commons:trade'),
                            ('exile_commons:commons/calling', 'exile_legends:ask_done'),
                            (LAND + 'harvest', 'exile_core:in_season')]:
            self.assertEqual(event, self.advs[step]['criteria']['c0']['conditions']['trigger'])

    def test_machine_locks_survive_the_switch_to_work(self):
        root = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/exile/step_locks'
        locks = {lock['key']: lock for path in root.glob('*.json') for lock in json.loads(path.read_text())['locks']}
        for step, item, prerequisite in (
            ('0/wheel', 'create:millstone', LAND + 'alloy'),
            ('1/brass', 'create:mechanical_mixer', RING + 'press'),
            ('2/steam', 'create:steam_engine', STEAM + 'boiler'),
            ('3/overhead', 'createaddition:alternator', STEAM + 'steam'),
        ):
            self.assertIn(item, locks[step]['items'])
            self.assertIn([prerequisite], locks[step]['needs'])


if __name__ == '__main__':
    unittest.main()
