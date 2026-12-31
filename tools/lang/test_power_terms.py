"""Regressions for presentation-only wording. Run with unittest discover -s tools/lang."""
import json
import unittest

import power_terms
import power_words


class PowerTermsTest(unittest.TestCase):
    def test_names(self):
        for name, expected in [
                ("Redstone Lamp", "Signal Lamp"), ("Redstone Dust", "Cinnabar Dust"), ("Dense Redstone Ore", "Dense Cinnabar Ore"),
                ("_Redstone Link_", "_Signal Link_"), ("REDSTONE RELAY", "SIGNAL RELAY"),
                ("Requires a redstone signal", "Requires a signal"),
                ("Redstone Control: %1$s", "Signal Control: %1$s"),
                ("§cRedstone Wire", "§cSignal Wire")]:
            with self.subTest(name=name):
                self.assertEqual(power_words.rewrite(name), expected)
                self.assertEqual(power_words.rewrite(expected), expected)

    def test_signal_and_energy(self):
        for text, expected in [
                ("Redstone Wire", "Signal Wire"), ("redstone conditions", "signal conditions"),
                ("Send a redstone pulse.", "Send a signal pulse."),
                ("It emits redstone.", "It emits a signal."),
                ("Powered by a redstone signal", "Powered by a signal"),
                ("The lever cut the comparator signal.", "The lever cut the output signal."),
                ("Measure signal strength", "Measure signal level"),
                ("Cinnabar Dust, Signal Wire and Energy Wire", "Cinnabar Dust, Signal Wire and Energy Wire")]:
            self.assertEqual(power_terms.display(text), expected)
            self.assertEqual(power_words.rewrite(text), expected)
            self.assertEqual(power_words.rewrite(expected), expected)

    def test_penalty_anchor_uses_the_dial(self):
        key = "block.createrailwaysnavigator.penalty_anchor.tooltip.behaviour2"
        self.assertTrue(power_words.stale_label("A _Comparator_ reads the resulting penalty.", key))
        label = power_words.HAND["createrailwaysnavigator"][key]
        self.assertIn("Wet Finger", label)
        self.assertIn("dial", label)
        self.assertFalse(power_words.stale_label(label, key))
        self.assertFalse(power_words.stale_label("Harrier's Repeater"))
        self.assertFalse(power_words.stale_label("minecraft:comparator"))

    def test_local_translation_does_not_hide_a_stale_jar(self):
        shipped = {"ore": "Redstone Resource Node", "control": "Use a _Comparator_.",
                   "title": "Unrelated title", "safe": "Cinnabar Dust"}
        local = {"ore": "Cinnabar Resource Node", "control": "Read the dial.",
                 "title": "Other title", "safe": "Cinnabar Dust"}
        out, issues = power_words.language_overlay("example", shipped, local)
        self.assertEqual(out, {"ore": local["ore"], "control": local["control"]})
        self.assertEqual(issues, [])
        self.assertEqual(power_words.language_overlay("example", local, local), ({}, []))
        _, issues = power_words.language_overlay("example", shipped, {})
        self.assertEqual(issues, ["example control: Use a _Comparator_."])

    def test_markup(self):
        for text, expected in [
                ("<link;redstone_wiring;Redstone Wires;coil>", "<link;redstone_wiring;Signal Wires;coil>"),
                ("[Redstone Control](redstone_control.md)", "[Signal Control](redstone_control.md)"),
                ("$(l:guide/redstone_signal)Redstone Signal$(/l)", "$(l:guide/redstone_signal)Signal$(/l)"),
                ("mod:redstone_control", "mod:redstone_control"),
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
        expected = "ativado com energia\r\nRequires a signal.\r\n"
        path = "assets/alexscaves/books/pt_br/abyssal_chasm/utilities.txt"
        self.assertEqual(power_terms.book(path, source, power_words.rewrite), expected)
        self.assertEqual(power_terms.book(path, expected, power_words.rewrite), expected)
