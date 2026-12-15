#!/usr/bin/env python3
"""Boot a disposable dedicated server on a seed, run a script of console commands, and record every reply and its time.

For live worldgen acceptance (#3445): the same script runs on any seed, so results compare across seeds and builds.

    live_survey.py --dir pack-run/survey/s27 --seed 27 --script survey.txt --report out.md [--jar dist.jar ...]

The first run clones pack-run/server into --dir (APFS clone, so it is cheap and the shared install stays untouched),
with a fresh world; --jar files replace the installed jars of the same name. Our data packs (datapacks/*) are
mirrored into the world before it is created. The launch waits for the machine's game slot (tools/game-slot).

Script lines:
    any console command          sent as is; the reply is everything the log prints until a marker `say` comes back
    !boot                        start the server (implicit before the first command)
    !restart                     stop (saving) and start again
    !stop                        stop and save
    !loaded X1 Z1 X2 Z2 [SEC [DIM]]  forceload the rectangle (in DIM, default the Overworld) and wait until every
                                 chunk in it is loaded; times it
    !surface NAME X Z            record the motion-blocking surface at X Z under NAME (summons and removes a marker)
    !leveldat                    record the saved generator type of each dimension from level.dat
    !retype DIM TYPE             (server stopped) rewrite DIM's saved generator type in level.dat, e.g. to replay a
                                 world on an older generator version that shares the codec
    !wipe                        (server stopped) delete the world's chunks and saved data, keeping level.dat and
                                 data packs, so the next boot regenerates everything on the saved settings
    # comment                    copied into the report as a heading
"""
from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'structures'))
from templates import read_nbt  # noqa: E402
from nbt_patch import Tag, Template, mutf8  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
READY = re.compile(r'\bDone \(\d+(?:\.\d+)?s\)! For help')
LINE = re.compile(r'^\[[^\]]*\] \[(?P<thread>[^\]]*)\] \[(?P<source>[^\]]*)\]: (?P<text>.*)$')


def alive(pid: int) -> bool:
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return False
    return subprocess.run(['ps', '-o', 'stat=', '-p', str(pid)], capture_output=True, text=True).stdout.strip()[:1] \
        not in ('Z', '')


class Server:
    def __init__(self, folder: Path, level: str, boot_timeout: int):
        self.dir, self.level, self.boot_timeout = folder, level, boot_timeout
        self.log = folder / 'survey.log'
        self.proc: subprocess.Popen | None = None
        self.stop_timeout = 300
        self.hung = False
        self.offset = 0
        self.marks = 0

    def start(self) -> float:
        if subprocess.run([str(ROOT / 'tools/game-slot/game-slot.sh'), 'live-survey']).returncode:
            raise SystemExit('live_survey: no game slot (hold switch or wait timed out); nothing launched')
        began = time.monotonic()
        out = self.log.open('ab')
        self.offset = self.log.stat().st_size
        self.proc = subprocess.Popen(['./run.sh', 'nogui'], cwd=self.dir, stdin=subprocess.PIPE, stdout=out,
                                     stderr=subprocess.STDOUT, start_new_session=True)
        self.wait_for(READY, self.boot_timeout, 'boot')
        self.run('list', self.boot_timeout)  # what mods log after Done is not the first command's reply
        return time.monotonic() - began

    def stop(self) -> float:
        if not self.proc or self.proc.poll() is not None:
            return 0.0
        began = time.monotonic()
        java = self.java_pid()
        self.send('stop')
        for sig, wait in ((0, self.stop_timeout), (15, 120), (9, 60)):
            if sig:  # a shutdown that never ends (#3553: ChunkMap.processUnloads waits on a save that never comes)
                self.hung = True
                if sig == 15:
                    (self.dir / f'stop-hang-{int(time.time())}.jstack').write_bytes(
                        subprocess.run(['jstack', str(java)], capture_output=True).stdout)
                for target in {java, self.proc.pid}:  # run.sh dies on SIGTERM at once; the JVM is what must end
                    try:
                        os.kill(target, sig)
                    except ProcessLookupError:
                        pass
            deadline = time.monotonic() + wait
            while time.monotonic() < deadline and alive(java):
                time.sleep(1)
            if not alive(java):
                break
        self.proc.wait(timeout=60)
        return time.monotonic() - began

    def java_pid(self) -> int:
        out = subprocess.run(['pgrep', '-g', str(self.proc.pid), 'java'], capture_output=True, text=True).stdout
        return int(out.split()[0]) if out.split() else self.proc.pid

    def send(self, command: str) -> None:
        assert self.proc and self.proc.stdin
        self.proc.stdin.write((command + '\n').encode())
        self.proc.stdin.flush()

    def new_lines(self) -> list[str]:
        with self.log.open('rb') as f:
            f.seek(self.offset)
            data = f.read()
        cut = data.rfind(b'\n') + 1
        self.offset += cut
        return data[:cut].decode('utf-8', 'replace').splitlines()

    def wait_for(self, pattern: re.Pattern[str], timeout: float, what: str) -> list[str]:
        seen: list[str] = []
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            for line in self.new_lines():
                seen.append(line)
                if pattern.search(line):
                    return seen
            if self.proc and self.proc.poll() is not None:
                raise SystemExit(f'live_survey: server exited during {what}; see {self.log}')
            time.sleep(0.5)
        raise TimeoutError(f'{what}: no reply in {timeout:.0f}s')

    def run(self, command: str, timeout: float = 900) -> tuple[float, list[str]]:
        """Send a command and a marker; the reply is the console text logged before the marker."""
        self.marks += 1
        mark = f'survey-mark-{self.marks}'
        began = time.monotonic()
        self.send(command)
        self.send(f'say {mark}')
        lines = self.wait_for(re.compile(re.escape(mark)), timeout, command)
        reply = []
        for line in lines[:-1]:
            m = LINE.match(line)
            if m and ('Server thread' in m['thread'] or m['source'].startswith('minecraft/')):
                reply.append(m['text'])
        return time.monotonic() - began, reply


def generators(level_dat: Path) -> dict[str, str]:
    root = read_nbt(level_dat.read_bytes())
    dims = root['Data']['WorldGenSettings']['dimensions']
    out = {}
    for name, dim in dims.items():
        if not name.startswith('minecraft:'):
            continue  # modded dimensions keep their own generators
        gen = dim.get('generator', {})
        out[name] = f"{gen.get('type')} settings={gen.get('settings')} source={(gen.get('biome_source') or {}).get('type')}"
    return out


def retype(level_dat: Path, dimension: str, kind: str) -> None:
    dat = Template.load(level_dat)
    data = dat.root.get('Data').value
    generator = data.get('WorldGenSettings').value.get('dimensions').value.get(dimension).value.get('generator').value
    generator.put('type', Tag(8, mutf8(kind)))
    level_dat.write_bytes(dat.pack())


def wipe(world: Path) -> None:
    for entry in world.iterdir():
        if entry.name not in ('level.dat', 'datapacks'):
            shutil.rmtree(entry) if entry.is_dir() else entry.unlink()


def prepare(folder: Path, seed: str, level: str, port: int, jars: list[Path], template: Path) -> None:
    if not folder.exists():
        folder.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(['cp', '-cR', str(template), str(folder)], check=True)
        for old in folder.iterdir():  # worlds of the template install are not ours to reuse
            if old.is_dir() and (old / 'level.dat').exists():
                shutil.rmtree(old)
    for jar in jars:
        shutil.copy2(jar, folder / 'mods' / jar.name)
    props = folder / 'server.properties'
    keep = [l for l in props.read_text().splitlines() if l.split('=')[0] not in {
        'level-seed', 'level-name', 'server-port', 'max-tick-time', 'online-mode', 'level-type', 'sync-chunk-writes'}]
    keep += [f'level-seed={seed}', f'level-name={level}', f'server-port={port}', 'max-tick-time=-1',
             'online-mode=false', 'level-type=minecraft\\:normal', 'sync-chunk-writes=false']
    props.write_text('\n'.join(keep) + '\n')
    e4mc = folder / 'config/e4mc/e4mc.toml'  # never open the public tunnel from a test server (as play-server.sh)
    e4mc.parent.mkdir(parents=True, exist_ok=True)
    lines = [l for l in (e4mc.read_text().splitlines() if e4mc.exists() else [])
             if l.split('=')[0].strip() not in ('hostEnabled', 'dialtoneHostEnabled')]
    e4mc.write_text('\n'.join(lines + ['hostEnabled = false', 'dialtoneHostEnabled = false']) + '\n')
    packs = folder / level / 'datapacks'
    packs.mkdir(parents=True, exist_ok=True)
    for pack in sorted((ROOT / 'datapacks').glob('*/pack.mcmeta')):
        shutil.copytree(pack.parent, packs / pack.parent.name, dirs_exist_ok=True)


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--dir', type=Path, required=True)
    ap.add_argument('--seed', required=True)
    ap.add_argument('--level', default='survey')
    ap.add_argument('--port', type=int, default=25641)
    ap.add_argument('--jar', type=Path, action='append', default=[])
    ap.add_argument('--template', type=Path, default=ROOT.parents[2] / 'pack-run/server'
                    if (ROOT.parent.name == 'worktrees') else ROOT / 'pack-run/server')
    ap.add_argument('--script', type=Path, required=True)
    ap.add_argument('--report', type=Path, required=True)
    ap.add_argument('--boot-timeout', type=int, default=2400)
    a = ap.parse_args(argv)
    folder = a.dir.resolve()
    prepare(folder, a.seed, a.level, a.port, a.jar, a.template.resolve())
    server = Server(folder, a.level, a.boot_timeout)
    report = [f'# Live survey: seed {a.seed}, {time.strftime("%Y-%m-%d %H:%M")}', '',
              f'Server {folder}, world {a.level}, load {os.getloadavg()[0]:.0f}.', '']

    def stopped() -> str:
        seconds = server.stop()
        hung, server.hung = server.hung, False
        return f'{seconds:.0f}s' + (' (hung; thread dump saved, then killed)' if hung else '')

    def note(text: str) -> None:
        report.append(text)
        a.report.write_text('\n'.join(report) + '\n')
        print(text, flush=True)

    try:
        for raw in a.script.read_text().splitlines():
            line = raw.strip()
            if not line:
                continue
            if line.startswith('#'):
                note(f'\n## {line.lstrip("# ")}\n')
                continue
            if line.split()[0] not in ('!boot', '!stop', '!leveldat', '!retype', '!wipe') and (not server.proc or server.proc.poll() is not None):
                note(f'- boot: {server.start():.0f}s (load {os.getloadavg()[0]:.0f})')
            word, *args = line.split()
            if word == '!boot':
                if not server.proc or server.proc.poll() is not None:
                    note(f'- boot: {server.start():.0f}s (load {os.getloadavg()[0]:.0f})')
            elif word == '!stop':
                note(f'- stop: {stopped()}')
            elif word == '!restart':
                note(f'- restart: stop {stopped()}, boot {server.start():.0f}s')
            elif word == '!leveldat':
                for dim, gen in generators(folder / a.level / 'level.dat').items():
                    note(f'- `{dim}`: {gen}')
            elif word in ('!retype', '!wipe'):
                if server.proc and server.proc.poll() is None:
                    note(f'- stop: {stopped()}')
                if word == '!wipe':
                    wipe(folder / a.level)
                    note('- wiped the world, kept level.dat and data packs')
                else:
                    retype(folder / a.level / 'level.dat', *args)
                    note(f'- retyped {args[0]} to `{args[1]}`')
            elif word == '!loaded':
                x1, z1, x2, z2 = map(int, args[:4])
                limit = float(args[4]) if len(args) > 4 else 1800
                at = f'execute in {args[5]} run ' if len(args) > 5 else ''
                began = time.monotonic()
                server.run(f'{at}forceload add {x1} {z1} {x2} {z2}')
                chunks = [(x, z) for x in range(x1 >> 4, (x2 >> 4) + 1) for z in range(z1 >> 4, (z2 >> 4) + 1)]
                while chunks and time.monotonic() - began < limit:
                    x, z = chunks[-1]
                    _, reply = server.run(f'execute {at.removeprefix("execute ").removesuffix("run ")}if loaded {x * 16} 0 {z * 16}')
                    if any('passed' in r for r in reply):
                        chunks.pop()
                    else:
                        time.sleep(2)
                note(f'- loaded {x1},{z1} to {x2},{z2} {args[5] if len(args) > 5 else ""}: {time.monotonic() - began:.0f}s'
                     + (f', {len(chunks)} chunks still missing' if chunks else ''))
            elif word == '!surface':
                name, x, z = args
                server.run(f'execute positioned {x} 0 {z} positioned over motion_blocking run summon marker ~ ~ ~ '
                           f'{{Tags:["survey"]}}')
                _, reply = server.run('data get entity @e[tag=survey,limit=1] Pos')
                server.run('kill @e[tag=survey]')
                note(f'- surface {name} ({x}, {z}): {" ".join(reply)}')
            else:
                seconds, reply = server.run(line)
                note(f'- `{line}` ({seconds:.1f}s): ' + ' / '.join(reply))
    except (TimeoutError, SystemExit) as exc:
        note(f'\n**Stopped early:** {exc}')
    finally:
        if server.proc and server.proc.poll() is None:
            note(f'- stop: {stopped()}')
    return 0


if __name__ == '__main__':
    sys.exit(main())
