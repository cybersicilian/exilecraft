#!/usr/bin/env python3
"""Tests of game-slot.init.gradle's run-task wait (#1750) on stand-in projects: python3 tools/game-slot/test_run_order.py

Two Gradle builds outside the pack (no build slot, no real game slot) share one world folder, as two queued
runGameTestServer runs in one checkout do. Each project's run task wipes the world in a doFirst, as Frontier's does;
a stand-in game-slot.sh lets one run in at a time. The queued run must neither wipe the running one's world nor start
on what it left behind, and an init script loaded twice (installed plus -I) must wait once.
INIT_SCRIPT names another copy of the init script to test (the one before #1750 fails the first test)."""
import os
import pathlib
import subprocess
import tempfile
import time
import unittest

HERE = pathlib.Path(__file__).resolve().parent
INIT = pathlib.Path(os.environ.get('INIT_SCRIPT') or HERE / 'game-slot.init.gradle')
GRADLEW = HERE.parent.parent / 'gradlew'
SOON = 180  # seconds for a Gradle start on a loaded Mac

# Takes the one slot (a folder); the run gives it back when it ends, as a game JVM's exit does.
GAME_SLOT = '''#!/usr/bin/env bash
echo "wait $1" >> "$FX_LOG"
until mkdir "$FX_SLOT" 2>/dev/null; do sleep 0.1; done
'''

BUILD = '''
apply plugin: 'base'

class FixtureRunGameTask extends DefaultTask {
    @TaskAction
    void play() {
        def who = System.getenv('FX_WHO')
        def log = new File(System.getenv('FX_LOG'))
        def level = new File(System.getenv('FX_WORLD'), 'level.dat')
        log << "start ${who}${level.exists() ? ' on leftovers' : ''}\\n"
        level.parentFile.mkdirs()
        level.text = who
        // plays until the other run is queued (or FX_PLAY_MS runs out), then a moment more
        def until = System.currentTimeMillis() + Long.parseLong(System.getenv('FX_PLAY_MS'))
        while (log.readLines().count { it.startsWith('wait') } < 2 && System.currentTimeMillis() < until) {
            Thread.sleep(100)
        }
        Thread.sleep(500)
        log << "${level.exists() ? 'kept' : 'wiped'} ${who}\\n"
        level.parentFile.mkdirs()
        level.text = who // the world is saved on the way out
        new File(System.getenv('FX_SLOT')).deleteDir()
    }
}

tasks.register('runGameTestServer', FixtureRunGameTask)
tasks.matching { it.name == 'runGameTestServer' }.configureEach {
    doFirst { new File(System.getenv('FX_WORLD')).deleteDir() }
}
'''


@unittest.skipUnless(GRADLEW.is_file(), 'no gradlew beside the tools')
class RunOrderTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.tmp = pathlib.Path(tmp.name).resolve()
        slot = self.tmp / 'slot'
        slot.mkdir()
        # The stand-ins match the init script's hooks; the installed init script ignores them.
        text = INIT.read_text().replace("'net.neoforged.moddev'", "'base'") \
            .replace("'net.neoforged.moddevgradle.internal.RunGameTask'", "'FixtureRunGameTask'")
        self.init = slot / 'game-slot.init.gradle'
        self.init.write_text(text)
        (slot / 'game-slot.sh').write_text(GAME_SLOT)
        self.log = self.tmp / 'log'
        self.log.touch()

    def project(self, name):
        d = self.tmp / name
        d.mkdir()
        (d / 'settings.gradle').write_text(f"rootProject.name = '{name}'\n")
        (d / 'build.gradle').write_text(BUILD)
        return d

    def gradle(self, name, *init, play_ms=0):
        env = {k: v for k, v in os.environ.items() if not k.startswith('EXILE_')}
        env.update(FX_WHO=name, FX_LOG=str(self.log), FX_SLOT=str(self.tmp / 'held'),
                   FX_WORLD=str(self.tmp / 'world'), FX_PLAY_MS=str(play_ms))
        args = [a for i in init or [self.init] for a in ('-I', str(i))]
        proc = subprocess.Popen([str(GRADLEW), '--no-daemon', '-q', *args, 'runGameTestServer'], cwd=self.project(name),
                                env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        self.addCleanup(lambda: (proc.kill(), proc.communicate()))
        return proc

    def finish(self, proc):
        out, _ = proc.communicate(timeout=SOON)
        self.assertEqual(proc.returncode, 0, out + '\nlog:\n' + self.log.read_text())

    def lines(self):
        return self.log.read_text().splitlines()

    def test_queued_run_leaves_the_running_world_alone(self):
        first = self.gradle('a', play_ms=60_000)
        deadline = time.time() + SOON
        while 'start a' not in self.lines():
            self.assertLess(time.time(), deadline, 'the first run never started')
            time.sleep(0.2)
        second = self.gradle('b')
        self.finish(first)
        self.finish(second)
        self.assertEqual(self.lines(), ['wait :runGameTestServer', 'start a', 'wait :runGameTestServer', 'kept a',
                                        'start b', 'kept b'])

    def test_loaded_twice_waits_once(self):
        link = self.tmp / 'installed.gradle'
        link.symlink_to(self.init)
        self.finish(self.gradle('a', self.init, link))
        self.assertEqual(self.lines(), ['wait :runGameTestServer', 'start a', 'kept a'])


if __name__ == '__main__':
    unittest.main()
