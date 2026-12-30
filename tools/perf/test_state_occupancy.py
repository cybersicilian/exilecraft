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

    def test_markers(self):
        marker = dict(headerBytes=12, views=True, directViews=1200, unopenedViews=503,
                      traits=True, traitRuns=100)
        for version, header, delta in (("21.0.11+1", 12, 32), ("25", 12, 32), ("25.0.5.1", 8, 32)):
            self.trace.events["runtime"] = [(0, version, "true")]
            row = self.scan(**(marker | dict(headerBytes=header)))
            self.assertEqual(row["traitEstimateFloorBytes"], delta*4097-48*100)
            self.assertEqual(row["unopenedViewBytes"], 16*503)
            self.assertEqual(row["slotEstimateBytes"], 8*4097-24*1602)
            plain = self.scan(headerBytes=header, views=False, directViews=0, unopenedViews=0,
                              traits=True, traitRuns=100)
            self.assertEqual(plain["traitEstimateFloorBytes"], (32 if header == 8 else 40)*4097-48*100)
        disabled = self.scan(headerBytes=8, views=False, directViews=0, unopenedViews=0)
        self.assertIsNone(disabled["unopenedViewBytes"])
        self.assertEqual(self.scan(**(marker | dict(unopenedViews=0)))["unopenedViewBytes"], 0)

    def test_unknown_and_legacy(self):
        result = summarize(self.trace, [dict(type=EVENT, values=self.v)])
        self.assertEqual(result["headerSource"], "assumed")
        self.assertIsNone(result["sweeps"][0]["unopenedViews"])
        self.trace.events["runtime"] = [(0, "25", "true")]
        for change in ({}, dict(headerBytes=0, views=True, directViews=4, unopenedViews=3)):
            row = self.scan(traits=True, traitRuns=49, **change)
            self.assertEqual(row["unopenedViews"], change.get("unopenedViews"))
            for key in ("slotEstimateBytes", "traitEstimateFloorBytes", "unopenedViewBytes"):
                self.assertIsNone(row[key])

    def test_invalid_markers(self):
        marker = dict(headerBytes=12, views=True, directViews=2, unopenedViews=1)
        for bad in (dict(headerBytes=8), dict(headerBytes=16), dict(views=1), dict(views=False),
                    dict(directViews=4098), dict(unopenedViews=3), dict(unopenedViews=-1),
                    dict(unopenedViews=True), dict(directViews=1.5), dict(lighting=0)):
            with self.assertRaises(ValueError):
                self.scan(**(marker | bad))
        for key in marker:
            with self.assertRaises(ValueError):
                self.scan(**{k: v for k, v in marker.items() if k != key})
        self.trace.frames.extend([Row(**(vars(f) | dict(seq=f.seq+2))) for f in self.trace.frames])
        for second in ({}, marker | dict(headerBytes=0), marker | dict(packed=True, privateRows=1600)):
            with self.assertRaisesRegex(ValueError, "Changing"):
                summarize(self.trace, [dict(type=EVENT, values=self.v | marker),
                                       dict(type=EVENT, values=self.v | second | dict(firstFrame=23,lastFrame=24))])
        self.trace.states.append(2)
        self.trace.events["runtime"].append((1, "25", "true"))
        with self.assertRaises(ValueError):
            self.scan(**marker)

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
