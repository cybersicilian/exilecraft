"""Exercise every advertised opening route without giving any unchosen side guides."""
import json
import unittest
from pathlib import Path

from walk import Player, load, walk

HERE = Path(__file__).resolve().parent
LAND = 'exile_core:landfall/'
FRONT = 'exile_frontier:'
STEAM = FRONT + 'shards_and_steam/'


class OpeningRoutes(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, tabs = load()
        cls.tabs = sorted(tabs, key=lambda t: t['act'])
        cls.routes = {}
        for tab in cls.tabs[:4]:
            for key in tab['required']:
                if '/route_' not in key:
                    continue
                ways = cls.advs[key]['criteria']['c0']['conditions']['advancements']
                assert all(w in cls.advs for w in ways), key
                cls.routes[key] = ways

    def attempt(self, selections, omitted=()):
        p = Player(self.advs, self.tabs)
        p.award_own(self.tabs[0]['root'])
        for route, ways in self.routes.items():
            if route not in omitted:
                p.award_own(selections.get(route, ways[0]))
        p.settle()
        return p

    def test_every_alternative_without_its_siblings(self):
        self.assertEqual(99, len(self.routes))
        for key, ways in self.routes.items():
            if len(ways) < 2:
                continue
            for way in ways:
                with self.subTest(route=key, selected=way):
                    p = self.attempt({key: way})
                    self.assertTrue(p.has(key))
                    self.assertTrue(p.has(self.tabs[4]['root']), p.next())
                    for other in set(ways) - {way}:
                        self.assertFalse(p.has(other), other)

    def test_all_last_choices_together(self):
        p = self.attempt({k: ways[-1] for k, ways in self.routes.items()})
        self.assertEqual(4, p.act(), p.next())

    def test_wheel_is_not_flour_and_bosses_cannot_be_skipped(self):
        for i, route in enumerate(('flour', 'ring', 'matriarch', 'mossback')):
            key = self.tabs[i]['root'].removesuffix('root') + 'route_' + route
            p = self.attempt({}, [key])
            self.assertEqual(i, p.act(), key)
            self.assertFalse(p.has(key))
            self.assertIsNotNone(p.next())
            for way in self.routes[key]:
                q = self.attempt({key: way})
                self.assertEqual(4, q.act(), way)

    def test_heart_credit_without_bypassing_the_boss(self):
        key = STEAM + 'discord_hearts'
        for trigger in ('exile_core:slain', 'exile_core:holding'):
            p = self.attempt({}, [STEAM + 'route_hearts', STEAM + 'route_matriarch'])
            self.assertFalse(p.has(key))
            criterion, = [name for name, rule in self.advs[key]['criteria'].items()
                          if rule['trigger'] == trigger]
            p.done[key].add(criterion)
            p.settle()
            self.assertTrue(p.has(key))
            self.assertEqual(2, p.act())
            p.award_own(STEAM + 'matriarch')
            p.settle()
            self.assertEqual(4, p.act())

    def test_first_day_and_early_machine_locks(self):
        p = Player(self.advs, self.tabs)
        for part in ('root', 'awake', 'hands', 'edge'):
            p.award_own(LAND + part)
        p.settle()
        self.assertTrue(p.has(LAND + 'edge'))
        self.assertFalse(p.has(LAND + 'first_night'))
        root = HERE.parents[1] / 'mods/exile-core/src/main/resources/data/exile_core/exile/step_locks'
        locks = [lock for path in root.glob('*.json') for lock in json.loads(path.read_text())['locks']]
        for item, unwanted in [('create:mechanical_press', {'anvil', 'quench'}),
                               ('exile_core:cupel_hearth', {'grey_metals'}),
                               ('create:blaze_burner', {'pipes', 'coke'})]:
            hits = [l for l in locks if any(item in m.split('|') for m in l['items'])]
            self.assertEqual(1, len(hits), item)
            needs = {dep.split('/')[-1] for group in hits[0]['needs'] for dep in group}
            self.assertFalse(needs & unwanted, item)

    def test_wayfinder_prepares_machines_before_their_locks(self):
        steps, problems = walk(self.advs, self.tabs)
        self.assertEqual([], problems)
        for act, early, late in [(0, 'alloy', 'turning'), (1, 'press', 'anvil'),
                                 (1, 'zinc', 'brass'), (2, 'boiler', 'steam'),
                                 (2, 'cupel', 'grey_metals'), (3, 'magnetic', 'magnet'),
                                 (3, 'mana_pool', 'novice')]:
            self.assertLess(steps[act].index(early), steps[act].index(late), (early, late))

    def test_side_content_doubled_without_adding_mandatory_grind(self):
        for tab, baseline in zip(self.tabs, (48, 44, 40, 38)):
            nodes = json.loads((HERE / 'tabs' / (tab['id'].split(':')[1] + '.json')).read_text())['nodes']
            objectives = [n for k, n in nodes.items() if not k.startswith('route_')]
            self.assertGreaterEqual(len(objectives), 2 * baseline)
            challenges = [n for n in objectives if n.get('frame') == 'challenge' and
                          not n.get('required') and not n.get('any') and len(n['criteria']) >= 3]
            self.assertGreaterEqual(len(challenges), 8)


if __name__ == '__main__':
    unittest.main()
