"""Physical counters and time windows. Do not add the JVM heap, RSS or GPU counters to these bytes."""
from __future__ import annotations
from dataclasses import dataclass
from decimal import Decimal
from statistics import median
import csv
import re

from .telemetry import NS, MIB, bounds, coverage, middle, require


@dataclass(frozen=True, slots=True)
class Sample:
    at: int
    pid: int
    physical: int
    highwater: int
    pages: int
    available: int | None = None
    swap: int | None = None
    dedicated: int | None = None
    shared: int | None = None


def parse_mib(text):
    return int(Decimal(text.replace(",", ".")) * MIB) if text else None


def thresholds(peak):
    return {"within6GB": peak <= 6_000_000_000, "within6GiB": peak <= 6 * (1 << 30),
            "over6GBBytes": max(0, peak - 6_000_000_000), "over6GiBBytes": max(0, peak - 6 * (1 << 30))}


class Physical:
    def __init__(self, samples, kind, precision=1):
        self.rows = list(samples)
        self.kind = kind
        self.precision = precision
        require(len(self.rows) > 1, "No process samples")
        self.pid = self.rows[0].pid
        require(self.pid > 0 and all(s.pid == self.pid and s.physical > 0 and s.highwater > 0 and s.pages >= 0
                and all(x is None or x >= 0 for x in (s.available,s.swap,s.dedicated,s.shared)) for s in self.rows),
                "Invalid process counters or PID changed")
        for a,b in zip(self.rows, self.rows[1:]):
            require(a.at < b.at and a.highwater <= b.highwater, "Process clock or high-water reset")
            # Darwin may publish the footprint one sample before the matching peak.
            require(a.physical <= b.highwater, "Unresolved high-water sample")
            if self.kind == "macPhysicalFootprint":
                require(a.pages <= b.pages, "Page-in counter reset")
        require(self.rows[-1].physical <= self.rows[-1].highwater, "Unresolved final high-water sample")

    @classmethod
    def read(cls, path, build):
        with path.open(encoding="utf-8-sig", newline="") as f:
            data = list(csv.DictReader(f))
        require(data, "Empty process CSV")
        if "WorkingSetBytes" in data[0]:
            require(all(x["BuildSHA256"] == build and x["Session"] == data[0]["Session"] and
                        x["ErrorSeen"] == "False" for x in data), "Build, Windows run or error marker mismatch")
            require(data[-1]["Phase"] == "end" and not data[-1]["WorkingSetBytes"],
                    "Missing clean end of Windows observation")
            return cls((Sample(int(x["UnixMillis"])*1_000_000, int(x["GamePid"]), int(x["WorkingSetBytes"]),
                               int(x["PeakWorkingSetBytes"]), int(x["PagesInputPerSec"]),
                               parse_mib(x["AvailableMiB"]), None, parse_mib(x["GpuDedicatedMiB"]),
                               parse_mib(x["GpuSharedMiB"])) for x in data[:-1]), "windowsWorkingSet")
        require(all(x["build"] == build for x in data), "Different build in macOS process CSV")
        return cls((Sample(int(x["unixNs"]), int(x["pid"]), int(x["physicalBytes"]), int(x["peakBytes"]),
                           int(x["pageins"]), None, int(x["swapBytes"]) if x.get("swapBytes") else None)
                    for x in data), "macPhysicalFootprint")

    def summary(self, start, end, *, strict=True):
        subset = [s for s in self.rows if bounds(s.at, start, end)]
        require(subset, "Missing process samples for this phase")
        times = [s.at for s in subset]
        complete = coverage(times, start, end, 3*NS)
        if strict:
            require(complete and self.precision == 1, "Sparse, rounded or incomplete process samples")
        values = [s.physical for s in subset]
        result = {"metric": self.kind, "byteResolution": self.precision, "samples": len(times),
                  "covered": complete, "physicalMedianBytes": median(values),
                  "physicalPeakBytes": max(values), "physicalLastBytes": values[-1],
                  "highWaterThroughPhaseBytes": subset[-1].highwater,
                  "availableMinBytes": min((x.available for x in subset if x.available is not None), default=None),
                  **thresholds(max(values))}
        if self.kind == "macPhysicalFootprint":
            result["processPageIns"] = subset[-1].pages - subset[0].pages
            if subset[0].swap is not None and subset[-1].swap is not None:
                result["systemSwapChangeBytes"] = subset[-1].swap - subset[0].swap
        else:
            result["systemPagesInputMedianPerSec"] = median(s.pages for s in subset)
            result["systemPagesInputPeakPerSec"] = max(s.pages for s in subset)
            result["dedicatedGpuMedianBytes"] = middle([s.dedicated for s in subset if s.dedicated is not None])
            result["sharedGpuMedianBytes"] = middle([s.shared for s in subset if s.shared is not None])
        return result


def categories(text, pid):
    """Parse macOS footprint -f bytes, retaining only aggregate dirty categories for one known process."""
    observed = re.findall(r"(?m)^.*?\[(\d+)\]:\s+\d+-bit\s+Footprint:\s+(\d+) B", text)
    require(len(observed) == 1 and int(observed[0][0]) == pid, "Wrong or ambiguous OS snapshot")
    buckets = {"graphics": 0, "malloc": 0, "allocatorTag": 0, "untagged": 0, "other": 0}
    total = None
    for line in text.splitlines():
        match = re.fullmatch(r"\s*(\d+) B\s+\d+ B\s+\d+ B\s+\d+\s+(.+)", line)
        if not match:
            continue
        value, name = int(match[1]), match[2].strip()
        if name == "TOTAL":
            require(total is None, "Multiple process tables")
            total = value
            continue
        bucket = ("graphics" if "(graphics)" in name else "malloc" if name.startswith("Malloc") else
                  "allocatorTag" if name == "CoreMedia Capture Data" else "untagged" if name == "Untagged" else "other")
        buckets[bucket] += value
    require(total and total == int(observed[0][1]) and abs(sum(buckets.values())-total) < 16384,
            "Incomplete footprint categories")
    return dict(total=total, **buckets)
