import gzip
import json
import zlib
import tempfile
import unittest
from pathlib import Path

from read_capture import LIMIT, review


class CaptureTest(unittest.TestCase):
    def test_partial(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "partial.jsonl"
            view = dict(scene="game", alive=True, focused=True, hud=True, visit=1, world="remote")
            window = dict(view=view, elapsedUs=1_000_000, frames=30, worstUs=120_000, over100Ms=1, endMs=1500)
            rows = [dict(schema=1), dict(atMs=1000, gcMs=22, peakWorkingSetBytes=6_000_000_001),
                    window, dict(window, view=dict(view, focused=False), frames=1),
                    dict(window, view=dict(view, alive=False)), dict(window, view=dict(view, scene="menu")),
                    dict(window, view=dict(view, visit=2), frames=60),
                    dict(atMs=2700, gcMs=250, dropped=1)]
            path.write_bytes(b"".join(json.dumps(row).encode()+b"\n" for row in rows)+b'{"atM')
            r = review(path)
            self.assertEqual([v["fps"] for v in r["visits"]], [30, 60])
            self.assertEqual(r["visits"][0]["focusedSeconds"], 1)
            self.assertEqual(r["gcMsDuringCapture"], 228)
            self.assertEqual(r["largestSampleGapMs"], 1700)
            self.assertEqual(r["dropped"], 1)
            self.assertFalse(r["within6GB"])
            self.assertTrue(r["within6GiB"])
            self.assertNotIn("max_gpuSharedBytes", r)
            self.assertEqual(r["end"], "partial")

    def test_gzip(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "recording.jsonl.gz"
            header = b'{"schema":1}\n{"atMs":1000,"heapUsedBytes":321}\n'
            stream = zlib.compressobj(wbits=16 + zlib.MAX_WBITS)
            flushed = stream.compress(header) + stream.flush(zlib.Z_SYNC_FLUSH)
            path.write_bytes(flushed)
            self.assertEqual(review(path)["max_heapUsedBytes"], 321)
            self.assertEqual(review(path)["end"], "partial")
            finished = flushed + stream.compress(b'{"end":"shutdown"}\n') + stream.flush()
            path.write_bytes(finished)
            self.assertEqual(review(path)["end"], "shutdown")
            path.write_bytes(finished[:-4])
            self.assertEqual(review(path)["end"], "partial")
            for invalid in (finished + b"x", finished[:-8]+b"12345678", gzip.compress(b"x"*(LIMIT+1))):
                path.write_bytes(invalid)
                with self.assertRaises(ValueError):
                    review(path)

    def test_no_frames(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "early.jsonl"
            path.write_bytes(b'{"schema":1}\n{"end":"shutdown","frameError":true}\n')
            result = review(path)
            self.assertTrue(result["frameError"])
            self.assertEqual(result["visits"], [])
            self.assertEqual(result["samples"], 0)
            self.assertNotIn("within6GB", result)
