package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create's belts go with Manifold's lines to the keeper and come back (#2400). Run with {@code -PwithManifold} and Create;
 * without them this passes as skipped and the body ({@link ManifoldBeltsChecks}, which names their classes) is never
 * loaded.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ManifoldBeltsGameTest {
    private ManifoldBeltsGameTest() {}

    private static boolean active() {
        return CompatPatch.MANIFOLD_LINES.active() && ModList.get().isLoaded("create");
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBeltKeepsItsStacksThroughHandOverAndTakeBack(GameTestHelper helper) {
        if (active()) ManifoldBeltsChecks.keepsItsStacks(helper);
        else helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBeltTheEngineEmptiedComesBackEmpty(GameTestHelper helper) {
        if (active()) ManifoldBeltsChecks.comesBackEmpty(helper);
        else helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBeltBetweenTwoLinesJoinsThem(GameTestHelper helper) {
        if (active()) ManifoldBeltsChecks.joinsTwoLines(helper);
        else helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anEmptyBeltGoesWithItsHeadStoresGood(GameTestHelper helper) {
        if (active()) ManifoldBeltsChecks.emptyBeltGoes(helper);
        else helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHandedBeltHoldsStill(GameTestHelper helper) {
        if (active()) ManifoldBeltsChecks.handedBeltHoldsStill(helper);
        else helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void beltsAreKeptThroughARestart(GameTestHelper helper) {
        if (active()) ManifoldBeltsChecks.keptThroughARestart(helper);
        else helper.succeed();
    }
}
