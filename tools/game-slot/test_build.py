#!/usr/bin/env python3
"""Tests of build.py with a stand-in gradlew, on a queue folder of their own: python3 tools/game-slot/test_build.py"""
import os
import pathlib
import signal
import subprocess
import sys
import tempfile
import time
import unittest

import build

HERE = pathlib.Path(__file__).resolve().parent
SOON = 60  # seconds; a loaded Mac is slow

GRADLEW = '''#!/bin/sh
echo "$@" >> runs
while [ -f hold ]; do sleep 0.05; done
echo "owner $EXILE_BUILD_SLOT_OWNER"
[ -f "$XDG_CACHE_HOME/exile-build-slots/held/$EXILE_BUILD_SLOT_OWNER" ] && echo "holds the slot"
echo BUILD FAILED
exit 3
'''


class MergeTest(unittest.TestCase):
    def merged(self, *requests):
        return build.merge([build.parse(r.split()) for r in requests])

    def test_tasks_once_each(self):
        self.assertEqual(self.merged(':a:build', 'a:build :b:build', ':b:build buildMods'),
                         [':a:build', ':b:build', 'buildMods'])

    def test_filters_add_up_and_a_whole_task_wins(self):
        self.assertEqual(self.merged(':a:test --tests X', ':a:test --tests=Y --tests X'),
                         [':a:test', '--tests', 'X', '--tests', 'Y'])
        self.assertEqual(self.merged(':a:test --tests X', ':a:test'), [':a:test'])
        self.assertEqual(self.merged(':a:test --tests X', ':a:build'), [':a:test', ':a:build'])
        self.assertEqual(self.merged(':a:test --tests X', ':b:build'), [':a:test', '--tests', 'X', ':b:build'])

    def test_left_out_only_when_all_leave_it_out(self):
        self.assertEqual(self.merged(':a:build -x test', ':b:build -x test'), [':a:build', ':b:build', '-x', 'test'])
        self.assertEqual(self.merged(':a:build -x test', ':b:build'), [':a:build', ':b:build'])

    def test_a_bare_task_in_a_module_is_its_own(self):
        self.assertEqual(build.parse(['test'], 'exile-rules')['tasks'], [(':exile-rules:test', [])])

    def test_what_does_not_fold(self):
        for args in (['runClient'], [':a:runGameTestServer'], [':a:build', '-PwithMagic'], ['--tests', 'X'], []):
            with self.assertRaises(SystemExit):
                build.parse(args)


class BuildTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.tmp = pathlib.Path(tmp.name).resolve()
        self.root = self.tmp / 'A'
        (self.root / 'mods/m').mkdir(parents=True)
        (self.root / 'pack').mkdir()
        (self.root / 'pack/pack.toml').touch()
        (self.root / 'gradlew').write_text(GRADLEW)
        (self.root / 'gradlew').chmod(0o755)
        kept = {k: v for k, v in os.environ.items() if not k.startswith('EXILE_')}
        self.env = {**kept, 'XDG_CACHE_HOME': str(self.tmp), 'EXILE_BUILD_GATHER': '0'}
        self.blocker = subprocess.Popen(['sleep', '600'])
        self.addCleanup(lambda: (self.blocker.kill(), self.blocker.wait()))
        self.addCleanup(self.stop_runner)

    def build_dir(self):
        return next((self.tmp / 'exile-build-slots/rolling').iterdir())

    def runner(self):
        f = self.build_dir() / 'runner'
        return int(f.read_text()) if f.exists() else None

    def stop_runner(self):
        (self.root / 'hold').unlink(missing_ok=True)
        try:
            os.kill(self.runner(), signal.SIGTERM)
        except (StopIteration, FileNotFoundError, TypeError, ProcessLookupError):
            pass

    def slot(self, *args):
        subprocess.run(['bash', HERE / 'build-slot.sh', *map(str, args)], cwd=self.root, env=self.env, check=True,
                       capture_output=True)

    def ask(self, name, *args, below='.'):
        log = self.tmp / f'{name}.log'
        with open(log, 'w') as out:
            p = subprocess.Popen([sys.executable, HERE / 'build.py', *args], cwd=self.root / below, env=self.env,
                                 stdout=out, stderr=subprocess.STDOUT)
        p.log = log
        self.addCleanup(lambda: (p.terminate(), p.wait()))
        return p

    def says(self, p, text):
        end = time.time() + SOON
        while text not in p.log.read_text():
            self.assertLess(time.time(), end, p.log.read_text())
            time.sleep(0.05)

    def until(self, check):
        end = time.time() + SOON
        while not check():
            self.assertLess(time.time(), end)
            time.sleep(0.05)

    def runs(self):
        return (self.root / 'runs').read_text().splitlines()

    def test_all_that_waits_is_one_pass_of_one_build(self):
        self.slot('acquire', 'running', self.blocker.pid)
        a = self.ask('a', ':m:build')
        b = self.ask('b', 'test', '--tests', 'X', below='mods/m')
        c = self.ask('c', ':n:build')
        for p in (a, b, c):
            self.says(p, 'asked of the rolling build here')
        runner = self.runner()
        self.assertTrue(all(f'runner pid {runner})' in p.log.read_text() for p in (a, b, c)))
        self.assertFalse((self.root / 'runs').exists())
        self.slot('release', self.blocker.pid)
        for p in (a, b, c):
            self.assertEqual(p.wait(SOON), 3, p.log.read_text())
            self.assertIn(f'owner {runner}\nholds the slot\nBUILD FAILED', p.log.read_text())
        self.assertEqual(len(self.runs()), 1)
        self.assertEqual(set(self.runs()[0].split()),
                         {'--console=plain', '--continue', ':m:build', ':m:test', ':n:build'})
        self.until(lambda: self.runner() is None)
        self.assertEqual(list((self.tmp / 'exile-build-slots/held').iterdir()), [])

    def test_what_comes_in_during_a_pass_rolls_into_the_next(self):
        (self.root / 'hold').touch()
        a = self.ask('a', ':m:build')
        self.until(lambda: (self.root / 'runs').exists())
        runner = self.runner()
        b = self.ask('b', ':n:build')
        c = self.ask('c', ':m:build')
        for p in (b, c):
            self.says(p, f'runner pid {runner})')
        (self.root / 'hold').unlink()
        for p in (a, b, c):
            self.assertEqual(p.wait(SOON), 3, p.log.read_text())
        self.assertEqual(self.runs(), ['--console=plain --continue :m:build',
                                       '--console=plain --continue :n:build :m:build'])
        self.until(lambda: self.runner() is None)

    def test_a_caller_that_goes_does_not_stop_the_build(self):
        self.slot('acquire', 'running', self.blocker.pid)
        a = self.ask('a', ':m:build')
        b = self.ask('b', ':n:build')
        for p in (a, b):
            self.says(p, 'asked of the rolling build here')
        a.terminate()
        a.wait(SOON)
        self.slot('release', self.blocker.pid)
        self.assertEqual(b.wait(SOON), 3)
        self.assertEqual(self.runs(), ['--console=plain --continue :n:build'])

    def test_when_the_runner_dies_a_caller_starts_another(self):
        self.slot('acquire', 'running', self.blocker.pid)
        a = self.ask('a', ':m:build')
        self.says(a, 'asked of the rolling build here')
        first = self.runner()
        os.kill(first, signal.SIGTERM)
        self.says(a, 'the runner stopped before running this; asked again')
        self.assertNotEqual(self.runner(), first)
        self.slot('release', self.blocker.pid)
        self.assertEqual(a.wait(SOON), 3, a.log.read_text())
        self.assertEqual(self.runs(), ['--console=plain --continue :m:build'])


if __name__ == '__main__':
    unittest.main()
