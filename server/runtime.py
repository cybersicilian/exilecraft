"""Dedicated JVM console and loopback-only admission control."""
import asyncio
from contextlib import suppress
from pathlib import Path
import re
import shutil
import sys
import time

from release import ARGS
from storage import privacy

LOOPBACK = "127.0.0.1"
# Chunky 1.4.23 otherwise allows 50 outstanding chunk requests alongside players and town upkeep.
JVM = ["java", "-Dchunky.maxWorkingCount=1", "-Xmx8G", "-XX:ReservedCodeCacheSize=512m", "-XX:+UseStringDeduplication",
       "-XX:SoftRefLRUPolicyMSPerMB=100", "@" + ARGS, "nogui"]
# As in pack/tools/boot-check.py, require both Done and a fresh console response.
DONE = re.compile(r"\]: Done \(\d+(?:\.\d+)?s\)! For help")
LIST = re.compile(r"\]: There are (\d+) of a max of \d+ players online")
SAVED = "ThreadedAnvilChunkStorage: All dimensions are saved"


async def pump(reader, writer):
    while block := await reader.read(65536):
        writer.write(block)
        await writer.drain()


class Gate:
    """Keep new joins outside the JVM throughout the final idle check and trial."""
    def __init__(self, backend=25566):
        self.backend = backend
        self.open = False
        self.connections = 0
        self.idle_since = time.monotonic()

    async def accept(self, reader, writer):
        if not self.open:
            writer.close()
            return
        self.connections += 1
        remote = None
        tasks = []
        try:
            incoming, remote = await asyncio.open_connection(LOOPBACK, self.backend)
            tasks = [asyncio.create_task(pump(reader, remote)), asyncio.create_task(pump(incoming, writer))]
            await asyncio.wait(tasks, return_when=asyncio.FIRST_COMPLETED)
        except OSError:
            pass
        finally:
            for task in tasks:
                task.cancel()
            await asyncio.gather(*tasks, return_exceptions=True)
            if remote:
                remote.close()
            writer.close()
            self.connections -= 1
            self.idle_since = time.monotonic()

    async def seal_if_idle(self, game, quiet):
        if self.connections or time.monotonic() - self.idle_since < quiet:
            return False
        if await game.players() != 0 or self.connections or time.monotonic() - self.idle_since < quiet:
            return False
        self.open = False
        if await game.players() == 0:
            return True
        self.open = True
        return False


class Game:
    def __init__(self, process):
        self.process = process
        self.ready = asyncio.Event()
        self.answer = None
        self.saved = False
        self.stopping = False
        self.logs = asyncio.create_task(self.observe())

    async def observe(self):
        while line := await self.process.stdout.readline():
            text = line.decode(errors="replace")
            print(text, end="", flush=True)
            if "[Server thread/INFO]" not in text:
                continue
            if DONE.search(text):
                self.ready.set()
            if self.stopping and SAVED in text:
                self.saved = True
            match = LIST.search(text)
            if match and self.answer and not self.answer.done():
                self.answer.set_result(int(match[1]))
        self.ready.set()  # Wake a failed launch.

    async def players(self, timeout=20):
        if self.process.returncode is not None or self.logs.done():
            return None
        self.answer = asyncio.get_running_loop().create_future()
        try:
            self.process.stdin.write(b"list\n")
            await self.process.stdin.drain()
            return await asyncio.wait_for(self.answer, timeout)
        except (TimeoutError, ConnectionError):
            return None
        finally:
            self.answer = None

    async def stop(self, timeout=180):
        self.stopping = True
        if self.process.returncode is None:
            with suppress(ConnectionError):
                self.process.stdin.write(b"stop\n")
            try:
                await asyncio.wait_for(self.process.wait(), timeout)
            except TimeoutError:
                print("Stop hung. Aborting switch.", flush=True)
                self.process.terminate()
                try:
                    await asyncio.wait_for(self.process.wait(), 30)
                except TimeoutError:
                    self.process.kill()
                    await self.process.wait()
                return False
        await self.logs
        return self.process.returncode == 0 and self.saved

    @classmethod
    async def launch(cls, folder, lock, shutdown, stable=30, command=JVM):
        if sys.platform == "darwin" and command is JVM:
            slot = Path(__file__).resolve().parents[1] / "tools/game-slot/game-slot.sh"
            guard = await asyncio.create_subprocess_exec(slot, "private-server")
            if await guard.wait():
                raise RuntimeError("No game slot")
        privacy(folder)
        shutil.copyfile(folder.parent.parent / "eula.txt", folder / "eula.txt")
        process = await asyncio.create_subprocess_exec(*command, cwd=folder, pass_fds=(lock.fileno(),),
            stdin=asyncio.subprocess.PIPE, stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.STDOUT,
            limit=16 << 20)
        game = cls(process)
        try:
            async with asyncio.timeout(900):
                while not game.ready.is_set() and not shutdown.is_set():
                    await asyncio.sleep(0.25)
            # NeoForge can still be creating dimensions for over a minute after Done.
            # Allow only that first console command extra time. Keep the live gate strict.
            if shutdown.is_set() or await game.players(timeout=180) != 0:
                raise RuntimeError("Startup probe failed")
            until = time.monotonic() + stable
            while time.monotonic() < until and process.returncode is None and not shutdown.is_set():
                await asyncio.sleep(0.25)
            if shutdown.is_set() or await game.players() != 0:
                raise RuntimeError("Stability probe failed")
            return game
        except BaseException:
            await game.stop()
            raise
