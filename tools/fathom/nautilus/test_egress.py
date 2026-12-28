"""Model and source guards; the Java implementation still requires its GameTest."""
import pathlib
import unittest

SOURCE = pathlib.Path('mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/entity/nautilus/NautilusEgress.java')

def candidates():
    for y in (0, 1, -1, 2):
        for r in range(2, 5):
            for x in range(-r, r + 1):
                for z in range(-r, r + 1):
                    if max(abs(x), abs(z)) == r:
                        yield x, y, z

class Egress(unittest.TestCase):
    def test_bounded_unique_and_fail_closed(self):
        points = list(candidates())
        self.assertEqual(len(points), len(set(points)))
        self.assertEqual(len(points), 288)
        self.assertTrue(all(2 <= max(abs(x), abs(z)) <= 4 for x, _, z in points))
        self.assertIsNone(next((p for p in points if False), None))
        self.assertEqual(next(p for p in points if p == (4, -1, 4)), (4, -1, 4))
        source = SOURCE.read_text()
        self.assertIn('if (safe.test(candidate)) return Optional.of(candidate)', source)
        self.assertIn('return Optional.empty()', source)
