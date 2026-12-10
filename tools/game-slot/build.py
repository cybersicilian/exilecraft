#!/usr/bin/env python3
"""tools/game-slot/build.py <tasks> [--tests PATTERN] [-x TASK] | status: this checkout's one rolling build.

Ian, 2026-12-02: "Let's not stack up so many builds at once. When we have substantial changes, flatten them into the
next build." And 2026-12-03, with 22 requests split between a running build and a waiting one: "You shouldn't stack up
sixteen distinct builds; as more changes come in, roll them into the same build." So a checkout has one build, kept by
one detached runner. Whatever is asked for joins it, and the runner works in passes: when it gets the build slot, all
that is asked for and not yet run goes into one Gradle invocation (--continue, so one mod's failure hides no other's).
Gradle can't take tasks into an invocation already running, so what is asked for during a pass rides the build's next
pass, where whatever the last pass finished is up to date and costs nothing. A pass starts once requests stop arriving
for EXILE_BUILD_GATHER seconds (default 10; at most four times that), so a burst of edits lands in one pass; edits
saved before a pass starts are in it.

Every caller gets the log and exit code of the pass that ran its request and waits for no later one. A caller that is
stopped doesn't stop the build (its request is dropped if no pass has taken it yet), and if the runner dies the callers
still waiting start another. The runner gives the build slot back between passes, so whatever queued for it meanwhile
(a GameTest run, another checkout) goes first in arrival order, and it quits when nothing is left. `build.py status`
shows the build: the pass running, and how many wait for the next.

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
KEEP = 20  # finished passes' logs kept per checkout
GATHER = float(os.environ.get('EXILE_BUILD_GATHER', '10'))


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



def caller(request):
    return int(request.stem.partition('-')[2])


def newest(files):
    """The latest change among files that may vanish meanwhile, in epoch seconds."""
    times = [0.0]
    for f in files:
        try:
            times.append(f.stat().st_mtime)
        except FileNotFoundError:
            pass
    return max(times)


class Rolling:
    """A checkout's rolling build: requests in pending/, the runner's pid, and a folder per pass."""

    def __init__(self, root):
        self.root = root
        self.dir = CACHE / 'rolling' / hashlib.sha256(str(root).encode()).hexdigest()[:12]
        self.pending = self.dir / 'pending'
        self.pending.mkdir(parents=True, exist_ok=True)

    def locked(self):
        f = open(self.dir / 'lock', 'w')
        fcntl.flock(f, fcntl.LOCK_EX)
        return f

    def runner(self):
        """The runner's pid while it runs, else None."""
        try:
            pid = int((self.dir / 'runner').read_text())
        except (FileNotFoundError, ValueError):
            return None
        return pid if alive(pid) else None

    def waiting(self):
        return [f for f in sorted(self.pending.glob('request-*.json')) if alive(caller(f))]

    def passes(self):
        return sorted(self.dir.glob('pass-*'))

    def ask(self, request, me):
        """Files a request, or files it again after its runner died; returns the runner's pid, starting one if none
        runs. A request file of this pid left in an old pass (a dead runner's, or a reused pid's) goes."""
        with self.locked():
            for old in self.dir.glob(f'pass-*/request-{me}.json'):
                old.unlink()
            (self.pending / f'request-{me}.json').write_text(json.dumps(request))
            pid = self.runner()
            if pid is None:
                pid = spawn(self.root, self.dir / 'runner.log')
                (self.dir / 'runner').write_text(str(pid))
            return pid

    def take(self):
        """Moves the waiting requests of callers still there into a new pass and returns its folder; None if none."""
        with self.locked():
            requests = self.waiting()
            if not requests:
                return None
            batch = self.dir / f'pass-{time.time_ns()}'
            batch.mkdir()
            for f in requests:
                f.rename(batch / f.name)
            return batch

    def stop(self, me):
        """Ends the runner when no request waits, so the next one asked starts a runner; False when one does."""
        with self.locked():
            if self.waiting():
                return False
            for f in self.pending.glob('request-*.json'):
                f.unlink()  # their callers are gone
            if (self.dir / 'runner').exists() and (self.dir / 'runner').read_text() == me:
                (self.dir / 'runner').unlink()
            return True

    def tidy(self):
        done = [p for p in self.passes() if (p / 'exit').exists()]
        for old in done[:-KEEP]:
            for f in old.iterdir():
                f.unlink()
            old.rmdir()


def spawn(root, log):
    """Starts the runner detached (its own session, a grandchild, so no caller is left with a zombie); its pid. Its
    own lines (the slot waits, its passes) go to runner.log, which each runner starts afresh."""
    r, w = os.pipe()
    child = os.fork()
    if child == 0:
        try:
            os.setsid()
            if os.fork() == 0:
                os.write(w, str(os.getpid()).encode())
                out = os.open(log, os.O_WRONLY | os.O_CREAT | os.O_TRUNC)
                os.dup2(os.open(os.devnull, os.O_RDONLY), 0)
                os.dup2(out, 1)
                os.dup2(out, 2)
                os.execv(sys.executable, [sys.executable, str(HERE / 'build.py'), '--runner', str(root)])
        finally:
            os._exit(0)
    os.close(w)
    os.waitpid(child, 0)
    with os.fdopen(r) as f:
        return int(f.read() or 0)


def gather(build):
    """Waits until requests stop arriving for GATHER seconds, at most four times that."""
    end = time.time() + 4 * GATHER
    while time.time() < end and time.time() - newest(build.pending.glob('request-*.json')) < GATHER:
        time.sleep(min(1.0, GATHER))


def run(root):
    """The runner: a pass whenever requests wait, the build slot held only while a pass runs."""
    build = Rolling(root)
    me = str(os.getpid())
    slot = ['bash', str(HERE / 'build-slot.sh')]
    child = None
    signal.signal(signal.SIGHUP, signal.SIG_IGN)
    for s in (signal.SIGTERM, signal.SIGINT):
        signal.signal(s, lambda *_: sys.exit(143))
    try:
        while not build.stop(me):
            child = subprocess.Popen([*slot, 'acquire', 'the rolling build', me], cwd=root)
            if child.wait() != 0:
                sys.exit(1)  # gave up waiting; callers still waiting start another runner
            gather(build)
            batch = build.take()
            if batch is None:  # its callers went meanwhile
                subprocess.run([*slot, 'release', me])
                continue
            requests = [json.loads(f.read_text()) for f in sorted(batch.glob('request-*.json'))]
            args = merge(requests)
            with open(batch / 'log', 'w') as log:
                def say(line):
                    log.write(line)
                    log.flush()
                say(f'build: pass for {len(requests)} request(s): ./gradlew {" ".join(args)}\n')
                print(f'build: {batch.name} for {len(requests)} request(s)', flush=True)
                child = subprocess.Popen([str(root / 'gradlew'), '--console=plain', '--continue', *args], cwd=root,
                                         stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                                         errors='replace', env={**os.environ, 'EXILE_BUILD_SLOT_OWNER': me})
                for line in child.stdout:
                    say(line)
            (batch / 'exit.new').write_text(str(child.wait()))
            (batch / 'exit.new').rename(batch / 'exit')
            subprocess.run([*slot, 'release', me])
            build.tidy()
    finally:
        if child and child.poll() is None:
            child.terminate()
            child.wait()
        subprocess.run([*slot, 'release', me])


def follow(build, request):
    """Asks the rolling build and waits for the pass that runs the request; its exit code."""
    me = os.getpid()
    runner = build.ask(request, me)
    print(f'build: asked of the rolling build here (runner pid {runner}); it runs at its next pass. '
          f'`build.py status` shows it.', flush=True)
    told = None
    while True:
        gone = not alive(runner)
        mine = next(iter(build.dir.glob(f'pass-*/request-{me}.json')), None)
        batch = mine and mine.parent
        if batch and batch != told:
            told = batch
            began = time.strftime('%H:%M:%S', time.localtime(int(batch.name.partition('-')[2]) / 1e9))
            print(f'build: in the pass that started at {began}; its log: {batch}/log', flush=True)
        if batch and (batch / 'exit').exists():
            print((batch / 'log').read_text(), end='')
            return int((batch / 'exit').read_text())
        if gone:
            runner = build.ask(request, me)
            told = None
            print(f'build: the runner stopped before running this; asked again (runner pid {runner}).', flush=True)
        time.sleep(1)


def status(build):
    runner = build.runner()
    if runner is None:
        print(f'build: no build in {build.root}.')
        return
    print(f'build: one rolling build in {build.root} (runner pid {runner}).')
    last = (build.passes() or [None])[-1]
    if last and not (last / 'exit').exists():
        minutes = (time.time_ns() - int(last.name.partition('-')[2])) / 6e10
        head = (last / 'log').read_text().partition('\n')[0] if (last / 'log').exists() else ''
        print(f'  pass running {minutes:.0f} min: {head.removeprefix("build: pass ")}')
    else:
        print('  between passes: waiting for the build slot, or gathering requests.')
    print(f'  {len(build.waiting())} request(s) wait for the next pass.')


def main():
    if sys.argv[1:2] == ['--runner']:
        return run(pathlib.Path(sys.argv[2]))
    here = pathlib.Path.cwd().resolve()
    build = Rolling(checkout(here))
    if sys.argv[1:] == ['status']:
        return status(build)
    below = here.relative_to(build.root).parts
    sys.exit(follow(build, parse(sys.argv[1:], below[1] if len(below) > 1 and below[0] in ('mods', 'libs') else '')))


if __name__ == '__main__':
    main()
