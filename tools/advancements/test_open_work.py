"""Exercise generated routes, including indirect boss requirements and legacy paths."""
import unittest

from walk import Player, load


class OpenWorkTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()

    def finish(self, skipped):
        self.assertLessEqual(skipped, self.advs.keys())
        player = Player(self.advs, self.tabs)
        for key in self.advs.keys() - skipped:
            player.award_own(key)
        player.settle()
        for tab in self.tabs:
            self.assertEqual([], [key for key in tab['required'] if not player.has(key)], tab['id'])
        self.assertFalse(any(player.has(key) for key in skipped))

    def test_every_required_act_can_be_earned_without_a_single_skill_criterion(self):
        for method in ('exile_core:formed', 'exile_core:operated'):
            player = Player(self.advs, self.tabs)
            for key, adv in self.advs.items():
                for name, c in adv['criteria'].items():
                    if c['trigger'] in ('exile_core:skill', 'exile_core:earned'):
                        continue
                    if 'operated' in adv['criteria'] and c['conditions']['trigger'] != method:
                        continue
                    player.done[key].add(name)
            player.settle()
            for tab in self.tabs:
                self.assertEqual([], [k for k in tab['required'] if not player.has(k)], (tab['id'], method))

    def test_formation_or_operation_and_the_act(self):
        for trade, machine in [('smithing/trip_hammer', 'trip_hammer_forge'),
                               ('engineering/grand_assembly', 'grand_assembly'),
                               ('alchemy/great_cauldron', 'great_cauldron')]:
            key = 'exile_core:' + trade
            adv = self.advs[key]
            self.assertNotIn('c1', adv['criteria'])  # previously the level criterion on existing saves
            player = Player(self.advs, self.tabs)
            player.done[key].add('after')
            self.assertFalse(player.has(key))
            for name, trigger in [('c0', 'formed'), ('operated', 'operated')]:
                self.assertEqual({'trigger': 'exile_core:' + trigger, 'match': 'exile_core:' + machine,
                                  'count': 1}, adv['criteria'][name]['conditions'])
                player.done[key] = {name}
                self.assertFalse(player.has(key))
                player.done[key].add('after')
                self.assertTrue(player.has(key))

    def test_unscripted_route(self):
        skip = {'exile_frontier:' + tab + '/' + node for tab, names in {
            'tolling_ring': 'pipes',
            'shards_and_steam': 'arm battery ejector',
            'first_spark': 'computer',
            'foundry_keeper': 'steel_plate',
            'slag_regent': 'fireproof',
            'warden': 'soundproof',
            'wither': 'diesel_engine',
            'ender_dragon': 'lead_lining',
            'above_the_sky': 'ward_torch',
        }.items() for node in names.split()}
        self.finish(skip | {'exile_core:landfall/table', 'exile_core:kitchen/board',
                            'exile_core:engineering/logic', 'exile_core:engineering/breaker'})

    def test_existing_alternatives(self):
        self.finish({'exile_core:landfall/supper', 'exile_frontier:foundry_keeper/protected',
                     'exile_frontier:slag_regent/nether_depot', 'exile_frontier:wither/clean_delivery',
                     'exile_frontier:above_the_sky/moon_food'})

    def test_required_pilots_measure_work(self):
        for tab, step, event in [('tolling_ring', 'fluids', 'water'), ('shards_and_steam', 'arm', 'gap'),
                                 ('first_spark', 'logic', 'regulated'), ('warden', 'soundproof', 'quiet'),
                                 ('ender_dragon', 'lining', 'shielded')]:
            prefix = 'exile_frontier:' + tab + '/'
            route = self.advs[prefix + 'route_' + step]
            self.assertEqual([prefix + event], route['criteria']['c0']['conditions']['advancements'])
            rule = self.advs[prefix + event]['criteria']['c0']
            self.assertEqual({'trigger': 'exile_core:work', 'match': event, 'count': 1}, rule['conditions'])

    def test_source_precedes_shielding(self):
        prefix = 'exile_frontier:ender_dragon/route_'
        def deps(name):
            return {adv for key, rule in self.advs[prefix + name]['criteria'].items()
                    if key.startswith('after') for adv in rule['conditions']['advancements']}
        self.assertIn(prefix + 'reactor', deps('lining'))
        self.assertNotIn(prefix + 'lining', deps('uranium'))
