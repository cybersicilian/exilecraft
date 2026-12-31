package com.cybersicilian.exile.rules.wiring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

final class SignalLevelsTest {
    @Test void eachPossibleBundleRoundTripsAndStrandsAreIndependent() {
        for (int packed = 0; packed <= 0xffff; packed++) {
            SignalLevels bundle = new SignalLevels(packed);
            int rebuilt = 0;
            for (WireColour c : WireColour.values()) {
                int shift = c.ordinal() * 4;
                rebuilt |= bundle.get(c) << shift;
                assertEquals(packed & ~(15 << shift), bundle.with(c, 0).packed());
                assertSame(bundle, bundle.with(c, bundle.get(c)));
            }
            assertEquals(packed, rebuilt);
        }
    }

    @Test void oldSavesGiveFullStrengthOnlyToLitColours() {
        for (int mask = 0; mask < 16; mask++) {
            SignalLevels migrated = SignalLevels.fromLit(mask);
            for (WireColour c : WireColour.values())
                assertEquals((mask & (1 << c.ordinal())) == 0 ? 0 : 15, migrated.get(c));
        }
    }

    @Test void outOfRangeSourcesStayInsideTheirStrand() {
        SignalLevels bundle = SignalLevels.OFF.with(WireColour.BLUE, 7).with(WireColour.RED, Integer.MAX_VALUE);
        assertEquals(15, bundle.get(WireColour.RED));
        assertEquals(7, bundle.get(WireColour.BLUE));
        assertEquals(0x70, bundle.with(WireColour.RED, -1).packed());
    }
}
