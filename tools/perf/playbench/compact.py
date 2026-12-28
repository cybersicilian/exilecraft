"""Screen the Compact client bundles on five serial managed runs. Never sum individual wins."""
from statistics import median

from .physical import thresholds
from .study import COSTS, LIGHT, REQUIRED, matching
from .telemetry import require

AMBIENCE = {"ambience", "footsteps", "animations", "items"}
ORDER = ("stock", "A", "B", "AB", "repeat")
VISITS = ("play1", "play2")
METRICS = COSTS + ("heapUsedMedianBytes", "afterGcPeakBytes", "metaspaceUsedMedianBytes",
                   "loadedClassesMedian", "over50ms", "over250ms", "systemSwapChangeBytes",
                   "dedicatedGpuMedianBytes", "sharedGpuMedianBytes")


def check_trial(run, name):
    manifest = run["registration"]
    require(run["comparable"] and not run["diagnostic"] and not run["problems"]
            and manifest.get("nativeMemoryTracking", "off") == "off", "Invalid or diagnostic run")
    require((run.get("javaVersion") or "").split(".")[0].split("+")[0] == "21", "Need a recorded Java 21 runtime")
    require(run["version"].endswith(".8") and run["context"]["world"] == "remote"
            and run["context"]["feature"] == "lightEffects"
            and run["profile"] == manifest["profile"] == "COMPACT"
            and run["heapMiB"] == manifest["heapMiB"] == 4096, "Need .8 Compact 4 GiB multiplayer")
    options = manifest["options"]
    light, ambience = name in ("A","AB"), name in ("B","AB")
    overrides = {"lightEffects":"ON"} if light else {}
    if ambience:
        overrides.update(dict.fromkeys(AMBIENCE, "OFF"))
    require({k:v["choice"] for k,v in options.items() if v["choice"] != "AUTO"} == overrides,
            "Unexpected choices for " + name)
    require(options["lightEffects"]["enabled"] == light, "Light effects not applied")
    disabled = {"horizons"} | (LIGHT if light else set()) | (AMBIENCE | {"creativecore"} if ambience else set())
    groups = run["runtimeGroups"]
    require(LIGHT | AMBIENCE | {"iris","skins","firstPerson","thirdPerson","creativecore","horizons"} <= groups.keys()
            and {k for k,v in groups.items() if not v} == disabled, "Unexpected loaded mods for " + name)
    phases = run["phases"]
    order = (*REQUIRED[:3], "reload", "afterReload", *REQUIRED[3:])
    require(tuple(p for p in phases if p in order) == order, "Missing or out-of-order reload or reconnect")
    for label, phase in phases.items():
        require(phase["covered"] and phase["byteResolution"] == 1 and phase["metric"] == run["metric"]
                and 0 < phase["physicalMedianBytes"] <= phase["physicalPeakBytes"] <= run["observedHighWaterBytes"],
                "Incomplete physical memory data")
        if label in VISITS:
            require(phase["durationMs"] == 60000 and phase["settings"]["limit"] == 60
                    and phase["p99Ms"] > 0 and phase["heapUsedPeakBytes"] is not None,
                    "Need two complete 60 s visits at a 60 FPS cap")


def compact_trials(reports):
    require(len(reports) == 5, "Need five processes")
    runs = dict(zip(ORDER, sorted(reports, key=lambda x:x["processStartMs"]), strict=True))
    first, repeat = runs["stock"], runs["repeat"]
    last = 0
    results = {}
    for name, run in runs.items():
        check_trial(run, name)
        require(last < run["processStartMs"] < run["lastSampleMs"], "Overlapping or reused processes")
        last = run["lastSampleMs"]
        matching(first, run, "lightEffects", extra=AMBIENCE)
        high = run["observedHighWaterBytes"]
        result = results[name] = {"startMs":run["processStartMs"], "observedHighWaterBytes":high,
                                  **thresholds(high), "phases":{}}
        for label, row in run["phases"].items():
            phase = result["phases"][label] = {k:row[k] for k in METRICS if k in row}
            phase.update(thresholds(row["physicalPeakBytes"]))
            phase["highWaterThroughPhaseBytes"] = row["highWaterThroughPhaseBytes"]
            if label not in VISITS:
                continue
            controls = [r["phases"][label] for r in (first,repeat)]
            base, end = [r["physicalMedianBytes"] for r in controls]
            reference = median([base,end])
            savings = reference - row["physicalMedianBytes"]
            phase.update(medianGapBytes=thresholds(row["physicalMedianBytes"])["over6GBBytes"],
                         stockSpreadBytes=abs(end-base))
            if name in ("A","B","AB"):
                p99 = median([r["p99Ms"] for r in controls])
                phase.update(stockMinusTrialBytes=savings,
                             beyondStockSpread=savings > abs(end-base),
                             p99ChangePercent=100*(row["p99Ms"]/p99-1),
                             p99WithinFivePercent=row["p99Ms"] <= p99*1.05)
    return {"javaVersion":first["javaVersion"], "build":first["registration"]["buildSha256"], "metric":first["metric"],
            "reference":"median of stock and repeat per visit", "runs":results,
            "combinedSavingsBytes":{k:results["AB"]["phases"][k]["stockMinusTrialBytes"] for k in VISITS}}
