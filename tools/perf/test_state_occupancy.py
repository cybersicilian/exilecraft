"""Synthetic client state sweep tests. No game or recorder."""
from types import SimpleNamespace as Row
import unittest

from state_occupancy import EVENT, summarize


class Occupancy(unittest.TestCase):
    def setUp(self):
        self.trace = Row(identity=lambda: None, states=[1], events={"runtime": [(0, "21", "true")]},
                         frames=[Row(seq=i, visit=1, scene="game", world="remote", active=True,
                                     focused=True, alive=True) for i in (21, 22)])
        self.v = dict(firstFrame=21, lastFrame=22, visit=1, scene="game", states=4097, present=1000,
                      cleared=500, framed=250, custom=700, full=1200, needsRow=1600,
                      packed=False, privateRows=0, traits=False, traitRuns=0, lighting=False)

    def scan(self, **updates):
        return summarize(self.trace, [dict(type=EVENT, values=self.v | updates)])["sweeps"][0]

    def test_overlap(self):
        row = self.scan()
        self.assertEqual(row["slotEstimateBytes"], 8*4097-24*1602)
        self.assertIsNone(row["traitEstimateFloorBytes"])
        self.trace.frames[1].focused = False
        row = self.scan(packed=True, privateRows=1600, traits=True, traitRuns=37)
        self.assertFalse(row["allFocused"])
        self.assertEqual(row["traitEstimateFloorBytes"], 40*4097-48*37)
        self.assertGreater(self.scan(present=0, cleared=0, framed=0, custom=0, needsRow=0)["slotEstimateBytes"], 0)

    def test_reject(self):
        for change in (dict(needsRow=1499), dict(privateRows=1), dict(custom=3000), dict(visit=2),
                       dict(traits=True, traitRuns=1), dict(states=4096), dict(cleared=-1),
                       dict(needsRow=2451), dict(packed=True, privateRows=1599)):
            with self.assertRaises(ValueError):
                self.scan(**change)
        with self.assertRaises(ValueError):
            summarize(self.trace, [])
        self.trace.frames[1].world = "integrated"
        with self.assertRaises(ValueError):
            self.scan()
        self.trace.frames[1].world = "remote"
        self.trace.events["runtime"] = [(0, "21", "false")]
        with self.assertRaises(ValueError):
            self.scan()


if __name__ == "__main__":
    unittest.main()
