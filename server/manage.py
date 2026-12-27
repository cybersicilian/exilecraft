"""Private Exilecraft dedicated server. See README.md for setup."""
import argparse
import json
import sys
import asyncio
import os
from pathlib import Path
import shutil
import signal
import tempfile
import time

from release import MIB, channel, loader, manifest, receive, unpack
from runtime import Game, Gate, LOOPBACK
from storage import Store, capacity, migrate


def stage(store, pointer, token):
    # Bound peak usage even if the pack expands to its configured limits.
    if shutil.disk_usage(store.root).free < 14 * 1024 * MIB:
        raise OSError("Need 14 GiB free to stage the pack and loader")
    active = store.read()["active"]
    old = store.game(active) if active else None
    record = store.new(pointer[0])
    target = store.game(record)
    unpack(pointer, target, old, token)
    shutil.copytree(loader(store.root) / "libraries", target / "libraries")
    if old:
        capacity(old)
    return record


class Supervisor:
    def __init__(self, store, lock, shutdown, launch=Game.launch):
        self.store = store
        self.lock = lock
        self.shutdown = shutdown
        self.launch = launch
        self.gate = Gate()
        self.live = None

    async def start_active(self):
        record = self.store.read()["active"]
        if record and not self.shutdown.is_set():
            self.live = await self.launch(self.store.game(record), self.lock, self.shutdown)
            self.admit(record)

    def admit(self, record):
        self.gate.idle_since = time.monotonic()
        self.gate.open = True
        print("Serving", record["sha"], flush=True)

    async def switch(self, candidate, quiet):
        old = self.store.read()["active"]
        if self.live:
            if not await self.gate.seal_if_idle(self.live, quiet):
                print("Update deferred, busy or no reliable player count", flush=True)
                return False
            if self.shutdown.is_set() or self.store.pause.exists():
                self.gate.open = True
                return False
            print("Empty server. Saving before update.", flush=True)
            if not await self.live.stop():
                self.store.pause.touch()
                raise RuntimeError("Unconfirmed save. Keeping current game, no promotion.")
            self.live = None
        new = self.store.game(candidate)
        try:
            if old:
                await asyncio.to_thread(capacity, self.store.game(old))
                await asyncio.to_thread(migrate, self.store.game(old), new)
            if self.shutdown.is_set() or self.store.pause.exists():
                return True
            self.live = await self.launch(new, self.lock, self.shutdown)
        except Exception as error:
            if not self.shutdown.is_set():
                print("Candidate failed", candidate["sha"], error, flush=True)
                self.store.reject(candidate)
                if not old:
                    raise
        else:
            self.store.promote(candidate)
            self.admit(candidate)
        finally:
            if self.live is None and old:
                await self.start_active()
        return True

    async def run(self, feed, token, interval, quiet):
        pending = None
        check_at = 0
        try:
            await self.start_active()
            await asyncio.to_thread(self.store.clean)
            while not self.shutdown.is_set():
                if self.live and (self.live.process.returncode is not None or self.live.logs.done()):
                    raise RuntimeError("Active game exited or lost console")
                now = time.monotonic()
                if now >= check_at:
                    check_at = now + interval
                    try:
                        if self.store.pause.exists():
                            pending = None
                        else:
                            pointer = await asyncio.to_thread(channel, feed, token)
                            if not self.store.eligible(pointer[0]):
                                pending = None
                            elif not pending or pending["sha"] != pointer[0]:
                                pending = None
                                await asyncio.to_thread(self.store.clean)
                                pending = await asyncio.to_thread(stage, self.store, pointer, token)
                                print("Staged", pointer[0], flush=True)
                    except Exception as error:
                        print("Check failed. Active game unchanged.", error, flush=True)
                        pending = None
                        if not self.live:
                            raise
                    if not pending:
                        await asyncio.to_thread(self.store.clean)
                if pending and not self.shutdown.is_set() and self.store.eligible(pending["sha"]):
                    if not self.gate.connections and (not self.live or now - self.gate.idle_since >= quiet):
                        try:
                            current = await asyncio.to_thread(channel, feed, token)
                        except Exception as error:
                            print("Cannot reconfirm release", error, flush=True)
                            current = None
                        if current is None or current[0] != pending["sha"]:
                            pending = None
                        elif await self.switch(pending, quiet):
                            pending = None
                            await asyncio.to_thread(self.store.clean)
                if not self.live:
                    raise RuntimeError("No eligible release. Check pause, feed and rejected digests.")
                try:
                    await asyncio.wait_for(self.shutdown.wait(), 30 if pending else min(10, interval))
                except TimeoutError:
                    pass
        finally:
            self.gate.open = False
            if self.live and self.live.process.returncode is None:
                if not await self.live.stop():
                    print("Shutdown did not confirm save", flush=True)


async def serve(store, args, lock):
    if (store.root / "eula.txt").read_text().strip() != "eula=true":
        raise ValueError("EULA approval absent. See README.md")
    shutdown = asyncio.Event()
    for sig in (signal.SIGINT, signal.SIGTERM):
        asyncio.get_running_loop().add_signal_handler(sig, shutdown.set)
    supervisor = Supervisor(store, lock, shutdown)
    async with await asyncio.start_server(supervisor.gate.accept, LOOPBACK, 25565):
        await supervisor.run(args.feed, args.token_file, args.interval, args.quiet)


def main():
    os.umask(0o077)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path("/var/lib/exilecraft"))
    choices = parser.add_subparsers(dest="action", required=True)
    for action in ("init", "status", "where", "pause", "resume", "rollback", "retry"):
        choices.add_parser(action)
    choices.add_parser("manifest").add_argument("pack", type=Path)
    mirror = choices.add_parser("receive", help="Install an approved pack from standard input into the private mirror")
    mirror.add_argument("sha256")
    mirror.add_argument("--directory", type=Path, default=Path("/srv/exilecraft/releases"))
    for action in ("run", "verify"):
        cmd = choices.add_parser(action)
        cmd.add_argument("feed", help="absolute path, gs:// or trusted HTTPS release.json")
        cmd.add_argument("--token-file", type=Path)
    choices.choices["verify"].add_argument("--reuse", type=Path, help="existing mods parent for verified local reuse")
    run = choices.choices["run"]
    run.add_argument("--interval", type=int, default=900)
    run.add_argument("--quiet", type=int, default=300)
    args = parser.parse_args()
    if args.action == "manifest":
        print(json.dumps(manifest(args.pack)))
        return
    if args.action == "receive":
        print(json.dumps(receive(sys.stdin.buffer, args.sha256, args.directory)))
        return
    if args.action == "verify":
        with tempfile.TemporaryDirectory() as tmp:
            unpack(channel(args.feed, args.token_file), Path(tmp) / "game", args.reuse, args.token_file)
        return
    store = Store(args.root)
    if args.action == "init":
        store.initialize()
        return
    data = store.read()
    if args.action == "status":
        print("paused" if store.pause.exists() else "following channel")
        for key in ("active", "previous", "rejected"):
            print(key, data[key])
    elif args.action == "where":
        if not data["active"]:
            raise ValueError("No active game")
        print(store.game(data["active"]))
    elif args.action == "pause":
        store.pause.touch()
    elif args.action == "resume":
        store.pause.unlink(missing_ok=True)
    else:
        with store.lock() as lock:
            if args.action == "rollback":
                store.rollback()
            elif args.action == "retry":
                data = store.read()
                data["rejected"] = []
                store.save(data)
            else:
                if args.interval < 60 or args.quiet < 30:
                    raise ValueError("Use interval >= 60 and quiet >= 30 seconds")
                asyncio.run(serve(store, args, lock))


if __name__ == "__main__":
    main()
