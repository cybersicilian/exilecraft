package com.cybersicilian.exile.compat.numismatics;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Numismatics bridge (#507): a Vendor sells for copper from the purse, a Brass Depositor opens a toll for coins,
 * a Vendor buying pays into the purse, accounts are the Town Ledger, and Numismatics' own coins never appear. Run with
 * {@code ./gradlew :exile-compat:runGameTestServer -PwithNumismatics}; without the bridge's mods these pass as skipped
 * and the bodies ({@link NumismaticsChecks}, which name their classes) are never loaded.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NumismaticsGameTest {
    private NumismaticsGameTest() {}

    private static boolean skipped(GameTestHelper helper) {
        if (CompatPatch.NUMISMATICS.active()) return false;
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void vendorSellsForCopperFromThePurse(GameTestHelper helper) {
        if (!skipped(helper)) NumismaticsChecks.vendorSellsForCopperFromThePurse(helper);
    }

    @GameTest(template = "empty")
    public static void vendorBuyingPaysIntoThePurse(GameTestHelper helper) {
        if (!skipped(helper)) NumismaticsChecks.vendorBuyingPaysIntoThePurse(helper);
    }

    @GameTest(template = "empty")
    public static void brassDepositorOpensATollForCoins(GameTestHelper helper) {
        if (!skipped(helper)) NumismaticsChecks.brassDepositorOpensATollForCoins(helper);
    }

    @GameTest(template = "empty")
    public static void bankAccountsAreTheTownLedger(GameTestHelper helper) {
        if (!skipped(helper)) NumismaticsChecks.bankAccountsAreTheTownLedger(helper);
    }

    @GameTest(template = "empty")
    public static void numismaticsCoinsNeverAppear(GameTestHelper helper) {
        if (!skipped(helper)) NumismaticsChecks.numismaticsCoinsNeverAppear(helper);
    }

    @GameTest(template = "empty")
    public static void townBuysFromAStockedSalepoint(GameTestHelper helper) {
        if (!skipped(helper)) NumismaticsChecks.townBuysFromAStockedSalepoint(helper);
    }
}
