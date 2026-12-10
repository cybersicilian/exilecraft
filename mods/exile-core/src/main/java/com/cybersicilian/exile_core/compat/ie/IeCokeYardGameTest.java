package com.cybersicilian.exile_core.compat.ie;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The coke oven's yard (#2729): coal in a chest beside a formed coke oven is carried in and coked on the oven's own
 * clock, its coke and a bucket of creosote come back out to the chest, and the load is a row on the Jobs band. Without
 * IE this passes as skipped and its body ({@link IeCokeYardChecks}, which names IE's classes) is never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IeCokeYardGameTest {
    private IeCokeYardGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aYardCarriesCoalInAndCokeAndCreosoteOut(GameTestHelper helper) {
        if (ModList.get().isLoaded("immersiveengineering")) IeCokeYardChecks.aYardCarriesCoalInAndCokeAndCreosoteOut(helper);
        else helper.succeed();
    }
}
