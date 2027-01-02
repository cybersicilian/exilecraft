"""Pack staging and boot regression tests with temporary artifacts and stub processes."""
import contextlib
import io
import hashlib
import os
import shutil
import runpy
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

TOOLS = Path(__file__).resolve().parent
ARTIFACTS = runpy.run_path(str(TOOLS / "pack-artifacts.py"))
BOOT = TOOLS / "boot-check.py"


def jar(path):
    path.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(path, "w") as output:
        output.writestr("fixture.bin", b"x" * 110_000)


class ArtifactsTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        (self.root / "settings.gradle").write_text("mod('exile-core')\nmod('exile-earlywindow')\nmod('exile-lens')\n")
        for project in ("exile-core", "exile-earlywindow", "exile-lens", "oritech"):
            mod = self.root / "mods" / project
            mod_id = project.replace("-", "_")
            jar(mod / "dist" / f"{mod_id}.jar")
            (mod / "gradle.properties").write_text(f"mod_id={mod_id}\n")
        oritech = self.root / "mods/oritech"
        (oritech / "gradle.properties").write_text("mod_id=oritech\nversion=1.2.15\nminecraft_version=1.21.1\n")
        self.fork = oritech / "neoforge/build/libs/oritech-neoforge-1.21.1-1.2.15.jar"
        jar(self.fork)
        with ZipFile(self.fork, "a") as output:
            output.writestr("rearth/oritech/api/laser/BeamOutlet.class", b"outlet")
        self.tide = self.root / "mods/tide"
        self.tide.mkdir()
        (self.tide / "build.gradle.kts").write_text('        modVersion = "2.1.1"\n')
        self.tide_jar = self.tide / "versions/1.21.1-neoforge/build/libs/tide-neoforge-1.21.1-2.1.1.jar"
        jar(self.tide_jar)
        jar(self.tide_jar.with_name("tide-neoforge-1.21.1-stale.jar"))
        jar(self.root / "mods/exile-core/dist/exile_core-sources.jar")

    def test_release_and_installed_staging_have_same_jars_and_bytes(self):
        installed, release = self.root / "instance/mods", self.root / "release"
        jar(installed / "user.jar")
        jar(installed / "old.jar")
        (installed / ".exile-ours").write_text("old.jar\n")
        names = ARTIFACTS["stage"](self.root, installed, "full", True)
        self.assertEqual(names, ARTIFACTS["stage"](self.root, release, "full", False))
        self.assertEqual(set(names), {"exile_core.jar", "exile_earlywindow.jar", self.tide_jar.name, self.fork.name})
        self.assertFalse((release / ".exile-ours").exists())
        self.assertFalse((installed / "old.jar").exists())
        self.assertTrue((installed / "user.jar").exists())
        for name in names:
            self.assertEqual((installed / name).read_bytes(), (release / name).read_bytes())

    def test_only_the_previous_pack_pin_is_replaced(self):
        installed = self.root / "instance"
        old = installed / ARTIFACTS["OLD_ORITECH"]
        jar(old)
        with self.assertRaisesRegex(ValueError, "Unrecognized Oritech jar"):
            ARTIFACTS["stage"](self.root, installed, "full", True)
        self.assertTrue(old.exists())
        self.assertFalse((installed / self.fork.name).exists())
        from unittest.mock import patch
        with patch.dict(ARTIFACTS["stage"].__globals__, OLD_ORITECH_SHA512=hashlib.sha512(old.read_bytes()).hexdigest()):
            ARTIFACTS["stage"](self.root, installed, "full", True)
        self.assertEqual(list(installed.glob("oritech-*.jar")), [installed / self.fork.name])
        self.assertEqual((installed / self.fork.name).read_bytes(), self.fork.read_bytes())
        ARTIFACTS["stage"](self.root, installed, "full", True)

    def test_invalid_tide_leaves_existing_install_until_diagnostic_selected(self):
        self.tide_jar.write_bytes(b"bad jar")
        installed = self.root / "instance"
        jar(installed / "old.jar")
        (installed / ".exile-ours").write_text("old.jar\n")
        with self.assertRaisesRegex(ValueError, "missing or invalid pack JARs"):
            ARTIFACTS["stage"](self.root, installed, "full", True)
        self.assertTrue((installed / "old.jar").exists())
        with contextlib.redirect_stderr(io.StringIO()):
            names = ARTIFACTS["stage"](self.root, installed, "partial", True)
        self.assertEqual(names, ["exile_core.jar", "exile_earlywindow.jar", self.fork.name])
        self.assertEqual(ARTIFACTS["stage"](self.root, installed, "none", True), [])
        self.assertEqual(list(installed.glob("*.jar")), [])

    def test_duplicate_names_and_invalid_ownership_rejected(self):
        properties = self.root / "mods/exile-earlywindow/gradle.properties"
        properties.write_text("mod_id=exile_core\n")
        with self.assertRaisesRegex(ValueError, "same packaged JAR name"):
            ARTIFACTS["stage"](self.root, self.root / "release", "full", False)
        (self.root / ".exile-ours").write_text("../private.jar\n")
        with self.assertRaisesRegex(ValueError, "invalid JAR name"):
            ARTIFACTS["stage"](self.root, self.root, "none", True)

    def test_host_only_jars_split_from_shared(self):
        # Exile Writer (it installs the writer's Claude adapter, #3465) ships to the world's host only.
        (self.root / "settings.gradle").write_text(
            "mod('exile-core')\nmod('exile-writer')    // host-only\nmod('exile-lens')\n")
        writer = self.root / "mods/exile-writer"
        jar(writer / "dist/exile_writer.jar")
        (writer / "gradle.properties").write_text("mod_id=exile_writer\n")
        shared = {jar.name for jar in ARTIFACTS["packaged_jars"](self.root, "shared")}
        host = [jar.name for jar in ARTIFACTS["packaged_jars"](self.root, "host")]
        every = {jar.name for jar in ARTIFACTS["packaged_jars"](self.root)}
        self.assertEqual(shared, {"exile_core.jar", self.tide_jar.name, self.fork.name})
        self.assertEqual(host, ["exile_writer.jar"])
        self.assertEqual(every, shared | set(host))
        installed = self.root / "instance/mods"
        ARTIFACTS["stage"](self.root, installed, "full", True, "all")
        self.assertTrue((installed / "exile_writer.jar").exists())
        ARTIFACTS["stage"](self.root, installed, "full", True, "shared")
        self.assertFalse((installed / "exile_writer.jar").exists())

    @unittest.skipUnless(shutil.which("rsync"), "pack shell entry points require rsync")
    def test_combined_boot_stages_same_jars_and_stops_before_client_on_failure(self):
        tools = self.root / "pack/tools"
        tools.mkdir(parents=True)
        for name in ("pack-artifacts.py", "boot-check.py", "boot-test.sh", "boot-client.sh"):
            shutil.copy2(TOOLS / name, tools / name)
        (self.root / "pack/pack.toml").write_text('neoforge = "fixture"\n')
        slot = self.root / "tools/game-slot/game-slot.sh"
        slot.parent.mkdir(parents=True)
        slot.write_text("#!/bin/sh\nexit 0\n")
        slot.chmod(0o755)
        run = self.root / "run"
        server, client = run / "server", run / "client"
        server.mkdir(parents=True)
        jar(client / "mods/dependency.jar")
        jar(server / "mods/dependency.jar")
        jar(server / "mods-skipped/old.jar")
        (server / "mods/.exile-ours").write_text("old.jar\n")
        run_server = server / "run.sh"
        run_server.write_text("#!/bin/sh\nexit 0\n")
        run_server.chmod(0o755)
        run_env = dict(os.environ, PACK_RUN=str(run), BOOT_OURS="1", BOOT_NO_INSTALL="1",
                       BOOT_CLIENT="1", BOOT_TIMEOUT="2", BOOT_CLIENT_TIMEOUT="2",
                       BOOT_CLIENT_CMD="echo Sound engine started > logs/latest.log", BOOT_SKIP="",
                       BOOT_TIMING="0")
        cmd = ["bash", tools / "boot-test.sh"]
        failed = subprocess.run(cmd, env=run_env, text=True, capture_output=True, timeout=8)
        self.assertNotEqual(failed.returncode, 0)
        self.assertIn("Server: exited (0)", failed.stdout)
        self.assertFalse((run / "client-test").exists())
        run_server.write_text("#!/bin/sh\necho 'Done (1.0s)! For help'\nread command\n[ \"$command\" = list ] || exit 1\necho 'There are 0 of a max of 20 players online:'\nread command\n[ \"$command\" = stop ]\n")
        ready = subprocess.run(cmd, env=run_env, text=True, capture_output=True, timeout=8)
        self.assertEqual(ready.returncode, 0, ready.stdout + ready.stderr)
        self.assertIn("Client: ready", ready.stdout)
        local = (server / "mods/.exile-ours").read_text()
        client_mods = run / "client-test/mods"
        self.assertEqual(local, (client_mods / ".exile-ours").read_text())
        self.assertFalse((server / "mods/old.jar").exists())
        for name in local.splitlines():
            self.assertEqual((server / "mods" / name).read_bytes(), (client_mods / name).read_bytes())

    def tide_build(self, before, build_exit, restore_exit=0, switch_exit=0):
        state = self.tide / "stonecutter.gradle.kts"
        state.write_text(f'stonecutter active "{before}"\n')
        gradle = self.tide / "gradlew"
        gradle.write_text(f"""#!/usr/bin/env bash
printf '%s\n' "$1" >> tasks
case "$1" in
  "Set active project to 1.21.1-neoforge")
    echo 'stonecutter active "1.21.1-neoforge"' > stonecutter.gradle.kts
    exit {switch_exit} ;;
  *:build) exit {build_exit} ;;
  "Reset active project")
    if [ {restore_exit} -eq 0 ]; then
      echo 'stonecutter active "1.21.1-fabric"' > stonecutter.gradle.kts
    fi
    exit {restore_exit} ;;
  "Set active project to "*)
    printf 'stonecutter active "%s"\n' "${{1##* }}" > stonecutter.gradle.kts ;;
esac
""")
        gradle.chmod(0o755)
        with contextlib.redirect_stderr(io.StringIO()):
            status = ARTIFACTS["build_tide"](self.tide)
        return status, state.read_text().strip(), (self.tide / "tasks").read_text().splitlines()

    def test_tide_build_failure_restores_default_and_preserves_exit(self):
        status, state, tasks = self.tide_build("1.21.1-fabric", 37)
        self.assertEqual((status, state), (37, 'stonecutter active "1.21.1-fabric"'))
        self.assertEqual(tasks[-2:], [":1.21.1-neoforge:build", "Reset active project"])

    def test_tide_switch_failure_restores_and_preserves_exit(self):
        status, state, tasks = self.tide_build("1.21.1-fabric", 37, switch_exit=35)
        self.assertEqual((status, state), (35, 'stonecutter active "1.21.1-fabric"'))
        self.assertEqual(tasks[-1], "Reset active project")
        self.assertNotIn(":1.21.1-neoforge:build", tasks)

    def test_tide_restore_failure_is_returned_after_successful_build(self):
        status, _, _ = self.tide_build("1.21.1-fabric", 0, restore_exit=44)
        self.assertEqual(status, 44)

    def test_tide_build_status_wins_over_restore_failure(self):
        status, _, _ = self.tide_build("1.21.1-fabric", 37, restore_exit=44)
        self.assertEqual(status, 37)

    def test_tide_restores_the_actual_previous_target(self):
        status, state, tasks = self.tide_build("1.20.1-fabric", 0)
        self.assertEqual((status, state), (0, 'stonecutter active "1.20.1-fabric"'))
        self.assertEqual(tasks[-1], "Set active project to 1.20.1-fabric")


class BootTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        (self.root / "logs").mkdir()
        (self.root / "crash-reports").mkdir()

    def run_server(self, body, timeout=2, *args):
        run = self.root / "run.sh"
        run.write_text("#!/usr/bin/env bash\n" + body)
        run.chmod(0o755)
        return self.boot("server", timeout, *args)

    def boot(self, side, timeout, *args):
        return subprocess.run([sys.executable, BOOT, side, self.root, "--timeout", str(timeout), *args],
                              text=True, capture_output=True, timeout=8)

    def test_server_ready_requires_clean_shutdown(self):
        result = self.run_server("""echo 'Done (1.0s)! For help, type "help"'
read -r command
test "$command" = stop
""")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("Server: ready", (self.root / "boot-summary.txt").read_text())

    def test_list_probe_must_answer_before_stop(self):
        result = self.run_server("""echo 'Done (1.0s)! For help'
read -r command
test "$command" = list || exit 2
read -r command
""", 0.5, "--probe-ready")
        self.assertIn("timeout before readiness", result.stdout)
        self.assertNotIn("Sent stop", result.stdout)

    def test_zero_exit_before_ready_fails(self):
        result = self.run_server("exit 0\n")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("exited (0)", result.stdout)

    def test_nonzero_exit_after_ready_fails(self):
        result = self.run_server("echo 'Done (1.0s)! For help'\nread -r command\nexit 17\n")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("exited (17)", result.stdout)

    def test_ready_timeout_fails(self):
        result = self.run_server("exec sleep 30\n", timeout=0.25)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("timeout before readiness", result.stdout)

    def test_server_crash_fails(self):
        result = self.run_server("echo 'This crash report has been saved to: crash-reports/crash-1'\n"
                                 "exec sleep 30\n")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Server: crash", result.stdout)

    def test_client_ignores_old_crashes_and_waits_for_generated_log(self):
        (self.root / "crash-reports/crash-old").touch()
        result = self.boot("client", 2, "--client-command", "echo Sound engine started > logs/latest.log")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("Client: ready", result.stdout)

    def test_client_does_not_reuse_old_ready_log(self):
        (self.root / "logs/latest.log").write_text("Sound engine started\n")
        result = self.boot("client", 2, "--client-command", "exit 0")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Client: exited (0)", result.stdout)


if __name__ == "__main__":
    unittest.main()
