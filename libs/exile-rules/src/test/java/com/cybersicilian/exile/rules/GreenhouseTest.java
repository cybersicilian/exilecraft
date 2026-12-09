package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.RoomClimate.Outdoor;
import com.cybersicilian.exile.rules.RoomClimate.Warmth;
import org.junit.jupiter.api.Test;

class GreenhouseTest {
    static final Outdoor WINTER = new Outdoor(-12, 0.5), SPRING = new Outdoor(8, 0.5), SUMMER = new Outdoor(24, 0.4);

    @Test
    void aBurningStoveHoldsWarmThroughAWinterNight() {
        var held = Greenhouse.hold(WINTER, true, false, 0);
        assertEquals(Warmth.WARM, held.warmth());
        assertTrue(held.cropsGrow());
        assertTrue(Greenhouse.outOfSeason(held));
    }

    @Test
    void aColdStoveLetsTheWinterNightFreezeIt() {
        var held = Greenhouse.hold(WINTER, false, false, 0);
        assertFalse(held.cropsGrow());
        assertFalse(Greenhouse.outOfSeason(held));
    }

    @Test
    void springSunAloneWarmsTheGlass() {
        assertTrue(Greenhouse.outOfSeason(Greenhouse.hold(SPRING, false, false, 1)));
    }

    @Test
    void aShutHouseOverheatsInSummerSunAndTheVentCoolsIt() {
        assertEquals(Warmth.HOT, Greenhouse.hold(SUMMER, false, false, 1).warmth());
        assertEquals(Warmth.WARM, Greenhouse.hold(SUMMER, false, true, 1).warmth());
    }

    @Test
    void theGlassNeverReadsColderThanTheOpenAir() {
        for (Outdoor o : new Outdoor[] {WINTER, SPRING, SUMMER, new Outdoor(35, 0.1)})
            for (boolean vent : new boolean[] {false, true})
                assertTrue(Greenhouse.hold(o, false, vent, 0).tempC() >= o.tempC());
    }

    @Test
    void biggerHousesBurnFasterAndStokingIsCapped() {
        assertTrue(Greenhouse.burnTicks(1600, 49) < Greenhouse.burnTicks(1600, 9));
        assertEquals(Greenhouse.burnTicks(1600, 1), Greenhouse.burnTicks(1600, 9));
        assertEquals(100 + Greenhouse.MAX_BURN_TICKS, Greenhouse.stoke(100, 0, Long.MAX_VALUE / 4));
        assertEquals(150, Greenhouse.stoke(100, 120, 30));
    }

    @Test
    void theStovesFuelLoadFillsItInOneGo() {
        long coal = Greenhouse.burnTicks(1600, 9);
        int load = Greenhouse.fuelToFill(0, coal);
        assertTrue(load > 1, "a cold stove wants more than one coal");
        assertTrue(load * coal >= Greenhouse.MAX_BURN_TICKS && (load - 1) * coal < Greenhouse.MAX_BURN_TICKS);
        assertEquals(1, Greenhouse.fuelToFill(Greenhouse.MAX_BURN_TICKS - 1, coal));
        assertEquals(0, Greenhouse.fuelToFill(Greenhouse.MAX_BURN_TICKS, coal));
    }
}
