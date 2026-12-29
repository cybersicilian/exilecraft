"""Mac physical footprint, one fresh JVM per Lodestone arm, separate from the game."""
import json
import statistics
import subprocess
import sys
import time

from playbench.mac import MacCounters


def measure(mode, compact, high):
    cmd = ["java", "-XstartOnFirstThread", "-ea", "-Xms192m", "-Xmx192m",
           "-XX:+AlwaysPreTouch", "-XX:+UseSerialGC", "-XX:ActiveProcessorCount=1",
           "-XX:TieredStopAtLevel=1", "-Djava.awt.headless=true", "-Dfixture.measure=true",
           "-Dexilecraft.compact=" + compact, "-Dfixture.high=" + str(high).lower(),
           "-cp", mode + ":" + sys.argv[1], "CheckSceneDepth", mode]
    snapshots = {}
    timing = {}
    with subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True) as child:
        counter = MacCounters(child.pid, "lodestone-depth")
        for line in child.stdout:
            if line.startswith("SNAP "):
                stage = line.split()[1]
                if stage in snapshots:
                    raise RuntimeError(stage)
                samples = []
                for _ in range(21):
                    samples.append(counter.sample()["physicalBytes"])
                    time.sleep(.1)
                print('TRACE', mode, stage, *samples, file=sys.stderr)
                snapshots[stage] = statistics.median(samples[-5:])
                child.stdin.write("x")
                child.stdin.flush()
            elif line.startswith("PASS depth "):
                timing = dict(item.split("=") for item in line.split()[2:])
                print(line.strip(), file=sys.stderr)
        if child.wait() or not timing or list(snapshots) != ["start", "idle", "sampled", "released"]:
            raise RuntimeError("Incomplete scene depth check")
    if min(snapshots.values()) <= 0 or timing["optimized"] != str(mode == "auto").lower():
        raise RuntimeError("Invalid measurement")
    return snapshots, {k: int(timing[k]) for k in ("emptyNs", "firstNs")}


for high in (False, True):
    for compact, order in [("false", ("off", "auto")), ("true", ("auto", "off"))]:
        arms = {m: measure(m, compact, high) for m in order}
        raw = {m: data[0] for m, data in arms.items()}
        times = {m: data[1] for m, data in arms.items()}
        delta = {stage: (raw["off"][stage] - raw["off"]["start"])
                 - (raw["auto"][stage] - raw["auto"]["start"]) for stage in raw["off"]}
        retained = {stage: delta[stage] - delta["released"] for stage in ("idle", "sampled")}
        print(json.dumps(dict(high=high, compact=compact, physicalBytes=raw,
                              aboveReleaseSavings=retained,
                              adjustedSavings=delta, nanos=times)), flush=True)
