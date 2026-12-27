package com.cybersicilian.exile.rules.sea;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.character.Effects;
import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile.rules.character.Species;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CarciniTest {
    @Test void eligibilityAndHouseholdSelection() {
        assertTrue(WaterBreathers.eligible("crustfolk"));
        assertFalse(WaterBreathers.eligible("Crustfolk"));
        assertFalse(WaterBreathers.eligible(""));
        assertFalse(WaterBreathers.eligible(null));
        Species shell = new Species("crustfolk", "Carcini", "", "shell", "", "", "", "holdfolk", Effects.NONE, "", Map.of());
        Species merrow = new Species("tidekin", "Merrow", "", "gills", "", "", "", "settler", Effects.NONE, "", Map.of());
        for (int seed = 0; seed < 100; seed++) {
            var mix = Folk.weighted(seed, Map.of(shell, 1, merrow, 1), "crustfolk");
            assertEquals("crustfolk", mix.get(0).species());
            assertEquals(100, mix.stream().mapToInt(Folk.Share::percent).sum());
            assertTrue(List.of("crustfolk", "tidekin").contains(Folk.next(mix, Map.of())));
            var home = new Folk.Place("hold", "Hold", "fathom", 0, 0, mix);
            assertEquals(List.of(home), Folk.offer(List.of(home), "crustfolk", seed, 3));
        }
    }
}
