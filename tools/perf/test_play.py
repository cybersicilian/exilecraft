"""Offline, synthetic integrity tests. Never selects a real client, controls a game or connects."""
import copy
import hashlib
import json
from dataclasses import replace
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

from playbench.phases import phases
from playbench.physical import Physical, Sample, categories, thresholds
from playbench.profile import Registration, verify
from playbench.study import compare, diagnostic, run_plan, summarize
from playbench.telemetry import MIB, NS, Recording, pause_metrics


BUILD = "1"*64
IDS = {"title":["fancymenu","drippy"],"firstPerson":["punchy"],"thirdPerson":["moves"],
       "iris":["iris","bridge"],"ambience":["ambience"],"items":["items"],"creativecore":["core"]}
SECS = {"title":(1,11),"join1":(11,16),"play1":(17,77),"disconnect":(77,83),
        "join2":(83,87),"play2":(88,148)}


def registration(enabled=True, tracked=False):
    options = {k:dict(kind="feature",choice="AUTO",enabled=True) for k in IDS if k != "creativecore"}
    options["firstPerson"].update(choice="ON" if enabled else "OFF",enabled=enabled)
    for key, parent in [("shaders","iris"), ("punchy","firstPerson"), ("snapshots","punchy")]:
        options[key] = dict(choice="AUTO", enabled=options[parent]["enabled"], requires=parent, kind="optimization")
    values = dict(schema=1,managed=True,buildSha256=BUILD,profile="COMPACT",heapMiB=4096,physicalMiB=8192,
                  threads=12,gpuTier="MEDIUM",nativeMemoryTracking="summary" if tracked else "off",options=options)
    return Registration(values, {k:k!="firstPerson" or enabled for k in IDS}, IDS, "experimental")


def fake(index=0, enabled=True, tracked=False, world="remote"):
    r = registration(enabled, tracked)
    stamp = (1000+200*index)*NS
    pid = 401+index
    events, rows = [], []
    mods = ",".join(["minecraft","exile_core","neoforge"] + [v for k in IDS for v in IDS[k] if r.present[k]])
    def add(*args):
        events.append("\t".join(str(x).lower() if isinstance(x,bool) else str(x) for x in args))
    for tick in range(1501):
        t = stamp + tick*100_000_000
        visit = 1 if 160 <= tick < 770 else 2 if tick >= 870 else 0
        scene = "game" if visit else "title" if tick < 110 else "menu"
        add("frame",t,tick+1,t-stamp,visit,scene,True,True,world if visit else "none",bool(visit),True,True,1708,960,0,5,90,False)
        if tick % 10:
            continue
        add("state", t, tick+1,pid,stamp//1_000_000,4096*MIB,3100*MIB,4096*MIB,4,True,18,23,
            "off","fast",tick*10000,tick*20000,20_000_000 if world=="integrated" and visit else -1,mods)
        add("heap",t,3090*MIB,4096*MIB)
        add("pause",t,2_000_000)
        if tracked:
            add("native",t,"JVM total",4900*MIB)
            add("native",t,"Native Memory Tracking",255000)
        footprint = 6_100_000_000 if enabled else 5_900_000_000
        rows.append(Sample(t,pid,footprint,footprint+20_000_000,tick))
    start = stamp//1_000_000
    windows = [dict(phase=k,startMs=start+a*1000,endMs=start+b*1000-100 if k=="title" else start+b*1000)
               for k,(a,b) in SECS.items()]
    windows[0]["startMs"] -= 100
    windows[2]["startMs"] -= 100
    windows[2]["endMs"] -= 100
    ex = dict(context=dict(world=world,server="2"*64,machine="lab",conditions="warm",route="flat",feature="firstPerson"),
              publicServer=world=="remote",isolatedWorld=world=="integrated",sameRoute=True,normalDisconnect=True,triggerObserved=True,intervals=windows)
    return r,Recording(reversed(events)),Physical(rows,"macPhysicalFootprint"),ex


class StudyTest(unittest.TestCase):
    def test_reversed_pairs_and_units(self):
        reports = [summarize(*fake(i,on)) for i,on in enumerate((True,False,False,True))]
        self.assertTrue(all(d["comparable"] for d in reports),reports[0]["problems"])
        self.assertEqual(len(list(run_plan(["a","b","creativecore"],2))),16)
        self.assertEqual([r["within6GB"] for r in reports],[False,True,True,False])
        self.assertTrue(all(r["within6GiB"] for r in reports))
        self.assertTrue(thresholds(6_000_000_000)["within6GB"])
        self.assertFalse(thresholds((6<<30)+1)["within6GiB"])
        compared = compare(reports[::-1])
        self.assertEqual(compared["effectiveChanges"],["firstPerson","punchy","snapshots"])
        phase = compared["offMinusOn"]["play1"]
        self.assertEqual(phase["physicalMedianBytes"]["pairs"],[-200_000_000]*2)
        self.assertEqual(phase["low1Fps"]["median"],0)
        with self.assertRaises(ValueError):
            compare([reports[0]]*4)
        for field in ["heapMiB","runtimeCpus","version","metric"]:
            bad = copy.deepcopy(reports)
            bad[1][field]="changed"
            with self.assertRaises(ValueError):
                compare(bad)
        for change in [{"choice":"OFF","enabled":False},{"choice":"AUTO","enabled":False}]:
            bad = copy.deepcopy(reports)
            bad[2]["registration"]["options"]["thirdPerson"].update(change)
            with self.assertRaises(ValueError):
                compare(bad)

    def test_dedicated_gpu_hint(self):
        runs = [summarize(*fake(i,on)) for i,on in enumerate((True,False,False,True))]
        for report in runs:
            report["registration"]["dedicatedGpu"] = True
        compare(runs)
        gpu = runs[1]["registration"]
        for value in (False, 1, "true", None):
            gpu["dedicatedGpu"] = value
            with self.assertRaises(ValueError):
                compare(runs)
        del gpu["dedicatedGpu"]
        with self.assertRaises(ValueError):
            compare(runs)

    def test_isolated_windows_and_legacy(self):
        _,trace,os,ex = fake(world="integrated")
        meta = dict(build=BUILD,profile="COMPACT",labSha256="b"*64,heapMiB=4096)
        case = dict(world="integrated",intervals=[dict(ex["intervals"][2],scene="game",visit=1)])
        run = phases(meta,trace,os,case)
        self.assertFalse(run["problems"])
        self.assertEqual(run["phases"]["play1"]["meanFps"],10)
        self.assertEqual(run["phases"]["play1"]["serverMspt"],20)
        trace.frames, trace.states = [], []
        legacy = phases(meta,trace,os,case)
        self.assertFalse(legacy["framesAvailable"])
        self.assertEqual(legacy["phases"]["play1"]["afterGcMedianBytes"],3090*MIB)
        self.assertNotIn("meanFps",legacy["phases"]["play1"])
        with self.assertRaises(ValueError):
            phases(meta,trace,os,dict(case,world="remote"))

    def test_native_diagnostics_separate(self):
        a = summarize(*fake())
        b = summarize(*fake(1,tracked=True))
        self.assertFalse(b["comparable"])
        self.assertEqual(diagnostic(a,b)["trackingBytes"]["join1"],255000)
        with self.assertRaises(ValueError):
            diagnostic(a,summarize(*fake(1,False,True)))
        with self.assertRaises(ValueError):
            compare([a,summarize(*fake(1,False)),summarize(*fake(2,False)),summarize(*fake(3,True,True))])
        text = "java [401]: 64-bit    Footprint: 89011 B\n66011 B 0 B 0 B 1 (graphics)\n23000 B 0 B 1 B 2 Malloc Small\n89011 B 0 B 1 B 3 TOTAL"
        self.assertEqual(categories(text,401)["graphics"],66011)
        with self.assertRaises(ValueError):
            categories(text,402)
        with self.assertRaises(ValueError):
            categories(text.split("23000")[0],401)

    def test_precise_frames(self):
        reg,trace,ps,ex = fake()
        run = summarize(reg,trace,ps,ex)
        phase = run["phases"]["play2"]
        self.assertEqual(phase["frames"],600)
        self.assertEqual(phase["meanFps"],10)
        self.assertEqual(phase["low1Fps"],10)
        self.assertEqual(phase["renderAllocatedBytesPerFrame"],20_000)
        self.assertEqual(phase["pauseMs"],120)
        self.assertEqual(phase["afterGcMedianBytes"],3090*MIB)
        # Unequal durations, with a long frame that crosses a boundary.
        for n in range(901,917,2):
            f = trace.frames[n]
            trace.frames[n] = replace(f, clock=f.clock+50_000_000,when=f.when+50_000_000)
            trace.times[n] += 50_000_000
        result = summarize(reg,trace,ps,ex)["phases"]["play2"]
        self.assertAlmostEqual(result["low1Fps"],1000/150)
        self.assertEqual(result["worstMs"],150)
        self.assertEqual(pause_metrics([(-10,30),(5,18),(55,10)],0,60)["pauseMs"],28/1e6)

    def test_integrated_is_separate(self):
        integral = summarize(*fake(1,False,world="integrated"))
        self.assertTrue(integral["comparable"],integral["problems"])
        self.assertEqual(integral["phases"]["play2"]["serverMspt"],20)
        with self.assertRaises(ValueError):
            compare([summarize(*fake()),integral,summarize(*fake(2,False)),summarize(*fake(3,True))])

    def test_ignored_windows(self):
        reg,trace,ps,ex = fake()
        original = trace.frames[211]
        for change in [dict(active=False),dict(focused=False),dict(alive=False),dict(world="none"),
                       dict(hud=False),dict(visit=2),dict(scene="death"),dict(scene="menu"),
                       dict(scene="overlay"),dict(settings=(900,650,0,5,90,False))]:
            trace.frames[211]=replace(original,**change)
            bad = summarize(reg,trace,ps,ex)
            self.assertFalse(bad["comparable"],change)
            self.assertNotIn("meanFps",bad["phases"]["play1"])
        trace.frames[211]=original
        self.assertFalse(summarize(reg,trace,Physical(ps.rows[:50]+ps.rows[60:],ps.kind),ex)["comparable"])
        trace.frames.pop(234)
        with self.assertRaises(ValueError):
            trace.identity()

    def test_runtime_failures(self):
        reg,trace,ps,ex = fake()
        for marker in ("forced","loss"):
            trace.events[marker].append((1010*NS,))
            with self.assertRaises(ValueError):
                trace.identity()
            del trace.events[marker]
        for change in [dict(pid=2),dict(heap_limit=5120*MIB),dict(compact=False),
                       dict(mods="minecraft,neoforge,exile_core")]:
            candidate=copy.copy(trace)
            candidate.states=[replace(s,**change) for s in trace.states]
            with self.assertRaises(ValueError):
                summarize(reg,candidate,ps,ex)
        for change in [dict(managed=False),dict(heapMiB=8192),dict(schema=2)]:
            bad=replace(reg,manifest=dict(reg.manifest,**change))
            with self.assertRaises(ValueError):
                summarize(bad,trace,ps,ex)
        for change in [dict(pages=-1),dict(physical=-1),dict(pid=2),dict(highwater=1)]:
            with self.assertRaises(ValueError):
                Physical([ps.rows[0],replace(ps.rows[1],**change)],ps.kind)
        reg.manifest["options"]["punchy"]["requires"]="snapshots"
        with self.assertRaises(ValueError):
            summarize(reg,trace,ps,ex)

    def test_complete_registration(self):
        # Real ZIP/TOML metadata in a disposable instance. Simulate parking one mod.
        with TemporaryDirectory() as temp:
            root = Path(temp)
            game = root/"test"/".minecraft"
            mods = game/"mods"
            mods.mkdir(parents=True)
            with ZipFile(mods/"exile_core.jar","w") as z:
                z.writestr("META-INF/exilecraft/client-features-v1",b"")
            pins,files = {},[]
            for key,ids in IDS.items():
                for mid in ids:
                    jar=mods/(mid+".jar")
                    with ZipFile(jar,"w") as z:
                        z.writestr("META-INF/neoforge.mods.toml",'[[mods]]\nmodId="'+mid+'"')
                    sha = hashlib.sha512(jar.read_bytes()).hexdigest()
                    files.append({"path":"mods/"+jar.name,"hashes":{"sha512":sha}})
                    pins[jar.name]=(key,sha)
            core = (mods/"exile_core.jar").read_bytes()
            index = json.dumps(dict(versionId="exp",dependencies={"minecraft":"1.21.1","neoforge":"21.1.267"},
                                    files=files,overrides=[["mods/exile_core.jar",hashlib.sha256(core).hexdigest(),len(core)]]))
            digest = hashlib.sha256(index.encode()).hexdigest()
            base=root/("Exilecraft-"+digest[:12])
            game.parent.rename(base)
            game=base/".minecraft"
            (base/".content.json").write_bytes(index.encode())
            (root/".exilecraft-active").write_text(digest)
            (base/".exilecraft-release.json").write_text(json.dumps({"title":"Nightly exp","sha256":digest}))
            (base/".exilecraft-optimizations.json").write_text(json.dumps(dict(registration(False).manifest,buildSha256=digest)))
            with self.assertRaises(ValueError):
                verify(game,digest,pins)
            jar=game/"mods/punchy.jar"
            saved=base/".exilecraft-compact-punchy.jar.disabled"
            jar.rename(saved)
            self.assertEqual(verify(game,digest,pins).ids, IDS)
            jar.write_bytes(saved.read_bytes())
            with self.assertRaises(ValueError):
                verify(game,digest,pins)
            jar.unlink()
            saved.write_bytes(b"changed")
            with self.assertRaises(ValueError):
                verify(game,digest,pins)


if __name__ == "__main__":
    unittest.main()
