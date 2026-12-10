package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Ritual of Cleansing burns jar Resonance to clear a chunk's pollution (#2989, magic-industry seam 3). Ars is in
 * Core's dev run only with {@code -PwithMagic}; without it this passes as skipped and the body is never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CleansingRitualGameTest {
    private CleansingRitualGameTest() {}

    @GameTest(template = "empty")
    public static void cleansingBurnsJarResonanceToClearTheAir(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ExileCompat.ARS)) { helper.succeed(); return; }
        com.cybersicilian.exile_core.compat.ars.CleansingChecks.aPulseBurnsJarResonanceToClearTheAir(helper);
    }
}
