"""Synthetic managed reports, never accepted as game measurements."""
import copy
from dataclasses import replace
import unittest

from playbench.compact import AMBIENCE, ORDER, compact_trials
from playbench.profile import validate
from playbench.study import LIGHT, compare, summarize
from test_play import fake


def trial(index, name, footprint):
    data = fake(index)
    data[1].events["runtime"] = [(s.when,"21.0.4+7","false") for s in data[1].states]
    run = summarize(*data)
    run["context"]["feature"] = "lightEffects"
    run["version"] = "0.1.0-alpha.20261228.8"
    run["observedHighWaterBytes"] = footprint + 100
    options = run["registration"]["options"]
    for k in LIGHT | AMBIENCE | {"skins","horizons","firstPerson"}:
        options[k] = dict(kind="feature", choice="AUTO", enabled=k != "horizons")
    options["lightEffects"] = dict(kind="optimization", choice="AUTO", enabled=False)
    if "A" in name:
        options["lightEffects"].update(choice="ON", enabled=True)
        for key in LIGHT:
            options[key]["enabled"] = False
    if "B" in name:
        for key in AMBIENCE:
            options[key].update(choice="OFF", enabled=False)
    for key, parent in (("locations","title"),("airScan","ambience")):
        options[key] = dict(kind="optimization", choice="AUTO", requires=parent, enabled=options[parent]["enabled"])
    run["runtimeGroups"] = {k:v["enabled"] for k,v in options.items() if v["kind"] == "feature"}
    run["runtimeGroups"]["creativecore"] = "B" not in name
    phases = run["phases"]
    run["phases"] = {}
    for key, phase in phases.items():
        phase.update(physicalMedianBytes=footprint, physicalPeakBytes=footprint+50)
        if "settings" in phase:
            phase["settings"]["limit"] = 60
        run["phases"][key] = phase
        if key == "play1":
            run["phases"]["reload"] = dict(phases["join1"], physicalMedianBytes=footprint,
                                            physicalPeakBytes=footprint+50)
            run["phases"]["afterReload"] = copy.deepcopy(phase)
    return run


class CompactTrials(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.runs = [trial(i,k,n*1_000_000) for i,(k,n) in enumerate(zip(ORDER,[6200,6050,6100,6000,6220]))]

    def test_signed_savings(self):
        runs = copy.deepcopy(self.runs)
        runs[3]["phases"]["play2"].update(physicalMedianBytes=6_300_000_000, physicalPeakBytes=6_300_000_000,
                                         p99Ms=106)
        runs[3]["observedHighWaterBytes"] = 6_300_000_000
        result = compact_trials(runs[::-1])
        self.assertEqual(result["combinedSavingsBytes"], {"play1":210_000_000, "play2":-90_000_000})
        combined = result["runs"]["AB"]
        self.assertEqual(combined["over6GBBytes"], 300_000_000)
        first,second = (combined["phases"][key] for key in ("play1","play2"))
        self.assertEqual(first["stockSpreadBytes"], 20_000_000)
        self.assertEqual(first["medianGapBytes"], 0)
        self.assertEqual(first["over6GBBytes"], 50)
        self.assertFalse(second["p99WithinFivePercent"])
        self.assertFalse(second["beyondStockSpread"])

    def test_reload_overlay(self):
        registration, trace, physical, exercise = fake()
        exercise["context"]["feature"] = "lightEffects"
        registration.manifest["options"]["lightEffects"] = dict(kind="optimization", choice="AUTO", enabled=False)
        windows = exercise["intervals"]
        start = windows[3]["startMs"]
        windows[3]["startMs"] += 2000
        windows.insert(3, dict(phase="reload", startMs=start, endMs=start+2000))
        def report():
            return summarize(registration, trace, physical, exercise)
        self.assertFalse(report()["comparable"])
        frames = [i for i,f in enumerate(trace.frames) if start <= f.when//1_000_000 < start+2000]
        for i in frames:
            trace.frames[i] = replace(trace.frames[i], scene="overlay", visit=1)
        self.assertTrue(report()["comparable"])
        trace.frames[frames[0]] = replace(trace.frames[frames[0]], focused=False)
        self.assertFalse(report()["comparable"])

    def test_instrumentation(self):
        data = fake()
        data[1].events["runtime"] = [(s.when,"21.0.4+7","true") for s in data[1].states]
        self.assertFalse(summarize(*data)["comparable"])

    def test_standard_saved_preference(self):
        run = copy.deepcopy(self.runs[1])
        manifest = run["registration"]
        manifest["profile"] = "STANDARD"
        manifest["options"]["lightEffects"]["enabled"] = False
        for k in LIGHT | {"locations"}:
            manifest["options"][k]["enabled"] = True
        validate(manifest, manifest["buildSha256"], set(run["runtimeGroups"]))
        manifest["options"]["lightEffects"]["enabled"] = True
        with self.assertRaises(ValueError):
            validate(manifest, manifest["buildSha256"], set(run["runtimeGroups"]))

    def test_reject_contamination(self):
        for change in (lambda r:r.update(javaVersion=None), lambda r:r.update(javaVersion="25.0.1"),
                       lambda r:r.update(diagnostic=True), lambda r:r.update(version=".7"),
                       lambda r:r["registration"]["options"]["skins"].update(enabled=False),
                       lambda r:r["registration"]["options"]["punchy"].update(enabled=False),
                       lambda r:r["runtimeGroups"].update(creativecore=False),
                       lambda r:r["phases"].pop("reload"), lambda r:r.update(comparable=False),
                       lambda r:r["context"].update(world="integrated"),
                       lambda r:r["phases"]["play2"]["settings"].update(limit=90),
                       lambda r:r["phases"]["play1"].update(covered=False),
                       lambda r:r.update(heapMiB=6144), lambda r:r.update(processStartMs=1)):
            runs = copy.deepcopy(self.runs)
            change(runs[1])
            with self.assertRaises(ValueError):
                compact_trials(runs)

    def test_reversed_preset_pairs(self):
        runs = [trial(i,k,6_100_000_000) for i,k in enumerate(("A","stock","stock","A"))]
        for run in runs[1:3]:
            run["registration"]["options"]["lightEffects"]["choice"] = "OFF"
        self.assertEqual(set(compare(runs)["effectiveChanges"]), LIGHT | {"locations","lightEffects"})
        runs[0]["registration"]["options"]["rain"]["enabled"] = True
        runs[0]["runtimeGroups"]["rain"] = True
        with self.assertRaises(ValueError):
            compare(runs)
