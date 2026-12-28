package com.cybersicilian.exile.rules;

import static com.cybersicilian.exile.rules.IndoorClimate.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class IndoorClimateTest {
    @Test void woodRequiresAnActualDryRoom() {
        for (boolean room : new boolean[]{false, true}) for (boolean sky : new boolean[]{false, true}) {
            for (double humidity : new double[]{0, 0.299, 0.3, 0.65, 1}) {
                var air = new CampRules.Weather(sky, true, false, 3, true, 22, humidity);
                double rate = cureRate(air, room);
                assertEquals(room && !sky && humidity < 0.3, rate > 0);
                if (rate > 0) assertEquals(CampRules.dryingRate(air), rate);
            }
        }
    }

    @Test void steamNeedsRealWaterHeatAndShelter() {
        var wet = new RoomClimate.Reading(26, 0.66);
        assertEquals(Session.STEAM, sauna(true, true, true, true, wet));
        assertEquals(Session.HEAT, sauna(true, true, true, false, wet));
        assertEquals(Session.HEAT, sauna(true, true, true, true, new RoomClimate.Reading(26, 0.65)));
        assertEquals(Session.COLD, sauna(true, true, true, true, new RoomClimate.Reading(25.9, 1)));
        assertEquals(Session.COLD, sauna(false, true, true, true, wet));
        assertEquals(Session.COLD, sauna(true, false, true, true, wet));
        assertEquals(Session.COLD, sauna(true, true, false, true, wet));
    }

    @Test void realPanCanTurnACuringRoomIntoASteamBath() {
        for (boolean wet : new boolean[]{false, true}) {
            var control = RoomClimate.Control.pan(wet ? 3 : 0, 4, true, false);
            var fx = new RoomClimate.Effects(true, 27, 9, 1, 0, 0, 0, 0, 0, .5, 0, control);
            var air = RoomClimate.read(fx, new RoomClimate.Outdoor(20, .5), 0);
            assertEquals(wet ? Session.STEAM : Session.HEAT, sauna(true, true, true, wet, air));
            assertEquals(wet ? RoomClimate.Wetness.DAMP : RoomClimate.Wetness.DRY, air.wetness());
            assertEquals(wet, DampExposure.active(true, air));
            assertEquals(!wet, cureRate(new CampRules.Weather(false,true,false,3,false,air.tempC(),air.humidity()), true) > 0);
        }
    }

    @Test void noCreditForInterruptedSessions() {
        for (Session mode : new Session[]{Session.HEAT, Session.STEAM}) {
            int t = mode.advance(0, false);
            for (int i = 1; i <= mode.seconds; i++) assertEquals(i, t = mode.advance(t, true));
            assertEquals(mode.seconds, mode.advance(t, true));
            assertEquals(0, mode.advance(t, false));
            assertEquals(0, Session.COLD.advance(t, true));
        }
    }
}
