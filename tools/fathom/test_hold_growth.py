"""Offline truth table for the Java growth predicate; no JVM is started."""
from itertools import product
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / 'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/block/hold/HoldGrowth.java'

class GrowthTest(unittest.TestCase):
    def test_java_predicate_exhaustively(self):
        source = SOURCE.read_text()
        expression = re.search(r'return\s+([^;]+);', source).group(1)
        self.assertRegex(expression, r'^[a-zA-Z\s&|!()]+$')
        expression = expression.replace('&&', ' and ').replace('||', ' or ').replace('!', ' not ')
        for frame, submerged, livingNeighbour in product((False, True), repeat=3):
            actual = eval(expression, {'__builtins__': {}}, locals())
            self.assertEqual(actual, all((frame, submerged, livingNeighbour)), (frame, submerged, livingNeighbour))

if __name__ == '__main__':
    unittest.main()
