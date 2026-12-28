#!/usr/bin/env python3
"""Read one Java 21 JFR offline. No JVM attach, live probe or forced collection."""
from __future__ import annotations

import argparse
from bisect import bisect_right
from datetime import datetime
import json
import subprocess

MIB = 1024 * 1024
TYPES = ("jdk.GCHeapSummary", "jdk.MetaspaceSummary", "jdk.GarbageCollection", "jdk.ClassLoadingStatistics")


def stamp(value: str) -> datetime:
    instant = datetime.fromisoformat(value.replace("Z", "+00:00"))
    if instant.tzinfo is None:
        raise ValueError("Include the time zone in each timestamp")
    return instant


def summarize(events: list[dict], start=None, end=None, caps=(4096, 3840, 3584)) -> dict:
    """Only pair events from the same GC ID. Class statistics have a separate clock."""
    classes, collections = {}, {}
    for event in events:
        kind, v = event["type"], event["values"]
        if kind not in TYPES:
            continue
        t = stamp(v["startTime"])
        if (start and t < start) or (end and t >= end):
            continue
        if kind == "jdk.ClassLoadingStatistics":
            classes[t] = {name: v[name] for name in ("loadedClassCount", "unloadedClassCount")}
        elif kind == "jdk.GarbageCollection" or v["when"] == "After GC":
            collections.setdefault(v["gcId"], {})[kind] = v
    times = sorted(classes)
    rows = []
    for number, group in sorted(collections.items()):
        if not all(k in group for k in TYPES[:3]):
            continue
        heap, meta, gc = (group[k] for k in TYPES[:3])
        used = heap["heapUsed"]
        t = stamp(heap["startTime"])
        i = bisect_right(times, t)
        rows.append(dict(gcId=number, after=heap["startTime"], name=gc["name"],
                         longestPause=gc["longestPause"], heapUsed=used,
                         heapCommitted=heap["heapSpace"]["committedSize"],
                         metaspaceUsed=meta["metaspace"]["used"],
                         metaspaceCommitted=meta["metaspace"]["committed"],
                         includedClassSpaceUsed=meta["classSpace"]["used"],
                         precedingClassSample=None if not i else
                         dict(time=times[i-1].isoformat(), **classes[times[i-1]]),
                         remainingBytesAtMiB={str(cap): cap * MIB - used for cap in caps}))
    if not rows:
        raise ValueError("No complete post-GC heap, metaspace and collection events in this window")
    full = [r for r in rows if r["name"] == "G1Full"]
    return dict(units="bytes", complete=len(rows), incomplete=len(collections) - len(rows),
                classSamples=len(times), peakPostGC=max(rows, key=lambda r: r["heapUsed"]),
                peakMetadata=max(rows, key=lambda r: r["metaspaceUsed"]),
                peakPostG1Full=max(full, key=lambda r: r["heapUsed"], default=None), timeline=rows)


if __name__ == "__main__":
    from jfr_hot import jfr_bin
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("recording")
    parser.add_argument("--jfr")
    parser.add_argument("--start", type=stamp, help="Inclusive ISO timestamp with offset")
    parser.add_argument("--end", type=stamp, help="Exclusive ISO timestamp with offset")
    parser.add_argument("--timeline", action="store_true")
    parser.add_argument("--caps", nargs="+", type=int, default=[4096, 3840, 3584], help="Candidate heap caps in MiB")
    args = parser.parse_args()
    if min(args.caps) <= 0 or (args.start and args.end and args.start >= args.end):
        parser.error("Use positive heap caps and an increasing time range")
    data = subprocess.check_output([args.jfr or jfr_bin(), "print", "--json", "--events", ",".join(TYPES), args.recording])
    try:
        result = summarize(json.loads(data)["recording"]["events"], args.start, args.end, args.caps)
    except ValueError as exc:
        parser.error(str(exc))
    if not args.timeline:
        result.pop("timeline")
    print(json.dumps(result, indent=2))
