package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.WaterCapture.Draw;
import org.junit.jupiter.api.Test;

class WaterCaptureTest {
    @Test
    void aDesertCisternCatchesNothingAPlainsOneDoes() {
        assertEquals(0, WaterCapture.rainMb(9, 0.0, 12000), 1e-9);
        assertEquals(9 * 4 * 0.4 * 10, WaterCapture.rainMb(9, 0.4, 12000), 1e-9); // ten minutes
        assertTrue(WaterCapture.rainMb(9, 0.9, 1200) > WaterCapture.rainMb(9, 0.4, 1200));
        assertEquals(0, WaterCapture.rainMb(-3, 0.5, 1200), 1e-9);
    }

    @Test
    void dewWorksInDesertsAndStaysUnderTheCap() {
        int desert = WaterCapture.dewMb(25, 0.0), swamp = WaterCapture.dewMb(4, 0.9), mild = WaterCapture.dewMb(8, 0.4);
        assertEquals(125, desert); // full drop, bone dry air: half of 250
        assertTrue(desert > swamp, "a cold desert night out-dews a warm damp one");
        assertTrue(mild >= WaterCapture.DEW_FLOOR_MB);
        assertEquals(WaterCapture.DEW_FLOOR_MB, WaterCapture.dewMb(0, 0));
        assertEquals(WaterCapture.DEW_MAX_MB, WaterCapture.dewMb(40, 1.0));
    }

    @Test
    void rechargeFollowsDownfallAndNeverFallsToZero() {
        assertEquals(WaterCapture.RECHARGE_FLOOR_MB_DAY, WaterCapture.rechargeMb(0.0, false));
        assertEquals(1200, WaterCapture.rechargeMb(0.4, false));
        assertEquals(1800, WaterCapture.rechargeMb(0.4, true));
        assertEquals(4500, WaterCapture.rechargeMb(1.0, true));
    }

    @Test
    void overdrawDropsTheTableAndItRecharges() {
        assertEquals(new Draw(900, 100), WaterCapture.draw(1000, 100));
        assertEquals(new Draw(0, 40), WaterCapture.draw(40, 1000));
        assertEquals(new Draw(0, 0), WaterCapture.draw(-5, 10));
        int held = WaterCapture.AQUIFER_MB;
        held = WaterCapture.draw(held, 15000).heldMb();
        assertEquals(1000, held);
        assertEquals(0.0625, WaterCapture.tableLevel(held), 1e-9);
        assertEquals(WaterCapture.AQUIFER_MB, WaterCapture.recharged(held, 100000));
        assertEquals(2200, WaterCapture.recharged(held, 1200));
    }

    @Test
    void openCisternsEvaporateOnlyWhenHot() {
        assertEquals(950, WaterCapture.afterEvaporation(1000, false, true));
        assertEquals(1000, WaterCapture.afterEvaporation(1000, true, true));
        assertEquals(1000, WaterCapture.afterEvaporation(1000, false, false));
    }

    @Test
    void catchmentAndNightsFollowThePlace() {
        assertEquals(9, WaterCapture.catchBlocks(false, 0));
        assertEquals(25, WaterCapture.catchBlocks(true, 25));
        assertEquals(24.0, WaterCapture.nightDropC(0.0), 1e-9);
        assertEquals(6.0, WaterCapture.nightDropC(0.9), 1e-9);
        assertEquals(125, WaterCapture.dewMb(WaterCapture.nightDropC(0.0), 0.0));
    }

    @Test
    void aSpringHouseSeepsByHumidityAndNeverRunsDry() {
        int desert = WaterCapture.springMbMinute(0.0, false, 30, false);
        int plains = WaterCapture.springMbMinute(0.4, false, 15, false);
        int swamp = WaterCapture.springMbMinute(0.9, false, 20, false);
        assertEquals(WaterCapture.SPRING_FLOOR_MB_MINUTE, desert, "a desert spring house still trickles");
        assertEquals(120, plains);
        assertTrue(swamp > plains && plains > desert);
        assertEquals(180, WaterCapture.springMbMinute(0.4, true, 15, false), "water near raises the seep by half");
        assertEquals(WaterCapture.SPRING_TANK_MB, 8000);
    }

    @Test
    void rainAddsTheRoofAndFrostSkinsTheBasin() {
        int dry = WaterCapture.springMbMinute(0.6, false, 15, false);
        int wet = WaterCapture.springMbMinute(0.6, false, 15, true);
        assertEquals(dry + (int) Math.round(WaterCapture.rainMb(WaterCapture.SPRING_ROOF, 0.6, WaterCapture.MINUTE_TICKS)), wet);
        int frozen = WaterCapture.springMbMinute(0.6, false, -5, true);
        assertEquals(Math.round(dry * WaterCapture.SPRING_FROZEN), frozen, "under ice a quarter seeps and the roof takes snow");
        assertTrue(WaterCapture.springMbMinute(0.0, false, -20, false) > 0, "a frozen desert still gives a little");
    }

    @Test
    void aCairnInTheCloudDrinksItAllDay() {
        assertTrue(WaterCapture.inCloud(false, 256), "the overworld's cloud starts at the layer's underside");
        assertFalse(WaterCapture.inCloud(false, 255));
        assertTrue(WaterCapture.inCloud(true, 296), "the Welkin's cloud runs up to the sea's top");
        assertFalse(WaterCapture.inCloud(true, 297));
        assertEquals(WaterCapture.CLOUD_MB_DAY, WaterCapture.cloudMb(24000), 1e-9);
        assertTrue(WaterCapture.cloudMb(24000) > WaterCapture.DEW_MAX_MB, "the cloud gives more than the best dew");
    }
}
