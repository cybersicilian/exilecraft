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
}
