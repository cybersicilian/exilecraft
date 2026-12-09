package com.cybersicilian.exile.rules.economy;

import com.cybersicilian.exile.rules.calendar.Season;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonYieldTest {
    /** The fixture the Rust rules read too. */
    @Test
    void seasonsMatchTheSharedFixture() throws Exception {
        var in = getClass().getResourceAsStream("/economy/seasons.txt");
        assertNotNull(in, "fixture on the test classpath");
        Map<String, List<Double>> curves = new HashMap<>();
        int checked = 0;
        try (var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.trim().split("\\s+");
                switch (f[0]) {
                    case "curve" -> {
                        List<Double> c = new ArrayList<>();
                        for (int i = 2; i < f.length; i++) c.add(Double.parseDouble(f[i]));
                        curves.put(f[1], c);
                    }
                    case "yield" -> {
                        assertEquals(Double.parseDouble(f[4]), SeasonYield.factor(curves.get(f[1]),
                                Integer.parseInt(f[2]), Double.parseDouble(f[3])), 1e-12, line);
                        checked++;
                    }
                    default -> {
                        assertEquals(Double.parseDouble(f[3]), SeasonYield.spoilScale(
                                Season.values()[Integer.parseInt(f[1])], Double.parseDouble(f[2])), 1e-12, line);
                        checked++;
                    }
                }
            }
        }
        assertTrue(checked >= 15);
    }

    @Test
    void anUnknownPlaceHasTheEvenYear() {
        assertEquals(1, SeasonYield.factor(List.of(0.0, 6.0), null));
        assertEquals(1, SeasonYield.spoilScale(null));
    }

    @Test
    void offSeasonBelowHalf() {
        assertTrue(SeasonYield.offSeason(0.4));
        assertFalse(SeasonYield.offSeason(0.5));
    }
}
