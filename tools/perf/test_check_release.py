"""Negative controls for the paired rehearsal. No real game or host."""
from dataclasses import replace
import unittest

from check_release import check_client, check_host
from playbench.study import summarize
from test_play import BUILD, fake

VERSION = "0.1.0-alpha.20261227.10"
SERVER = "2" * 64
PREFIX = "[12:00:01] [Server thread/INFO] [minecraft/DedicatedServer]: "
EMPTY = PREFIX + "There are 0 of a max of 8 players online:"
CONSOLE = ["[0.010s][info][gc,init] Version: 21.0.11 (release)",
           "[0.011s][info][gc,init] Heap Max Capacity: 8G",
           PREFIX + "Done (1.2s)! For help", EMPTY, EMPTY, "Serving " + SERVER,
           *([PREFIX + "Player joined the game", PREFIX + "Player left the game"] * 2),
           PREFIX + "ThreadedAnvilChunkStorage: All dimensions are saved"]


class PairedRehearsal(unittest.TestCase):
    def test_server(self):
        check_host(CONSOLE, SERVER)
        for i in range(len(CONSOLE)):
            with self.subTest(missing=i), self.assertRaises(ValueError):
                check_host(CONSOLE[:i] + CONSOLE[i+1:], SERVER)
        for bad in [CONSOLE * 2, CONSOLE + ["java.lang.OutOfMemoryError"],
                    [s.replace("8G", "12G") for s in CONSOLE],
                    [s.replace("are 0", "are 1") for s in CONSOLE]]:
            with self.assertRaises(ValueError):
                check_host(bad, SERVER)
        with self.assertRaises(ValueError):
            check_host(CONSOLE, "3"*64)

    def test_two_visits(self):
        reg, trace, physical, exercise = fake()
        reg = replace(reg, version=VERSION)
        trace.events["runtime"] = [(s.when, "21.0.11", "false") for s in trace.states]
        report = summarize(reg, trace, physical, exercise)
        result = check_client(report, VERSION, BUILD, SERVER)
        self.assertEqual(result["heapUsedPeakBytes"], [3100 << 20] * 2)
        for change in ({"heapMiB":8192}, {"profile":"STANDARD"}, {"version":"old"},
                       {"javaVersion":None}, {"comparable":False}, {"diagnostic":True},
                       {"context":dict(report["context"], world="integrated")}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                check_client(report | change, VERSION, BUILD, SERVER)
        with self.assertRaises(ValueError):
            check_client(report, VERSION, BUILD, BUILD)
        with self.assertRaises(ValueError):
            check_client(report, VERSION, SERVER, SERVER)
        report["phases"]["play2"]["fullCollections"] = 4
        with self.assertRaisesRegex(ValueError, "full GC"):
            check_client(report, VERSION, BUILD, SERVER)
