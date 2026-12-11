import unittest
from pathlib import Path

from java_refs import Index, Source, problems

P = 'com.cybersicilian.demo'


def src(name: str, body: str, pkg: str = P) -> Source:
    return Source(Path(f'{name}.java'), f'package {pkg};\n' + body)


class JavaRefsTests(unittest.TestCase):
    def setUp(self):
        self.room = src('RoomType', 'public enum RoomType { WORKSHOP, TOLL_HOUSE; }\n')
        self.base = src('Base', 'public abstract class Base { protected static int shared() { return 1; } }\n')
        self.reward = src('Reward', 'public interface Reward { record Title(Rank r) { public enum Rank { LEAD } } }\n')

    def check(self, s: Source) -> list[str]:
        return problems(s, Index([self.room, self.base, self.reward, s]))

    def test_a_missing_enum_constant_is_reported(self):
        s = src('T', 'class T { Object a = RoomType.GATEHOUSE; Object b = RoomType.TOLL_HOUSE; }\n')
        self.assertEqual(len(self.check(s)), 1)
        self.assertIn('GATEHOUSE', self.check(s)[0])

    def test_enum_builtins_and_inherited_members_pass(self):
        s = src('T', 'class T extends Base { Object a = RoomType.values(); int b = T.shared(); }\n')
        self.assertEqual(self.check(s), [])

    def test_imports_of_missing_and_nested_classes(self):
        s = src('T', f'import {P}.Gone;\nimport {P}.Reward.Title.Rank;\nimport static {P}.RoomType.WORKSHOP;\n'
                     f'import static {P}.RoomType.SMELTERY;\nclass T {{}}\n', pkg='com.cybersicilian.other')
        out = self.check(s)
        self.assertEqual(len(out), 2, out)
        self.assertTrue(any('Gone' in o for o in out) and any('SMELTERY' in o for o in out))

    def test_outside_classes_and_strings_are_ignored(self):
        s = src('T', 'import java.util.List;\nclass T { Object a = List.nope(); String s = "RoomType.NOPE"; }\n')
        self.assertEqual(self.check(s), [])


if __name__ == '__main__':
    unittest.main()
