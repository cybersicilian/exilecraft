import json
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import roadside_trial as trial


class RoadsideTrial(unittest.TestCase):
    def test_exclusion_preserves_grid_and_every_other_set(self):
        with TemporaryDirectory() as scratch:
            out = Path(scratch) / "trial"
            trial.stage(out)
            with self.assertRaises(FileExistsError):
                trial.stage(out)
            name = trial.SETS / "wayworks_camps.json"
            self.assertEqual([name], [p.relative_to(out) for p in out.rglob("*.json")])
            changes = json.loads((out / name).read_text())
            self.assertEqual(changes["placement"].pop("exclusion_zone"),
                             {"chunk_count": 8, "other_set": "exile_wilderness:wayworks_towers"})
            self.assertEqual(changes, json.loads((trial.DATA / name).read_text()))

    def test_square_edge_and_multiple_towers_count_once(self):
        r = trial.summarize([(trial.CAMP, -8, 8), (trial.CAMP, 9, 0),
                             (trial.TOWER, 0, 0), (trial.TOWER, -1, 1)])
        self.assertEqual((2, 2, 1), (r["camps"], r["towers"], r["near_tower"]))
        self.assertEqual([[-120, 136]], r["camp_centres_xz"])

    def test_matching_walk_includes_ends_and_preserves_observations(self):
        base = dict(seed=27, route="Wake to town", length=1200, stops=[
            dict(id="a", at=150, kind="chest"), dict(id="b", at=350, kind="lesson")])
        full, quiet = trial.walk(base), trial.walk(dict(base, stops=[]))
        self.assertEqual([150, 200, 850], full["stretches"])
        self.assertEqual({"chest": 1, "lesson": 1}, full["kinds"])
        self.assertEqual(1200, trial.paired(full, quiet)["trial"]["longest_quiet"])
        for mismatch in (dict(quiet, seed=15), dict(quiet, route="town to Frontier")):
            with self.assertRaises(ValueError):
                trial.paired(full, mismatch)
        with self.assertRaises(ValueError):
            trial.walk(dict(base, stops=base["stops"][::-1]))


if __name__ == "__main__":
    unittest.main()
