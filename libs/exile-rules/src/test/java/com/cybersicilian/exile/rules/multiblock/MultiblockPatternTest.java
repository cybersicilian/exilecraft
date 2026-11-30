package com.cybersicilian.exile.rules.multiblock;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MultiblockPatternTest {
    private static final BlockInfo STONE = BlockInfo.of("minecraft:stone");
    private static final BlockInfo PLANKS = BlockInfo.of("minecraft:oak_planks", "minecraft:planks");
    private static final BlockInfo LOG = BlockInfo.of("minecraft:oak_log", "minecraft:logs");
    private static final BlockInfo RACK = BlockInfo.of("exile_core:storehouse_rack");

    /** A world as a map from offsets to blocks; everything unset is air. */
    private static final class World implements BlockLookup {
        final Map<String, BlockInfo> blocks = new HashMap<>();

        World put(int x, int y, int z, BlockInfo b) { blocks.put(x + "," + y + "," + z, b); return this; }

        public BlockInfo at(int x, int y, int z) { return blocks.getOrDefault(x + "," + y + "," + z, BlockInfo.AIR); }
    }

    /** One layer, front to the south; the controller C is at the right of the bottom row. a, b, c are behind it. */
    private static MultiblockPattern l() {
        return new MultiblockPattern(List.of(List.of("abc", "  C")), 'C',
                Map.of('a', List.of(BlockMatcher.parse("minecraft:stone")),
                        'b', List.of(BlockMatcher.parse("#minecraft:planks")),
                        'c', List.of(BlockMatcher.parse("#minecraft:logs"), BlockMatcher.parse("air"))),
                Set.of(), List.of());
    }

    /** Where a, b and c stand for each rotation: a turn clockwise sends the back (north) round to the east, south, west. */
    private static final int[][][] PLACES = {
            {{-2, -1}, {-1, -1}, {0, -1}},   // front south
            {{1, -2}, {1, -1}, {1, 0}},      // front west
            {{2, 1}, {1, 1}, {0, 1}},        // front north
            {{-1, 2}, {-1, 1}, {-1, 0}}};    // front east

    private static World built(int rotation) {
        int[][] p = PLACES[rotation];
        return new World().put(p[0][0], 0, p[0][1], STONE).put(p[1][0], 0, p[1][1], PLANKS).put(p[2][0], 0, p[2][1], LOG);
    }

    @Test
    void matchesInEveryRotationAndSaysWhich() {
        for (int r = 0; r < 4; r++) {
            Optional<MultiblockMatch> m = l().match(built(r));
            assertTrue(m.isPresent(), "rotation " + r);
            assertEquals(r, m.get().rotation());
            assertEquals(Facing.values()[r], m.get().facing());
            assertEquals(Facing.ofRotation(r + 4), m.get().facing());
        }
        assertEquals(Facing.SOUTH, Facing.ofRotation(0));
        assertEquals(Facing.NORTH, Facing.ofRotation(-2));
    }

    @Test
    void cellsFollowTheRotation() {
        for (int r = 0; r < 4; r++) {
            List<MultiblockPattern.Cell> cells = l().cells(r);
            assertEquals(3, cells.size());
            for (int i = 0; i < 3; i++) {
                assertEquals(new MultiblockPattern.Cell(PLACES[r][i][0], 0, PLACES[r][i][1], "abc".charAt(i)), cells.get(i), "rotation " + r);
            }
        }
        assertEquals(List.of('b'), l().cellsOf('b', 2).stream().map(MultiblockPattern.Cell::key).toList());
        MultiblockPattern.Bounds b = l().bounds(1);
        assertEquals(new MultiblockPattern.Bounds(0, 0, -2, 1, 0, 0), b);
        assertEquals(2, l().horizontalReach());
    }

    @Test
    void aMissingOrWrongBlockFails() {
        for (int r = 0; r < 4; r++) {
            World noStone = built(r);
            noStone.put(PLACES[r][0][0], 0, PLACES[r][0][1], BlockInfo.AIR);
            assertTrue(l().match(noStone).isEmpty(), "missing, rotation " + r);
            World wrong = built(r).put(PLACES[r][1][0], 0, PLACES[r][1][1], STONE);
            assertTrue(l().match(wrong).isEmpty(), "wrong, rotation " + r);
        }
        assertTrue(l().match(new World()).isEmpty());
    }

    @Test
    void matchersTakeExactTagAirAndAny() {
        assertTrue(BlockMatcher.parse("stone").matches(STONE));
        assertFalse(BlockMatcher.parse("minecraft:stone").matches(PLANKS));
        assertTrue(BlockMatcher.parse("#minecraft:planks").matches(PLANKS));
        assertTrue(BlockMatcher.parse("#planks").matches(PLANKS));
        assertFalse(BlockMatcher.parse("#minecraft:logs").matches(PLANKS));
        assertTrue(BlockMatcher.parse("air").matches(BlockInfo.AIR));
        assertTrue(BlockMatcher.parse("air").matches(BlockInfo.of("minecraft:cave_air")));
        assertFalse(BlockMatcher.parse("air").matches(STONE));
        assertTrue(BlockMatcher.parse("any").matches(STONE));
        assertTrue(BlockMatcher.parse("any").matches(BlockInfo.AIR));
        assertThrows(IllegalArgumentException.class, () -> BlockMatcher.parse(" "));
        // Alternatives: the c cell takes a log or air.
        assertTrue(l().match(built(0).put(0, 0, -1, BlockInfo.AIR)).isPresent());
    }

    @Test
    void theFirstRotationTriedIsTheHint() {
        // A symmetric pattern fits every way; the hint decides which is reported.
        MultiblockPattern sym = new MultiblockPattern(List.of(List.of("sCs")), 'C', Map.of('s', List.of(BlockMatcher.ANY)), Set.of(), List.of());
        assertEquals(0, sym.match(new World()).orElseThrow().rotation());
        assertEquals(3, sym.match(new World(), 3).orElseThrow().rotation());
    }

    /** A wall of three slots in front of the controller; racks may stand in the slots, up to two count. */
    private static MultiblockPattern wall() {
        return new MultiblockPattern(List.of(List.of("WWW", " C ")), 'C',
                Map.of('W', List.of(BlockMatcher.parse("#minecraft:planks"))), Set.of('W'),
                List.of(new AddonKind("rack", List.of(BlockMatcher.parse("exile_core:storehouse_rack")), 2)));
    }

    @Test
    void addonsAreCountedInTheirSlots() {
        World w = new World().put(-1, 0, -1, PLANKS).put(0, 0, -1, RACK).put(1, 0, -1, PLANKS);
        MultiblockMatch m = wall().match(w).orElseThrow();
        assertEquals(1, m.addon("rack"));
        assertEquals(0, m.addon("nothing"));
        assertEquals(Map.of("rack", 1), m.addons());
        // No addons at all still forms, and counts zero.
        World none = new World().put(-1, 0, -1, PLANKS).put(0, 0, -1, PLANKS).put(1, 0, -1, PLANKS);
        assertEquals(0, wall().match(none).orElseThrow().addon("rack"));
    }

    @Test
    void addonsAreCappedAtTheirMax() {
        World w = new World().put(-1, 0, -1, RACK).put(0, 0, -1, RACK).put(1, 0, -1, RACK);
        MultiblockMatch m = wall().match(w).orElseThrow();
        assertEquals(2, m.addon("rack"), "counted up to the max");
        assertEquals(3, m.found().get("rack"), "all three were there");
    }

    @Test
    void addonsCountWhateverTheRotation() {
        // Front east: the wall stands to the west of the controller.
        World w = new World().put(-1, 0, 1, RACK).put(-1, 0, 0, PLANKS).put(-1, 0, -1, RACK);
        MultiblockMatch m = wall().match(w).orElseThrow();
        assertEquals(Facing.EAST, m.facing());
        assertEquals(2, m.addon("rack"));
    }

    @Test
    void anAddonOutsideASlotIsNotAWallBlock() {
        MultiblockPattern strict = new MultiblockPattern(List.of(List.of("WWW", " C ")), 'C',
                Map.of('W', List.of(BlockMatcher.parse("#minecraft:planks"))), Set.of(),
                List.of(new AddonKind("rack", List.of(BlockMatcher.parse("exile_core:storehouse_rack")), 2)));
        World w = new World().put(-1, 0, -1, PLANKS).put(0, 0, -1, RACK).put(1, 0, -1, PLANKS);
        assertTrue(strict.match(w).isEmpty());
    }

    @Test
    void layersStackUpwardAndTheControllerSetsTheOrigin() {
        MultiblockPattern tower = new MultiblockPattern(List.of(List.of("s"), List.of("C"), List.of("t")), 'C',
                Map.of('s', List.of(BlockMatcher.parse("minecraft:stone")), 't', List.of(BlockMatcher.parse("#minecraft:planks"))),
                Set.of(), List.of());
        assertTrue(tower.match(new World().put(0, -1, 0, STONE).put(0, 1, 0, PLANKS)).isPresent());
        assertTrue(tower.match(new World().put(0, 1, 0, STONE).put(0, -1, 0, PLANKS)).isEmpty());
        assertEquals(new MultiblockPattern.Bounds(0, -1, 0, 0, 1, 0), tower.bounds(0));
    }

    @Test
    void badPatternsAreRefused() {
        Map<Character, List<BlockMatcher>> keys = Map.of('s', List.of(BlockMatcher.ANY));
        assertThrows(IllegalArgumentException.class, () -> new MultiblockPattern(List.of(List.of("ss")), 'C', keys, Set.of(), List.of()), "no controller");
        assertThrows(IllegalArgumentException.class, () -> new MultiblockPattern(List.of(List.of("CC")), 'C', keys, Set.of(), List.of()), "two controllers");
        assertThrows(IllegalArgumentException.class, () -> new MultiblockPattern(List.of(List.of("sCx")), 'C', keys, Set.of(), List.of()), "unknown key");
        assertThrows(IllegalArgumentException.class, () -> new MultiblockPattern(List.of(List.of("sC", "s")), 'C', keys, Set.of(), List.of()), "ragged rows");
        assertThrows(IllegalArgumentException.class, () -> new MultiblockPattern(List.of(), 'C', keys, Set.of(), List.of()), "no layers");
        assertThrows(IllegalArgumentException.class, () -> new MultiblockPattern(List.of(List.of("sC")), 'C', keys, Set.of('q'), List.of()), "slot not a key");
    }
}
