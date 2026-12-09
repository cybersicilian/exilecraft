package com.cybersicilian.exile.rules.multiblock.form;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockLookup;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FormSearchTest {
    private static final BlockInfo BRICK = BlockInfo.of("minecraft:bricks");
    private static final BlockInfo ANVIL = BlockInfo.of("minecraft:anvil", "minecraft:anvil");
    private static final BlockInfo FURNACE = BlockInfo.of("minecraft:blast_furnace");

    /** A line of three: brick, controller (a blast furnace), anvil, written front to the south. */
    private static MultiblockPattern forge() {
        return new MultiblockPattern(List.of(List.of("BCA")), 'C',
                Map.of('B', List.of(BlockMatcher.parse("minecraft:bricks")),
                       'C', List.of(BlockMatcher.parse("minecraft:blast_furnace")),
                       'A', List.of(BlockMatcher.parse("#minecraft:anvil"))),
                Set.of(), List.of());
    }

    private static final class World implements BlockLookup {
        final Map<String, BlockInfo> blocks = new HashMap<>();
        World put(int x, int y, int z, BlockInfo b) { blocks.put(x + "," + y + "," + z, b); return this; }
        public BlockInfo at(int x, int y, int z) { return blocks.getOrDefault(x + "," + y + "," + z, BlockInfo.AIR); }
        BlockLookup from(int ox, int oy, int oz) { return (x, y, z) -> at(x + ox, y + oy, z + oz); }
    }

    @Test
    void strikingAnyBlockOfACompleteFrameFindsIt() {
        World w = new World().put(-1, 0, 0, BRICK).put(0, 0, 0, FURNACE).put(1, 0, 0, ANVIL);
        for (int[] at : new int[][] {{-1, 0, 0}, {0, 0, 0}, {1, 0, 0}}) {
            FormSearch.Result r = FormSearch.strike(forge(), w.from(at[0], at[1], at[2])).orElseThrow();
            FormSearch.Found f = assertInstanceOf(FormSearch.Found.class, r);
            assertEquals(-at[0], f.placement().cx());
            assertEquals(0, f.placement().rotation());
        }
    }

    @Test
    void aTurnedFrameIsFoundInItsRotation() {
        // rotation 1: a quarter turn clockwise maps +x to +z
        World w = new World().put(0, 0, -1, BRICK).put(0, 0, 0, FURNACE).put(0, 0, 1, ANVIL);
        FormSearch.Found f = assertInstanceOf(FormSearch.Found.class, FormSearch.strike(forge(), w.from(0, 0, 0)).orElseThrow());
        assertEquals(1, f.placement().rotation());
    }

    @Test
    void anIncompleteFrameSaysWhatIsMissing() {
        World w = new World().put(-1, 0, 0, BRICK).put(0, 0, 0, FURNACE);
        FormSearch.Missing m = assertInstanceOf(FormSearch.Missing.class, FormSearch.strike(forge(), w.from(0, 0, 0)).orElseThrow());
        assertEquals(1, m.cells().size());
        assertEquals('A', m.cells().get(0).key());
    }

    @Test
    void aBlockThatIsNoPartFindsNothing() {
        World w = new World().put(0, 0, 0, BlockInfo.of("minecraft:dirt"));
        assertTrue(FormSearch.strike(forge(), w.from(0, 0, 0)).isEmpty());
    }

    @Test
    void layoutNamesPartsAndTheCore() {
        FormSpec spec = new FormSpec(null, null, Map.of('A', "anvil"), null);
        FormLayout l = new FormLayout(forge(), 0, spec);
        assertEquals("anvil", l.partAt(1, 0, 0).orElseThrow().part());
        assertEquals(FormSpec.CORE, l.partAt(0, 0, 0).orElseThrow().part());
        assertEquals(FormSpec.FRAME, l.partAt(-1, 0, 0).orElseThrow().part());
        assertTrue(l.partAt(5, 0, 0).isEmpty());
        assertEquals(FormSpec.DEFAULT_TOOL, spec.tool());
    }

    @Test
    void anyCellsAreInteriorAndNeverReplaced() {
        MultiblockPattern room = new MultiblockPattern(List.of(List.of("BIC")), 'C',
                Map.of('B', List.of(BlockMatcher.parse("minecraft:bricks")), 'I', List.of(BlockMatcher.ANY)),
                Set.of(), List.of());
        FormLayout l = new FormLayout(room, 0, new FormSpec(null, null, Map.of(), null));
        assertEquals(2, l.cells().size());
        assertEquals(1, l.interior().size());
        assertTrue(l.partAt(-1, 0, 0).isEmpty());
    }

    @Test
    void keptCellsStayOutOfTheReplacedCellsButKeepTheirPartName() {
        FormSpec spec = new FormSpec(null, null, Map.of('A', "anvil"), null, Set.of('A'));
        FormLayout l = new FormLayout(forge(), 0, spec);
        assertEquals(2, l.cells().size());
        assertEquals(1, l.kept().size());
        assertTrue(l.partAt(1, 0, 0).isEmpty());
        assertEquals(1, l.cellsOf("anvil").size());
    }
}
