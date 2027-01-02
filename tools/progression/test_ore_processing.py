"""Mutation checks for the ore ladder, independent of a local mod installation."""
from fractions import Fraction
import unittest

import check_ore_processing as audit
import ore_processing as ore


class OreTest(unittest.TestCase):
    def setUp(self):
        self.table = ore.flows()
        self.recipes = {}
        for path, data in ore.machines(self.table):
            ns, _, *parts = path.relative_to(ore.DATA).with_suffix('').parts
            self.recipes[ns + ':' + '/'.join(parts)] = data
        for m in ore.GRIT:
            small = dict(item=f'oritech:small_{m}_clump')
            self.recipes[f'oritech:{m}_clump'] = dict(ingredients=[small] * 9, result=ore.product(f'oritech:{m}_clump'))
            if m in ore.OXIDES:
                key = 'oritech:refinery/roast/' + m
                self.recipes[key] = audit.read(ore.recipe(key))
        self.lab = audit.labs()
        self.plant = audit.read(ore.CORE / 'multiblocks/dissolving_plant.json')['properties']['dissolving_plant']
        self.recipes['chemlib:aluminum_ingot_from_smelting_aluminum_dust'] = dict(
            ingredient=dict(item='chemlib:aluminum_dust'), result=ore.product('chemlib:aluminum_ingot'))

    def test_projection_drift(self):
        self.assertEqual(ore.check(), [])

    def test_tailings_require_the_sifter_for_dry_screening(self):
        process = audit.read(ore.CORE / 'multiblocks/gravel_riddle.json')['form']['process']
        rows = [row for row in process['alternatives'] if row['input'] == 'exile_core:tailings']
        self.assertEqual(rows, [dict(input='exile_core:tailings', cost=1, recovery=40, output='minecraft:sand', count=1)])
        path = ore.recipe('exile_core:deploying/screen_tailings')
        self.assertFalse(path.exists())
        self.assertNotIn(path, dict(ore.projections()))
        magnet = audit.read(ore.recipe('exile_core:deploying/magnetic_sand'))
        resolve = lambda tag: {'exile_core:riddle_mesh'}
        self.assertFalse(audit.conflicts({'magnet': magnet}, resolve, self.table))
        for mesh in ({'item': 'exile_core:riddle_mesh'}, {'item': 'exile_core:copper_sifter_mesh'},
                     {'item': 'exile_core:iron_sifter_mesh'}, {'tag': 'test:meshes'}):
            old = dict(type='create:deploying', ingredients=[{'item': 'exile_core:tailings'}, mesh])
            self.assertIn('Sifter Mesh', audit.conflicts({'old': old}, resolve, self.table)[0])

    def test_mesh_upgrades_and_formed_feeds(self):
        def frame(name):
            return audit.read(ore.CORE / f'multiblocks/{name}.json')
        sifter = frame('gravel_riddle')
        base, copper, iron = sifter['keys'][sifter['controller']]
        self.assertEqual(base, 'exile_core:riddle_mesh')
        for item, metal, count, act, level in ((copper, 'create:copper_nugget', 4, 1, 5),
                                               (iron, 'minecraft:iron_nugget', 8, 2, 10)):
            path = 'working_part/workbench/' + item.split(':')[1]
            craft = audit.read(ore.CORE.parent / f'recipe/{path}.json')
            cells = [craft['key'][c]['item'] for c in ''.join(craft['pattern']) if c != ' ']
            self.assertCountEqual(cells, [base] + [metal] * count)
            self.assertEqual(craft['result'], dict(id=item, count=1))
            rule = audit.read(ore.CORE / f'recipe_skills/working_parts/act_{act}.json')
            self.assertEqual((rule['skill'], rule['level']), ('construction', level))
            self.assertIn('exile_core:' + path, rule['recipes'])
        row = self.table['copper']
        for name, feed, result, n in [('arrastra', 'raw', 'crushed', 1), ('rocker_box', 'crushed', 'washed', row['count'])]:
            plan = frame(name)
            self.assertTrue(plan['properties']['strike_controller'])
            job = plan['form']['process']
            self.assertEqual((job['input'], job['cost'], job['output'], job['count']), (row[feed], 1, row[result], n))

    def test_raw_and_crushed(self):
        for m in ore.GRIT:
            self.assertEqual(audit.balance(m, self.recipes), Fraction(5, 2))
        self.recipes['oritech:grinder/crushed/gold']['results'][1]['count'] = 6
        with self.assertRaisesRegex(ValueError, 'crushed recovery'):
            audit.balance('gold', self.recipes)

    def test_grit(self):
        self.recipes['oritech:iron_clump']['ingredients'].pop()
        with self.assertRaisesRegex(ValueError, 'grit'):
            audit.balance('iron', self.recipes)

    def test_free_acid(self):
        self.recipes['oritech:centrifuge/fluid/clumpacid/copper']['fluidInput']['amount'] = 0
        with self.assertRaisesRegex(ValueError, 'unpaid'):
            audit.balance('copper', self.recipes)

    def test_uncertain_primary(self):
        self.recipes['oritech:foundry/alloy/gem/nickel']['results'][0]['chance'] = .75
        with self.assertRaisesRegex(ValueError, 'yield'):
            audit.balance('nickel', self.recipes)

    def test_cannot_skip_roast(self):
        self.recipes['oritech:foundry/alloy/gem/iron']['ingredients'] = [dict(item='oritech:iron_gem')] * 2
        with self.assertRaisesRegex(ValueError, 'disconnected'):
            audit.balance('iron', self.recipes)

    def test_tag_collision(self):
        rows = {k: ore.process('create:crushing', v, [ore.product('create:crushed_raw_iron')])
                for k, v in [('a', '#c:raw_materials/iron'), ('b', 'minecraft:raw_iron')]}
        self.assertEqual(audit.conflicts(rows, lambda _: set(), self.table), [])
        issues = audit.conflicts(rows, lambda _: {'minecraft:raw_iron'}, self.table)
        self.assertIn('collision', issues[0])

    def test_ore_and_reactor_bypasses(self):
        for feed, product in [('create:crushed_raw_iron', 'minecraft:raw_iron'),
                              ('oritech:raw_nickel', 'oritech:raw_platinum'),
                              ('oritech:raw_uranium', 'oritech:plutonium_dust'),
                              ('exile_core:tailings', 'exile_core:tailings')]:
            row = ore.process('oritech:grinder', feed, [ore.product(product)])
            self.assertTrue(audit.conflicts({'x': row}, lambda _: set(), self.table))

    def test_recycling(self):
        row = dict(pattern=['III'] * 3, key={'I': dict(item='minecraft:iron_nugget')},
                   result=ore.product('minecraft:iron_ingot'))
        def check():
            return audit.recovery({'x': row}, lambda _: set(), self.table)
        self.assertFalse(check())
        row['pattern'].pop()
        self.assertTrue(check())
        row['result'] = ore.product('minecraft:raw_iron')
        self.assertTrue(check())

    def test_copper_reaches_the_existing_cast(self):
        melts = audit.read(ore.CORE / 'crucible_melting/metals.json')['entries']
        stock = {row['input']: row['amount'] for row in melts
                 if row['fluid'] == 'tconstruct:molten_copper' and row['ticks'] > 0}
        copper = self.table['copper']
        cast = next(row for row in audit.read(ore.CORE / 'mould_casting/copper.json')['entries']
                    if row['fluid'] == '#c:molten_copper' and row['mould'] == 'exile_core:ingot_mould')
        self.assertEqual(cast['result']['item'], copper['ingot'])
        self.assertEqual(cast['amount'], 90)
        self.assertEqual(stock['#c:raw_materials/copper'], cast['amount'])
        self.assertEqual(copper['count'] * stock['#c:nuggets/copper'], cast['amount'])
        self.assertEqual(stock['#c:ingots/copper'], cast['amount'])
        self.assertGreater(cast['cool_ticks'], 0)

    def test_plant_infrastructure(self):
        mounts = audit.read(ore.CORE / 'fittings/works.json')['exile_core:gas_wash_plant']['mounts']
        self.assertEqual([(row['part'], row['block']) for row in mounts if row['role'] == 'acid'],
                         [('manifold', 'oritech:pump_block')])
        for machine, act in [('gas_wash_plant', 6), ('dissolving_plant', 9)]:
            self.assertEqual(audit.read(ore.CORE / f'multiblocks/{machine}.json')['upgrades']['act'], act)
        self.assertIn('#c:raw_materials', audit.read(ore.CORE / 'kiln/pack.json')['metal'])

    def test_reactor_stock_has_a_source_after_cuts(self):
        route = self.lab['plutonium_from_irradiated_uranium']
        self.assertEqual(route['result']['item'], 'oritech:plutonium_dust')
        self.assertIn(dict(item='hbm:irradiated_uranium', count=4), route['ingredients'])
        self.assertGreaterEqual(route['ring'], 6)
        self.assertIn('oritech:laser/plutoniumdust', audit.read(ore.RULES)['remove'])

    def test_station_and_power(self):
        def check():
            return audit.chemistry(self.lab, self.plant, self.recipes)
        self.assertEqual(check(), [])
        self.lab['float_and_roast_lead']['needs'].remove('heat')
        self.lab['electrolyse_nickel_chloride']['ring'] = 2
        self.plant['fe'] = 0
        self.assertEqual(len(check()), 3)


if __name__ == '__main__':
    unittest.main()
