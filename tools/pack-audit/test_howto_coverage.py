import json
import pathlib
import tempfile
import unittest

import howto_coverage as hc

BLOCK = """package x;
public class KilnBlock extends Block {
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult h) { return null; }
}
"""
REG = 'BLOCKS.registerBlock("kiln", KilnBlock::new, p);\nBLOCKS.register("pot", () -> new KilnBlock(p));\n'


class HowToCoverageTest(unittest.TestCase):
    def tree(self, hints):
        root = pathlib.Path(tempfile.mkdtemp())
        mod = root / "mods/exile-x"
        (mod / "src/main/java/x").mkdir(parents=True)
        (mod / "gradle.properties").write_text("mod_id=exile_x\n")
        (mod / "src/main/java/x/KilnBlock.java").write_text(BLOCK)
        (mod / "src/main/java/x/Blocks.java").write_text(REG)
        hdir = mod / "src/main/resources/data/exile_x/exile/hints"
        hdir.mkdir(parents=True)
        (hdir / "h.json").write_text(json.dumps(hints))
        return root

    def test_card_covers_and_glob(self):
        root = self.tree({"a": {"trigger": "look", "match": "exile_x:kiln|exile_x:p*", "tooltip": True}})
        gaps, ok, _ = hc.audit(root)
        self.assertEqual(gaps, [])
        self.assertEqual(len(ok), 2)

    def test_diary_line_and_star_are_no_card(self):
        root = self.tree({"a": {"trigger": "look", "match": "exile_x:kiln"},
                          "b": {"trigger": "place", "match": "*", "tooltip": True}})
        gaps, _, _ = hc.audit(root)
        self.assertEqual(len(gaps), 2)


if __name__ == "__main__":
    unittest.main()
