package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.RoomClimate.Control;
import com.cybersicilian.exile.rules.RoomClimate.Effects;
import com.cybersicilian.exile.rules.RoomClimate.Outdoor;
import com.cybersicilian.exile.rules.RoomClimate.Reading;
import org.junit.jupiter.api.Test;

class RackClimateTest {
    private static Reading room(int volume, Control control) {
        Effects fx = new Effects(true, volume, 16, 0, 0, 0, 0, 0, 0, 0.5, 0, control);
        return RoomClimate.read(fx, new Outdoor(18, 0.5), 0);
    }

    private static CampRules.Weather weather(double humidity, boolean open, boolean raining) {
        return new CampRules.Weather(open, true, raining, 4, true, 35, humidity);
    }

    @Test void dryAirIsRequiredEvenWithWindSunAndHeat() {
        assertEquals(0, CampRules.dryingRate(weather(0.30, true, false), true));
        assertTrue(CampRules.dryingRate(weather(0.299, true, false), true) > 0);
        assertEquals(0, CampRules.dryingRate(weather(0.1, true, true), true));
        assertTrue(CampRules.dryingRate(weather(0.1, false, true), true) > 0);
        assertTrue(CampRules.dryingRate(weather(1, true, true), false) > 0);
    }

    @Test void addingSaltDriesTheRoomAndWaterCoversItUntilEvaporated() {
        Control salt = Control.pan(0, 3, false, false);
        Control wet = Control.pan(3, 3, false, false);
        assertEquals(0.2, room(48, salt).humidity(), 1e-9);
        assertEquals(0.8, room(48, wet).humidity(), 1e-9);
        assertEquals(0.5, room(48, salt.plus(wet)).humidity(), 1e-9);
        assertEquals(0.35, room(128, salt).humidity(), 1e-9);
        assertEquals(0, room(48, salt.plus(salt)).humidity());
        assertEquals(1, room(48, wet.plus(wet)).humidity());
        assertEquals(0, CampRules.dryingRate(weather(room(48, wet).humidity(), false, false), true));
        assertTrue(CampRules.dryingRate(weather(room(48, salt).humidity(), false, false), true) > 0);
    }

    @Test void thermalSupportWorksIndependentlyAndOnlyIndoors() {
        Control heat = Control.pan(0, 0, true, false);
        Control cold = Control.pan(0, 0, false, true);
        assertEquals(21, room(64, heat).tempC());
        assertEquals(11, room(64, cold).tempC());
        assertEquals(room(64, Control.NONE), room(64, heat.plus(cold)));
        Effects open = new Effects(false, 32, 16, 0, 0, 0, 0, 0, 0, 0.5, 0, Control.pan(0, 6, true, false));
        assertEquals(new Reading(18, 0.5), RoomClimate.read(open, new Outdoor(18, 0.5), 0));
    }
}
