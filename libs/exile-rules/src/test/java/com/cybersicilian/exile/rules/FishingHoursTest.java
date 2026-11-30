package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cybersicilian.exile.rules.FishingHours.Span;
import java.util.List;
import org.junit.jupiter.api.Test;

class FishingHoursTest {
    @Test
    void dayTicksAreClockHours() {
        assertEquals(6, FishingHours.clockHour(0));
        assertEquals(12, FishingHours.clockHour(6000));
        assertEquals(0, FishingHours.clockHour(18000));
        assertEquals(6, FishingHours.clockHour(24000));
    }

    @Test
    void aNightFishBitesFromDuskToDawn() {
        assertEquals("18:00-06:00", FishingHours.clock(List.of(new Span(12000, 24000))));
    }

    @Test
    void rangesAcrossTheDaysEndAreJoined() {
        // Tide's mooneye: 0-1000 and 12000-24000 are one stretch, 18:00 to 07:00
        assertEquals("18:00-07:00", FishingHours.clock(List.of(new Span(0, 1000), new Span(12000, 24000))));
    }

    @Test
    void separateRangesStaySeparate() {
        assertEquals("06:00-09:00, 15:00-18:00", FishingHours.clock(List.of(new Span(9000, 12000), new Span(0, 3000))));
    }

    @Test
    void allDayIsNoHoursAtAll() {
        assertEquals("", FishingHours.clock(List.of(new Span(0, 24000))));
        assertEquals("", FishingHours.clock(List.of()));
    }
}
