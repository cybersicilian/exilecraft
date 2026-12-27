"""Offline algebra and source contract checks; runtime entity physics needs GameTests."""
import math
import pathlib
import unittest

SOURCE = pathlib.Path('mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/entity/nautilus/NautilusMotion.java')

def pilot(yaw, pitch, forward, speed):
    if not all(map(math.isfinite, (yaw, pitch, forward, speed))) or speed <= 0:
        return (0, 0, 0)
    yaw = math.radians(yaw)
    pitch = math.radians(max(-90, min(90, pitch)))
    power = max(-1, min(1, forward)) * speed
    horizontal = math.cos(pitch) * power
    return (-math.sin(yaw) * horizontal, -math.sin(pitch) * power, math.cos(yaw) * horizontal)

class Motion(unittest.TestCase):
    def test_source_contract(self):
        text = SOURCE.read_text()
        for expression in ('Double.isFinite(forward)', 'Math.max(-90, Math.min(90, pitchDegrees))',
                           'Math.max(-1, Math.min(1, forward))', '-Math.sin(pitch) * power',
                           '-Math.sin(yaw) * horizontal', 'Math.cos(yaw) * horizontal'):
            self.assertIn(expression, text)

    def test_axes_reverse_and_clamps(self):
        for args, expected in [((0, 0, 1, 1), (0, 0, 1)), ((90, 0, 1, 1), (-1, 0, 0)),
                               ((0, -90, 1, 1), (0, 1, 0)), ((0, 90, -1, 1), (0, 1, 0)),
                               ((0, 200, 5, 1), (0, -1, 0))]:
            for actual, want in zip(pilot(*args), expected):
                self.assertAlmostEqual(actual, want)
        for yaw in range(-360, 361, 45):
            for pitch in range(-90, 91, 15):
                self.assertLessEqual(math.dist(pilot(yaw, pitch, 9, .2), (0, 0, 0)), .20000001)
        for bad in (float('nan'), float('inf'), -float('inf')):
            for index in range(4):
                args = [0, 0, 1, 1]
                args[index] = bad
                self.assertEqual(pilot(*args), (0, 0, 0))
        self.assertEqual(pilot(0, 0, 1, -1), (0, 0, 0))

if __name__ == '__main__':
    unittest.main()
