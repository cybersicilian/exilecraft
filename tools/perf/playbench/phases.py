"""Same physical and GC views for legacy and instrumented clients, including isolated QA runs."""
from .physical import Physical, thresholds
from .profile import KEY, digest, load
from .telemetry import Recording, MIB, require


def evidence(folder, java):
    meta = load(folder / "armed.json")
    started = load(folder / "started.json")
    ended = load(folder / "ended.json")
    flags = load(folder / "flags.json")
    require(digest(folder/"play.jfr") == ended["recording"], "Recording changed after close")
    os = Physical.read(folder/"os.csv",meta["build"])
    require(os.pid == started["pid"] and flags["MaxHeapSize"] == meta["heapMiB"]*MIB,
            "JFR and OS identity mismatch")
    trace = Recording.read(folder/"play.jfr",java)
    return meta, trace, os


def phases(meta, trace, os, exercise):
    world = exercise["world"]
    require(world in ("integrated","remote"), "Expected a named world type")
    require(not meta.get("labSha256") or world == "integrated", "Private lab covers isolated worlds only")
    high = os.rows[-1].highwater
    result = {"build":meta["build"],"profile":meta["profile"],"world":world,"heapMiB":meta["heapMiB"],
              "labSha256":meta.get("labSha256"), "framesAvailable":bool(trace.frames),
              "gameHighWaterBytes":high, **thresholds(high), "phases":{}, "problems":[]}
    # A .7 recording has no custom events. Never turn the lack of frames into a zero or a play pass.
    if trace.frames:
        first = trace.identity()
        require(first.pid == os.pid and first.heap_limit == meta["heapMiB"]*MIB and
                first.compact == (meta["profile"] == "COMPACT"), "Caller and effective JVM profile disagree")
        result.update(observedHeapBytes=first.heap_limit,processors=first.cpus,
                      iris="iris" in first.mods.split(","), horizons="distanthorizons" in first.mods.split(","))
    for window in exercise["intervals"]:
        key = window["phase"]
        a,b = window["startMs"]*1_000_000,window["endMs"]*1_000_000
        require(KEY.fullmatch(key) and key not in result["phases"] and type(a) is type(b) is int and 0<a<b,
                "Bad window label, duplicate label or reversed time")
        row = result["phases"][key] = {"durationMs":(b-a)/1_000_000, **trace.memory(a,b)}
        try:
            row.update(os.summary(a,b,strict=False))
            if not row["covered"]:
                result["problems"].append(key+" sparse OS data")
            if "scene" in window and trace.frames:
                row.update(trace.measure(a,b,window["scene"],window["visit"],world))
        except ValueError as problem:
            result["problems"].append(f"{key} {problem}")
    require(result["phases"], "No measurement windows")
    return result
