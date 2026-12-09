package com.cybersicilian.exile_core.compat.ae2;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * AE2's quantum link runs on the beam (#1104), a wiring signal stops its molecular assembler (#1355), and the assembler
 * runs only learned patterns (#2575); only the Resonium cell holds blocks (#950). AE2 is in
 * Core's dev run only with {@code -PwithAe2}; without it these pass as skipped, and the bodies ({@link Ae2BeamChecks},
 * {@link Ae2AssemblerChecks}, which name AE2's classes) are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Ae2BeamGameTest {
    private Ae2BeamGameTest() {}

    private static boolean skipped(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.AE2)) return false;
        helper.succeed();
        return true;
    }

    @GameTest(template = "room7", timeoutTicks = 300)
    public static void quantumLinkRunsWhileTheBeamLasts(GameTestHelper helper) {
        if (!skipped(helper)) Ae2BeamChecks.linkRunsWhileTheBeamLasts(helper);
    }

    @GameTest(template = "room7", timeoutTicks = 300)
    public static void quantumLinkWaitsForBothBeams(GameTestHelper helper) {
        if (!skipped(helper)) Ae2BeamChecks.linkWaitsForBothBeams(helper);
    }

    /** Not a beam case: a redstone signal stops the molecular assembler (#1355). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void assemblerStopsOnASignal(GameTestHelper helper) {
        if (!skipped(helper)) Ae2AssemblerChecks.assemblerStopsOnASignal(helper);
    }

    /** Not a beam case: the assembler runs only patterns its owner has learned by hand (#2575). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void assemblerNeedsItsOwnersPattern(GameTestHelper helper) {
        if (!skipped(helper)) Ae2AssemblerChecks.assemblerNeedsItsOwnersPattern(helper);
    }

    /** Not a beam case: ExtendedAE's Assembler Matrix runs only patterns its owner has learned (#2595). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void assemblerMatrixNeedsItsOwnersPattern(GameTestHelper helper) {
        if (!skipped(helper)) Ae2AssemblerChecks.assemblerMatrixNeedsItsOwnersPattern(helper);
    }

    /** Not a beam case: only the Resonium (4k) cells hold placeable blocks (#950, {@code BasicCellRefusesBlocksMixin}). */
    @GameTest(template = "empty")
    public static void onlyTheResoniumCellHoldsBlocks(GameTestHelper helper) {
        if (!skipped(helper)) Ae2CellChecks.onlyTheResoniumCellHoldsBlocks(helper);
    }

    @GameTest(template = "empty")
    public static void spatialPortTakesTheBeam(GameTestHelper helper) {
        if (!skipped(helper)) Ae2BeamChecks.spatialPortTakesTheBeam(helper);
    }
}
