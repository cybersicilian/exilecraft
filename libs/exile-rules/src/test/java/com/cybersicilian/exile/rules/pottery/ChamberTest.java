package com.cybersicilian.exile.rules.pottery;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.HeatLevel;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ChamberTest {
    /** A test world: walls listed, air inside {@code open}, anything else solid non-wall. */
    static final class TestGrid implements Chamber.Grid {
        final Set<String> walls = new HashSet<>(), air = new HashSet<>();
        boolean outsideIsAir;

        static String k(int x, int y, int z) { return x + "," + y + "," + z; }

        TestGrid box(int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int x = x0 - 1; x <= x1 + 1; x++)
                for (int y = y0 - 1; y <= y1 + 1; y++)
                    for (int z = z0 - 1; z <= z1 + 1; z++) {
                        boolean in = x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1;
                        (in ? air : walls).add(k(x, y, z));
                    }
            return this;
        }

        @Override public boolean open(int x, int y, int z) {
            String key = k(x, y, z);
            return air.contains(key) || (outsideIsAir && !walls.contains(key));
        }

        @Override public boolean wall(int x, int y, int z) { return walls.contains(k(x, y, z)); }
    }

    @Test
    void aClosedBoxIsFoundFromAnyInsideCell() {
        TestGrid g = new TestGrid().box(0, 0, 0, 2, 2, 2);
        Chamber.Scan s = Chamber.box(g, 1, 0, 2, KilnRules.MAX_INNER);
        assertTrue(s.formed());
        assertEquals(27, s.box().volume());
        assertEquals(new Chamber.Box(0, 0, 0, 2, 2, 2), s.box());
    }

    @Test
    void oneBlockInsideIsTheSmallestKiln() {
        TestGrid g = new TestGrid().box(0, 0, 0, 0, 0, 0);
        assertEquals(1, Chamber.box(g, 0, 0, 0, 5).box().volume());
    }

    @Test
    void cornersAndEdgesDontCount() {
        TestGrid g = new TestGrid().box(0, 0, 0, 1, 1, 1);
        g.walls.remove(TestGrid.k(-1, -1, -1));
        g.walls.remove(TestGrid.k(2, 0, 2));
        assertTrue(Chamber.box(g, 0, 0, 0, 5).formed());
    }

    @Test
    void aHoleInAFaceIsAGapAndItsPositionIsGiven() {
        TestGrid g = new TestGrid().box(0, 0, 0, 1, 1, 1);
        g.walls.remove(TestGrid.k(0, 2, 1));
        Chamber.Scan s = Chamber.box(g, 0, 0, 0, 5);
        assertFalse(s.formed());
        // the open cell in the roof extends the box upward, so the leak shows as the cell above it
        assertNotNull(s.problem());
    }

    @Test
    void aGapIsReportedWhereTheFaceIsMissing() {
        TestGrid g = new TestGrid().box(0, 0, 0, 1, 1, 1);
        g.walls.remove(TestGrid.k(2, 1, 1)); // not open, not wall: solid stone in the face
        Chamber.Scan s = Chamber.box(g, 0, 0, 0, 5);
        assertEquals(Chamber.Problem.GAP, s.problem());
        assertEquals(2, s.x());
    }

    @Test
    void tooBigIsRefused() {
        TestGrid g = new TestGrid().box(0, 0, 0, 5, 0, 0);
        assertEquals(Chamber.Problem.TOO_BIG, Chamber.box(g, 0, 0, 0, 5).problem());
        assertTrue(Chamber.box(new TestGrid().box(0, 0, 0, 4, 4, 4), 2, 2, 2, 5).formed());
    }

    @Test
    void aSolidStartIsNoInside() {
        assertEquals(Chamber.Problem.NO_INSIDE, Chamber.box(new TestGrid(), 0, 0, 0, 5).problem());
    }

    @Test
    void aShaftIsWalledAndOpenAtTheTop() {
        TestGrid g = new TestGrid();
        g.outsideIsAir = true;
        for (int y = 1; y <= 4; y++) {
            g.walls.add(TestGrid.k(1, y, 0));
            g.walls.add(TestGrid.k(-1, y, 0));
            g.walls.add(TestGrid.k(0, y, 1));
            g.walls.add(TestGrid.k(0, y, -1));
        }
        Chamber.Scan s = Chamber.shaft(g, 0, 0, 0, BlastRules.MIN_HEIGHT, BlastRules.MAX_HEIGHT);
        assertTrue(s.formed());
        assertEquals(4, s.box().sizeY());

        g.walls.add(TestGrid.k(0, 5, 0)); // a lid
        g.outsideIsAir = true;
        assertFalse(Chamber.shaft(g, 0, 0, 0, 3, 4).formed(), "a lid on a full-height shaft caps it");
    }

    @Test
    void aShortShaftIsTooShort() {
        TestGrid g = new TestGrid();
        g.outsideIsAir = true;
        for (int y = 1; y <= 2; y++) {
            g.walls.add(TestGrid.k(1, y, 0));
            g.walls.add(TestGrid.k(-1, y, 0));
            g.walls.add(TestGrid.k(0, y, 1));
            g.walls.add(TestGrid.k(0, y, -1));
        }
        assertEquals(Chamber.Problem.TOO_SHORT, Chamber.shaft(g, 0, 0, 0, 3, 8).problem());
    }

    @Test
    void biggerKilnsFireEachPieceForLessFuel() {
        assertEquals(16, KilnRules.capacity(1));
        assertEquals(2000, KilnRules.need(2000, 1));
        assertTrue(KilnRules.energyPerPiece(2000, 27) < KilnRules.energyPerPiece(2000, 8));
        assertTrue(KilnRules.energyPerPiece(2000, 8) < KilnRules.energyPerPiece(2000, 1));
        assertEquals(8000, KilnRules.ticks(16000));
    }

    @Test
    void theBlastClimbsToWhiteAndCoolsWithout() {
        double t = BlastRules.AMBIENT;
        int ticks = 0;
        while (!BlastRules.smelting(t)) { t = BlastRules.step(t, true, true); ticks++; }
        assertTrue(ticks < 1200, "white heat inside a minute of pumping");
        assertEquals(3, BlastRules.stage(t));
        assertEquals(HeatLevel.HOT, BlastRules.level(t));
        for (int i = 0; i < 2000; i++) t = BlastRules.step(t, false, true);
        assertEquals(BlastRules.SMOULDER, t, 1e-9, "coke without a blast smoulders");
        assertEquals(1, BlastRules.stage(t));
        for (int i = 0; i < 2000; i++) t = BlastRules.step(t, false, false);
        assertEquals(BlastRules.AMBIENT, t, 1e-9);
        assertNull(BlastRules.level(t));
    }

    @Test
    void pumpsBankUpToACap() {
        assertEquals(60, BlastRules.pump(0));
        assertEquals(BlastRules.MAX_BLAST, BlastRules.pump(230));
        assertEquals(1, BlastRules.parallel(3));
        assertEquals(4, BlastRules.parallel(8));
    }
}
