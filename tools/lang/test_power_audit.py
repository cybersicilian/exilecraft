"""Prevent reintroducing retired instructions while preserving game references."""
import unittest

import power_audit as audit


class AuditTest(unittest.TestCase):
    def test_retired(self):
        for line in ("Redstone", "§cRedstone Dust", "A _redstone_ signal", "Use a comparator here.",
                     "Point a repeater from that receiver.", "Point the **repeater** into the block.",
                     "Insert a Repeater", "Use Cinnabar Wire.", "[Redstone](redstone.md)",
                     "[[signal|Redstone]]", "signal signal", "Lay dust as wire"):
            with self.subTest(line=line):
                self.assertTrue(audit.stale(line))

    def test_current(self):
        for line in ("A Signal Wire carries a pulse. Energy Wire carries FE.", "Cinnabar Dust",
                     "Point a Repeater at the target.", "[[create:redstone_link|Signal Links]]",
                     "Harrier’s Repeater", "Mechanical Repeater Modifier", "Take Test Lamp",
                     "minecraft:comparator", "control.redstone", "setting.redstone", "#c:dusts/redstone", "icon-redstone-7.png",
                     "See [Signal](books/redstone/guide.md)", "$(l:parts/comparator)Threshold Switch$(/l)"):
            with self.subTest(line=line):
                self.assertFalse(audit.stale(line))

    def test_page(self):
        labels = audit.labels('<style>.redstone{}</style><script>const test = "redstone"</script>'
                              '<a href="redstone.html">Signal</a><img src="redstone.png" alt="Redstone">'
                              '<div aria-label="Comparator">Red<b>stone</b> Dust</div>')
        self.assertEqual([hit for label in labels if (hit := audit.stale(label))],
                         ["Redstone", "Comparator", "Redstone"])

    def test_keys_and_resources_are_not_copy(self):
        labels = list(audit.strings({"redstone": "Signal", "tip": [{"id": "redstone", "text": "Redstone"}]}))
        self.assertEqual(labels, ["Signal", "Redstone"])


if __name__ == "__main__":
    unittest.main()
