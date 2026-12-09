package com.cybersicilian.exile_core.compat.ie;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Machine upgrades on Immersive Engineering's kept machines (#2407): a coke oven with a brass speed upgrade against it
 * counts its batch down faster than one tick a tick. Without IE this passes as skipped and its body
 * ({@link IeUpgradeChecks}, which names IE's classes) is never loaded; nothing else changes without IE, since the mixins
 * apply only with it ({@code CompatMixinPlugin}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IeUpgradesGameTest {
    private IeUpgradesGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSpeedUpgradeCooksTheCokeFaster(GameTestHelper helper) {
        if (ModList.get().isLoaded("immersiveengineering")) IeUpgradeChecks.aSpeedUpgradeCooksTheCokeFaster(helper);
        else helper.succeed();
    }
}
