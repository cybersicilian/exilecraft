#!/usr/bin/env python3
"""Where a game thread spends its time, from a Java Flight Recorder file (docs/performance.md).

    python3 tools/perf/jfr_hot.py RECORDING.jfr [--thread render | --thread-prefix Worker-Main-] [--after 11:20:00] [--before 11:35:00] [--top 25]

`--thread render` (the default) is the client's render thread, named "Render thread", or "main" on macOS, where the
client runs with -XstartOnFirstThread. Any other value is a thread name, e.g. "Server thread".
Use --thread-prefix to pool all workers with the same prefix. Each CPU sample has equal weight.
Reads jdk.ExecutionSample events through the JDK's `jfr` tool (JFR_BIN, else next to `java` on PATH, else Homebrew's
openjdk@21) and prints, for samples of that thread inside the time window:
  - owners: the share of samples whose stack passes through each code owner (inclusive), where an owner is a package
    prefix (minecraft, sodium, create, exile_core, ...); a sample counts once per owner;
  - self: the methods most often on top of the stack;
  - pass-through self: time spent in the PASS_THROUGH wrapper frames themselves (see below).
Pass-through wrappers (PASS_THROUGH: Species' DisguiseTickContext.runQueuedTask, Sable's
SubLevelInclusiveLevelEntityGetter.get) only hand control to other code, so their frames are dropped before samples are
charged to owners; the work under them goes to the inner mod or vanilla, and their own top-of-stack time is printed apart.
`--within PREFIX` (a package or class prefix, e.g. com.bokmcdok.butterflies) adds, for the samples passing through it,
that code's methods by inclusive share and its entry points (its outermost method, with the caller that reached it).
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
# Wrapper methods that only delegate: "SimpleClass.method" (matched as a suffix of "pkg.Class.method"). Samples are not
# charged to the owner of these frames; a sample stopped inside one is reported under "pass-through self".
PASS_THROUGH = {
    "DisguiseTickContext.runQueuedTask",  # Species: wraps every queued main-thread task
    "SubLevelInclusiveLevelEntityGetter.get",  # Sable: hands straight to vanilla's entity lookup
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


def is_wrapper(cls, meth):
    full = f"{cls}.{meth}"
    return any(full == w or full.endswith("." + w) for w in PASS_THROUGH)


def strip_wrappers(stack):
    """The stack without pass-through frames (top first); unchanged if nothing else would be left."""
    kept = [f for f in stack if not is_wrapper(*f)]
    return kept or stack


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


def samples(path, threads, depth, prefix=None):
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
            if stack and (th.startswith(prefix) if prefix is not None else th in threads):
                yield t, stack
            th = None
        else:
            m = FRAME.match(line)
            if m:
                stack.append((m.group(1), m.group(2)))
    if proc.wait():
        raise subprocess.CalledProcessError(proc.returncode, cmd)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("jfr")
    group = ap.add_mutually_exclusive_group()
    group.add_argument("--thread", default="render")
    group.add_argument("--thread-prefix")
    ap.add_argument("--after", default="")
    ap.add_argument("--before", default="99:99:99")
    ap.add_argument("--top", type=int, default=25)
    ap.add_argument("--depth", type=int, default=96)
    ap.add_argument("--within", default="", help="class prefix whose methods and entry points to list")
    a = ap.parse_args()
    owners, selfm = collections.Counter(), collections.Counter()
    within, entries = collections.Counter(), collections.Counter()
    within_self, wrapper_self = collections.Counter(), collections.Counter()
    n = 0
    threads = RENDER if a.thread == "render" else {a.thread}
    label = a.thread if a.thread_prefix is None else a.thread_prefix + "*"
    for t, stack in samples(a.jfr, threads, a.depth, a.thread_prefix):
        if t is None or not (a.after <= t <= a.before):
            continue
        n += 1
        top_wrapper = is_wrapper(*stack[0])
        if top_wrapper:
            wrapper_self[f"{stack[0][0]}.{stack[0][1]}"] += 1
        stack = strip_wrappers(stack)
        for o in {owner(c) for c, _ in stack}:
            owners[o] += 1
        c, m = stack[0]
        if not top_wrapper:
            selfm[f"{c}.{m}"] += 1
            if a.within and c.startswith(a.within):
                within_self[f"{c}.{m}"] += 1
        hits = [i for i, (c, _) in enumerate(stack) if a.within and c.startswith(a.within)]
        if hits:
            for meth in {f"{stack[i][0]}.{stack[i][1]}" for i in hits}:
                within[meth] += 1
            out = hits[-1]  # stacks are top first, so the last hit is the outermost frame
            caller = f"{stack[out + 1][0]}.{stack[out + 1][1]}" if out + 1 < len(stack) else "?"
            entries[f"{stack[out][0]}.{stack[out][1]}  <-  {caller}"] += 1
    if not n:
        sys.exit(f"no samples for thread {label!r} in {a.after}..{a.before}")
    print(f"{n} samples of {label!r} between {a.after or 'start'} and {a.before}")
    print("\nowner (inclusive)")
    for o, c in owners.most_common(a.top):
        print(f"  {100 * c / n:5.1f}%  {o}")
    print("\nself (top of stack)")
    for m, c in selfm.most_common(a.top):
        print(f"  {100 * c / n:5.1f}%  {m}")
    if wrapper_self:
        print("\npass-through self (wrapper frames on top of the stack; not charged to any owner)")
        for m, c in wrapper_self.most_common(a.top):
            print(f"  {100 * c / n:5.1f}%  {m}")
    if a.within:
        print(f"\nwithin {a.within} (inclusive, self)")
        for m, c in within.most_common(a.top):
            print(f"  {100 * c / n:5.1f}%  {100 * within_self[m] / n:5.1f}%  {m}")
        print(f"\nentry into {a.within}  <-  caller")
        for m, c in entries.most_common(a.top):
            print(f"  {100 * c / n:5.1f}%  {m}")


if __name__ == "__main__":
    main()
