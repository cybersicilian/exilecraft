"""Each turn of a process kit must build once, including exact diagonals."""
import re
import unittest

import gen_processes as kits


# Minecraft's rotation selectors include both endpoints. A reversed range crosses north.
TURN = re.compile(
    r"execute if entity @s\[y_rotation=(-?\d+)\.\.(-?\d+)\] "
    r"(?:unless entity @s\[y_rotation=(-?\d+)\] )?"
    r"rotated (-?\d+) 0 run function diegetics:process/setup/\w+(?: .*)?"
)


def matching_turns(lines, yaw):
    for start, stop, excluded, turn in lines:
        a, b = int(start), int(stop)
        inside = a <= yaw <= b if a < b else yaw >= a or yaw <= b
        if inside and (excluded is None or yaw != int(excluded)):
            yield int(turn)


class ProcessKitTest(unittest.TestCase):
    def test_builds_exactly_once_at_the_nearest_heading(self):
        for entry in ({"blocks": [{"at": [0, 0, 0], "block": "minecraft:furnace[facing=toward]"}]},
                      {"entities": [{"at": [0, 0, 0], "type": "minecraft:villager"}]}):
            generated = kits.kit("test:work", entry)
            commands = [line for line in generated["work.mcfunction"].splitlines()
                        if "run function diegetics:process/setup/" in line]
            self.assertEqual(len(commands), 4)
            turns = []
            for cmd in commands:
                match = TURN.fullmatch(cmd)
                self.assertIsNotNone(match, cmd)
                turns.append(match.groups())
            # Half-degree samples include the seams and both neighbouring sides.
            for twice in range(-360, 361):
                yaw = twice / 2
                expected = (0, 90, 180, -90)[int((yaw + 45) // 90) % 4]
                with self.subTest(yaw=yaw, kit=next(iter(entry))):
                    self.assertEqual(list(matching_turns(turns, yaw)), [expected])

    def test_supplies_are_given_once_outside_the_turns(self):
        generated = kits.kit("test:bundle", {"items": ["minecraft:paper 2"]})
        self.assertEqual(set(generated), {"bundle.mcfunction"})
        lines = generated["bundle.mcfunction"].splitlines()
        self.assertEqual([s for s in lines if s.startswith("give ")], ["give @s minecraft:paper 2"])
        self.assertFalse(any("run function" in s for s in lines))
