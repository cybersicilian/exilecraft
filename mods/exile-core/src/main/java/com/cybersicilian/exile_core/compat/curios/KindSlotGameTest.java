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
 * stack between the bag and a kind slot (#2803), in the worn Sophisticated backpack's inventory too (#2819). Without
 * Curios these pass as skipped (the worn-pack one without Sophisticated Backpacks as well), and the bodies
 * ({@link KindSlotChecks}, {@link PackKindSlotChecks}, which name those mods' classes) are never loaded.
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

    @GameTest(template = "empty")
    public static void shiftClickInTheWornPackMovesBetweenTheBagAndAKindSlot(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ExileCompat.SOPHISTICATED_BACKPACKS)) helper.succeed();
        else if (!skipped(helper)) PackKindSlotChecks.shiftClickInTheWornPackMovesBetweenTheBagAndAKindSlot(helper);
    }

    @GameTest(template = "empty")
    public static void fullBackpacksKeepCargoAcrossPlacementAndPickup(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ExileCompat.SOPHISTICATED_BACKPACKS)) helper.succeed();
        else if (!skipped(helper)) PackTransferChecks.allTiers(helper);
    }
}
