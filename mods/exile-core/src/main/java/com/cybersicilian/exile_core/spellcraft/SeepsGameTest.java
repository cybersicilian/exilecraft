package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Resonance seeps (#2507): the per-tick and per-day caps, and no seep outside a Starfall crater. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SeepsGameTest {
    private SeepsGameTest() {}

    @GameTest(template = "empty")
    public static void aSeepGivesSlowlyAndFinitely(GameTestHelper h) {
        h.assertTrue(Seeps.allowed(100, 0, 0) == Seeps.RATE, "a tick gives at most the rate");
        h.assertTrue(Seeps.allowed(100, 0, Seeps.RATE) == 0, "a tick's rate is spent");
        h.assertTrue(Seeps.allowed(3, 0, 0) == 3, "a small draw gets what it asks");
        h.assertTrue(Seeps.allowed(100, Seeps.DAILY - 2, 0) == 2, "the day's cap holds");
        h.assertTrue(Seeps.allowed(100, Seeps.DAILY, 0) == 0, "a spent seep gives nothing till morning");
        h.assertTrue(Seeps.seep(h.getLevel(), h.absolutePos(BlockPos.ZERO)) == null, "a test plot is no crater");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void lensReadsDailySupplyWhileTapsShareTheirLimits(GameTestHelper h) {
        Seeps.Tally tally = new Seeps.Tally();
        long crater = 42, day = 10, tick = 0;
        h.assertTrue(Scan.motes(tally.dailyLeft(day, tick, crater)) == 12, "full crater shows twelve motes");
        h.assertTrue(tally.take(day, tick, crater, 5, false) == 5, "simulation offers the tick rate");
        h.assertTrue(tally.dailyLeft(day, tick, crater) == 1000, "simulation does not spend supply");
        for (; tick < 100; tick++) {
            h.assertTrue(tally.take(day, tick, crater, 5, true) == 5, "draw five per tick");
            h.assertTrue(tally.take(day, tick, crater, 5, true) == 0, "second tap shares tick limit");
        }
        h.assertTrue(Scan.motes(tally.dailyLeft(day, tick - 1, crater)) == 6, "half supply shows six even after a draw");
        h.assertTrue(Scan.motes(tally.dailyLeft(day, tick, crater)) == 6, "half supply shows six on an idle tick");
        for (; tick < 199; tick++) tally.take(day, tick, crater, 5, true);
        h.assertTrue(tally.take(day, tick, crater, 4, true) == 4, "draw down to one");
        h.assertTrue(Scan.motes(tally.dailyLeft(day, tick, crater)) == 1, "one mB shows one mote");
        h.assertTrue(tally.take(day, tick, crater, 5, true) == 1, "last mB remains available in tick");
        h.assertTrue(Scan.motes(tally.dailyLeft(day, tick, crater)) == 0, "spent supply shows no motes");
        h.assertTrue(tally.take(day, tick + 1, crater, 5, true) == 0, "daily cap persists on next tick");
        h.assertTrue(Scan.motes(tally.dailyLeft(day + 1, tick + 1, crater)) == 12, "new day restores motes");
        h.assertTrue(tally.take(day + 1, tick + 1, crater, 5, true) == 5, "new day permits a draw");
        h.assertTrue(tally.dailyLeft(day + 1, tick + 1, crater) == 995, "draw updates new day's supply");
        h.succeed();
    }
}
