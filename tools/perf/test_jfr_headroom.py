"""Run python3 -I tools/perf/test_jfr_headroom.py."""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from jfr_headroom import MIB, stamp, summarize


def event(event_type, second=2, **fields):
    return dict(type="jdk." + event_type, values=dict(startTime=f"2026-12-27T11:40:{second:02d}Z", **fields))


def cycle(number=4, kind="G1Full"):
    return [
        event("GCHeapSummary", gcId=number, when="Before GC", heapUsed=4100 * MIB),
        event("GarbageCollection", gcId=number, name=kind, longestPause="PT0.3S"),
        event("GCHeapSummary", gcId=number, when="After GC", heapUsed=3600 * MIB,
              heapSpace=dict(committedSize=4096 * MIB)),
        event("MetaspaceSummary", gcId=number, when="After GC",
              metaspace=dict(used=100, committed=110), classSpace=dict(used=30))
    ]


class Headroom(unittest.TestCase):
    def test_heap_metadata_and_preceding_class_sample(self):
        events = [event("ClassLoadingStatistics", i, loadedClassCount=i, unloadedClassCount=0) for i in (3, 1)]
        result = summarize(events + cycle()[::-1])
        row = result["peakPostG1Full"]
        self.assertEqual(row["remainingBytesAtMiB"]["3584"], -16 * MIB)
        self.assertEqual(row["precedingClassSample"]["loadedClassCount"], 1)
        self.assertEqual(row["metaspaceUsed"], 100)

    def test_no_borrowing_or_inventing_full_collections(self):
        partial = cycle(5)[:-1] + cycle(6)[-1:]
        with self.assertRaises(ValueError):
            summarize(partial)
        result = summarize(partial + cycle(kind="G1New"))
        self.assertIsNone(result["peakPostG1Full"])
        self.assertIsNone(result["peakPostGC"]["precedingClassSample"])
        self.assertEqual(result["incomplete"], 2)

    def test_times(self):
        with self.assertRaises(ValueError):
            stamp("2026-12-27T11:40:00")
        t = stamp("2026-12-27T04:40:02-07:00")
        self.assertEqual(summarize(cycle(), start=t)["complete"], 1)
        with self.assertRaises(ValueError):
            summarize(cycle(), end=t)


if __name__ == "__main__":
    unittest.main()
