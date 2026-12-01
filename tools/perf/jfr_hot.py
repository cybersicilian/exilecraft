#!/usr/bin/env python3
"""Where a game thread spends its time, from a Java Flight Recorder file (docs/performance.md).

    python3 tools/perf/jfr_hot.py RECORDING.jfr [--thread render] [--after 11:20:00] [--before 11:35:00] [--top 25]

`--thread render` (the default) is the client's render thread, named "Render thread", or "main" on macOS, where the
client runs with -XstartOnFirstThread. Any other value is a thread name, e.g. "Server thread".
Reads jdk.ExecutionSample events through the JDK's `jfr` tool (JFR_BIN, else next to `java` on PATH, else Homebrew's
openjdk@21) and prints, for samples of that thread inside the time window:
  - owners: the share of samples whose stack passes through each code owner (inclusive), where an owner is a package
    prefix (minecraft, sodium, create, exile_core, ...); a sample counts once per owner;
  - self: the methods most often on top of the stack.
Times are wall-clock HH:MM:SS as `jfr print` shows them (the recording's own clock).
Record with: -XX:StartFlightRecording=filename=perf.jfr,settings=profile,dumponexit=true
"""
import argparse
import collections
import glob
import os
import re
import shutil
import subprocess
import sys

# Package prefix -> owner name. Longest prefix wins; anything else is named by its first three package parts.
OWNERS = {
    "net.minecraft": "minecraft", "com.mojang": "minecraft", "net.neoforged": "neoforge",
    "net.caffeinemc.mods.sodium": "sodium", "net.irisshaders": "iris", "dev.engine_room.flywheel": "flywheel",
    "com.simibubi.create": "create", "org.embeddedt.modernfix": "modernfix", "me.jellysquid.mods.lithium": "lithium",
    "net.caffeinemc.mods.lithium": "lithium", "dev.tr7zw.entityculling": "entityculling", "org.lwjgl": "lwjgl",
    "com.cybersicilian.exile_core": "exile_core", "com.cybersicilian.exile_wilderness": "exile_wilderness",
    "com.cybersicilian.exile_frontier": "exile_frontier", "com.cybersicilian.exile_commons": "exile_commons",
    "com.cybersicilian": "exile_other", "dev.ryanhcode.sable": "sable", "qouteall.imm_ptl": "immersive_portals",
    "java.": "jdk", "javax.": "jdk", "jdk.": "jdk", "sun.": "jdk", "com.sun": "jdk",
}
# The render thread's names: "main" on macOS (-XstartOnFirstThread), "Render thread" elsewhere.
RENDER = {"Render thread", "main"}
SORTED = sorted(OWNERS, key=len, reverse=True)
FRAME = re.compile(r"^\s+([\w$.]+)\.([\w$<>]+)\(")


def owner(cls):
    for p in SORTED:
        if cls.startswith(p):
            return OWNERS[p]
    return ".".join(cls.split(".")[:3])


def jfr_bin():
    if os.environ.get("JFR_BIN"):
        return os.environ["JFR_BIN"]
    java = shutil.which("java")
    if java:
        cand = os.path.join(os.path.dirname(os.path.realpath(java)), "jfr")
        if os.path.exists(cand):
            return cand
    for cand in glob.glob("/opt/homebrew/Cellar/openjdk@21/*/libexec/openjdk.jdk/Contents/Home/bin/jfr"):
        return cand
    sys.exit("no jfr tool: set JFR_BIN")


def samples(path, threads, depth):
    cmd = [jfr_bin(), "print", "--events", "jdk.ExecutionSample", "--stack-depth", str(depth), path]
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, text=True, bufsize=1 << 20)
    t = th = None
    stack = []
    for line in proc.stdout:
        s = line.strip()
        if s.startswith("jdk.ExecutionSample"):
            t, th, stack = None, None, []
        elif s.startswith("startTime ="):
            t = s.split("=", 1)[1].strip()[:8]
        elif s.startswith("sampledThread ="):
            th = s.split('"')[1] if '"' in s else s
        elif s == "}" and th is not None:
            if th in threads and stack:
                yield t, stack
            th = None
        else:
            m = FRAME.match(line)
            if m:
                stack.append((m.group(1), m.group(2)))
    proc.wait()


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("jfr")
    ap.add_argument("--thread", default="render")
    ap.add_argument("--after", default="")
    ap.add_argument("--before", default="99:99:99")
    ap.add_argument("--top", type=int, default=25)
    ap.add_argument("--depth", type=int, default=96)
    a = ap.parse_args()
    owners, selfm = collections.Counter(), collections.Counter()
    n = 0
    threads = RENDER if a.thread == "render" else {a.thread}
    for t, stack in samples(a.jfr, threads, a.depth):
        if t is None or not (a.after <= t <= a.before):
            continue
        n += 1
        for o in {owner(c) for c, _ in stack}:
            owners[o] += 1
        c, m = stack[0]
        selfm[f"{c}.{m}"] += 1
    if not n:
        sys.exit(f"no samples for thread {a.thread!r} in {a.after}..{a.before}")
    print(f"{n} samples of {a.thread!r} between {a.after or 'start'} and {a.before}")
    print("\nowner (inclusive)")
    for o, c in owners.most_common(a.top):
        print(f"  {100 * c / n:5.1f}%  {o}")
    print("\nself (top of stack)")
    for m, c in selfm.most_common(a.top):
        print(f"  {100 * c / n:5.1f}%  {m}")


if __name__ == "__main__":
    main()
