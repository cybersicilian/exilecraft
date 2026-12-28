#!/usr/bin/env python3
"""Offline integration contracts for the Fathom expedition; never launches Java.

These source checks establish wiring and data invariants, not runtime behavior.
Missing files and unsupported conditions are failures, not skips.
"""
import json
import re
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
W = 'mods/exile-wilderness/src/main/'
JAVA = W + 'java/com/cybersicilian/exile_wilderness/'
DATA = W + 'resources/data/'


def read(path):
    return (ROOT / path).read_text()


def load(path):
    return json.loads(read(path))


def required(text, *parts):
    for part in parts:
        if part not in text:
            raise AssertionError(f'missing production contract: {part}')


def exact_values(document, expected):
    values = document['values']
    if document.get('replace', False) or set(values) != set(expected):
        raise AssertionError(f'incompatible tag: {document!r}; expected {expected!r}')


class Expedition(unittest.TestCase):
    def test_negative_contract_fixtures(self):
        with self.assertRaises(AssertionError):
            required('registered', 'missing')
        for tag in ({'values': []}, {'replace': True, 'values': ['a']},
                    {'values': ['a', 'wrong']}):
            with self.subTest(tag=tag), self.assertRaises(AssertionError):
                exact_values(tag, ['a'])

    def test_coordinate_and_zone_contract(self):
        source = read(JAVA + 'world/sea/Fathom.java')
        constants = dict(re.findall(r'public static final int (\w+) = (-?\d+);', source))
        self.assertEqual({k: int(constants[k]) for k in ('TOP', 'FLOOR', 'CROSS_UP', 'CROSS_DOWN', 'BAND_BLEND', 'BAND_OWN')},
                         dict(TOP=16, FLOOR=-1088, CROSS_UP=-11, CROSS_DOWN=-20, BAND_BLEND=-32, BAND_OWN=-48))
        dim = load(DATA + 'exile_wilderness/dimension_type/fathom.json')
        self.assertEqual((dim['min_y'], dim['min_y'] + dim['height']), (-1088, 16))
        self.assertEqual(load(DATA + 'exile_wilderness/worldgen/noise_settings/fathom.json')['sea_level'], 63)
        zones = read(JAVA + 'world/sea/Zones.java')
        required(zones, 'FLOOR_REACH = 64', 'HADAL = -470', 'y > floor + FLOOR_REACH', 'floor < HADAL')
        for biome in ('fathom', 'abyssal_plain', 'hadal_trench'):
            load(DATA + 'exile_wilderness/worldgen/biome/' + biome + '.json')

    def test_town_growth_and_waystation_wiring(self):
        entry = read(JAVA + 'ExileWilderness.java')
        for hook in ('HoldBlocks.bootstrap()', 'TreadDiscovery::onPlayerTick', 'TreadPlanner::onLevelTick', 'TreadBuilder::onLevelTick'):
            self.assertEqual(entry.count(hook), 1, hook)
        required(read(JAVA + 'world/sea/SeaContinents.java'), 'HoldRegistration.register(modBus)', 'HoldSites.install(level)')
        exact_values(load(DATA + 'exile_wilderness/tags/block/hold_growth_frames.json'), ['exile_wilderness:hold_frame'])
        required(read(JAVA + 'block/hold/HoldBlocks.java'), 'register("hold_frame"', 'register("hold_shell"', 'register("lamp_polyp"')
        required(read(JAVA + 'world/tread/TreadDiscovery.java'), 'ServerPlayer', 'Fathom.LEVEL', 'TREAD_WAYSTATION', 'TreadRoutes.get(level).remember')
        floor = read(JAVA + 'world/tread/TreadFloor.java')
        required(floor, 'ServerLevel', 'hasChunk(', 'FloorRoute.Cell.PENDING', 'FluidTags.WATER', 'isFaceSturdy')
        required(read(JAVA + 'world/tread/TreadPlanner.java'), 'ServerLevel', 'Fathom.LEVEL', 'job.floor.check(previous, p)', 'putBetween')
        routes = read(JAVA + 'world/tread/TreadRoutes.java')
        required(routes, 'SavedData', 'computeIfAbsent', 'new TreadRoutes()',
                 'entry.contains("from")', 'BitSet.valueOf(entry.getByteArray("installed"))')
        # Java cannot redeclare a method parameter in a nested block.
        method = routes.split('boolean putBetween(BlockPos a, BlockPos b,', 1)[1].split('String key = key(a, b);', 1)[0]
        self.assertNotRegex(method, r'BlockPos\s+[ab]\s*=')

    def test_paving_unknown_provenance_fails_closed(self):
        builder = read(JAVA + 'world/tread/TreadBuilder.java')
        install = builder.split('static boolean install(', 1)[1]
        required(install, 'return false;')
        for mutation in ('setBlock(', 'setBlockAndUpdate(', 'markInstalled('):
            self.assertNotIn(mutation, install)
        required(builder, 'install(level, floor, road.points(), i)) ledger.markInstalled')
        runtime = read(JAVA + 'world/tread/TreadBuilderGameTest.java')
        required(runtime, 'unknown gravel provenance is refused', 'natural-looking floor untouched',
                 'water and potential lamp site untouched', 'obstructed floor untouched')

    def test_roads_chart_and_caravan_registration(self):
        base = 'mods/exile-legends/src/main/java/com/cybersicilian/exile_legends/roads/'
        entry = read(base + 'RoadsInit.java')
        for hook in ('TreadCharts::onLevelTick', 'TreadCaravans::onLevelTick'):
            self.assertEqual(entry.count(hook), 1, hook)
        required(read(base + 'TreadCharts.java'), 'ledger.built(road)', 'chartedBetween', 'network.chart(')
        required(read(base + 'TreadCaravans.java'), 'ServerLevel', 'Fathom.LEVEL', 'ledger.built(road)',
                 'ledger.hasCaravan(road)', 'UUID.nameUUIDFromBytes', 'level.addFreshEntity(trader)',
                 'ledger.markCaravan(road)')

    def test_catches_and_growth_existing_suites(self):
        for script in ('tools/fathom/test_hold_growth.py', 'tools/fathom/test_hold_assets.py',
                       'tools/fishing/check_fathom_catches.py', 'tools/fishing/check_deep_line.py',
                       'tools/tests/test_hold_site_offline.py',
                       'tools/tests/test_sea_hold_integration.py'):
            with self.subTest(script=script):
                result = subprocess.run([sys.executable, str(ROOT / script)], cwd=ROOT, capture_output=True, text=True)
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_line_uses_real_sample_and_one_shot_server_state(self):
        registry = read(JAVA + 'block/sea/SeaFarmBlocks.java')
        required(registry, 'ITEMS.register("deep_line"', 'DeepLineItem')
        load(DATA + 'exile_wilderness/recipe/deep_line.json')
        line = read(JAVA + 'block/sea/DeepLineItem.java')
        required(line, 'ServerPlayer', 'ServerLevel', 'Fathom.CROSS_DOWN', 'Fathom.FLOOR',
                 'getChunkNow', 'DeepLineTrace.scan', 'FluidTags.WATER', 'state.hasUUID("owner")',
                 'sample.getBiome(new BlockPos(x, y, z))', 'NightLines.roll(params)')
        collect = line.split('private static void collect(', 1)[1]
        self.assertLess(collect.index('clear(line)'), collect.index('NightLines.roll(params)'))
        required(read(JAVA + 'block/sea/DeepLineTrace.java'), 'if (cell != Cell.WATER)', 'UNLOADED')

    def test_pressure_is_in_production(self):
        source = read('mods/exile-core/src/main/java/com/cybersicilian/exile_core/body/AreaExposure.java')
        required(source, 'Pressure.bands(depth)', 'Pressure.sealed(')
        self.assertNotIn('Pressure.sealed(depth, w.hullRating(), false)', source,
                         'hull leak state is hard-coded absent')
        load('mods/exile-core/src/main/resources/data/exile_core/exile/exposure/fathom.json')
        load('mods/exile-core/src/main/resources/data/exile_core/tags/entity_type/fathom_hulls_800.json')


if __name__ == '__main__':
    unittest.main(verbosity=2)
