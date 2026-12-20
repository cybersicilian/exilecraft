"""Unit tests for jfr_hot.py wrapper skipping. Run: python3 -I tools/perf/test_jfr_hot.py"""
import collections
import os
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import jfr_hot as j  # noqa: E402

SPECIES = ("com.example.species.DisguiseTickContext", "runQueuedTask")
SABLE = ("dev.ryanhcode.sable.SubLevelInclusiveLevelEntityGetter", "get")
CREATE = ("com.simibubi.create.Foo", "tick")
VANILLA = ("net.minecraft.world.level.Level", "getEntities")


def owners_of(stack):
    return {j.owner(c) for c, _ in j.strip_wrappers(stack)}


class WorkerTests(unittest.TestCase):
    @patch.object(j, "jfr_bin", return_value="jfr")
    @patch.object(j.subprocess, "Popen")
    def test_pool_workers_and_reject_incomplete_output(self, popen, _bin):
        proc = popen.return_value
        proc.wait.return_value = 0
        proc.stdout = "".join(
            f'jdk.ExecutionSample {{\n startTime = 11:11:0{i}\n sampledThread = "{name}"\n'
            '    net.minecraft.Foo.bar()\n}\n'
            for i, name in enumerate(["Worker-Main-2", "Server thread", "Worker-Main-5", "main"])
        ).splitlines()
        self.assertEqual([t for t, _ in j.samples("file", j.RENDER, 96, "Worker-Main-")],
                         ["11:11:00", "11:11:02"])
        self.assertEqual([t for t, _ in j.samples("file", j.RENDER, 96)], ["11:11:03"])
        proc.wait.return_value = proc.returncode = 1
        with self.assertRaises(j.subprocess.CalledProcessError):
            list(j.samples("file", j.RENDER, 96))


class WrapperTests(unittest.TestCase):
    def test_is_wrapper(self):
        self.assertTrue(j.is_wrapper(*SPECIES))
        self.assertTrue(j.is_wrapper(*SABLE))
        self.assertFalse(j.is_wrapper(*CREATE))
        self.assertFalse(j.is_wrapper("dev.ryanhcode.sable.Other", "get"))

    def test_species_wrapper_charges_inner_mod(self):
        # top first: create work called from inside Species' wrapper
        stack = [CREATE, SPECIES, ("net.minecraft.server.MinecraftServer", "run")]
        self.assertEqual(owners_of(stack), {"create", "minecraft"})

    def test_sable_wrapper_charges_vanilla(self):
        stack = [VANILLA, SABLE, ("net.minecraft.world.level.Foo", "x")]
        self.assertEqual(owners_of(stack), {"minecraft"})

    def test_only_wrapper_frames_kept_as_fallback(self):
        self.assertEqual(j.strip_wrappers([SABLE]), [SABLE])

    def test_wrapper_self_reported_via_main(self):
        # end-to-end through main() with a fake sample stream
        samples = [("11:00:00", [SPECIES, ("net.minecraft.server.MinecraftServer", "run")]),
                   ("11:00:01", [CREATE, SPECIES, ("net.minecraft.server.MinecraftServer", "run")])]
        j.samples = lambda *a, **k: iter(samples)
        import io, contextlib
        sys.argv = ["jfr_hot.py", "x.jfr", "--thread", "Server thread"]
        buf = io.StringIO()
        with contextlib.redirect_stdout(buf):
            j.main()
        out = buf.getvalue()
        self.assertNotIn("species", out.split("self (top of stack)")[0])
        self.assertIn("pass-through self", out)
        self.assertIn("50.0%  com.example.species.DisguiseTickContext.runQueuedTask", out)
        self.assertIn("create", out)


if __name__ == "__main__":
    unittest.main()
