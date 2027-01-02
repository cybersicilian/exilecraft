import unittest
from balance import audit
from stock import ASSETS, compile_stock


class Pots(unittest.TestCase):
    def setUp(self):
        self.brick = "minecraft:brick"
        self.pot = "minecraft:decorated_pot"
        self.face = "test:inlaid_sherd"
        self.bills = {self.brick: {"Si": 1}, self.pot: {"Si": 4}, self.face: {"Si": 2, "Au": 1}}
        self.samples = {self.brick: [{"Si": 4}] * 4, self.face: [{"Si": 5, "Au": 1}] * 4}

    def errors(self, returns=None):
        return list(audit({"pot": {"type": "minecraft:crafting_decorated_pot"}}, self.bills,
                          {"minecraft:decorated_pot_ingredients": [self.brick, self.face]},
                          returns or {}, pots={"pot": self.samples}))

    def test_actual_face_replaces_brick(self):
        self.assertFalse(self.errors())
        self.assertTrue(self.errors({self.face: self.brick}))
        self.samples[self.face][3] = {"Si": 9, "Au": 1}
        self.assertTrue(self.errors())
        self.samples[self.face].pop()
        self.assertTrue(self.errors())
        del self.bills[self.face]
        self.assertEqual(self.errors()[0][2], "missing")

    def test_vanilla_sherds(self):
        bills = compile_stock(ASSETS)
        faces = [k for k in bills if k.startswith("minecraft:") and k.endswith("_pottery_sherd")]
        self.assertEqual(len(faces), 23)
        for face in faces:
            self.assertEqual(bills[face], bills[self.brick])
        self.assertEqual(bills[self.pot], {s: str(4 * int(n)) for s, n in bills[self.brick].items()})
