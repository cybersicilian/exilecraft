#!/usr/bin/env python3
"""Tests of build-slot.sh, on a queue folder of their own: python3 tools/game-slot/test_build_slot.py
BUILD_SLOT names another copy of the script to test."""
import os
import pathlib
import re
import signal
import subprocess
import tempfile
import time
import unittest

SCRIPT = os.environ.get('BUILD_SLOT') or str(pathlib.Path(__file__).with_name('build-slot.sh'))
SOON = 30  # seconds; a loaded Mac is slow, and only the pickup test is about time


class BuildSlotTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.tmp = pathlib.Path(tmp.name).resolve()
        self.queue = self.tmp / 'exile-build-slots'

    def env(self, **more):
        kept = {k: v for k, v in os.environ.items() if not k.startswith('EXILE_')}
        return {**kept, 'XDG_CACHE_HOME': str(self.tmp), **more}

    def owner(self):
        """A process that stands in for a Gradle daemon."""
        p = subprocess.Popen(['sleep', '600'])
        self.addCleanup(lambda: (p.kill(), p.wait()))
        return p

    def checkout(self, name):
        d = self.tmp / name
        (d / 'mods').mkdir(parents=True, exist_ok=True)
        (d / 'pack').mkdir(exist_ok=True)
        (d / 'pack/pack.toml').touch()
        return d

    def acquire(self, label, checkout, owner=None, below='', fold=False, **env):
        """Starts an acquire in a checkout (or a folder below it); its output collects in p.log."""
        d = self.checkout(checkout) / below
        d.mkdir(exist_ok=True)
        log = self.tmp / f'{label}.log'
        with open(log, 'w') as out:
            p = subprocess.Popen(['bash', SCRIPT, 'acquire', label, str((owner or self.owner()).pid),
                                  *(['fold'] if fold else [])], cwd=d,
                                 env=self.env(**env), stdout=out, stderr=subprocess.STDOUT)
        p.log = log
        self.addCleanup(lambda: (p.terminate(), p.wait()))
        return p

    def got(self, p):
        self.assertEqual(p.wait(SOON), 0, p.log.read_text())
        return p.log.read_text()

    def waits(self, p, reason, ahead):
        self.until(lambda: f'is waiting {reason}, {ahead} ahead in the queue' in p.log.read_text(), p)
        self.assertIsNone(p.poll(), p.log.read_text())

    def until(self, true, p=None):
        end = time.time() + SOON
        while not true():
            self.assertLess(time.time(), end, p and p.log.read_text())
            time.sleep(0.05)

    def call(self, *args, **env):
        return subprocess.run(['bash', SCRIPT, *map(str, args)], env=self.env(**env), capture_output=True, text=True)

    def names(self, folder):
        return sorted(f.name for f in (self.queue / folder).iterdir())

    def entry(self, folder, name, pid, born, label='left', since=None):
        (self.queue / folder).mkdir(parents=True, exist_ok=True)
        (self.queue / folder / name).write_text(f'{pid}\n{born}\n{label}\n{self.tmp}/left\n{since or int(time.time())}\n')

    def born(self, pid):
        out = subprocess.run(['ps', '-o', 'lstart=', '-p', str(pid)], capture_output=True, text=True).stdout
        return re.sub(' +', ' ', out.rstrip('\n'))

    def test_two_build_and_the_rest_start_in_arrival_order(self):
        owners = [self.owner() for _ in range(4)]
        self.assertEqual(self.got(self.acquire('a', 'A', owners[0])), 'build-slot: a may build (1/2 building).\n')
        self.assertEqual(self.got(self.acquire('b', 'B', owners[1])), 'build-slot: b may build (2/2 building).\n')
        c = self.acquire('c', 'C', owners[2])
        self.waits(c, 'for a free slot', 0)
        d = self.acquire('d', 'D', owners[3])
        self.waits(d, 'for a free slot', 1)
        self.assertEqual(c.log.read_text().splitlines()[0],
                         'build-slot: c is waiting for a free slot, 0 ahead in the queue; building (limit 2):')
        self.assertEqual(sorted(c.log.read_text().splitlines()[1:3]),
                         [f'  a, 0 min, in {self.tmp}/A', f'  b, 0 min, in {self.tmp}/B'])
        status = self.call('status').stdout.splitlines()
        self.assertEqual(status[0], 'build-slot: 2 of 2 building, 2 waiting.')
        self.assertEqual(status[3:], ['waiting, first first:', f'  c, 0 min, in {self.tmp}/C (waits for a free slot)',
                                      f'  d, 0 min, in {self.tmp}/D (waits for a free slot)'])
        self.call('release', owners[0].pid)
        self.assertIn('build-slot: c may build (2/2 building).', self.got(c))
        self.waits(d, 'for a free slot', 0)
        self.call('release', owners[2].pid)
        self.got(d)
        self.assertEqual(self.names('held'), sorted(str(owners[i].pid) for i in (1, 3)))
        self.assertEqual(self.names('queue'), [])

    def test_one_build_per_checkout_holds_up_no_other(self):
        first = self.owner()
        self.got(self.acquire('a', 'A', first))
        again = self.acquire('again', 'A', below='mods')
        self.waits(again, 'for another build in its checkout', 0)
        self.assertIn('(waits for its checkout)', self.call('status').stdout)
        self.assertEqual(self.got(self.acquire('b', 'B')), 'build-slot: b may build (2/2 building).\n')
        self.call('release', first.pid)
        self.got(again)

    def test_a_second_waiter_in_a_checkout_folds(self):
        first = self.owner()
        self.got(self.acquire('a', 'A', first))
        own = self.owner()
        waiter = self.acquire('b', 'A', own, fold=True)  # the first to wait, though a build runs here
        self.waits(waiter, 'for another build in its checkout', 0)
        stacked = self.acquire('c', 'A', below='mods', fold=True)
        self.assertEqual(stacked.wait(SOON), 1)
        self.assertIn('not queued: a build already waits in this checkout (b)', stacked.log.read_text())
        self.assertIn('/build.py', stacked.log.read_text())
        self.assertEqual(len(self.names('queue')), 1)
        tree = self.acquire('b2', 'A', own, fold=True)  # an included build of the one that waits
        self.waits(tree, 'for another build in its checkout', 1)
        self.got(self.acquire('d', 'B', fold=True))  # another checkout
        self.call('release', first.pid)
        self.got(waiter)
        self.got(tree)

    def test_the_owner_of_a_slot_gets_it_again_at_once(self):
        owner = self.owner()
        self.got(self.acquire('a', 'A', owner))
        self.assertEqual(self.got(self.acquire('a2', 'A', owner)), '')

    def test_a_dead_owner_frees_its_slot_and_place(self):
        owner = self.owner()
        self.got(self.acquire('a', 'A', owner))
        waiter = self.acquire('b', 'B', EXILE_BUILD_SLOTS='1')
        self.waits(waiter, 'for a free slot', 0)
        owner.kill()
        owner.wait()
        self.entry('queue', '0000000001-1', owner.pid, 'Wed Dec 2 10:00:00 2026')
        self.got(waiter)
        self.assertEqual(self.names('queue'), [])

    def test_a_reused_pid_is_not_its_old_owner(self):
        self.entry('held', str(os.getpid()), os.getpid(), 'Wed Dec 2 10:00:00 2020')
        self.entry('held', '1', 1, '')
        self.got(self.acquire('a', 'A', EXILE_BUILD_SLOTS='1'))

    def test_a_slot_held_too_long_is_abandoned(self):
        pid = os.getpid()
        self.entry('held', str(pid), pid, self.born(pid), since=int(time.time()) - 130)
        waiter = self.acquire('a', 'A', EXILE_BUILD_SLOTS='1', EXILE_BUILD_SLOT_MAX_HOLD='120')
        self.assertIn('build-slot: left held a slot for 2 min; counting it as abandoned.', self.got(waiter))
        self.assertEqual(len(self.names('held')), 1)

    def test_giving_up_says_who_builds(self):
        self.got(self.acquire('a', 'A'))
        waiter = self.acquire('b', 'B', EXILE_BUILD_SLOTS='1', EXILE_BUILD_SLOT_WAIT='2')
        self.assertEqual(waiter.wait(SOON), 1)
        self.assertIn(f'build-slot: gave up on b after 2s; building:\n  a, 0 min, in {self.tmp}/A\n'
                      'Run it again when those have finished.\n', waiter.log.read_text())
        self.assertEqual(self.names('queue'), [])

    def test_a_cancelled_wait_leaves_the_queue(self):
        self.got(self.acquire('a', 'A'))
        waiter = self.acquire('b', 'B', EXILE_BUILD_SLOTS='1')
        self.waits(waiter, 'for a free slot', 0)
        waiter.send_signal(signal.SIGTERM)
        self.assertEqual(waiter.wait(SOON), 1)
        self.assertEqual(self.names('queue'), [])

    def test_a_lock_left_behind_goes_after_its_30_seconds(self):
        self.entry('held', '1', 1, 'Wed Dec 2 10:00:00 2020')
        lock = self.queue / 'lock'
        lock.mkdir()
        os.utime(lock, (time.time() - 60,) * 2)
        self.got(self.acquire('a', 'A'))
        self.assertFalse(lock.exists())

    def test_a_failed_ps_frees_nothing(self):
        self.got(self.acquire('a', 'A'))
        (self.tmp / 'bin').mkdir()
        (self.tmp / 'bin/ps').write_text('#!/bin/sh\nexit 1\n')
        (self.tmp / 'bin/ps').chmod(0o755)
        self.call('status', PATH=f'{self.tmp}/bin:{os.environ["PATH"]}')
        self.assertEqual(len(self.names('held')), 1)

    def test_a_waiting_pass_starts_one_ps_and_one_sleep(self):
        """What a wait costs, counted by commands on the PATH: eight waiting builds once kept the Mac's cores busy."""
        self.got(self.acquire('a', 'A'))
        bin_, calls = self.tmp / 'bin', self.tmp / 'calls'
        bin_.mkdir()
        for tool in ('ps', 'sleep', 'sed', 'tr', 'date', 'stat', 'ls', 'wc', 'mkdir', 'rmdir'):
            real = subprocess.run(['which', tool], capture_output=True, text=True).stdout.strip()
            (bin_ / tool).write_text(f'#!/bin/sh\necho {tool} >> {calls}\nexec {real} "$@"\n')
            (bin_ / tool).chmod(0o755)
        waiter = self.acquire('b', 'B', EXILE_BUILD_SLOTS='1', PATH=f'{bin_}:{os.environ["PATH"]}')
        self.waits(waiter, 'for a free slot', 0)
        calls.write_text('')
        time.sleep(12)
        made = calls.read_text().split()
        self.assertEqual(set(made), {'ps', 'sleep'})
        self.assertLessEqual(len(made), 14)

    def test_a_waiter_starts_within_about_five_seconds(self):
        owner = self.owner()
        self.got(self.acquire('a', 'A', owner))
        waiter = self.acquire('b', 'B', EXILE_BUILD_SLOTS='1')
        self.waits(waiter, 'for a free slot', 0)
        self.call('release', owner.pid)
        freed = time.time()
        self.got(waiter)
        self.assertLess(time.time() - freed, 10)  # a pass waits four at most; the rest is a loaded machine

    def test_usage(self):
        self.assertEqual(self.call('what').returncode, 2)
        self.assertEqual(self.call('release', 1).returncode, 0)


if __name__ == '__main__':
    unittest.main()
