package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.RegionKind.Sample;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegionSurveyTest {
    /** A 10 by 10 grid of probes 32 blocks apart: 70 wood, 20 open, 10 river. */
    private static List<Sample> grid() {
        List<Sample> out = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                int n = i * 10 + j;
                Ground g = n < 70 ? Ground.WOOD : n < 90 ? Ground.OPEN : Ground.RIVER;
                out.add(new Sample(i * 32, j * 32, g == Ground.RIVER ? 40 : 70 + n, g));
            }
        }
        return out;
    }

    @Test
    void areaIsProbesTimesSpacingSquared() {
        assertEquals(100L * 32 * 32, RegionSurvey.of(grid(), 63).area());
    }

    @Test
    void sharesAreLargestFirstAndSumToAHundred() {
        RegionSurvey s = RegionSurvey.of(grid(), 63);
        assertEquals(Ground.WOOD, s.ground().get(0).ground());
        assertEquals(70, s.ground().get(0).percent());
        assertEquals(100, s.ground().stream().mapToInt(RegionSurvey.Share::percent).sum());
    }

    @Test
    void heightSpanIgnoresWater() {
        RegionSurvey s = RegionSurvey.of(grid(), 63);
        assertEquals(70, s.low());
        assertEquals(159, s.high());
    }

    @Test
    void emptyRegionIsAtSeaLevel() {
        RegionSurvey s = RegionSurvey.of(List.of(), 63);
        assertEquals(0, s.area());
        assertEquals(63, s.low());
        assertTrue(s.ground().isEmpty());
    }
}
