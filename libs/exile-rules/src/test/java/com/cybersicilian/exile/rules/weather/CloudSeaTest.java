package com.cybersicilian.exile.rules.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.weather.CloudSea.Cell;
import com.cybersicilian.exile.rules.weather.CloudSea.Config;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class CloudSeaTest {
    /** Two samples, never over open cloud, always over a summit, one size and life. */
    private static final Config SUMMITS_ONLY = new Config(60, 0.0, 1.0, 100, 2, 296, 48, 50, 50, 300, 300, 2, 0.2);

    /** Doubles in the order asked: each sample's angle (a turn's fraction) and distance, then the chance, the size. */
    private static RandomGenerator script(double... values) {
        return new RandomGenerator() {
            private int i;
            @Override public long nextLong() { return 0; }
            @Override public double nextDouble() { return values[i++]; }
            @Override public int nextInt(int bound) { return 0; }
        };
    }

    @Test
    void aCellBuildsHoldsAndFades() {
        Cell c = new Cell(1, 0, 0, 50, 0, 0, 0, 400);
        assertEquals(0, c.strength(), 1e-9, "just formed");
        assertEquals(0.5, new Cell(1, 0, 0, 50, 0, 0, 50, 400).strength(), 1e-9);
        assertEquals(1, new Cell(1, 0, 0, 50, 0, 0, 100, 400).strength(), 1e-9, "full a quarter in");
        assertEquals(1, new Cell(1, 0, 0, 50, 0, 0, 200, 400).strength(), 1e-9);
        assertEquals(0.5, new Cell(1, 0, 0, 50, 0, 0, 350, 400).strength(), 1e-9);
        assertEquals(0, new Cell(1, 0, 0, 50, 0, 0, 400, 400).strength(), 1e-9, "spent");
    }

    @Test
    void cellsDriftAgeAndDie() {
        List<Cell> cells = List.of(new Cell(1, 0, 0, 50, 2, -1, 0, 100), new Cell(2, 0, 0, 50, 0, 0, 90, 100));
        List<Cell> next = CloudSea.age(cells, 10);
        assertEquals(1, next.size(), "the old one is spent");
        assertEquals(20, next.get(0).x(), 1e-9);
        assertEquals(-10, next.get(0).z(), 1e-9);
        assertEquals(10, next.get(0).age());
    }

    @Test
    void aThunderheadFormsOverTheSummitAboveTheSea() {
        CloudSea.Ground summitEast = (x, z) -> x > 50 ? 400 : 200;
        // first sample due west at full reach (open cloud), second due east at 90 blocks (the summit)
        Optional<Cell> cell = CloudSea.build(SUMMITS_ONLY, List.of(), 0, 0, summitEast,
                script(0.5, 1.0, 0.0, 0.81, 0.99, 0.0), 7, 1.5, 0);
        assertTrue(cell.isPresent());
        assertEquals(90, cell.get().x(), 1e-6);
        assertEquals(0, cell.get().z(), 1e-6);
        assertEquals(7, cell.get().id());
        assertEquals(300, cell.get().life());
        assertEquals(1.5, cell.get().vx(), 1e-9, "drifts with the wind");
    }

    @Test
    void openCloudFormsLessReadilyAndUnknownGroundIsOpenCloud() {
        assertTrue(CloudSea.build(SUMMITS_ONLY, List.of(), 0, 0, (x, z) -> 200,
                script(0.5, 1.0, 0.0, 0.81, 0.0, 0.0), 1, 0, 0).isEmpty(), "no summit, and no chance over open cloud");
        Config open = new Config(60, 1.0, 1.0, 100, 2, 296, 48, 50, 50, 300, 300, 2, 0.2);
        Optional<Cell> cell = CloudSea.build(open, List.of(), 10, 10, (x, z) -> Double.NaN,
                script(0.0, 0.0, 0.25, 1.0, 0.5, 0.0), 1, 0, 0);
        assertTrue(cell.isPresent(), "before the ground is wired, still weather");
        assertEquals(10, cell.get().x(), 1e-6, "the first sample, as none is higher");
    }

    @Test
    void noNewCellWhileTwoAreAbout() {
        List<Cell> two = List.of(new Cell(1, 150, 0, 60, 0, 0, 0, 300), new Cell(2, -80, 30, 50, 0, 0, 0, 300));
        assertEquals(2, CloudSea.near(two, 0, 0, 100));
        assertTrue(CloudSea.build(SUMMITS_ONLY, two, 0, 0, (x, z) -> 400,
                script(0, 0, 0, 0, 0, 0), 3, 0, 0).isEmpty());
        assertEquals(1, CloudSea.near(two, 0, 0, 50), "the far one's edge is 40 blocks out of reach");
    }

    @Test
    void aCellIsADryThunderstorm() {
        Cell c = new Cell(4, 10, -20, 60, 2, 4, 100, 400);
        Storm s = c.storm();
        assertEquals(Storm.Kind.THUNDER, s.kind());
        assertFalse(s.precipitating(), "no rain above the clouds");
        assertFalse(s.soaking(), "fills no river");
        assertTrue(s.kind().soaks(), "but it thunders: Sky.thunderingAt counts it");
        assertEquals(0.1, s.vx(), 1e-9, "blocks a tick");
        assertEquals(1, s.intensity(), 1e-9);
        assertTrue(s.covers(60, -20));
        assertFalse(s.covers(71, -20));
    }

    @Test
    void stormsWithinReachByTheirEdge() {
        List<Cell> cells = List.of(new Cell(1, 300, 0, 60, 0, 0, 50, 300), new Cell(2, 500, 0, 60, 0, 0, 50, 300));
        assertEquals(1, CloudSea.storms(cells, 0, 0, 256).size(), "300 away, 60 wide: its edge is inside 256");
        assertEquals(0.2 * cells.get(0).strength(), CloudSea.flashChance(Config.welkin(296), cells.get(0)), 1e-9);
    }
}
