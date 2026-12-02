package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Solves the plan on a real world's land reading, when EXILE_DRAIN_REPLAY names one: the path stem of a .surface
 * (big-endian ints) and a .rain (one byte each, 0 to 255) file, exported from a level's exile_wilderness_drainage.dat.
 * Skipped otherwise. The grid is the overworld's: radius 10,000, 32-block cells, sea level 63.
 */
class ReplayTest {
    @Test
    void aRealReadingSolves() throws IOException {
        String stem = System.getenv("EXILE_DRAIN_REPLAY");
        assumeTrue(stem != null && !stem.isBlank(), "EXILE_DRAIN_REPLAY not set");
        for (String one : stem.split(",")) {
            DrainageGrid g = DrainageGrid.around(10_000, 32, 63, 2);
            ByteBuffer surface = ByteBuffer.wrap(Files.readAllBytes(Path.of(one + ".surface")));
            byte[] r = Files.readAllBytes(Path.of(one + ".rain"));
            float[] rain = new float[g.cells()];
            for (int k = 0; k < g.cells(); k++) {
                g.surface()[k] = surface.getInt();
                rain[k] = (r[k] & 255) / 255f;
            }
            DrainagePlan plan = DrainagePlan.solve(g, rain, DrainageConfig.DEFAULT);
            System.out.println(one + ": " + plan.stats);
            assertTrue(plan.stats.streamCells() > 0);
        }
    }
}
