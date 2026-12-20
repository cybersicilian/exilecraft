#!/usr/bin/env python3
"""Observe readiness and shut down only the process group started for this boot."""
from __future__ import annotations

import argparse
import math
import os
import re
import signal
import subprocess
import time
from pathlib import Path

SERVER_READY = re.compile(r"\bDone \(\d+(?:\.\d+)?s\)! For help")
LIST_REPLY = re.compile(r"\bThere are \d+ of a max of \d+ players online")
CLIENT_READY = re.compile(r"Sound engine started|OpenAL initialized")
DIAGNOSTIC = re.compile(r"ERROR|Exception|Done \(|Mixin apply failed|Mixin transformation|Missing or unsupported mandatory")


def signal_group(process: subprocess.Popen, sig: int) -> bool:
    for attempt in range(5):
        try:
            os.killpg(process.pid, sig)
            return True
        except ProcessLookupError:
            return False
        except PermissionError:
            # macOS can report EPERM briefly while the last process is exiting.
            if process.poll() is not None:
                return False
            if attempt == 4:
                raise
            time.sleep(0.02)


def stop_group(process: subprocess.Popen, grace: float = 10) -> None:
    if signal_group(process, signal.SIGTERM):
        deadline = time.monotonic() + grace
        while time.monotonic() < deadline:
            process.poll()
            if not signal_group(process, 0):
                break
            time.sleep(0.1)
        else:
            signal_group(process, signal.SIGKILL)
    process.wait()


def observe(process: subprocess.Popen, directory: Path, log: Path, side: str,
            timeout: float, hold: float, old_crashes: set[Path], probe_ready: bool = False) -> str:
    ready_marker = SERVER_READY if side == "server" else CLIENT_READY
    deadline = time.monotonic() + timeout
    ready_at = stop_at = None
    probing = False
    progress = ["Stopping the server", "Stopping server", "Saving worlds", "All dimensions are saved"]
    offset = 0
    while True:
        now = time.monotonic()
        exited = process.poll()
        if log.is_file():
            with log.open("rb") as stream:
                stream.seek(offset)
                for raw in stream:
                    if not raw.endswith(b"\n") and exited is None:
                        break
                    offset += len(raw)
                    line = raw.decode("utf-8", errors="replace")
                    if side == "server":
                        print(line, end="", flush=True)
                    if "This crash report has been saved to" in line:
                        return "crash"
                    if stop_at is not None:
                        for marker in tuple(progress):
                            if marker in line:
                                print(f"Stop +{now-stop_at:.2f}s {marker}", flush=True)
                                progress.remove(marker)
                    if ready_at is None and (LIST_REPLY if probing else ready_marker).search(line):
                        if side == "server" and probe_ready and not probing:
                            if exited is not None:
                                continue
                            assert process.stdin is not None
                            try:
                                process.stdin.write(b"list\n")
                                process.stdin.flush()
                            except BrokenPipeError:
                                return "exited before readiness"
                            probing = True
                        else:
                            ready_at = now
        if set((directory / "crash-reports").glob("crash-*")) - old_crashes:
            return "crash"
        if exited is not None:
            if stop_at is not None:
                print(f"Stop +{now-stop_at:.2f}s exit {exited}", flush=True)
            ready = ready_at is not None and (side == "client" or stop_at is not None)
            return "ready" if ready and exited == 0 else f"exited ({exited})"
        if side == "client" and ready_at is not None:
            return "ready"
        if ready_at is None and now >= deadline:
            return "timeout before readiness"
        if side == "server" and ready_at is not None and stop_at is None and now >= ready_at + hold:
            assert process.stdin is not None
            try:
                process.stdin.write(b"stop\n")
                process.stdin.flush()
            except BrokenPipeError:
                return "exited before shutdown"
            stop_at = time.monotonic()
            print(f"Sent stop {stop_at-ready_at:.2f}s after readiness", flush=True)
        if stop_at is not None and now - stop_at >= 30:
            return "timeout waiting for shutdown"
        time.sleep(0.1)


def dump_threads(process: subprocess.Popen, directory: Path) -> None:
    """A stop that never ends (#3553, ChunkMap.processUnloads): keep each JVM's thread dump in logs/ before
    stop_group kills the session, so the hang leaves evidence and no orphan holds the game slot."""
    found = subprocess.run(["pgrep", "-g", str(process.pid), "java"], capture_output=True, text=True)
    stamp = time.strftime("%Y%m%d-%H%M%S")
    for pid in found.stdout.split():
        target = directory / "logs" / f"stop-hang-{stamp}-{pid}.jstack"
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open("w") as out:
            try:
                subprocess.run(["jstack", pid], stdout=out, stderr=subprocess.STDOUT, timeout=60, check=False)
            except (OSError, subprocess.TimeoutExpired) as error:
                out.write(f"jstack failed: {error}\n")
        print(f"Stop hung (#3553): thread dump {target}")


def boot(side: str, directory: Path, timeout: float, hold: float, client_command: str | None,
         probe_ready: bool = False) -> str:
    server = side == "server"
    launch_log = directory / ("boot.log" if server else "launch.log")
    log = launch_log if server else directory / "logs/latest.log"
    if not server:
        log.unlink(missing_ok=True)
    old_crashes = set((directory / "crash-reports").glob("crash-*"))
    command = ["./run.sh", "nogui"] if server else ["bash", "-c", client_command]
    with launch_log.open("wb") as output:
        process = subprocess.Popen(command, cwd=directory, stdout=output, stderr=subprocess.STDOUT,
                                   stdin=subprocess.PIPE if server else subprocess.DEVNULL,
                                   start_new_session=True)
        try:
            status = observe(process, directory, log, side, timeout, hold, old_crashes, probe_ready)
            if status == "timeout waiting for shutdown":
                dump_threads(process, directory)
        finally:
            stop_group(process)
            if process.stdin:
                process.stdin.close()
    summary = directory / "boot-summary.txt"
    with summary.open("w") as output:
        output.write(f"{side.title()}: {status}\n")
        if log.is_file():
            with log.open(errors="replace") as stream:
                for index, line in enumerate(line for line in stream if DIAGNOSTIC.search(line)):
                    if index == 200:
                        break
                    output.write(line)
    print(f"{side.title()}: {status}  Log: {log}  Summary: {summary}")
    return status


def interrupted(_signal, _frame):
    raise KeyboardInterrupt


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("side", choices=("client", "server"))
    parser.add_argument("directory", type=Path)
    parser.add_argument("--timeout", type=float, default=900)
    parser.add_argument("--hold", type=float, default=0)
    parser.add_argument("--client-command")
    parser.add_argument("--probe-ready", action="store_true", help="Wait for a server list reply after Done")
    args = parser.parse_args()
    if args.side == "client" and not args.client_command:
        parser.error("--client-command is required for a client boot")
    if not (math.isfinite(args.timeout) and args.timeout > 0 and math.isfinite(args.hold) and args.hold >= 0):
        parser.error("timeout must be positive and hold must be nonnegative")
    signal.signal(signal.SIGTERM, interrupted)
    try:
        status = boot(args.side, args.directory.resolve(), args.timeout, args.hold, args.client_command, args.probe_ready)
    except (OSError, KeyboardInterrupt) as exc:
        print(f"{args.side.title()}: launch failed or interrupted ({exc})", flush=True)
        return 1
    return 0 if status == "ready" else 1


if __name__ == "__main__":
    raise SystemExit(main())
