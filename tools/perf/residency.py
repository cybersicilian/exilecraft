"""Read-only, after exit. Inventory, manager entries and class-load events are NOT RAM."""
import argparse
import hashlib
import json
import re
import struct
import subprocess
from collections import Counter
from pathlib import Path
from urllib.parse import unquote
from zipfile import ZipFile

from jfr_hot import jfr_bin
from playbench.profile import KEY as LABEL, groups, digest, load
from playbench.telemetry import Recording, coverage, require

LOG = "-Xlog:class+load=info:file=compact-classes-%p.log:timemillis,pid,level,tags:filecount=0"
LINE = re.compile(r"\[(\d+)ms\]\[(\d+)\]\[info\]\[class,load\]\s+(\S+) source: (.+)")
KEY = re.compile(r"assets/(superbwarfare/textures/(?:overlay|crosshair)|exile_frontier/textures/entity)/[a-z0-9_./-]+[.]png")
EVENT = "exilecraft.CompactTextures"


def inventory(game, build):
    index = game.parent / ".content.json"
    require(digest(index) == build, "Release mismatch")
    manifest = load(index)
    files = [(v["path"], "sha512", v["hashes"].get("sha512")) for v in manifest["files"]]
    files += [(k, "sha256", v) for k, v, _ in manifest["overrides"]]
    pins, active, textures, sources = groups(), {}, {}, set()
    for path, alg, sha in files:
        if not re.fullmatch(r"mods/[^/:\\]+\.jar", path):
            continue
        jar = game / path
        if jar.name in pins:
            group, pin = pins[jar.name]
            require((alg, sha) == ("sha512", pin), "Different launcher pin")
            if jar.exists():
                require(digest(jar, alg) == sha, "Changed feature JAR")
                active[str(jar)] = group
        if not (jar.name.startswith("superbwarfare-") or jar.name == "exile_frontier.jar"):
            continue
        source = "exile_frontier" if jar.name == "exile_frontier.jar" else "superbwarfare"
        require(source not in sources and digest(jar, alg) == sha, "Repeated or changed texture JAR")
        sources.add(source)
        with ZipFile(jar) as z:
            for f in z.namelist():
                if not KEY.fullmatch(f) or f + ".mcmeta" in z.NameToInfo:
                    continue
                with z.open(f) as stream:
                    header = stream.read(24)
                require(header.startswith(b"\x89PNG\r\n\x1a\n") and header[12:16] == b"IHDR", "Bad PNG")
                w, h = struct.unpack(">II", header[16:24])
                if max(w, h) <= 512 or min(w, h) < 64:
                    continue
                key = f.removeprefix("assets/").replace("/", ":", 1)
                require(key.startswith(source + ":") and len(key) <= 192 and ".." not in key
                        and key not in textures, "Bad texture key")
                textures[key] = w * h * 4
    require(len(sources) == 2 and 0 < len(textures) <= 128 and len(",".join(textures)) <= 16384,
            "Check source coverage and probe limits")
    return active, dict(sorted(textures.items()))


def classes(lines, active, pid, started, checkpoints):
    """Count unique binary names by verified direct source, never infer ownership from package names."""
    observed, unknown = {}, 0
    first = last = None
    for line in lines:
        if not line.strip():
            continue
        m = LINE.fullmatch(line.strip())
        require(m and int(m[2]) == pid, "Unexpected class log format or PID")
        when, name, src = int(m[1]), m[3], m[4]
        if first is None:
            first = when
            require(abs(first - started) < 5000 and name == "java.lang.Object", "Missing JVM startup")
        last = max(last or when, when)
        uri = re.fullmatch(r"(?:union|file):(/[^?#]+)", src)
        path = unquote(uri[1]) if uri else ""
        # NeoForge's union URLs suffix the root archive with an ordinal. Exclude nested JARs.
        path = re.sub(r"(?i)(\.jar)#\d+(?:!/)?$", r"\1", path)
        group = active.get(path)
        if group is None:
            unknown += 1
        else:
            pair = (path, name)
            observed[pair] = min(when, observed.get(pair, when))
    require(first is not None and observed, "No attributable class sources. Check log paths and selected mods.")

    def counts(end):
        return dict(Counter(active[path] for (path, _), at in observed.items() if at <= end))

    out = {label: counts(stamp) for label, stamp in checkpoints.items() if stamp <= last}
    return dict(through=out, allObserved=counts(last), unmatchedEvents=unknown, lastEventMs=last,
                unconfirmedCheckpoints=[x for x in checkpoints if x not in out])


def category(key):
    if key.startswith("superbwarfare:"):
        return key.split("/")[1]
    return "cracks" if key.endswith("_cracks.png") else "glow" if key.endswith("_glowmask.png") else "entity"


def samples(trace, catalog, events):
    signature = hashlib.sha256(",".join(catalog).encode("ascii")).hexdigest()
    expected = {s.seq for s in trace.states}
    frames = {f.seq: f for f in trace.frames if f.seq in expected}
    require(expected and set(frames) == expected, "Missing state frame")
    rows = {}
    for event in events:
        v = event["values"]
        seq, status = v["sequence"], v["status"]
        require(event["type"] == EVENT and v["catalog"] == signature and seq in expected
                and seq not in rows and len(status) == len(catalog) and set(status) <= set("-S=?"),
                "Unexpected catalog, status or sequence")
        frame = frames[seq]
        present = [key for key, ch in zip(catalog, status) if ch == "S"]
        rows[seq] = dict(ms=frame.when // 1_000_000, scene=frame.scene, world=frame.world, visit=frame.visit,
                         simpleByGroup=dict(Counter(map(category, present))), unknown=status.count("?"),
                         aliases=status.count("="), absent=status.count("-"), status=status)
    require(rows.keys() == expected, "Missing diagnostic samples")
    return [rows[k] for k in sorted(rows)]


def action_windows(trace, rows, catalog, exercise):
    """Use the operator's timestamps. A texture in two snapshots need not be the same object."""
    world = exercise["world"]
    require(world in ("remote", "integrated"), "Unknown world type")
    intervals = exercise["intervals"]
    require(isinstance(intervals, list) and 0 < len(intervals) <= 32, "Expected 1 to 32 action windows")
    result, previous = {}, {}
    last = 0
    for window in intervals:
        label, start, end, visit = (window[k] for k in ("phase", "startMs", "endMs", "visit"))
        require(isinstance(label, str) and LABEL.fullmatch(label) and label not in result
                and type(start) is type(end) is int and last <= start < end
                and type(visit) is int and visit >= 0, "Invalid label, time, order or visit")
        last = end
        lo, hi = start * 1_000_000, end * 1_000_000
        frames = [f for f in trace.frames if lo <= f.when < hi]
        require(frames and all(f.active and f.focused and f.visit == visit and
                ((f.scene == "title" and f.world == "none") if not visit else
                 (f.alive and f.world == world and f.scene not in ("death","loading","overlay")))
                for f in frames), "Unfocused or mismatched action window: " + label)
        selected = [r for r in rows if start <= r["ms"] < end]
        require(len(selected) >= 2 and coverage([r["ms"] for r in selected], start, end, 2000),
                "Insufficient texture samples: " + label)
        states = {}
        for key, column in zip(catalog, zip(*(r["status"] for r in selected)), strict=True):
            states[key] = column[0] if len(set(column)) == 1 else "~"
        present = sorted((k for k in catalog if states[k] == "S"), key=lambda k: -catalog[k])
        memory = trace.memory(lo, hi)
        result[label] = dict(visit=visit, world=world if visit else "none", startMs=start, endMs=end,
            samples=len(selected), lastSampleMs=selected[-1]["ms"],
            scenes=sorted({f.scene for f in frames}), simpleThroughout=present,
            added=[k for k in present if previous.get(k) == "-"],
            alsoInPrevious=[k for k in present if previous.get(k) == "S"],
            gone=[k for k in catalog if previous.get(k) == "S" and states[k] == "-"],
            uncertain=[k for k in catalog if states[k] in ("~","?","=")],
            **{k:memory[k] for k in ("afterGcSamples","afterGcMedianBytes","afterGcPeakBytes",
                                      "metaspaceUsedMedianBytes","loadedClassesMedian")})
        previous = states
    return result


def analyze(game, evidence, build, active, catalog, windows=None):
    meta = load(evidence / "armed.json")
    jfr = evidence / "play.jfr"
    require(meta["build"] == build and meta["version"].endswith(".8") and meta["profile"] in ("COMPACT", "STANDARD")
            and digest(jfr) == load(evidence / "ended.json")["recording"], "Unsealed or unmatched diagnostic")
    trace = Recording.read(jfr)
    vm = trace.identity()
    runtime = trace.events.get("runtime", [])
    require(len(runtime) == len(trace.states) and all(r[-1] == "true" for r in runtime),
            "Unmarked diagnostic. Use the combined .8 recording tools")
    require(vm.compact == (meta["profile"] == "COMPACT") and vm.pid == load(evidence / "started.json")["pid"]
            and vm.heap_limit == meta["heapMiB"] * 2**20, "JVM mismatch")
    events = json.loads(subprocess.check_output([jfr_bin(), "print", "--json", "--events", EVENT, str(jfr)]))
    rows = samples(trace, catalog, events["recording"]["events"])
    checkpoints = {}
    for r in rows:
        if r["scene"] in ("title", "game", "inventory", "container"):
            checkpoints.setdefault(r["scene"] + str(r["visit"]), r["ms"])
    actions = action_windows(trace, rows, catalog, windows) if windows is not None else {}
    checkpoints.update({"action." + label: row["lastSampleMs"] for label,row in actions.items()})
    log = game / f"compact-classes-{vm.pid}.log"
    require(log.is_file() and not log.is_symlink(), "Missing private class log")
    with log.open(encoding="utf-8", errors="replace") as f:
        stats = classes(f, active, vm.pid, vm.started, checkpoints)
    return dict(build=build, profile=meta["profile"], diagnosticOnly=True, recording=digest(jfr), classLog=digest(log),
                actionWindows=actions, classNamesByFeature=stats, catalogOrder=list(catalog), packagedBaseBytes=catalog, samples=rows)


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("game", type=Path)
    p.add_argument("build", help="expected client manifest SHA-256")
    p.add_argument("--evidence", type=Path, help="closed private recording folder, otherwise print JVM options")
    p.add_argument("--windows", type=Path, help="optional operator action intervals for the closed recording")
    args = p.parse_args()
    if args.windows and not args.evidence:
        p.error("--windows requires --evidence")
    game = args.game.resolve()
    active, catalog = inventory(game, args.build)
    if args.evidence:
        windows = load(args.windows) if args.windows else None
        print(json.dumps(analyze(game, args.evidence, args.build, active, catalog, windows)))
    else:
        print(LOG)
        print("-Dexilecraft.diagnostic.textureKeys=" + ",".join(catalog))
