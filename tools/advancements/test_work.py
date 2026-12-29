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

    def test_late_outcomes_have_independent_witnesses(self):
        for name, choices in {
            'foundry_keeper/frogport': {'sorted', 'create:frogport_builtin'},
            'slag_regent/timetable': {'scheduled_train', 'exile_core:rail_between_towns'},
            'warden/excavator': {'vein', 'excavated'},
            'wither/processor': {'clean_press'},
            'ender_dragon/autocraft': {'restocked', 'create:factory_gauge_builtin'},
            'above_the_sky/rocket': {'orbital_air'},
            'hollow_star/lens': {'crown_lens'},
        }.items():
            step = self.advs['exile_frontier:' + name]
            direct = {k: c for k, c in step['criteria'].items() if c['trigger'] != EARNED}
            self.assertIn(list(direct), step['requirements'], name)
            def event(c):
                if c['trigger'] != 'exile_core:hint':
                    return c['trigger']
                cond = c['conditions']
                return cond.get('match', cond['trigger'])
            self.assertEqual(choices, set(map(event, direct.values())), name)

    def test_no_equipment_backdoors_on_late_routes(self):
        # A boss, a later act or an automatic parent link must not make an optional build compulsory.
        from walk import Player
        removed = {
            'foundry_keeper': 'packager stock_ticker turtle',
            'slag_regent': 'rails',
            'warden': 'core_sample rich_ground',
            'wither': 'asphalt catenary',
            'ender_dragon': 'network storage_bus bulk_cell requester cannon_interface',
            'above_the_sky': 'implant hermetic_seal spatial',
        }
        skip = {'exile_frontier:' + t + '/' + n for t, names in removed.items() for n in names.split()}
        skip.add('exile_commons:commons/rail_town')
        self.assertTrue(skip <= self.advs.keys())
        # walk.load reads first-party tabs only. Model Create's real requirement as present
        # and unearned, because missing third-party advancements are intentionally waived.
        advs = dict(self.advs)
        advs['create:packager'] = {'criteria': {'0': {'trigger': 'create:packager_builtin'}}}
        skip.add('create:packager')
        player = Player(advs, self.tabs)
        for key in advs.keys() - skip:
            player.award_own(key)
        player.settle()
        for tab in self.tabs:
            missing = [k for k in tab['required'] if not player.has(k)]
            self.assertFalse(missing, (tab['id'], missing))
        self.assertEqual([], [k for k in skip if player.has(k)])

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
