package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Single-kind slots (#265): perks open them as many as their grants say, an ore bag takes ore and refuses blocks, a
 * hod takes blocks and refuses ore, pickups top up a slot already holding the same item, and shift-click moves a
 * stack between the bag and a kind slot (#2803). Without Curios these pass
 * as skipped, and the bodies ({@link KindSlotChecks}, which name Curios' classes) are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KindSlotGameTest {
    private KindSlotGameTest() {}

    private static boolean skipped(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.CURIOS)) return false;
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void perksOpenKindSlotsAsTheirGrantsSay(GameTestHelper helper) {
        if (!skipped(helper)) KindSlotChecks.perksOpenKindSlotsAsTheirGrantsSay(helper);
    }

    @GameTest(template = "empty")
    public static void kindSlotTakesItsKindAndRefusesOthers(GameTestHelper helper) {
        if (!skipped(helper)) KindSlotChecks.kindSlotTakesItsKindAndRefusesOthers(helper);
    }

    @GameTest(template = "empty")
    public static void pickupsTopUpAKindSlot(GameTestHelper helper) {
        if (!skipped(helper)) KindSlotChecks.pickupsTopUpAKindSlot(helper);
    }

    @GameTest(template = "empty")
    public static void shiftClickMovesBetweenTheBagAndAKindSlot(GameTestHelper helper) {
        if (!skipped(helper)) KindSlotChecks.shiftClickMovesBetweenTheBagAndAKindSlot(helper);
    }
}
