package com.cybersicilian.exile.rules.perf;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ManualPinsTest {
    static final Map<String, String> APPLIED = Map.of("render_distance", "12", "clouds", "fancy", "shaders", "on");

    @Test
    void untouchedSettingsStayFree() {
        assertEquals(Set.of(), ManualPins.update(Set.of(), APPLIED, APPLIED));
    }

    @Test
    void aChangedSettingIsPinned() {
        Map<String, String> now = Map.of("render_distance", "16", "clouds", "fancy", "shaders", "on");
        assertEquals(Set.of("render_distance"), ManualPins.update(Set.of(), APPLIED, now));
    }

    @Test
    void pinsAreKeptEvenWhenTheValueMatchesAgain() {
        assertEquals(Set.of("clouds"), ManualPins.update(Set.of("clouds"), APPLIED, APPLIED));
    }

    @Test
    void missingSettingsPinNothing() {
        Map<String, String> now = Map.of("render_distance", "12");
        assertEquals(Set.of(), ManualPins.update(Set.of(), APPLIED, now));
        assertEquals(Set.of(), ManualPins.update(Set.of(), Map.of(), now));
    }
}
