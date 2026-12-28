"""Offline route algebra and source guards; this does not execute Java or prove runtime physics."""
import math
from pathlib import Path
import unittest

SOURCE = Path('mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/entity/drift/DriftRoute.java')

class RouteContract(unittest.TestCase):
    def test_source_guards(self):
        source = SOURCE.read_text()
        for guard in ('MAX_STEP = 0.1', 'MAX_RANGE = 256', '!home.finite()',
                      'home.distance(stop) > MAX_RANGE', 'if (!clear ||',
                      'distance <= MAX_STEP', 'Phase.VISITING', 'Phase.RETURNING'):
            self.assertIn(guard, source)

    def test_step_algebra_adversarial(self):
        for target in [(0, 0, 0), (256, 0, 0), (3, -4, 12), (1e-12, 0, 0)]:
            distance = math.dist((0, 0, 0), target)
            step = target if distance <= .1 else tuple(v * .1 / distance for v in target)
            self.assertLessEqual(math.dist((0, 0, 0), step), .1000000001)
            self.assertLessEqual(math.dist(step, target), distance)

if __name__ == '__main__':
    unittest.main()

class PlacementContract(unittest.TestCase):
    def test_source_fails_closed(self):
        source = Path('mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/entity/drift/DriftPlacement.java').read_text()
        for guard in ('!Double.isFinite(floor)', '!Double.isFinite(abyssShare)',
                      'abyssShare < 0.5', 'floor + FLOOR_CLEARANCE', 'TOP_LIMIT',
                      'Integer.MAX_VALUE - HALF_WIDTH', 'water.isClear('):
            self.assertIn(guard, source)

class HouseholdContract(unittest.TestCase):
    def test_unknown_presence_and_created_members_wait(self):
        source = Path('mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/entity/drift/DriftHousehold.java').read_text()
        self.assertIn('presence == Presence.UNLOADED_OR_UNKNOWN || member.created()', source)
        self.assertIn('return Action.WAIT', source)
        self.assertIn('UUID id', source)

class WaterAdapterContract(unittest.TestCase):
    def test_water_clearance_fails_closed(self):
        source = Path('mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/entity/drift/DriftWater.java').read_text()
        for guard in ('!Fathom.is(level)', '!level.hasChunkAt(pos)',
                      'SeaDeeps.share(bx, bz) < 0.5', '!Double.isFinite(SeaDeeps.fathomFloor',
                      'getCollisionShape(level, pos).isEmpty()', '!representable(from)',
                      'from.distance(to) > DriftRoute.MAX_STEP'):
            self.assertIn(guard, source)
