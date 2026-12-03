#!/usr/bin/env python3
"""tools/game-slot/build.py <tasks> [--tests PATTERN] [-x TASK]: this checkout's next build, shared.

Ian, 2026-12-02: "Let's not stack up so many builds at once. When we have substantial changes, flatten them into the
next build." Eleven builds were queued behind one, nearly all for the same modules of the same checkout, each with a
Gradle daemon of its own. While a build runs here, what is asked for is collected instead: the first to ask leads the
next build and waits for the build slot without starting Gradle, the others join it, and when the slot comes free
Gradle runs once with everything asked for (--continue, so one mod's failure hides no other's). Everybody gets its log
and its exit code. Edits saved before that run starts are in it.

Options differ between the tasks of one Gradle run, so they are merged to the larger build: a task somebody wants
whole runs unfiltered, and a task is left out (-x) only when everybody leaves it out. Run tasks (runGameTestServer,
runClient, ...) and other options don't fold: give those to ./gradlew, through the slots as before.

Tests: python3 tools/game-slot/test_build.py
"""
import fcntl
import hashlib
import json
import os
import pathlib
import re
import signal
import subprocess
import sys
import time

HERE = pathlib.Path(__file__).resolve().parent
CACHE = pathlib.Path(os.environ.get('XDG_CACHE_HOME') or pathlib.Path.home() / '.cache') / 'exile-build-slots'
KEEP = 20  # finished builds' logs kept per checkout


def checkout(start):
    """The checkout a folder is in: the nearest at or above it with pack/pack.toml and mods/."""
    for d in (start, *start.parents):
        if (d / 'pack/pack.toml').is_file() and (d / 'mods').is_dir():
            return d
    sys.exit(f'build: {start} is not in an exilecraft checkout.')


def parse(args, module=''):
    """One request: its tasks, each with its --tests patterns (none: the whole task), and the tasks it leaves out.
    A bare task name asked for in a module's folder is that module's."""
    tasks, without = [], []
    rest = iter(args)
    for a in rest:
        option, _, value = a.partition('=')
        if option in ('--tests', '-x', '--exclude-task'):
            value = value or next(rest, None)
            if value is None or option == '--tests' and not tasks:
                sys.exit(f'build: {option} needs a value, and --tests a task before it.')
            (tasks[-1][1] if option == '--tests' else without).append(value)
        elif option in ('--console', '--continue'):
            continue
        elif a.startswith('-') or re.match(r'run[A-Z]', a.split(':')[-1]):
            sys.exit(f'build: {a} does not fold into a shared build; give it to ./gradlew.')
        else:
            a = f':{module}:{a}' if module and not a.startswith(':') else a
            tasks.append((f':{a}' if ':' in a and not a.startswith(':') else a, []))
    if not tasks:
        sys.exit(__doc__.splitlines()[0])
    return {'tasks': tasks, 'without': without}


def merge(requests):
    """The Gradle arguments that cover every request."""
    wanted = {}
    for r in requests:
        for task, tests in r['tasks']:
            wanted.setdefault(task, []).append(tests)
    args = []
    for task, filters in wanted.items():
        args.append(task)
        module = task.rpartition(':')[0]
        bigger = ('build', 'check', 'buildMods', f'{module}:build', f'{module}:check')
        whole = not all(filters) or any(t in wanted for t in bigger)
        if not whole:
            for pattern in dict.fromkeys(p for f in filters for p in f):
                args += ['--tests', pattern]
    for task in requests[0]['without']:
        if all(task in r['without'] for r in requests):
            args += ['-x', task]
    return args


def alive(pid):
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return False
    except PermissionError:
        pass
    return True


class NextBuild:
    """The checkout's next build: a folder of requests, which its leader closes when Gradle starts."""

    def __init__(self, root):
        self.root = root
        self.dir = CACHE / 'next' / hashlib.sha256(str(root).encode()).hexdigest()[:12]
        self.dir.mkdir(parents=True, exist_ok=True)

    def locked(self):
        f = open(self.dir / 'lock', 'w')
        fcntl.flock(f, fcntl.LOCK_EX)
        return f

    def join(self, request):
        """Adds a request to the open batch, or opens one; returns its folder and whether this process leads it."""
        with self.locked():
            pointer = self.dir / 'open'
            batch = self.dir / pointer.read_text() if pointer.exists() else None
            lead = not batch or not (batch / 'leader').exists() or not alive(int((batch / 'leader').read_text()))
            if lead:
                batch = self.dir / f'{time.time_ns()}-{os.getpid()}'
                batch.mkdir()
                (batch / 'leader').write_text(str(os.getpid()))
                pointer.write_text(batch.name)
            (batch / f'request-{os.getpid()}.json').write_text(json.dumps(request))
            return batch, lead

    def close(self, batch):
        """Closes the batch to newcomers; returns the requests of those still waiting for it."""
        with self.locked():
            if (self.dir / 'open').exists() and (self.dir / 'open').read_text() == batch.name:
                (self.dir / 'open').unlink()
            return [json.loads(f.read_text()) for f in sorted(batch.glob('request-*.json'))
                    if alive(int(f.stem.partition('-')[2]))]

    def tidy(self):
        for old in sorted(d for d in self.dir.iterdir() if d.is_dir())[:-KEEP]:
            if (old / 'exit').exists():
                for f in old.iterdir():
                    f.unlink()
                old.rmdir()


def lead(build, batch):
    me = str(os.getpid())
    slot = ['bash', str(HERE / 'build-slot.sh')]
    child = None
    for s in (signal.SIGTERM, signal.SIGINT, signal.SIGHUP):
        signal.signal(s, lambda *_: sys.exit(143))
    try:
        child = subprocess.Popen([*slot, 'acquire', 'the next build', me], cwd=build.root)
        if child.wait() != 0:
            sys.exit(1)  # gave up; whoever joined finds this leader gone and leads
        requests = build.close(batch)
        args = merge(requests)
        print(f'build: {len(requests)} asked for this build: ./gradlew {" ".join(args)}', flush=True)
        with open(batch / 'log', 'w') as log:
            child = subprocess.Popen([str(build.root / 'gradlew'), '--console=plain', '--continue', *args],
                                     cwd=build.root, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                                     errors='replace', env={**os.environ, 'EXILE_BUILD_SLOT_OWNER': me})
            for line in child.stdout:
                log.write(line)
                sys.stdout.write(line)
                sys.stdout.flush()
        code = child.wait()
        (batch / 'exit.new').write_text(str(code))
        (batch / 'exit.new').rename(batch / 'exit')
        build.tidy()
        return code
    finally:
        if child and child.poll() is None:
            child.terminate()
            child.wait()
        subprocess.run([*slot, 'release', me])


def follow(batch):
    """Waits for the batch; its exit code, or None when its leader went without finishing."""
    leader = int((batch / 'leader').read_text())
    print(f'build: folded into the next build here (pid {leader} leads it); waiting. Its log: {batch}/log', flush=True)
    while True:
        gone = not alive(leader)
        if (batch / 'exit').exists():
            break
        if gone:
            return None
        time.sleep(1)
    print((batch / 'log').read_text(), end='')
    return int((batch / 'exit').read_text())


def main():
    here = pathlib.Path.cwd().resolve()
    build = NextBuild(checkout(here))
    below = here.relative_to(build.root).parts
    request = parse(sys.argv[1:], below[1] if len(below) > 1 and below[0] in ('mods', 'libs') else '')
    while True:
        batch, leads = build.join(request)
        code = lead(build, batch) if leads else follow(batch)
        if code is not None:
            sys.exit(code)


if __name__ == '__main__':
    main()
