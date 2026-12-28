"""Assess raw observations, then compare repeated reversed pairs with a single changed feature."""
from statistics import median

from .physical import categories, thresholds
from .profile import DIGEST, KEY, validate
from .telemetry import NS, require

# A phase can measure memory without making a claim about gameplay. Keep these labels separate.
PHASES = {
    "loading": None, "title": ("title",0), "join1": None, "play1": ("game",1),
    "inventory1": ("inventory",1), "container1": ("container",1), "reload": None,
    "afterReload": ("game",1), "disconnect": None, "join2": None, "play2": ("game",2),
}
REQUIRED = ("title","join1","play1","disconnect","join2","play2")
COSTS = ("physicalMedianBytes","physicalPeakBytes","afterGcMedianBytes","heapUsedPeakBytes",
         "directMedianBytes","metaspaceCommittedMedianBytes","processPageIns","systemPagesInputMedianPerSec",
         "availableMinBytes","meanFps","low1Fps","p99Ms","worstMs","pauseMs","longestPauseMs","fullCollections","serverMspt",
         "renderCpuMsPerFrame","renderAllocatedBytesPerFrame","durationMs")


def run_plan(keys, repeats=1):
    """List only. Never changes preferences, registers, enters a world or drives another process."""
    require(repeats > 0, "Expected at least one pair in both orders")
    for key in keys:
        if key == "creativecore":
            continue  # shared transitive dependency, never an independent choice
        for cycle in range(repeats):
            for i, choice in enumerate(("ON","OFF","OFF","ON")):
                yield dict(key=key, run=cycle*4+i+1, choice=choice)


def summarize(registration, trace, physical, exercise, snapshot_dir=None):
    m = registration.manifest
    require(registration.present == validate(m, m["buildSha256"], set(registration.ids)),
            "Invalid registration snapshot")
    state = trace.identity()
    nmt = bool(trace.events.get("native"))
    loaded = registration.verify_runtime(state, nmt)
    require(physical.pid == state.pid and physical.rows[0].at >= (state.started-2000)*1_000_000,
            "OS and JVM process mismatch")
    require(set(exercise["context"]) == {"machine","server","route","conditions","feature","world"} and
            DIGEST.fullmatch(exercise["context"]["server"]) and
            all(KEY.fullmatch(val) for key,val in exercise["context"].items() if key != "server"),
            "Use anonymous machine, route, condition and feature labels and a server archive hash")
    context = exercise["context"]
    require(context["feature"] in m["options"], "Unknown test switch")
    runtime = trace.events.get("runtime", [])
    versions = {version for _, version, _ in runtime}
    require(not runtime or (len(versions) == 1 and len(runtime) == len(trace.states)), "Inconsistent JDK metadata")
    phases, problems = {}, []
    if any(probe != "false" for _, _, probe in runtime):
        problems.append("Class or texture diagnostics active, exclude from timings")
    require(context["world"] in ("remote","integrated"), "Expected remote or integrated world")
    confirmation = "publicServer" if context["world"] == "remote" else "isolatedWorld"
    if not all(exercise.get(k) is True for k in (confirmation,"sameRoute","triggerObserved","normalDisconnect")):
        problems.append("Missing operator confirmation of route, feature exercise or world type")
    last = 0
    for step in exercise["intervals"]:
        label, start, end = step["phase"], step["startMs"]*1_000_000, step["endMs"]*1_000_000
        require(label in PHASES and label not in phases and type(start) is type(end) is int
                and last <= start < end, "Unknown, duplicate, overlapping or reversed phase")
        last = end
        row = phases[label] = {"durationMs": (end-start)/1_000_000, **trace.memory(start,end)}
        try:
            row.update(physical.summary(start, end))
            if label == "reload" and context["feature"] == "lightEffects":
                frames = [f for f in trace.frames if start <= f.when < end]
                require(any(f.scene == "overlay" and f.visit == 1 for f in frames)
                        and all(f.active and f.focused for f in frames), "Missing focused reload overlay")
            if nmt:
                require("JVM total" in row["nmtCommittedMedianBytes"], "Missing native sample")
            if "snapshotMs" in step:
                require(snapshot_dir and nmt and start <= step["snapshotMs"]*1_000_000 < end,
                        "Only same-phase native diagnostics can use OS snapshots")
                raw = (snapshot_dir / (label+".foot")).read_text()
                row["dirtyBytes"] = categories(raw, state.pid)
            if PHASES[label]:
                scene, visit = PHASES[label]
                require(end-start >= (60 if label in ("play1","play2") else 10)*NS, "Interval too short")
                row.update(trace.measure(start, end, scene, visit, context["world"]))
                require((row["shaders"] != "absent") == loaded["iris"], "Shader support differs from mod list")
                if m["options"]["shaders"]["enabled"]:
                    require(row["shaders"] != "on", "Shader suppression failed")
                if label in ("play1","play2"):
                    camera = row["settings"]["camera"]
                    if context["feature"] == "firstPerson":
                        require(camera == 0, "Not a first-person view")
                    if context["feature"] == "thirdPerson":
                        require(camera in (1,2), "Not a third-person view")
        except ValueError as problem:
            problems.append(f"{label} {problem}")
    if tuple(p for p in phases if p in REQUIRED) != REQUIRED:
        problems.append("Need title, two joins, two living minutes and a disconnect in order")
    if context["feature"] == "immersiveUi" and not set(phases) & {"inventory1","container1"}:
        problems.append("No inventory exercise")
    if any(f.scene == "death" for f in trace.frames):
        problems.append("Death screen occurred during the run")
    if set(REQUIRED) <= phases.keys():
        steps = {x["phase"]: x for x in exercise["intervals"]}
        a,b = steps["disconnect"]["startMs"],steps["disconnect"]["endMs"]
        if not any(a*1_000_000 <= f.when < b*1_000_000 and f.visit == 0 and f.world == "none" for f in trace.frames):
            problems.append("No observed disconnect")
    high = physical.rows[-1].highwater
    return {"schema":1, "version":registration.version, "registration":m, "runtimeGroups":loaded, "javaVersion":next(iter(versions),None),
            "profile":m["profile"], "heapMiB":m["heapMiB"], "runtimeCpus":state.cpus, "context":context,
            "pid":state.pid, "processStartMs":state.started, "lastSampleMs":physical.rows[-1].at//1_000_000,
            "metric":physical.kind, "diagnostic":nmt, "observedHighWaterBytes":high, **thresholds(high),
            "phases":phases, "problems":problems, "comparable":not problems and not nmt}


def difference(a, b):
    """Numeric B minus A, with no cross-category totals or missing values filled as zeros."""
    out = {}
    for k in a.keys() & b.keys():
        if type(a[k]) in (int,float) and type(b[k]) in (int,float):
            out[k] = b[k]-a[k]
        elif isinstance(a[k],dict) and isinstance(b[k],dict):
            out[k] = difference(a[k],b[k])
    return out


LIGHT = {"title", "soundPhysics", "rain", "particular", "explosions"}


def matching(a,b,key, *, extra=frozenset()):
    for field in ("version","context","metric","profile","heapMiB","runtimeCpus"):
        require(a[field] == b[field], "Changed benchmark context: "+field)
    require(a.get("javaVersion") == b.get("javaVersion"), "Different JDK versions")
    x,y = a["registration"], b["registration"]
    for v in (x,y):
        observed = a["runtimeGroups"] if v is x else b["runtimeGroups"]
        require(validate(v, x["buildSha256"], set(observed)) == observed, "Runtime group mismatch")
    require(x.get("dedicatedGpu") == y.get("dedicatedGpu"), "Changed dedicated GPU hint")
    for field in ("physicalMiB","threads","gpuTier","buildSha256"):
        require(x[field] == y[field], "Changed hardware or client build")
    opts, other = x["options"],y["options"]
    require(opts.keys() == other.keys(), "Different option catalog")
    require(a["phases"].keys() == b["phases"].keys(), "Different phase selection")
    for name, left in a["phases"].items():
        right = b["phases"][name]
        if PHASES[name]:
            require(left["settings"] == right["settings"] and left["durationMs"] == right["durationMs"],
                    "Mismatched render settings or time window")
            if key in ("iris","shaders"):
                if key == "iris":
                    require("on" not in (left["shaders"],right["shaders"]), "Active shader pack confounds Iris")
            else:
                require(left["shaders"] == right["shaders"], "Shader state changed")
    requested = {key} | extra
    affected = set(requested)
    if key == "lightEffects":
        require(a["profile"] == "COMPACT", "Light effects requires Compact")
        for name in LIGHT:
            for options in (opts, other):
                if options[name]["choice"] == "AUTO":
                    require(options[name]["enabled"] != options[key]["enabled"], "Incorrect Light preset")
            affected.add(name)
    for option in opts:
        left, right = opts[option], other[option]
        require(left["kind"] == right["kind"] and left.get("requires") == right.get("requires"),
                "Different dependency graph")
        if option in requested:
            continue
        require(left["choice"] == right["choice"], "More than one requested change")
        if option in affected:
            continue
        parent = left.get("requires")
        while parent and parent not in affected:
            parent = opts[parent].get("requires")
        if parent and parent in affected:
            affected.add(option)
        else:
            require(left["enabled"] == right["enabled"], "Unrelated effective change")
    for k in a["runtimeGroups"].keys() | b["runtimeGroups"].keys():
        if k == "creativecore" and requested & {"ambience","items"}:
            continue
        require(k in affected or a["runtimeGroups"][k] == b["runtimeGroups"][k], "Unrelated mod change")
    return sorted(k for k in affected if k and opts[k]["enabled"] != other[k]["enabled"])


def compare(runs):
    require(len(runs) >= 4 and len(runs)%4 == 0, "Supply complete ON/OFF/OFF/ON blocks")
    runs = sorted(runs,key=lambda x:x["processStartMs"])
    first = runs[0]
    key = first["context"]["feature"]
    require(key != "closeLauncher", "Measure launcher residency independently of the Java client")
    require(all(a["lastSampleMs"] < b["processStartMs"] for a,b in zip(runs,runs[1:])),
            "Runs overlap or reuse the same process")
    cascade = set()
    for run, choice in zip(runs, run_plan([key],len(runs)//4), strict=True):
        require(run["comparable"] and not run["diagnostic"] and not run["problems"]
                and run["registration"].get("nativeMemoryTracking","off") == "off",
                "Failed, incomplete or diagnostic run")
        require(set(REQUIRED) <= run["phases"].keys(), "Incomplete phases")
        active = run["registration"]["options"][key]
        require(active["choice"] == choice["choice"] and active["enabled"] == (choice["choice"]=="ON"),
                "Unbalanced order or ineffective switch")
        cascade.update(matching(first,run,key))
    if key == "shaders":
        require({x["phases"]["play1"]["shaders"] for x in runs} == {"on","off"}, "Shader pack never exercised")
    paired = []
    for i in range(0,len(runs),2):
        a,b = runs[i:i+2]
        on,off = (a,b) if i%4 == 0 else (b,a)
        paired.append(difference(on["phases"],off["phases"]))
    deltas = {}
    for label in first["phases"]:
        fields = deltas[label] = {}
        for metric in COSTS:
            changes = [pair[label].get(metric) for pair in paired]
            if None not in changes:
                fields[metric] = {"median": median(changes), "pairs": changes}
    return {"feature": key, "effectiveChanges":sorted(cascade), "processes":len(runs),
            "profile":first["profile"], "metric":first["metric"], "offMinusOn":deltas}


def diagnostic(normal, tracked):
    """NMT is a different experiment. Never subtract JVM counters from OS footprint."""
    require(normal["comparable"] and not normal["diagnostic"] and tracked["diagnostic"]
            and not tracked["problems"] and not normal["problems"], "Need a normal run and a clean NMT run")
    a,b = sorted((normal,tracked), key=lambda x:x["processStartMs"])
    require(a["lastSampleMs"] < b["processStartMs"], "Diagnostic needs a fresh process")
    matching(normal, tracked, None)
    changes = difference(normal["phases"], tracked["phases"])
    return {"diagnosticOnly":True, "trackedMinusNormal":changes,
            "trackingBytes": {key: phase["nmtCommittedMedianBytes"].get("Native Memory Tracking")
                              for key,phase in tracked["phases"].items()},
            "observedHighWaterChangeBytes": tracked["observedHighWaterBytes"]-normal["observedHighWaterBytes"]}
