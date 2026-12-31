"""Read a finished paired rehearsal. Never start a game or contact a server."""
import argparse
import json
from pathlib import Path
import re
import sys
from zipfile import BadZipFile, ZipFile

from playbench.phases import evidence
from playbench.profile import Registration, digest, groups, load
from playbench.study import summarize
from playbench.telemetry import require

ROOT = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(ROOT / "server"), str(ROOT / "launcher/delivery")]
from runtime import DONE, LIST, SAVED
from release import plan
from pack_version import NIGHTLY_10


def check_host(lines, archive):
    """One dedicated Java 21 console from GC initialization through clean world save."""
    init = [line.split("] ", 1)[-1] for line in lines if re.search(r"\[gc,init\s*\] ", line)]
    require([s for s in init if s.startswith("Heap Max Capacity: ")] in
            (["Heap Max Capacity: 8G"], ["Heap Max Capacity: 8192M"]), "Need one 8 GiB server JVM")
    require(any(re.match(r"Version: 21[.+]", s) for s in init), "Need Java 21 GC init")
    require(not any(re.search(r"OutOfMemoryError|Encountered an unexpected exception|Watchdog.*FATAL", s)
                    for s in lines), "Server failure in rehearsal")
    events = []
    for line in lines:
        if line.startswith("Serving "):
            require(line.strip() == "Serving " + archive, "Wrong server archive")
            events.append("serving")
        if "[Server thread/INFO]" not in line:
            continue
        if DONE.search(line):
            events.append("ready")
        match = LIST.search(line)
        if match and "serving" not in events:
            require(match[1] == "0", "Nonempty startup probe")
            events.append("empty")
        if line.rstrip().endswith(" joined the game"):
            events.append("join")
        if line.rstrip().endswith(" left the game"):
            events.append("leave")
        if SAVED in line:
            events.append("saved")
    require(events == ["ready", "empty", "empty", "serving", "join", "leave", "join", "leave", "saved"],
            "Need one isolated supervisor start, two probes, two visits and a saved shutdown")


def check_client(report, version, client, server):
    require(report["version"] == version and report["registration"]["buildSha256"] == client
            and report["context"]["server"] == server, "Client and server must match this release")
    require(report["comparable"] and not report["problems"] and not report["diagnostic"]
            and report["context"]["world"] == "remote", "Need complete dedicated play and reconnect")
    require(report["profile"] == "COMPACT" and report["heapMiB"] == 4096
            and (report["javaVersion"] or "").split(".")[0].split("+")[0] == "21",
            "Need Java 21 Compact with a 4096 MiB heap")
    visits = [report["phases"][label] for label in ("play1", "play2")]
    for row in visits:
        require(row["durationMs"] >= 60000 and row["heapUsedPeakBytes"] and row["covered"],
                "Missing play or heap samples")
        require(row["fullCollections"] < 2, "Review repeated full GC during play before signoff")
    return {key: [v[key] for v in visits] for key in
            ("heapUsedPeakBytes", "afterGcPeakBytes", "fullCollections", "longestPauseMs", "p99Ms", "physicalPeakBytes")}


def review(pack, label, folder, console, java):
    from publish import bundle

    server = digest(pack)
    with ZipFile(pack) as archive:
        version = json.loads(archive.read("modrinth.index.json"))["versionId"]
        require(NIGHTLY_10.fullmatch(version), "Expected Nightly .10")
        plan(archive)
        client = bundle(archive, label).digest
    check_host(console.read_text(errors="replace").splitlines(), server)
    meta, trace, physical = evidence(folder, java)
    require(meta["verifiedRegistration"] and meta["build"] == client and meta["heapMiB"] == 4096
            and meta["profile"] == "COMPACT" and meta["version"] == version, "Wrong client recording")
    reg = Registration(**load(folder / "registration.json"))
    require(set(reg.ids) == {key for key, _ in groups().values()}, "Missing launcher groups")
    report = summarize(reg, trace, physical, load(folder / "exercise.json"), folder)
    visits = check_client(report, version, client, server)
    return dict(version=version, manifest=client, archive=server, console=digest(console),
                recording=load(folder / "ended.json")["recording"], visits=visits)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pack", type=Path)
    parser.add_argument("label", help="Exact release label used by the client publisher")
    parser.add_argument("folder", type=Path, help="Managed record_play.py evidence with exercise.json")
    parser.add_argument("console", type=Path, help="Raw disposable supervisor output with GC initialization")
    parser.add_argument("--java", default="java")
    args = parser.parse_args()
    try:
        print(json.dumps(review(**vars(args)), indent=2, allow_nan=False))
    except (BadZipFile, OSError, ValueError, TypeError, KeyError) as exc:
        parser.error(str(exc))
