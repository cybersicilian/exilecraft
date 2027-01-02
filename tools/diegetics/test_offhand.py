"""Exercise the installed asset formats and the actual functions a tester runs."""
import json
from pathlib import Path
import unittest

HERE = Path(__file__).resolve().parent
MODS = HERE.parents[1] / "mods"
ASSETS = MODS / "exile-core/src/main/resources/assets"
FORGE = MODS / "exile-tinkers/src/main/resources/data/exile_tinkers/exile/forging"
FUNCTIONS = HERE / "pack/data/diegetics/function"


class OffhandTest(unittest.TestCase):
    def test_quench_and_forge_supply_safe_steel_work(self):
        steel = json.loads((FORGE / "metals/steel.json").read_text())
        anvils = json.loads((FORGE / "anvils.json").read_text())["anvils"]
        self.assertTrue(any(a.get("tier_from_metal") for a in anvils))
        anvil = 'tconstruct:tinkers_anvil{Material:"' + steel["material"] + '"}'
        for kit in ("forging", "process/quench"):
            with self.subTest(kit=kit):
                commands = (FUNCTIONS / f"{kit}.mcfunction").read_text().splitlines()
                if kit == "process/quench":
                    commands += (FUNCTIONS / "process/setup/quench.mcfunction").read_text().splitlines()
                items = {s.split()[2] for s in commands if s.startswith("give @s ")}
                self.assertTrue({"exile_tinkers:tongs", "alloyed:steel_ingot", "tconstruct:sledge_hammer"} <= items)
                blocks = [s.split()[4] for s in commands if s.startswith("setblock ")]
                self.assertIn(anvil, blocks)
                self.assertIn("minecraft:campfire[lit=true]", blocks)
                self.assertTrue(any(b.startswith("minecraft:water") for b in blocks))

    def test_both_hands_move_and_return_in_both_views(self):
        for verb in ("clamp", "tip_in", "quench"):
            for path in (ASSETS / f"exile/punchy/animations/work/{verb}.animation.json",
                         ASSETS / f"punchy_moves/animations/exile/work/{verb}.json"):
                with self.subTest(clip=path):
                    clip = json.loads(path.read_text())["animations"][f"exile.work.{verb}"]
                    for arm in ("left_arm", "right_arm"):
                        keys = clip["bones"][arm]["rotation"]
                        times = list(map(float, keys))
                        self.assertEqual(times, sorted(set(times)))
                        self.assertEqual(times[0], 0)
                        self.assertEqual(times[-1], clip["animation_length"])
                        poses = list(keys.values())
                        self.assertEqual(poses[0], [0, 0, 0])
                        self.assertEqual(poses[-1], poses[0])
                        self.assertGreaterEqual(len(set(map(tuple, poses[1:-1]))), 2)


if __name__ == "__main__":
    unittest.main()
