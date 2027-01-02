package com.cybersicilian.exile.rules.forging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.HeatLevel;
import org.junit.jupiter.api.Test;

class ForgingRulesTest {
    @Test
    void qualityFollowsEfficiencySkillAndCap() {
        assertEquals(ForgeQuality.SUPERIOR, ForgeQuality.grade(6, 6, 0, ForgeQuality.MASTERWORK, false));
        assertEquals(ForgeQuality.FINE, ForgeQuality.grade(6, 8, 0, ForgeQuality.MASTERWORK, false));
        assertEquals(ForgeQuality.PLAIN, ForgeQuality.grade(6, 12, 0, ForgeQuality.MASTERWORK, false));
        assertEquals(ForgeQuality.ROUGH, ForgeQuality.grade(6, 20, 0, ForgeQuality.MASTERWORK, false));
        // Smithing's bonus lifts whole grades, never past Superior on its own.
        assertEquals(ForgeQuality.FINE, ForgeQuality.grade(6, 20, 2.0, ForgeQuality.MASTERWORK, false));
        assertEquals(ForgeQuality.SUPERIOR, ForgeQuality.grade(6, 8, 1.4, ForgeQuality.MASTERWORK, false));
        // A stone anvil caps it.
        assertEquals(ForgeQuality.PLAIN, ForgeQuality.grade(6, 6, 0, ForgeQuality.PLAIN, false));
        // Masterwork: a perfect piece and the chance.
        assertEquals(ForgeQuality.MASTERWORK, ForgeQuality.grade(6, 6, 2.0, ForgeQuality.MASTERWORK, true));
        assertEquals(ForgeQuality.SUPERIOR, ForgeQuality.grade(6, 7, 2.0, ForgeQuality.MASTERWORK, true));
    }

    @Test
    void heatClimbsTowardsTheFireAndCoolsInAir() {
        double steelWork = 950;
        double onWood = ForgeHeat.ticksToHeat(ForgeHeat.AMBIENT, HeatLevel.FIRE.celsius(), steelWork);
        double onLava = ForgeHeat.ticksToHeat(ForgeHeat.AMBIENT, HeatLevel.HOT.celsius(), steelWork);
        assertTrue(onWood > 140 && onWood < 180, "wood " + onWood);
        assertTrue(onLava > 80 && onLava < 100, "lava " + onLava);
        assertEquals(-1, ForgeHeat.ticksToHeat(20, 900, 950));
        double heated = ForgeHeat.heated(ForgeHeat.AMBIENT, HeatLevel.FIRE.celsius(), onWood);
        assertEquals(steelWork, heated, 0.5);
        // A fire never cools a hotter piece.
        assertEquals(1300, ForgeHeat.heated(1300, HeatLevel.FIRE.celsius(), 100), 1e-9);
        double after = ForgeHeat.cooled(1100, 200, 0);
        assertTrue(after < 960 && after > 930, "cooled " + after);
        assertTrue(ForgeHeat.cooled(1100, 200, 0.25) > after);
    }

    /**
     * The feel pass (#300): out of a wood fire steel stays workable about 9 s, out of lava about 25 s, and at the
     * anvil's 8-tick strike rhythm a pick head (40 pixels) is drawn within one wood heat.
     */
    @Test
    void workingWindowsBuyTime() {
        double steelWork = 950;
        double onWood = window(HeatLevel.FIRE.celsius() * 0.98, steelWork);
        double onLava = window(HeatLevel.HOT.celsius() * 0.98, steelWork);
        assertTrue(onWood > 160 && onWood < 200, "wood window " + onWood);
        assertTrue(onLava > 470 && onLava < 520, "lava window " + onLava);
        int strikeTicks = 8;   // WorkpieceBlockEntity.STRIKE_TICKS
        int pickBlows = (int) Math.ceil(40 * (1 - DrawGrid.LUMP_SHARE) / DrawGrid.PUSH);
        assertTrue(pickBlows * strikeTicks < onWood, "pick head " + pickBlows * strikeTicks + " ticks");
    }

    /** Ticks a piece at {@code from} takes to cool in still air to {@code to}. */
    private static double window(double from, double to) {
        double ticks = 0;
        while (ForgeHeat.cooled(from, ticks, 0) >= to) {
            ticks++;
        }
        return ticks;
    }

    @Test
    void temperFollowsQuenchHeat() {
        assertEquals(Temper.SOFT, Temper.at(700, 950));
        assertEquals(Temper.BLUE, Temper.at(740, 950));
        assertEquals(Temper.BRONZE, Temper.at(820, 950));
        assertEquals(Temper.STRAW, Temper.at(930, 950));
    }

    @Test
    void aNoviceCanTimeASafeStrawTemperAndPracticeWidensTheWindow() {
        double work = 950;
        assertEquals(Temper.STRAW, Temper.at(895, work));
        assertTrue(!Temper.shockRisk(895, work, false));
        assertTrue(Temper.shockRisk(940, work, false));
        assertTrue(!Temper.shockRisk(940, work, true));
        assertTrue(Temper.shockRisk(980, work, true));
    }

    @Test
    void heatLevelsOrderAndParse() {
        assertTrue(HeatLevel.HOT.reaches(HeatLevel.FIRE));
        assertTrue(!HeatLevel.FIRE.reaches(HeatLevel.BLAZING));
        assertEquals(HeatLevel.BLAZING, HeatLevel.byId("Blazing").orElseThrow());
    }
}
