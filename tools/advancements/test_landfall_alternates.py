#!/usr/bin/env python3
"""Regression checks for Landfall's alternate routes and remaining guide prerequisites."""
import unittest

from walk import Player, load

PREFIX = "exile_core:landfall/"
ACT_ONE = "exile_frontier:tolling_ring/root"


class LandfallAlternates(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.advs, cls.tabs = load()

    def player_without(self, *guides):
        player = Player(self.advs, self.tabs)
        withheld = {PREFIX + guide for guide in guides}
        for advancement in self.advs:
            if advancement not in withheld:
                player.award_own(advancement)
        player.settle()
        return player

    def test_all_awarded_opens_act_one(self):
        self.assertTrue(self.player_without().has(ACT_ONE))

    def test_alternate_credit_leaves_named_guide_discoverable(self):
        for guide, route in (("bound", "route_first_tool"), ("hunt", "route_food"),
                             ("petals", "route_food"), ("glide", "route_gear_up")):
            with self.subTest(guide=guide):
                player = self.player_without(guide)
                self.assertTrue(player.has(PREFIX + route))
                self.assertFalse(player.has(ACT_ONE))
                self.assertEqual(PREFIX + guide, player.next())
                player.award_own(PREFIX + guide)
                player.settle()
                self.assertTrue(player.has(ACT_ONE))

    def test_wheel_alone_does_not_open_act_one(self):
        player = self.player_without("flour", "windmill")
        self.assertTrue(player.has(PREFIX + "turning"))
        self.assertFalse(player.has(ACT_ONE))
        self.assertEqual(PREFIX + "flour", player.next())
        for guide in ("flour", "windmill"):
            with self.subTest(guide=guide):
                alternative = self.player_without("flour", "windmill")
                alternative.award_own(PREFIX + guide)
                alternative.settle()
                self.assertTrue(alternative.has(ACT_ONE))


if __name__ == "__main__":
    unittest.main()
