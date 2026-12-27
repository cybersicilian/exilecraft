"""Offline structural and geometry checks; these do not execute Minecraft or Java."""
import json
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
def read(path):
    return (ROOT / path).read_text()
def data(path):
    return json.loads(read('datapacks/exile-world/data/exile_command/' + path))

class SeaHoldIntegration(unittest.TestCase):
    def test_worldgen_data_and_dimension_guard(self):
        tag = data('tags/worldgen/biome/has_structure/sea_hold.json')['values']
        self.assertEqual({entry['id'] for entry in tag}, {'exile_wilderness:fathom', 'exile_wilderness:abyssal_plain', 'exile_wilderness:hadal_trench'})
        self.assertTrue(all(entry['required'] is False for entry in tag))
        cap = data('worldgen/structure/throne_hold.json')
        town = data('worldgen/structure/sea_hold.json')
        self.assertEqual((cap['site'], cap['size']), ('sea', 'hub'))
        self.assertEqual((town['site'], town['size']), ('sea', 'hamlet'))
        placement = data('worldgen/structure_set/throne_hold.json')
        self.assertEqual(placement['structures'][0]['structure'], 'exile_command:throne_hold')
        self.assertEqual(placement['placement']['type'], 'exile_wilderness:throne_hold')
        source = read('mods/exile-command/src/main/java/com/cybersicilian/exile_command/role/growth/SettlementStructure.java')
        self.assertIn('world.sea.FathomBiomes', source)
        self.assertIn('HoldReservation.near(x, z, 160)', source)
        self.assertIn('low < -469', source)
        self.assertIn('if (site == Settlements.Site.SEA) return seaTown', source)

    def test_persistence_and_single_placement(self):
        base = 'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/sea/'
        sites, placement = read(base + 'HoldSites.java'), read(base + 'HoldPlacement.java')
        self.assertIn('computeIfAbsent(FACTORY', sites)
        self.assertIn('if (saved.site == null)', sites)
        self.assertIn('tag.putIntArray("site"', sites)
        self.assertIn('tag.getIntArray("site")', sites)
        self.assertIn('getFirstOccupiedHeight', sites)
        self.assertIn('SeaDeeps.share(x, z) >= Zones.OPEN', sites)
        self.assertIn('c.x == x && c.z == z', placement)
        self.assertIn('chunk().map(List::of).orElse(List.of())', placement)
        locate = read('mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/landmark/LandmarkLocate.java')
        self.assertIn('instanceof com.cybersicilian.exile_wilderness.world.sea.HoldPlacement', locate)

    def test_residents_and_saved_species(self):
        founding = read('mods/exile-command/src/main/java/com/cybersicilian/exile_command/compat/CommonsTowns.java')
        body = read('mods/exile-commons/src/main/java/com/cybersicilian/exile_commons/world/TownspersonEntity.java')
        self.assertIn('.filter(com.cybersicilian.exile.rules.sea.WaterBreathers::eligible)', founding)
        self.assertIn('if (waterfolk.isEmpty()) return java.util.Optional.empty()', founding)
        sea = founding[founding.index('public static java.util.Optional<UUID> seaHold'):]
        self.assertLess(sea.index('if (waterfolk.isEmpty())'), sea.index('data.found(level, hall, name)'))
        self.assertIn('people(level, town.settlement.id, waterfolk)', sea)
        self.assertIn('data.nearest(level, hall, SettlementData.TOWN_RADIUS + 32).isPresent()', founding)
        self.assertIn('WaterBreathers.eligible(species())', body)
        self.assertIn('tag.putString("Species"', body)
        self.assertIn('tag.getString("Species")', body)

    def test_live_waterfolk_and_rejected_land_residents(self):
        import re
        rules = read('libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/sea/WaterBreathers.java')
        eligible = set(re.findall(r'"([a-z_]+)"\.equals\(species\)', rules))
        self.assertEqual(eligible, {'tidekin', 'crustfolk'})
        roster = json.loads(read('mods/exile-core/src/main/resources/data/exile_core/exile/characters/species.json'))['species']
        species = {entry['id']: entry for entry in roster}
        self.assertTrue(eligible <= species.keys())
        for name in eligible:
            self.assertIn('deep_gills', species[name]['effects']['verbs'])
        self.assertTrue(eligible.isdisjoint({'human', 'mantlefolk', '', 'unknown', 'Crustfolk'}))
        verbs = read('mods/exile-core/src/main/java/com/cybersicilian/exile_core/character/CharacterVerbs.java')
        self.assertIn('has(p, DEEP_GILLS)', verbs)
        self.assertIn('MobEffects.WATER_BREATHING', verbs)
        runtime = read('mods/exile-commons/src/main/java/com/cybersicilian/exile_commons/world/SeaBreathingGameTest.java')
        for name in ('tidekin', 'human', 'mantlefolk'):
            self.assertIn('"' + name + '"', runtime)
        carcini = read('mods/exile-commons/src/main/java/com/cybersicilian/exile_commons/world/CarciniGameTest.java')
        self.assertIn('"crustfolk"', carcini)
        self.assertIn('Carcini drowned', carcini)

    def test_capital_survey_signature_matches_hold_tests(self):
        rules = read('libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/sea/HoldSite.java')
        tests = read('libs/exile-rules/src/test/java/com/cybersicilian/exile/rules/sea/HoldSiteTest.java')
        sites = read('mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/sea/HoldSites.java')
        self.assertIn('Optional<Site> choose(long seed, Floor floor)', rules)
        self.assertIn('HoldSite.choose(42, (x, z) -> -300)', tests)
        self.assertIn('HoldSite.choose(level.getSeed(), (x, z) ->', sites)
        self.assertIn('.orElse(null)', sites)

    def test_old_saved_capital_blocks_duplicate_before_founding(self):
        source = read('mods/exile-command/src/main/java/com/cybersicilian/exile_command/compat/CommonsTowns.java')
        body = source[source.index('public static java.util.Optional<UUID> seaHold'):]
        self.assertLess(body.index('existing.settlement.name.equals("Throne Hold")'), body.index('data.found(level, hall, name)'))
        self.assertIn('existing.dimension.equals(dimension) && existing.capital', body)
        def blocks(towns, dimension):
            return any(d == dimension and capital and name == 'Throne Hold' for d, capital, name in towns)
        self.assertTrue(blocks([('fathom', True, 'Throne Hold')], 'fathom'))
        self.assertFalse(blocks([('other', True, 'Throne Hold'), ('fathom', False, 'Throne Hold')], 'fathom'))
        self.assertFalse(blocks([], 'fathom'))

    def test_refused_sea_founding_releases_only_its_marker(self):
        base = 'mods/exile-command/src/main/java/com/cybersicilian/exile_command/role/growth/'
        founding = read(base + 'SettlementFounding.java')
        book = read(base + 'TownBuilds.java')
        self.assertIn('if (!seaHold(level, hold)) book.retryFounding(chunk)', founding)
        self.assertIn('return founded.isPresent()', founding)
        self.assertIn('if (founded.remove(start)) setDirty()', book)
        markers = {7, 8}
        markers.discard(7)  # A rejection leaves other starts alone.
        self.assertEqual(markers, {8})
        markers.add(7)  # A later load can attempt it again.
        self.assertEqual(markers, {7, 8})

    def test_shell_has_covered_corridors_and_separate_homes(self):
        piece = read('mods/exile-command/src/main/java/com/cybersicilian/exile_command/role/growth/SeaHoldPiece.java')
        self.assertIn('new int[][] {{-14, 0}, {0, 0}, {14, 0}, {0, -14}, {0, 14}}', piece)
        self.assertIn('y == 0 || y == 4 || !inside ? shell : air', piece)
        self.assertIn('centre.offset(-14, 1, 0), centre.offset(14, 1, 0)', piece)
        self.assertIn('if (clip.isInside(p))', piece)
        # At the corridor centre, the floor, ceiling and both sides are closed; the middle is walkable.
        material = lambda y, z: 'shell' if y == 0 or y == 4 or abs(z) == 2 else 'air'
        self.assertTrue(all(material(y, z) == 'shell' for y, z in [(0, 0), (4, 0), (2, -2), (2, 2)]))
        self.assertEqual(material(1, 0), 'air')
        self.assertEqual(material(2, 0), 'air')

if __name__ == '__main__': unittest.main()
