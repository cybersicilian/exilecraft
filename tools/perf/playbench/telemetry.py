"""Reduce an allowlisted Java 21 recording. Times are Unix nanoseconds, durations are monotonic."""
from __future__ import annotations
import bisect
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path
from statistics import median
import subprocess

NS = 1_000_000_000
MIB = 1 << 20


def require(condition, problem):
    if not condition:
        raise ValueError(problem)


def flag(s):
    require(s in ("true", "false"), "Bad boolean")
    return s == "true"


def quantile(values, p):
    # LensPerf uses the reciprocal of sorted frame time at floor(count * p).
    return sorted(values)[min(len(values)-1, int(len(values)*p))]


def middle(values):
    return median(values) if values else None


def bounds(t, start, end):
    return start <= t < end


@dataclass(frozen=True, slots=True)
class Frame:
    when: int
    seq: int
    clock: int
    visit: int
    scene: str
    active: bool
    focused: bool
    world: str
    alive: bool
    moving: bool
    hud: bool
    settings: tuple[int, int, int, int, int, bool]

    @classmethod
    def parse(cls, f):
        return cls(*map(int, f[:4]), f[4], flag(f[5]), flag(f[6]), f[7], *map(flag, f[8:11]), (*map(int, f[11:16]), flag(f[16])))


@dataclass(frozen=True, slots=True)
class State:
    when: int
    seq: int
    pid: int
    started: int
    heap_limit: int
    used: int
    committed: int
    cpus: int
    compact: bool
    entities: int
    sections: int
    shaders: str
    graphics: str
    cpu: int
    allocated: int
    server_tick: int
    mods: str

    @classmethod
    def parse(cls, f):
        return cls(*map(int, f[:8]), flag(f[8]), *map(int, f[9:11]), f[11], f[12], *map(int, f[13:16]), f[16])


def coverage(times, start, end, maximum):
    return bool(times) and all(0 < right-left <= maximum for left, right in zip(
        [start-1, *times], [*times, end]))


def pause_metrics(spans, start, end):
    """Clip true stop-the-world intervals at both boundaries and merge overlaps exactly once."""
    merged = []
    for left, length in sorted(spans):
        require(length >= 0, "Negative pause")
        left, right = max(left, start), min(left + length, end)
        if right <= left:
            continue
        if merged and left <= merged[-1][1]:
            merged[-1][1] = max(merged[-1][1], right)
        else:
            merged.append([left, right])
    lengths = [b-a for a,b in merged]
    return {"pauseMs": sum(lengths)/1e6, "longestPauseMs": max(lengths, default=0)/1e6,
            "pausesOver100ms": sum(n >= 100_000_000 for n in lengths)}


def counter_rate(states, name):
    """State counters include the recorder's own work. Never subtract counters through a reset."""
    values = [getattr(s, name) for s in states]
    if len(values) < 2 or min(values) < 0:
        return None
    require(all(b >= a for a,b in zip(values, values[1:])), "Thread counter reset")
    return (values[-1]-values[0]) / (states[-1].seq-states[0].seq)


class Recording:
    def __init__(self, lines):
        self.frames, self.states = [], []
        self.events = defaultdict(list)
        symbols = {}
        for line in lines:
            kind, *f = line.rstrip("\r\n").split("\t")
            if kind == "frame":
                require(len(f) == 17 and len(self.frames) < 1_000_000, "Bad or excessive frame data")
                f[4] = symbols.setdefault(f[4], f[4])
                self.frames.append(Frame.parse(f))
            elif kind == "state":
                require(len(f) == 17, "Unexpected state columns")
                f[16] = symbols.setdefault(f[16], f[16])
                self.states.append(State.parse(f))
            elif kind == "pause":
                self.events[kind].append(tuple(map(int, f)))
            else:
                self.events[kind].append((int(f[0]), *f[1:]))
        self.frames.sort(key=lambda f: f.seq)
        self.times = [f.when for f in self.frames]
        self.states.sort(key=lambda s: s.seq)
        require(all(a < b for a,b in zip(self.times, self.times[1:])), "Clock jump or duplicate frame sequence")
        for records in self.events.values():
            records.sort()

    @classmethod
    def read(cls, path: Path, java="java"):
        # Use source-file mode so no game dependency or persistent build directory is needed.
        reader = Path(__file__).resolve().parents[1] / "ReadPlay.java"
        with subprocess.Popen([java, "-Xmx192m", "-XX:ActiveProcessorCount=1", str(reader), str(path)],
                              stdout=subprocess.PIPE, text=True, encoding="utf-8") as proc:
            try:
                result = cls(proc.stdout)
            finally:
                proc.stdout.close()
            require(proc.wait() == 0, "JDK 21 could not project this recording")
        return result

    def memory(self, start, end):
        def rows(kind):
            return [item for item in self.events.get(kind, []) if bounds(item[0], start, end)]

        heap, meta = rows("heap"), rows("metaspace")
        native, code = defaultdict(list), defaultdict(list)
        for _, name, n in rows("native"):
            native[name].append(int(n))
        for _, name, n in rows("code"):
            code[name].append(int(n))
        result = pause_metrics(self.events.get("pause", []), start, end)
        result.update({
            "collections": len(rows("gc")),
            "fullCollections": sum(name == "G1Full" for _, name, _ in rows("gc")),
            "afterGcSamples": len(heap),
            "afterGcMedianBytes": middle([int(r[1]) for r in heap]),
            "afterGcPeakBytes": max((int(r[1]) for r in heap), default=None),
            "heapCommittedMedianBytes": middle([int(r[2]) for r in heap]),
            "metaspaceUsedMedianBytes": middle([int(r[1]) for r in meta]),
            "metaspaceCommittedMedianBytes": middle([int(r[2]) for r in meta]),
            "directMedianBytes": middle([int(r[1]) for r in rows("direct")]),
            "codeUsedMedianBytesByHeap": {k: median(v) for k,v in code.items()},
            "loadedClassesMedian": middle([int(a)-int(b) for _,a,b in rows("classes")]),
            "nmtCommittedMedianBytes": {k: median(v) for k,v in native.items()},
        })
        states = [s for s in self.states if bounds(s.when, start, end)]
        result.update({"heapUsedPeakBytes": max((s.used for s in states), default=None),
                       "heapUsedMedianBytes": middle([s.used for s in states])})
        return result

    def identity(self):
        require(self.states and self.frames, "Missing opt-in render data")
        require(not self.events.get("loss"), "Recorder reported lost events")
        require(not self.events.get("forced") and
                not any(cause in {"System.gc()", "Diagnostic Command", "Heap Inspection Initiated GC", "Heap Dump Initiated GC"}
                        for _,_,cause in self.events.get("gc", [])), "Explicit GC or heap inspection")
        require(all(b.seq == a.seq+1 for a,b in zip(self.frames,self.frames[1:])), "Missing frame sequence")
        first = self.states[0]
        require(first.pid > 0 and 0 < first.started*1_000_000 <= first.when and first.heap_limit > 0
                and first.cpus > 0 and first.mods, "Bad JVM identity")
        key = lambda s: (s.pid, s.started, s.heap_limit, s.cpus, s.compact, s.mods)
        require(all(key(s) == key(first) for s in self.states), "Changing process, launch or mod list")
        require(all(0 <= s.used <= s.committed <= s.heap_limit for s in self.states), "Invalid heap sample")
        require(all(b.seq > a.seq and b.when > a.when for a,b in zip(self.states, self.states[1:])),
                "Out-of-order JVM states")
        return first

    def measure(self, start, end, scene, visit, world):
        require(start < end, "Empty window")
        # Include the whole frame crossing each edge, including a long stall.
        lo = bisect.bisect_right(self.times, start) - 1
        hi = bisect.bisect_left(self.times, end)
        require(0 <= lo < hi < len(self.frames), "Frames do not cover both window edges")
        frames = self.frames[lo:hi+1]
        require(all(f.active and f.focused for f in frames), "Lost game or native focus")
        require(all(f.scene == scene and f.visit == visit for f in frames), "Scene or visit changed")
        if scene == "title":
            require(visit == 0 and all(f.world == "none" for f in frames), "Invalid title sample")
        else:
            require(scene in ("game", "inventory", "container") and visit > 0 and
                    all(f.alive and f.world == world and f.hud for f in frames), "Wrong world type or not living play")
        require(all(f.settings == frames[0].settings for f in frames), "View, camera or frame limit changed")
        times = []
        for a,b in zip(frames, frames[1:]):
            duration = b.clock - a.clock
            require(b.seq == a.seq + 1 and duration > 0, "Dropped or repeated frame")
            times.append(duration)
        # A long frame can delay state publication. Preserve the stall instead of selecting it out.
        require(abs(frames[-1].when-frames[0].when-sum(times)) <= 100_000_000, "Frame clock discontinuity")
        states = [s for s in self.states if bounds(s.when, start, end)]
        require(len(states) >= 2 and coverage([s.when for s in states], start, end, 2*NS+max(times)),
                "Incomplete state samples")
        require(len({s.shaders for s in states}) == 1 and states[0].shaders in {"absent","off","on"},
                "Unknown or changing shader state")
        require(all(lo <= s.seq - self.frames[0].seq <= hi for s in states)
                and all(0 <= s.when - self.frames[s.seq - self.frames[0].seq].when < NS for s in states),
                "State and frame clocks disagree")
        require(len({s.graphics for s in states}) == 1 and states[0].graphics, "Graphics settings changed")
        w,h,camera,rd,limit,vsync = frames[0].settings
        require(min(w,h,limit) > 0 and camera in (0,1,2) and rd > 0, "Bad rendering settings")
        if scene != "title":
            require(all((s.server_tick >= 0) == (world == "integrated") for s in states), "Server type mismatch")
        cpu = counter_rate(states, "cpu")
        return {
            "settings": dict(width=w, height=h, distance=rd, camera=camera, limit=limit, vsync=vsync, graphics=states[0].graphics),
            "shaders": states[0].shaders, "frames": len(times), "frameSeconds": sum(times)/NS,
            "meanFps": len(times)*NS/sum(times), "medianFps": NS/quantile(times,.5),
            "low1Fps": NS/quantile(times,.99), "p99Ms": quantile(times,.99)/1e6,
            "worstMs": max(times)/1e6, "over50ms": sum(t >= 50_000_000 for t in times),
            "over250ms": sum(t >= 250_000_000 for t in times),
            "movingFraction": sum(f.moving for f in frames)/len(frames),
            "renderCpuMsPerFrame": None if cpu is None else cpu/1e6,
            "renderAllocatedBytesPerFrame": counter_rate(states, "allocated"),
            "serverMspt": middle([s.server_tick/1e6 for s in states if s.server_tick >= 0]),
            "entitiesMedian": median(s.entities for s in states), "sectionsMedian": median(s.sections for s in states),
        }
