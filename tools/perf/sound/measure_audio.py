"""Sample just the local decoder fixture. No client or sound device."""
import json
import statistics
import subprocess
import sys
import time

from playbench.mac import MacCounters


def check(compact, mode, cp, game):
    cmd = ["java", "-ea", "-Xms192m", "-Xmx192m", "-XX:MaxDirectMemorySize=192m",
           "-XX:+AlwaysPreTouch", "-XX:+UseSerialGC", "-XX:ActiveProcessorCount=2",
           "-XX:TieredStopAtLevel=1", "--add-opens", "java.base/java.lang.invoke=ALL-UNNAMED",
           "-Djava.awt.headless=true", "-Dfixture.measure=true", "-Dexilecraft.compact=" + compact,
           "-cp", mode + ":" + cp, "com.cybersicilian.exile_core.client.perf.CheckAudio", game, mode]
    phases = {}
    passed = False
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
            elif line.strip() == f"PASS sound sizes {mode} compact={compact}":
                passed = True
        if child.wait() or not passed or list(phases) != ["start", "decoded", "cached", "released"]:
            raise RuntimeError("incomplete audio check")
    print(json.dumps(dict(compact=compact, mode=mode, stages=phases)), flush=True)


for profile, order in (("false", ("off", "auto")), ("true", ("auto", "off"))):
    for setting in order:
        check(profile, setting, *sys.argv[1:])
