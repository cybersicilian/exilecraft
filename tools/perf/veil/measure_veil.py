"""Offline macOS process measurements of Veil first load or reloads and dynamic textures."""
import json
import statistics
import subprocess
import sys
import time
from playbench.mac import MacCounters


start = len(sys.argv) > 2 and sys.argv[2] == "--mac-start"
lights = len(sys.argv) > 2 and sys.argv[2] == "--mac-lights"
stages = (["loaded", "emptyPass", "registered"] if lights else
          ["start", "idle", "lighting", "effects", "end"] if start else
          ["empty", "hd", "high", "one", "all", "released",
           "beforeReload", "loaded0", "freed0", "loaded1", "freed1", "loaded2", "freed2"])


def measure(base, compact, arm, high):
    # For --mac-lights both arms use the same transformed managers. The prior
    # directory contains just VeilRenderSystem with the original drawLights method.
    classes = "auto" if start else arm
    if lights and arm == "off":
        classes = "prior:auto"
    cmd = ["java", "-XstartOnFirstThread", "-ea", "-Xms192m", "-Xmx192m", "-XX:+AlwaysPreTouch",
           "-XX:+UseSerialGC", "-XX:ActiveProcessorCount=1", "-XX:TieredStopAtLevel=1",
           "-Djava.awt.headless=true", "-Dfixture.measure=true", "-Dexilecraft.compact=" + compact,
           "-Dfixture.high=" + str(high).lower(), "-Dfixture.deferred=" + str(arm == "auto").lower(),
           "-Dfixture.start=" + str(start).lower(), "-Dfixture.lights=" + str(lights).lower(),
           "-cp", classes + ":" + base, "CheckVeilGL"]
    result = {}
    verified = False
    with subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True) as proc:
        counter = MacCounters(proc.pid, "veil-fixture")
        for line in proc.stdout:
            if line.startswith("SNAP "):
                name = line.split()[1]
                if name in result:
                    raise RuntimeError(name)
                time.sleep(2 if start or lights else .35)  # Let the driver settle before sampling each stage.
                points = []
                for _ in range(3):
                    points.append(counter.sample()["physicalBytes"])
                    time.sleep(.05)
                result[name] = statistics.median(points)
                proc.stdin.write("x")
                proc.stdin.flush()
            elif line.startswith("PASS lights " if lights else
                                 "PASS start " if start else "Verified Veil framebuffer ownership"):
                verified = True
                print(line.strip(), file=sys.stderr)
            elif line.startswith("PASS "):
                print(line.strip(), file=sys.stderr)
        if proc.wait() or not verified or list(result) != stages:
            raise RuntimeError("Incomplete fixture")
    return result


for compact, order in [("false", ["off","auto"]), ("true", ["auto","off"])]:
    for high in (False, True):
        pair = {arm: measure(sys.argv[1], compact, arm, high) for arm in order}
        delta = {stage: pair["off"][stage] - pair["auto"][stage] for stage in pair["off"]}
        print(json.dumps(dict(compact=compact, high=high, physicalBytes=pair, differenceBytes=delta)), flush=True)
