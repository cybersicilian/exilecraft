"""Exercise every advertised opening route without giving any unchosen side guides."""
import json
import unittest
from pathlib import Path

from walk import EARNED, Player, load, walk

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
                way = selections.get(route, ways[0])
                if way == LAND + 'roof':
                    # Only this choice builds both pieces from scratch. The bedroom route stays independent.
                    for part in ('pegs', 'frame', 'weave', 'rack', 'wattle', 'pallet'):
                        p.award_own(LAND + part)
                p.award_own(way)
        p.settle()
        return p

    def test_first_food_and_kitchen(self):
        berries = 'exile_core:foraging/berries'
        self.assertIn(berries, self.routes[LAND + 'route_food'])
        self.assertEqual({'c0'}, set(self.advs[berries]['criteria']))
        fruits = self.advs[berries]['criteria']['c0']['conditions']['match'].split('|')
        opening = self.advs['exile_core:foraging/root']['criteria']['c0']['conditions']
        self.assertTrue(set(fruits) <= set(opening['match'].split('|')))
        kitchen = self.advs['exile_core:kitchen/root']['criteria']['c0']['conditions']
        self.assertTrue(kitchen['any'])
        self.assertCountEqual(self.routes[LAND + 'route_eat'], kitchen['advancements'])
        hot = self.advs[LAND + 'hot_meal']['criteria']
        self.assertEqual([LAND + 'fire'], hot['after']['conditions']['advancements'])
        self.assertEqual('eat', hot['c0']['conditions']['trigger'])
        self.assertNotIn(LAND + 'hot_meal', self.tabs[0]['required'])

    def test_every_alternative_without_its_siblings(self):
        # The transfer and stock-control trials replace three compulsory equipment steps.
        self.assertEqual(92, len(self.routes))
        spine = json.loads((HERE.parent / 'stages' / 'spine.json').read_text())['acts']
        expected = {tab['root'].removesuffix('root') + 'route_' + step['id']
                    for tab in self.tabs[:4] for step in spine[str(tab['act'])]}
        self.assertEqual(expected, set(self.routes))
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
        self.assertFalse(p.has(LAND + 'wattle'))
        self.assertFalse(p.has(LAND + 'pallet'))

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

    def test_each_act_can_finish_its_optional_branches_before_moving_on(self):
        player = Player(self.advs, self.tabs)
        acts = {t['id'] for t in self.tabs}
        for tab in self.tabs[:4]:
            player.award_own(tab['root'])
            player.settle()
            self.assertTrue(player.has(tab['root']), tab['id'])
            todo = set(tab['nodes'])
            # Trade tabs supply real steps such as smithing/cast. Never grant a future act.
            for key in todo:
                for rule in self.advs[key]['criteria'].values():
                    if rule['trigger'] == EARNED:
                        for dep in rule['conditions']['advancements']:
                            if dep.split('/')[0] not in acts:
                                player.award_own(dep)
            player.settle()
            while todo:
                for key in todo:
                    adv = self.advs[key]
                    if adv.get('parent') and not player.has(adv['parent']):
                        continue
                    if all(r['trigger'] != EARNED or k in player.done[key]
                           for k, r in adv['criteria'].items()):
                        player.award_own(key)
                player.settle()
                rest = {key for key in todo if not player.has(key)}
                self.assertNotEqual(rest, todo, f"Unreachable in {tab['id']}: {sorted(rest)}")
                todo = rest

    def test_multi_step_challenges_require_each_distinct_action(self):
        player = Player(self.advs, self.tabs)
        for tab, minimum in zip(self.tabs, (8, 22, 10, 15)):
            count = 0
            for key in tab['nodes']:
                adv = self.advs[key]
                if adv.get('display', {}).get('frame') != 'challenge' or key in tab['required']:
                    continue
                parts = {k: r for k, r in adv['criteria'].items() if r['trigger'] != EARNED}
                if len(parts) < 3 or any(len(group) != 1 for group in adv.get('requirements', [])):
                    continue
                self.assertEqual(len(parts), len({json.dumps(r, sort_keys=True) for r in parts.values()}), key)
                player.done[key].update(adv['criteria'])
                self.assertTrue(player.has(key))
                for name in parts:
                    player.done[key].remove(name)
                    self.assertFalse(player.has(key), (key, name))
                    player.done[key].add(name)
                count += 1
            self.assertGreaterEqual(count, minimum, tab['id'])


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
