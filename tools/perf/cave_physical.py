"""Process-only measurement of a freshly started hidden graphics fixture on macOS."""
import json
from statistics import median
import subprocess
import sys
import time

from playbench.mac import MacCounters


def measure(classpath, mode):
    captures = {}
    cmd = ["java", "-Xms224m", "-Xmx224m", "-XX:+AlwaysPreTouch", "-XX:ActiveProcessorCount=1",
           "-ea", "-Djava.awt.headless=true", "-XstartOnFirstThread", "-cp", classpath, "CheckCaveGL", mode]
    with subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True) as proc:
        counter = MacCounters(proc.pid, "post-effect-fixture")
        for line in proc.stdout:
            if not line.startswith("SNAP "):
                print(line.rstrip(), file=sys.stderr)
                continue
            _, label = line.split()
            samples = []
            for _ in range(3):
                samples.append(counter.sample()["physicalBytes"])
                time.sleep(.05)
            captures[label] = median(samples)
            proc.stdin.write("x")
            proc.stdin.flush()
        if proc.wait() or len(captures) != 8:
            raise SystemExit("Post effect fixture failed or incomplete")
    return captures


def main():
    if sys.platform != "darwin" or len(sys.argv) != 2:
        raise SystemExit("Use check-cave-effects.sh with --mac-footprint on macOS")
    order = ["original", "deferred", "deferred", "original"]
    observations = [measure(sys.argv[1], mode) for mode in order]
    result = {}
    for key in observations[0]:
        adjusted = [x[key]-x["empty"] for x in observations]
        deltas = [adjusted[0]-adjusted[1], adjusted[3]-adjusted[2]]
        result[key] = dict(pairs=deltas, median=median(deltas))
    print(json.dumps(dict(order=order, macPhysicalBytes=observations, adjustedOriginalMinusDeferred=result), indent=2))


if __name__ == "__main__":
    main()
