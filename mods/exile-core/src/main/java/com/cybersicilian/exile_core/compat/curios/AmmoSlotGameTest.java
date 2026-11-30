package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Dedicated ammo slots (arrows and bullets): one of each to start, three at most; a bow draws from them before the
 * bag and after the hands; pickups top up a slot already holding the same ammo; guns' adapters count and spend bullets. Without Curios these pass as skipped, and the bodies
 * ({@link AmmoSlotChecks}, which name Curios' classes) are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AmmoSlotGameTest {
    private AmmoSlotGameTest() {}

    private static boolean skipped(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.CURIOS)) return false;
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void slotsGrowFromOneToThree(GameTestHelper helper) {
        if (!skipped(helper)) AmmoSlotChecks.slotsGrowFromOneToThree(helper);
    }

    @GameTest(template = "empty")
    public static void bowDrawsFromTheAmmoSlotBeforeTheBag(GameTestHelper helper) {
        if (!skipped(helper)) AmmoSlotChecks.bowDrawsFromTheAmmoSlotBeforeTheBag(helper);
    }

    @GameTest(template = "empty")
    public static void pickupsTopUpTheAmmoSlot(GameTestHelper helper) {
        if (!skipped(helper)) AmmoSlotChecks.pickupsTopUpTheAmmoSlot(helper);
    }

    @GameTest(template = "empty")
    public static void bulletSlotIsCountedSpentAndToppedUp(GameTestHelper helper) {
        if (!skipped(helper)) AmmoSlotChecks.bulletSlotIsCountedSpentAndToppedUp(helper);
    }
}
