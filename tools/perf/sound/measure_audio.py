"""Sample decoder or loopback buffer ownership. No game or hardware audio output."""
import json
import statistics
import subprocess
import sys
import time

from playbench.mac import MacCounters


def check(compact, mode, cp, game, option="--mac"):
    session = option == "--mac-session"
    # Both session arms use the same optimized sample writer. Vary only the sound cache hooks.
    classes = "sizesOnly" if session and mode == "off" else mode
    driver = "CheckSession" if session else "CheckAudio"
    expected = ["start", "loaded", "exited", "primordial_caves", "abyssal_chasm", "toxic_caves",
                "forlorn_hollows", "candy_cavity", "magnetic_caves", "rejoined", "released"] if session else [
        "start", "decoded", "cached", "released"]
    cmd = ["java", "-ea", "-Xms192m", "-Xmx192m", "-XX:MaxDirectMemorySize=192m",
           "-XX:+AlwaysPreTouch", "-XX:+UseSerialGC", "-XX:ActiveProcessorCount=2",
           "-XX:TieredStopAtLevel=1", "--add-opens", "java.base/java.lang.invoke=ALL-UNNAMED",
           "-Djava.awt.headless=true", "-Dfixture.measure=true", "-Dexilecraft.compact=" + compact,
           "-cp", classes + ":" + cp, "com.cybersicilian.exile_core.client.perf." + driver, game, mode]
    if session:
        cmd.remove("-XX:TieredStopAtLevel=1")
    phases = {}
    passed = False
    metrics = {}
    with subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True) as child:
        counters = MacCounters(child.pid, "audio")
        for line in child.stdout:
            if line.startswith("SNAP "):
                _, stage, direct = line.split()
                samples = []
                for _ in range(9):
                    samples.append(counters.sample()["physicalBytes"])
                    time.sleep(.05)
                assert min(samples) > 0 and stage not in phases
                phases[stage] = dict(direct=int(direct), physical=statistics.median(samples[-5:]), samples=samples)
                child.stdin.write("x")
                child.stdin.flush()
            elif session and line.startswith("CAVES "):
                metrics["caves"] = int(line.split()[1])
            elif session and line.startswith("PASS session "):
                result = dict(pair.split("=") for pair in line.split()[2:])
                passed = result["enabled"] == str(mode == "auto").lower() and result["compact"] == compact
                metrics.update({k: int(result[k]) for k in ("bytes", "cleanup", "longest")})
            elif not session and line.strip() == f"PASS sound sizes {mode} compact={compact}":
                passed = True
        if child.wait() or not passed or list(phases) != expected:
            raise RuntimeError("incomplete audio check")
    print(json.dumps(dict(compact=compact, mode=mode, stages=phases, **metrics)), flush=True)


for profile, order in (("false", ("off", "auto")), ("true", ("auto", "off"))):
    for setting in order:
        check(profile, setting, *sys.argv[1:])
