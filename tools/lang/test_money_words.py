"""Keep machine names, material counts and actual gem prices distinct."""
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import money_words
from money_words import OLD, PRICE


class MoneyWordsTest(unittest.TestCase):
    def test_prices_and_receipts(self):
        for text in ("A casement costs 70 copper.", "51 copper ready-made", "36 copper at base prices",
                     "Shop prices are in copper.", "Those were my last coppers.", "That was copper well spent.",
                     "Charge 40 copper for a day.", "Store %1$s · collect %2$s copper", "I owe you one copper.",
                     "Pay 1,000 copper for a shipment.", "12 copper apiece", "Worth 101 copper",
                     "A 20-copper good", "Base Copper per Piece", "The price its owner sets in copper.",
                     "Only received items earn copper.", "Lodge wares have copper prices."):
            with self.subTest(text=text):
                self.assertRegex(text, PRICE)
                self.assertRegex(text, OLD)

    def test_materials_and_beads(self):
        for text in ("Join one Copper Casing and one Chute.", "Mix 3 copper and 1 tin.",
                     "Save 1 tin per 3 copper for bronze.", "A module takes 5 copper, one Metal Beam and 2 silicon.",
                     "Pay for 2 copper ingots.", "One copper spring and one copper foil.",
                     "Brush is Act 0 copper", "Earn copper ingots.", "A little copper hood", "One copper stair returns 150 mB.",
                     "A casement costs 70 garnet beads.", "1 topaz bead 50 garnet beads",
                     "100 sapphire beads make a diamond bead."):
            with self.subTest(text=text):
                self.assertNotRegex(text, OLD)
        self.assertNotRegex("field-coin-turret", PRICE)

    def test_guide_and_dialogue_scan(self):
        with TemporaryDirectory() as folder, patch.object(money_words, "ROOT", Path(folder)):
            root = Path(folder)
            lang = root / "mods/demo/src/main/resources/assets/demo/lang/en_us.json"
            guide = root / "tools/wiki/player/guide-crafting.md"
            field = root / "tools/wiki/field/comparisons.json"
            for file in (lang, guide, field):
                file.parent.mkdir(parents=True, exist_ok=True)
            lang.write_text(json.dumps({"demo.wage": "That was copper well spent.",
                                        "demo.coin": "You earned 2 garnet beads."}))
            guide.write_text("A copper ingot.\nSave **36 copper** per batch.\n")
            field.write_text(json.dumps([{"heading": "Worth 100 Copper"}]))
            found = money_words.coin_lines()
            self.assertEqual(set(found), {f"{lang.relative_to(root)}.demo.wage",
                                          f"{guide.relative_to(root)}:2", f"{field.relative_to(root)}:1"})

    def test_commands_preserve_identifiers(self):
        with TemporaryDirectory() as folder, patch.object(money_words, "ROOT", Path(folder)):
            command = "mods/core/src/main/java/demo/PurseCommand.java"
            function = "tools/diegetics/pack/data/demo/function/pay.mcfunction"
            for path, text in {
                command: 'Commands.literal("coins")\nCommands.literal("beads")\n"exile_core.coins.added"',
                function: 'exile coins add 1\nexile beads add 1 garnet\n#exile_core:coins/garnet',
            }.items():
                file = Path(folder) / path
                file.parent.mkdir(parents=True, exist_ok=True)
                file.write_text(text, encoding="utf-8")
            self.assertEqual(set(money_words.coin_lines()), {command + ":1", function + ":1"})

    def test_market_and_projections(self):
        with TemporaryDirectory() as folder, patch.object(money_words, "ROOT", Path(folder)):
            samples = {
                "docs/progression/matrix/demo.json": json.dumps({
                    "mods": {"demo": {"subsystems": {"coin": {
                        "role": "Vendors charge the price its owner sets in copper.",
                        "takes": [{"from": "test:coin", "what": "the four coins"}],
                    }}}}
                }),
                "docs/progression/ledger/demo.csv": "Brush is Act 0 copper\nOnly received items earn copper.",
                "docs/progression/map/map-data.json": json.dumps({"role": "Lodge goods have copper prices."}),
                "docs/master-list/mods/demo.md": "`coin_turret`\n25 copper a shard",
            }
            for path, text in samples.items():
                file = Path(folder) / path
                file.parent.mkdir(parents=True, exist_ok=True)
                file.write_text(text)
            self.assertEqual(set(money_words.coin_lines()), {
                "docs/progression/matrix/demo.json.mods.demo.subsystems.coin.role",
                "docs/progression/matrix/demo.json.mods.demo.subsystems.coin.takes[0].what",
                "docs/progression/ledger/demo.csv:2",
                "docs/progression/map/map-data.json:1",
                "docs/master-list/mods/demo.md:2",
            })
