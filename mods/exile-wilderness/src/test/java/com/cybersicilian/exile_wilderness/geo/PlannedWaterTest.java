package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import org.junit.jupiter.api.Test;

class PlannedWaterTest {
    /** A cone falling from the middle to the sea at r 400, its plan, and a geography that names the plan's water. */
    private static final Channel CONE;
    private static final Geography GEO;

    static {
        DrainageGrid g = DrainageGrid.around(400, 16, 63, 2);
        for (int k = 0; k < g.cells(); k++) {
            double r = Math.hypot(g.centre(g.col(k)), g.centre(g.row(k)));
            g.surface()[k] = g.sink(k) ? 40 : 63 + (int) ((400 - r) / 8);
        }
        DrainageConfig d = DrainageConfig.DEFAULT;
        DrainageConfig c = new DrainageConfig(true, 16, 6, d.dryFloor(), d.lakeDepth(), d.lakeCells(), 12, d.lakeMaxCells(),
                d.minHalf(), d.widthScale(), 6, d.maxHalf(), d.tunnelCover(), d.headroom(), d.jitter(), d.bow(), d.current(),
                1e9);
        CONE = new Channel(DrainagePlan.solve(g, null, c), 42);
        Watercourses courses = Watercourses.of(CONE, c.riverArea());
        GEO = new Geography(1234L, GeoFixtures.grid(), GeoFixtures.terrain((x, z) -> Ground.OPEN, (x, z) -> 70),
                GeoFixtures.voices(), Geography.Config.parse(GeoFixtures.json("overworld.json")), Runnable::run,
                () -> courses);
    }

    @Test
    void aPlannedStreamIsNamedTheSameAllAlongItsCourse() {
        Channel.Columns cols = CONE.paint(-300, -300, 600, 600);
        int checked = 0;
        for (int k = 0; k < cols.level.length; k += 13) {
            if (cols.level[k] == DrainagePlan.DRY || cols.owner[k] < 0) {
                continue;
            }
            int x = cols.x0 + k % cols.w;
            int z = cols.z0 + k / cols.w;
            WaterBody here = GEO.waterAt(x, z);
            assertNotNull(here, "stream water with no name at " + x + " " + z);
            assertEquals(WaterBody.Kind.STREAM, here.kind());
            assertFalse(here.name().isEmpty());
            assertTrue(here.runs() && here.length() > 0);
            assertEquals(here, GEO.waterNow(x, z).orElseThrow(), "the place index never waits for a planned body");
            assertEquals(here, GEO.waterAt(x, z), "asked again, the same body");
            assertTrue(GEO.waterWithin(x, z, 64).contains(here));
            assertNotNull(GEO.nearest(x + 20, z, WaterBody.Kind.STREAM, 64));
            checked++;
        }
        assertTrue(checked > 20);
        assertNull(GEO.waterAt(0, 0), "the cone's top is dry");
    }
}
