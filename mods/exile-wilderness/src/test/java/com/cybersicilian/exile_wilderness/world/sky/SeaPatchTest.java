package com.cybersicilian.exile_wilderness.world.sky;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.weather.CloudSea;
import com.cybersicilian.exile.rules.weather.Storm;
import org.junit.jupiter.api.Test;

/** The weather the cloud sea shows from above (docs/welkin.md, "What the sea shows"). */
class SeaPatchTest {
    @Test
    void stormsBelowShowByHowBadTheyAre() {
        SeaPatch rain = SeaPatch.below(storm(Storm.Kind.RAIN, true));
        SeaPatch thunder = SeaPatch.below(storm(Storm.Kind.THUNDER, true));
        SeaPatch funnel = SeaPatch.below(storm(Storm.Kind.TORNADO, true));
        assertNotNull(rain);
        assertNotNull(thunder);
        assertNotNull(funnel);
        assertFalse(rain.flashes(), "rain does not flash");
        assertTrue(thunder.flashes() && funnel.flashes(), "thunder lights the cloud from inside");
        assertTrue(rain.dark() < thunder.dark() && thunder.dark() < funnel.dark(), "worse storms are darker");
        assertNull(SeaPatch.below(storm(Storm.Kind.SANDSTORM, false)), "dust never reaches the cloud tops");
        assertNull(SeaPatch.below(storm(Storm.Kind.RAIN, false)), "a dry front shows nothing");
    }

    @Test
    void aThunderheadSwellsAsItBuildsAndFades() {
        SeaPatch young = SeaPatch.thunderhead(new CloudSea.Cell(1, 0, 0, 80, 0, 0, 10, 400));
        SeaPatch grown = SeaPatch.thunderhead(new CloudSea.Cell(1, 0, 0, 80, 0, 0, 200, 400));
        assertTrue(young.rise() < grown.rise() && young.dark() < grown.dark());
        assertFalse(grown.flashes(), "its flashes are the server's bolts");
    }

    private static Storm storm(Storm.Kind kind, boolean wet) {
        return new Storm(1, kind, kind.funnel() ? 1 : -1, 100, -200, 160, 0, 0, wet, 1);
    }
}
