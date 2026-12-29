"""Process-only measurement of a freshly started hidden graphics fixture on macOS."""
import json
from statistics import median
import subprocess
import sys
import time

from playbench.mac import MacCounters


DRAW = "--mac-footprint"
IDLE = "--mac-idle-control"
SWAP = "--mac-swap"
STENCIL = "--mac-stencil"
SCREEN = "--mac-screen"
COMBINED = "--mac-combined"
HD = "--mac-combined-hd"
COLOR_TESTS = (SWAP, STENCIL, SCREEN, COMBINED, HD)
RESIZES = ["resize0", "resize1", "resize2"]
EFFECTS = ["irradiated", "hologram", "purple_witch"]


def verify(workload, captures, times):
    if workload in (COMBINED, HD):
        stages = ["empty", "idle", "settled", "hot", *RESIZES, "redrawn", "released"]
        if list(captures) != stages or list(times) != RESIZES:
            raise SystemExit("Incomplete combined draw or resize observations")
        return
    if workload == SCREEN:
        if list(captures) != ["empty", "idle", "settled", "hot", "released"] or times:
            raise SystemExit("Incomplete screen effect observations")
        return
    draw = workload != IDLE
    stages = ["empty", "idle", "settled"] + (["background"] if draw else [])
    if list(captures) != stages + EFFECTS + ["hot", "released"] or list(times) != (EFFECTS if draw else []):
        raise SystemExit("Incomplete or out-of-order post effect observations")


def measure(classpath, mode, workload):
    times = {}
    captures = {}
    swap = workload in COLOR_TESTS
    runner = {STENCIL: SWAP, HD: COMBINED}.get(workload, workload)
    cmd = ["java", "-Xms224m", "-Xmx224m", "-XX:+AlwaysPreTouch", "-XX:ActiveProcessorCount=1",
           "-ea", "-Djava.awt.headless=true", "-Dfixture.swap=" + str(swap).lower(),
           "-XstartOnFirstThread", "-cp", classpath, "CheckCaveGL", mode, runner]
    if swap:
        # Keep the offline sampler small and avoid background C2 compilation across anchors.
        cmd[1:1] = ["-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Dfixture.stencil=" + str(workload != SWAP).lower()]
    if workload == HD:
        cmd.insert(1, "-Dfixture.hd=true")
    with subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True) as proc:
        counter = MacCounters(proc.pid, "post-effect-fixture")
        for line in proc.stdout:
            if line.startswith("REQUEST "):
                _, name, elapsed = line.split()
                if name in times or int(elapsed) <= 0:
                    raise SystemExit("Invalid effect timing")
                times[name] = int(elapsed)
                continue
            if not line.startswith("SNAP "):
                print(line.rstrip(), file=sys.stderr)
                continue
            _, label = line.split()
            samples = []
            for _ in range(3):
                samples.append(counter.sample()["physicalBytes"])
                time.sleep(.05)
            if label in captures or min(samples) <= 0:
                raise SystemExit("Invalid post effect observation")
            captures[label] = median(samples)
            proc.stdin.write("x")
            proc.stdin.flush()
        if proc.wait():
            raise SystemExit("Post effect fixture failed or incomplete")
    verify(workload, captures, times)
    return captures, times


def summarize(observations):
    # Empty and released each have only the main target. Reject an entire block if
    # drift exceeds 12 MiB, just under half of one 1708x960 double-target chain.
    drift = [x["released"] - x["empty"] for x in observations]
    if len(drift) != 4:
        raise ValueError("Expected two reversed pairs")
    stable = max(map(abs, drift)) <= 12 * 1024**2
    result = {}
    for key in observations[0]:
        adjusted = [x[key] - x["empty"] for x in observations]
        deltas = [adjusted[0] - adjusted[1], adjusted[3] - adjusted[2]]
        result[key] = dict(pairs=deltas, median=median(deltas) if stable else None)
    return dict(macPhysicalBytes=observations, releasedMinusEmpty=drift, stableAnchors=stable,
                adjustedOriginalMinusDeferred=result)


def main():
    if sys.platform != "darwin" or len(sys.argv) != 3 or sys.argv[2] not in (DRAW, IDLE, *COLOR_TESTS):
        raise SystemExit("Use check-cave-effects.sh with a supported --mac-* workload on macOS")
    workload = sys.argv[2]
    candidate = "color" if workload in COLOR_TESTS else "deferred"
    order = ["original", candidate, candidate, "original"]
    observations, times = zip(*(measure(sys.argv[1], mode, workload) for mode in order))
    report = summarize(observations)
    if workload in COLOR_TESTS:
        report["adjustedOriginalMinusColor"] = report.pop("adjustedOriginalMinusDeferred")
    if workload in (COMBINED, HD):
        report["resizeNanos"] = times
        report["dimensions"] = [1920, 1080] if workload == HD else [3456, 2168]
    else:
        report["requestNanos"] = times
    print(json.dumps(dict(order=order, workload=workload, **report), indent=2))
    if not report["stableAnchors"]:
        raise SystemExit("Unstable empty/released baselines. Keep raw data and repeat the full comparison.")


if __name__ == "__main__":
    main()
