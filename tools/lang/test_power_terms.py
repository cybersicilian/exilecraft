"""Regressions for presentation-only wording. Run with unittest discover -s tools/lang."""
import json
import unittest

import power_terms
import power_words


class PowerTermsTest(unittest.TestCase):
    def test_names(self):
        for name, expected in [
                ("Redstone Lamp", "Test Lamp"), ("Redstone Dust", "Cinnabar Dust"), ("Dense Redstone Ore", "Dense Cinnabar Ore"),
                ("_Redstone Link_", "_Signal Link_"), ("REDSTONE RELAY", "SIGNAL RELAY"),
                ("Requires a redstone signal", "Requires power"),
                ("Redstone Control: %1$s", "Power Control: %1$s"),
                ("§cRedstone Wire", "§cSignal Wire")]:
            with self.subTest(name=name):
                self.assertEqual(power_words.rewrite(name), expected)
                self.assertEqual(power_words.rewrite(expected), expected)

    def test_markup(self):
        for text, expected in [
                ("<link;redstone_wiring;Redstone Wires;coil>", "<link;redstone_wiring;Signal Wires;coil>"),
                ("[Redstone Card](redstone_card.md)", "[Signal Card](redstone_card.md)"),
                ("$(l:mana/redstone_spreader)Redstone Dust$(/l)", "$(l:mana/redstone_spreader)Cinnabar Dust$(/l)"),
                ('<ItemLink id="redstone_card" />', '<ItemLink id="redstone_card" />')]:
            self.assertEqual(power_words.rewrite(text), expected)

    def test_book(self):
        page = {"icon": "minecraft:redstone", "anchor": "redstone", "title": "Redstone Torch",
                "text": "Use a redstone torch.", "recipe": "mod:redstone_torch"}
        output = power_terms.book("entry.json", json.dumps(page), power_words.rewrite)
        self.assertEqual(json.loads(output), dict(page, title="Signal Torch", text="Use a signal torch."))

    def test_vanilla(self):
        labels = power_words.HAND["minecraft"]
        self.assertEqual(labels["block.minecraft.redstone_block"], "Cinnabar Block")
        self.assertEqual(labels["advMode.mode.redstoneTriggered"], "Needs Power")
        self.assertEqual(labels["itemGroup.redstone"], "Signal Components")
        for entries in power_words.HAND.values():
            for value in entries.values():
                self.assertEqual(power_terms.prose(value), value)

    def test_english_fallback_in_translated_manual(self):
        source = "ativado com redstone\r\nRequires a redstone signal.\r\n"
        expected = "ativado com energia\r\nRequires power.\r\n"
        path = "assets/alexscaves/books/pt_br/abyssal_chasm/utilities.txt"
        self.assertEqual(power_terms.book(path, source, power_words.rewrite), expected)
        self.assertEqual(power_terms.book(path, expected, power_words.rewrite), expected)
