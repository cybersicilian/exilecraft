package com.cybersicilian.exile.rules.wild;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.weather.Forecast;
import com.cybersicilian.exile.rules.weather.Storm;
import java.util.List;
import org.junit.jupiter.api.Test;

class WildVoicesTest {
    @Test
    void theChorusIsFullestAtSunrise() {
        assertEquals(0, WildVoices.dawn(0.0));
        assertEquals(0, WildVoices.dawn(0.5));
        assertEquals(1, WildVoices.dawn(0.76), 1e-9);
        assertTrue(WildVoices.dawn(0.73) > 0 && WildVoices.dawn(0.73) < WildVoices.dawn(0.75));
    }

    @Test
    void aCricketIsAThermometer() {
        assertEquals(0, WildVoices.cricketInterval(5));
        assertEquals(0, WildVoices.cricketInterval(45));
        assertTrue(WildVoices.cricketInterval(30) < WildVoices.cricketInterval(20));
        assertTrue(WildVoices.cricketInterval(20) < WildVoices.cricketInterval(10));
        assertEquals(110, WildVoices.cricketChirpsPerMinute(20), 1e-9);
    }

    @Test
    void cicadasKeepToHotDays() {
        assertTrue(WildVoices.cicadas(0.0, 25));
        assertFalse(WildVoices.cicadas(0.0, 12));
        assertFalse(WildVoices.cicadas(0.5, 25));
        assertTrue(WildVoices.night(0.5) && !WildVoices.night(0.0));
    }

    @Test
    void frogsCallBeforeAStormAndNotOtherwise() {
        Storm coming = new Storm(1, Storm.Kind.THUNDER, 1, 1000, 0, 100, -1, 0, true, 1);
        Storm passing = new Storm(2, Storm.Kind.THUNDER, 1, 1000, 0, 100, 1, 0, true, 1);
        Storm rain = new Storm(3, Storm.Kind.RAIN, 0, 1000, 0, 100, -1, 0, true, 1);
        assertTrue(WildVoices.frogsCall(List.of(coming), 0, 0, Forecast.DAY));
        assertFalse(WildVoices.frogsCall(List.of(coming), 0, 0, 100));
        assertFalse(WildVoices.frogsCall(List.of(passing, rain), 0, 0, Forecast.DAY));
        assertFalse(WildVoices.frogsCall(List.of(), 0, 0, Forecast.DAY));
    }
}
