package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.FantasyPlate.BorderGrid;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.SeatKind;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.StreamLine;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests for the pure geometry of the in-game fantasy atlas overlays (#3207). */
class FantasyPlateTest {
    @Test
    void widthClassRisesWithCatchmentAndClampsToSix() {
        assertEquals(1, FantasyPlate.widthClass(5, 10));
        assertEquals(1, FantasyPlate.widthClass(10, 10));
        assertTrue(FantasyPlate.widthClass(80, 10) > FantasyPlate.widthClass(10, 10));
        assertEquals(6, FantasyPlate.widthClass(1_000_000, 10));
    }

    @Test
    void extractStreamsBuildsThickeningPolylinesFromDrainagePlan() {
        int sea = 63;
        DrainageGrid g = DrainageGrid.around(256, 16, sea, 2);
        for (int j = 0; j < g.size(); j++) {
            for (int i = 0; i < g.size(); i++) {
                int k = g.index(i, j);
                double x = g.centre(i), z = g.centre(j);
                g.surface()[k] = g.sink(k) ? 40 : sea + (int) ((300 - Math.hypot(x, z)) / 6);
            }
        }
        DrainageConfig d = DrainageConfig.DEFAULT;
        DrainageConfig cfg = new DrainageConfig(true, 16, 4.0, d.dryFloor(), d.lakeDepth(), d.lakeCells(), 8,
                d.lakeMaxCells(), d.minHalf(), d.widthScale(), 4.0, d.maxHalf(), 5, d.headroom(),
                d.jitter(), d.bow(), d.current(), d.riverArea());
        DrainagePlan plan = DrainagePlan.solve(g, null, cfg);

        List<StreamLine> streams = FantasyPlate.extractStreams(plan, -256, -256, 256, 256, 4.0, 64);
        assertFalse(streams.isEmpty(), "expected extracted streams on cone terrain");
        for (StreamLine s : streams) {
            assertTrue(s.points() >= 2);
            assertTrue(s.maxWidth() >= 1 && s.maxWidth() <= 6);
            int[] xzw = s.xzw();
            for (int i = 1; i < s.points(); i++) {
                assertTrue(xzw[i * 3 + 2] >= xzw[(i - 1) * 3 + 2], "river width never narrows downstream");
            }
        }
    }

    @Test
    void simplifyStreamKeepsWidthTransitions() {
        int[] line = {0, 0, 1, 10, 0, 1, 20, 0, 2, 30, 0, 2, 40, 0, 2};
        int[] simp = FantasyPlate.simplifyStream(line, 5.0);
        // Must keep start (0,0,1), pre-transition (10,0,1), post-transition (20,0,2), and end (40,0,2)
        assertEquals(12, simp.length);
        assertEquals(1, simp[5]);
        assertEquals(2, simp[8]);
    }

    @Test
    void simplifyRoadDropsColinearPointsAndKeepsBends() {
        int[] straight = {0, 0, 10, 0, 20, 0, 30, 0};
        int[] simpStraight = FantasyPlate.simplifyRoad(straight, 2.0);
        assertEquals(4, simpStraight.length);

        int[] bend = {0, 0, 20, 0, 20, 25, 40, 25};
        int[] simpBend = FantasyPlate.simplifyRoad(bend, 2.0);
        assertEquals(8, simpBend.length);
    }

    @Test
    void borderGridMarksOnlyDistinctNonZeroNeighbours() {
        byte[] ids = {
                1, 1, 2,
                1, 0, 2,
                3, 3, 2
        };
        BorderGrid grid = new BorderGrid(0, 0, 64, 3, ids);
        assertFalse(grid.isBorderEdge(0, 0, 1, 0), "same region");
        assertTrue(grid.isBorderEdge(1, 0, 1, 0), "region 1 meets region 2");
        assertFalse(grid.isBorderEdge(0, 1, 1, 0), "unknown cell 0 does not draw a border");
        assertTrue(grid.isBorderEdge(1, 2, 1, 0), "region 3 meets region 2");
        assertTrue(grid.isBorderEdge(0, 1, 0, 1), "region 1 meets region 3");
    }

    @Test
    void borderGridCoversTheFarEdgeAfterAlignment() {
        for (int span : new int[] {256, 1600, 4096, 32768}) {
            int step = FantasyPlate.borderStep(span);
            for (int start : new int[] {-32767, -1, 0, 1, 32767}) {
                int origin = Math.floorDiv(start, step) * step;
                assertTrue(origin <= start);
                assertTrue((long) origin + (long) step * FantasyPlate.MAX_BORDER_SIDE >= (long) start + span);
            }
        }
    }

    @Test
    void seatKindMatchesFantasyMapPopulationThresholds() {
        assertEquals(SeatKind.CITY, SeatKind.forPeople(700));
        assertEquals(SeatKind.TOWN, SeatKind.forPeople(400));
        assertEquals(SeatKind.VILLAGE, SeatKind.forPeople(150));
        assertEquals(SeatKind.HAMLET, SeatKind.forPeople(40));
    }
}
