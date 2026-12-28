"""Synthetic diagnostic acceptance tests. No game or recordings required."""
import hashlib
from types import SimpleNamespace as Row
import unittest

from residency import action_windows, classes, samples, category, EVENT


def line(ms, name, source, pid=42):
    return f"[{ms}ms][{pid}][info][class,load] {name} source: {source}\n"


class ClassSources(unittest.TestCase):
    active = {"/mods/A B.jar": "skins"}
    first = line(991, "java.lang.Object", "shared objects file")
    hit = line(1005, "mod.Core", "union:/mods/A%20B.jar%2354!/")

    def check(self, rows):
        return classes(rows, self.active, 42, 1000, {"title": 1003, "game1": 1006, "game2": 1010})

    def test_sources_and_intervals(self):
        result = self.check([self.first, self.hit, self.hit, line(1008, "mod.Inner", "file:/mods/A%20B.jar"),
                             line(1009, "mod.Core", "file:/other/A%20B.jar"),
                             line(1011, "mod.Foreign", "union:/mods/A%20B.jar%2354!/nested.jar")])
        self.assertEqual(result["through"], {"title": {}, "game1": {"skins": 1}, "game2": {"skins": 2}})
        self.assertEqual(result["allObserved"], {"skins": 2})
        self.assertEqual(result["unmatchedEvents"], 3)

    def test_interleaved_loaders(self):
        late = line(1011, "mod.Late", "file:/mods/A%20B.jar")
        early = line(1001, "mod.Core", "file:/mods/A%20B.jar")
        stats = self.check([self.first, self.hit, late, early])
        self.assertEqual(stats["through"]["title"], {"skins": 1})
        self.assertEqual(stats["allObserved"], {"skins": 2})

    def test_missing_tail(self):
        self.assertEqual(self.check([self.first, self.hit])["unconfirmedCheckpoints"], ["game1", "game2"])

    def test_wrong_pid_format_start_or_owner(self):
        for rows in ([self.hit], [self.first], [self.first, self.hit, "bad"],
                     [self.first, line(1003, "X", "file:/mods/A%20B.jar", pid=55)]):
            with self.assertRaises(ValueError):
                self.check(rows)


class TextureSamples(unittest.TestCase):
    def setUp(self):
        self.trace = Row(states=[Row(seq=3)], frames=[Row(seq=3, scene="game", visit=2, world="remote", when=123000000)])
        self.catalog = {"exile_frontier:textures/entity/a.png": 100,
                        "exile_frontier:textures/entity/b.png": 100,
                        "superbwarfare:textures/overlay/a.png": 100,
                        "superbwarfare:textures/overlay/b.png": 100}
        self.signature = hashlib.sha256(",".join(self.catalog).encode("ascii")).hexdigest()

    def event(self, **changed):
        v = {"sequence": 3, "catalog": self.signature, "status": "S=-?"}
        return {"type": EVENT, "values": v | changed}

    def test_no_alias_or_fallback_credit(self):
        row, = samples(self.trace, self.catalog, [self.event()])
        self.assertEqual(row["simpleByGroup"], {"entity": 1})
        self.assertEqual([row[k] for k in ("unknown", "absent", "aliases", "ms", "visit")], [1,1,1,123,2])
        self.assertEqual(category("exile_frontier:textures/entity/a_cracks.png"), "cracks")
        self.assertEqual(category("exile_frontier:textures/entity/a_glowmask.png"), "glow")
        self.assertEqual(category("superbwarfare:textures/crosshair/a.png"), "crosshair")

    def test_mismatch(self):
        for rows in ([], [self.event(), self.event()], [self.event(sequence=4)],
                     [self.event(catalog="stale")], [self.event(status="SS")], [self.event(status="!!!?")]):
            with self.assertRaises(ValueError):
                samples(self.trace, self.catalog, rows)


class Actions(unittest.TestCase):
    def setUp(self):
        self.catalog = {"reticle": 4, "pitch": 40, "glow": 16, "other": 1}
        self.rows = [dict(ms=i*1000, status=s)
                     for i,s in enumerate(["----","----","SS=?","SS=?","SS--","SS-S","-S-S","-S-S"], 1)]
        self.trace = Row(frames=[Row(when=r["ms"]*1_000_000, active=True, focused=True, visit=1,
                                     scene="game", world="remote", alive=True) for r in self.rows],
                         memory=lambda a,b: dict(afterGcSamples=0, afterGcMedianBytes=None, afterGcPeakBytes=None,
                                                 metaspaceUsedMedianBytes=None, loadedClassesMedian=500))
        self.exercise = dict(world="remote", intervals=[
            dict(phase=name, visit=1, startMs=1000+2000*i, endMs=3000+2000*i)
            for i,name in enumerate(("before","aim","exit","later"))])

    def analyze(self):
        return action_windows(self.trace, self.rows, self.catalog, self.exercise)

    def test_transitions(self):
        result = self.analyze()
        self.assertEqual(result["before"]["added"], [])
        self.assertEqual(result["aim"]["added"], ["pitch","reticle"])
        self.assertEqual(result["aim"]["uncertain"], ["glow","other"])
        self.assertEqual(result["exit"]["alsoInPrevious"], ["pitch","reticle"])
        self.assertEqual(result["exit"]["uncertain"], ["other"])
        self.assertEqual(result["later"]["gone"], ["reticle"])
        self.assertEqual(result["later"]["added"], [])
        self.assertIsNone(result["later"]["afterGcMedianBytes"])
        self.assertEqual(result["later"]["lastSampleMs"], 8000)

    def test_title_and_inventory(self):
        first = self.exercise["intervals"][0]
        first.update(visit=0, phase="title")
        for frame in self.trace.frames[:2]:
            frame.scene, frame.visit, frame.world, frame.alive = "title", 0, "none", False
        self.trace.frames[2].scene = "menu"
        result = self.analyze()
        self.assertEqual(result["title"]["world"], "none")
        self.assertEqual(result["aim"]["scenes"], ["game","menu"])

    def test_reject_stale_or_uncertain_windows(self):
        for update in (dict(visit=2), dict(startMs=2999), dict(phase="before"), dict(phase="bad label"),
                       dict(startMs=4500), dict(endMs=999999)):
            with self.subTest(update=update), self.assertRaises(ValueError):
                self.setUp()
                self.exercise["intervals"][1].update(update)
                self.analyze()
        for attr,value in (("world","integrated"), ("alive",False), ("focused",False), ("scene","overlay")):
            with self.subTest(attr=attr), self.assertRaises(ValueError):
                self.setUp()
                setattr(self.trace.frames[3], attr, value)
                self.analyze()


if __name__ == "__main__":
    unittest.main()
