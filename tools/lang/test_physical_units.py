"""Player copy must agree with the values supplied by PhysicalUnits and the machine panels."""
import json
import unittest

import physical_units
import power_words


class MeasurementTests(unittest.TestCase):
    def test_storage_and_rates_are_different_dimensions(self):
        for source, expected in (
                ("10,000 FE", "1 MJ"), ("1 RF", "100 J"), ("1.2M FE", "120 MJ"),
                ("1 FE/t", "2 kW"), ("1 RF per tick", "2 kW"), ("2 500 000 RF", "250 MJ"),
                ("1 AE/tick", "4 kW"), ("200k AE", "40 MJ"), ("2 billion FE", "200 GJ"),
                ("80 su", "800 W"), ("1,001 mB", "1,001 mB"), ("4 buckets", "4 buckets"),
                ("25 mB/t", "500 mB/s"), ("2 items per tick", "40 items/s"),
                ("3 ticks", "0.15 s"), ("240 ticks (12 s)", "12 s")):
            with self.subTest(source=source):
                self.assertEqual(expected, physical_units.display(source))
                self.assertEqual(expected, physical_units.display(expected))

    def test_native_inputs_and_identifiers_survive(self):
        for source in ["%d FE", "%1$s RF/t", "FE-1042", "mod:5fe", "1 block", "64 blocks",
                       "10 FE/mB", "[200 J](item/10FE.md)", "`10 FE`", "<ItemLink id=\"100FE\" />"]:
            self.assertEqual(source, power_words.rewrite(source))
        self.assertEqual("20 ticks", power_words.rewrite("20 ticks", "config.mod.cooldown"))
        self.assertEqual("Signal Wire, 4 kW", power_words.rewrite("Redstone Wire, 2 FE/t"))

    def test_machine_stats_and_reactor_column(self):
        base = "assets/oracle_index/books/oritech/"
        stat = '    RF Capacity: "20,000,000 base"\r\n    Max RF input: "5,000"\r\n    RF/t: "32"'
        want = '    Energy Capacity: "2 GJ base"\r\n    Max input: "10 MW"\r\n    Power: "64 kW"'
        self.assertEqual(want, power_words.book_text(base + "block.mdx", stat))
        markup = '<ItemLink id="mod:RF" /> [unit](ref/10RF.md) `12 RF` TURF mod:RF'
        self.assertEqual(markup, power_words.book_text(base + "block.mdx", markup))
        self.assertEqual("Stores energy.", power_words.book_text(base + "block.mdx", "Stores RF."))
        row = "| single rod | 1 | 1 | 0 | 1 | 4 | 32 | 1 | 1 | 1 |"
        page = power_words.book_text(base + "docs/reactor/designs.mdx", "RF Generated\n" + row)
        self.assertEqual("Power (kW)\n" + row.replace(" 32 ", " 64 "), page)
        self.assertEqual(stat, power_words.book_text(base + "translated/ja_jp/block.mdx", stat))

    def test_stellar_book_covers_static_and_runtime_fields(self):
        page = {"icono": "mod:power", "texto": "40 to 3,000 FE/t. Heat to 1,200 K. Next: {fe:star} FE/t."}
        text = power_words.book_text("assets/celestech/wiki/en_us/star.json", json.dumps(page))
        self.assertEqual(dict(page, texto="80 kW to 6 MW. Heat to 926.85 °C. Next: {fe:star} FE/t."), json.loads(text))


if __name__ == "__main__":
    unittest.main()
