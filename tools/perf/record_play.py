#!/usr/bin/env python3
"""macOS single-observer mode. Arm before Play. No launch, login, game input, forced GC or heap dump."""
from __future__ import annotations
import argparse
import csv
from dataclasses import asdict
from datetime import datetime, timezone
import fcntl
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time

from playbench.mac import MacCounters
from playbench.profile import DIGEST, digest, groups, load, verify
from playbench.telemetry import MIB, require

SETTINGS = Path(__file__).resolve().with_name("play.jfc")
SEVEN = "5724fe596b2bd2c7b5c0f675cf9cd15566115b2a3f91c24a886ed312d4d33760"


def save(path, value):
    with path.open("x",encoding="utf-8") as f:
        json.dump(value,f,indent=2,sort_keys=True)
        f.write("\n")


def flags(text, expected):
    values = {}
    for item in text.split():
        if not item.startswith("-XX:"):
            continue
        key, _, value = item[4:].partition("=")
        if key in ("ActiveProcessorCount","MaxHeapSize","InitialHeapSize","ReservedCodeCacheSize",
                   "SoftRefLRUPolicyMSPerMB") and value.isdigit():
            values[key] = int(value)
        if key[1:] in ("UseG1GC","UseStringDeduplication"):
            values[key[1:]] = key.startswith("+")
    require(values.get("MaxHeapSize") == expected*MIB and values.get("UseG1GC"), "Wrong JVM heap or GC")
    return values


def prepare(game, index, expected, profile, heap, out, lab=None):
    require(DIGEST.fullmatch(expected) and digest(index) == expected, "Expected release index SHA-256")
    require(not game.is_symlink() and (game/"mods").is_dir() and not (game/"mods").is_symlink()
            and not (game/"logs").is_symlink(), "Bad game directory")
    data = load(index)
    require(data["dependencies"]["minecraft"] == "1.21.1" and data["dependencies"]["neoforge"] == "21.1.267",
            "Unverified dependency set")
    receipt = game.parent/".exilecraft-optimizations.json"
    managed = game.name == ".minecraft" and game.parent.name == "Exilecraft-"+expected[:12]
    if lab:
        require(not managed and DIGEST.fullmatch(lab) and digest(game/"mods/exile_lab.jar") == lab,
                "Expected the separately pinned QA helper outside managed installs")
    if managed and expected != SEVEN:
        r = verify(game, expected, groups())
        require(r.manifest["profile"] == profile and r.manifest["heapMiB"] == heap, "Wrong managed profile")
        save(out/"registration.json",asdict(r))
    else:
        # .7 has no option manifest. A separate QA copy is never eligible for Auto comparisons.
        jars = {k[5:]:("sha256",h) for k,h,_ in data["overrides"] if re.fullmatch(r"mods/[^/\\]+\.jar",k)}
        jars.update({d["path"][5:]:("sha512",d["hashes"]["sha512"]) for d in data["files"]
                     if re.fullmatch(r"mods/[^/\\]+\.jar",d["path"])})
        active = {p.name for p in (game/"mods").iterdir() if p.suffix.lower() == ".jar"}
        dh = {name for name in jars if name.lower().startswith("distanthorizons-")}
        wanted = jars.keys() - (dh if profile == "COMPACT" else set())
        if lab:
            require("exile_lab.jar" not in jars, "QA helper must be separate from the release")
            active.discard("exile_lab.jar")
        require(active == wanted and "exile_core.jar" in active, "Unexpected QA mod set or Distant Horizons state")
        for name in sorted(active):
            algorithm, pin = jars[name]
            require(digest(game/"mods"/name,algorithm) == pin, "Changed QA mod")
    return {"labSha256":lab,"build":expected,"version":data["versionId"],"profile":profile,"heapMiB":heap,
            "verifiedRegistration":(out/"registration.json").exists(),"settings":digest(SETTINGS),
            "manifestHash":digest(receipt) if managed and expected != SEVEN else None,
            "armedMs":time.time_ns()//1_000_000}


def gamepid(game):
    log = game/"logs/latest.log"
    if not log.is_file() or log.is_symlink():
        return None
    result = subprocess.run(["/usr/sbin/lsof","-nP","-a","-c","java","-t",str(log)],
                            capture_output=True,text=True,timeout=15)
    ids = set(result.stdout.split())
    require(len(ids) <= 1, "Ambiguous game process")
    return int(ids.pop()) if ids else None


def command(jcmd, pid, *words):
    result = subprocess.run([str(jcmd),str(pid),*words],text=True,capture_output=True,timeout=30)
    require(result.returncode == 0 and "Exception:" not in result.stdout, "JFR command failed")
    return result.stdout


def quoted(path):
    value = str(path)
    require(not any(ch in value for ch in '"\n\r'), "Use a simple recording path")
    return '"'+value+'"'


def record(args, armed):
    game,out = args.game,args.out
    stop = out/"stop"
    deadline = time.monotonic() + args.wait
    print("ARMED",args.profile,args.build[:12],"waiting for Exilecraft",flush=True)
    while True:
        if stop.exists():
            return
        pid = gamepid(game)
        if pid:
            break
        require(time.monotonic() < deadline, "No game opened the verified log in time")
        time.sleep(1)
    if armed["manifestHash"]:
        require(digest(game.parent/".exilecraft-optimizations.json") == armed["manifestHash"],
                "Launcher settings changed after arming")
    if armed["labSha256"]:
        require(digest(game/"mods/exile_lab.jar") == armed["labSha256"], "Changed QA helper after arming")
    counters = MacCounters(pid,args.build)
    first = counters.sample()

    def confirm():
        counters.sample()
        require(gamepid(game) == pid, "Java no longer owns the same game log")

    save(out/"flags.json",flags(command(args.jcmd,pid,"VM.flags"),args.heap))
    require(not re.search(r"Recording \d+:",command(args.jcmd,pid,"JFR.check")), "Already recording")
    label = f"Play-{os.getpid()}-{pid}"
    file = out/"play.jfr"
    require(not file.exists() and not stop.exists(), "Recording cancelled or destination in use")
    confirm()
    ack = command(args.jcmd,pid,"JFR.start","settings="+quoted(SETTINGS),"name="+label,"maxsize=128m",
                  f"duration={args.seconds+60}s","dumponexit=true","filename="+quoted(file))
    require("Started recording" in ack, "Recorder start not confirmed")
    exit_seen = False
    try:
        save(out/"started.json",{"pid":pid,"label":label,"unixMs":time.time_ns()//1_000_000})
        print("Recording",pid,label,"until normal exit or stop marker",flush=True)
        deadline = time.monotonic() + args.seconds
        with (out/"os.csv").open("x",newline="",buffering=1) as f:
            writer = csv.DictWriter(f,fieldnames=list(first))
            writer.writeheader()
            writer.writerow(first)
            while not stop.exists() and time.monotonic() < deadline:
                try:
                    writer.writerow(counters.sample())
                except ProcessLookupError:
                    exit_seen = True
                    break
                time.sleep(1)
    finally:
        try:
            if not exit_seen:
                confirm()
                result = command(args.jcmd,pid,"JFR.stop","name="+label)
                require("Stopped recording" in result, "Recorder stop not acknowledged")
        except (OSError,ValueError,subprocess.TimeoutExpired):
            # During normal exit the log can close before the configured dump is complete.
            if gamepid(game) == pid:
                raise
        for _ in range(40):
            if file.is_file() and file.stat().st_size > 0:
                break
            time.sleep(.25)
        require(file.is_file() and file.stat().st_size > 0, "No saved JFR. Review the session before retrying")
        save(out/"ended.json",{"at":datetime.now(timezone.utc).isoformat(),"recording":digest(file)})
        print("Recorder finished",pid,flush=True)


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("game",type=Path)
    cli.add_argument("out",type=Path,help="new directory outside the instance")
    cli.add_argument("--build",required=True,help="full client SHA-256")
    cli.add_argument("--profile",required=True,choices=["STANDARD","COMPACT"])
    cli.add_argument("--heap",type=int,help="expected MiB, defaults to 4096 or 8192")
    cli.add_argument("--index",type=Path,help="pinned .content.json for a separate QA installation")
    cli.add_argument("--lab-sha256",help="expected SHA-256 for the isolated test-only exile_lab.jar")
    cli.add_argument("--jcmd",type=Path,default=Path("/usr/bin/jcmd"))
    cli.add_argument("--wait",type=int,default=1800)
    cli.add_argument("--seconds",type=int,default=3600)
    args = cli.parse_args()
    if args.heap is None:
        args.heap = 4096 if args.profile == "COMPACT" else 8192
    require(sys.platform == "darwin" and 1 <= args.seconds <= 5400 and args.wait > 0, "Use a bounded Mac session")
    args.game = args.game.absolute()
    args.out = args.out.absolute()
    require(not args.out.resolve().is_relative_to(args.game.resolve()), "Keep evidence outside the game")
    index = args.index or args.game.parent/".content.json"
    guard = Path(tempfile.gettempdir()) / f"exilecraft-play-{os.getuid()}.lock"
    with os.fdopen(os.open(guard,os.O_RDWR|os.O_CREAT|os.O_NOFOLLOW,0o600),"r+") as lock:
        fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        args.out.mkdir(mode=0o700)
        armed = prepare(args.game,index,args.build,args.profile,args.heap,args.out,args.lab_sha256)
        save(args.out/"armed.json",armed)
        record(args,armed)


if __name__ == "__main__":
    main()
