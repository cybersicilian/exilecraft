package com.cybersicilian.exile_core.compat.ae2;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.ExileCompat;
import java.util.List;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * AE2's quantum link runs on the beam (#1104), a wiring signal stops its molecular assembler (#1355), and the assembler
 * runs only learned patterns (#2575); only the Resonium cell holds blocks (#950); no FE or fluid P2P attunement and the
 * crafting terminal is your own grid (#953); processors need a clean room (#450). AE2 is in
 * Core's dev run only with {@code -PwithAe2}; without it these pass as skipped, and the bodies ({@link Ae2BeamChecks},
 * {@link Ae2AssemblerChecks}, {@link Ae2CleanRoomChecks}, which name AE2's classes) are never loaded.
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

    @GameTest(template = "room7", timeoutTicks = 100)
    public static void resoniumCanCondenseOneWholeSingularity(GameTestHelper helper) {
        if (!skipped(helper)) Ae2CondenserChecks.oneBatch(helper);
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

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void expandedPatternsReachTheAssembler(GameTestHelper helper) {
        if (!skipped(helper)) AssemblyPatternChecks.run(helper);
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

    /** Not a beam case: a bucket no longer turns an ME P2P into a fluid tunnel (#953, {@code P2PAttunementMixin}). */
    @GameTest(template = "empty")
    public static void bucketsNoLongerAttuneTunnels(GameTestHelper helper) {
        if (!skipped(helper)) Ae2TunnelChecks.bucketsNoLongerAttuneTunnels(helper);
    }

    /** A new operator gets the same valid hand recipes at a crafting terminal. */
    @GameTest(template = "empty")
    public static void craftingTerminalFollowsYourOwnGrid(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "ae2_terminal");
        try {
            ServerLevel level = helper.getLevel();
            CraftingInput input = CraftingInput.of(1, 1, List.of(new ItemStack(Items.OAK_LOG)));
            Optional<RecipeHolder<CraftingRecipe>> found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(found.isPresent(), "no crafting recipe takes one oak log");
            var own = com.cybersicilian.exile_core.crafting.StationAssignments.INSTANCE.forOwnGrid(level, input);
            helper.assertTrue(own.isPresent() && Ae2Grid.own(p, input, level, found).equals(own),
                    "a new operator can use the terminal for a valid hand recipe");
            helper.assertTrue(Ae2Grid.own(p, input, level, Optional.empty()).isEmpty(), "a missing match stays missing");
            var tooWide = CraftingInput.of(4, 1, java.util.Collections.nCopies(4, new ItemStack(Items.OAK_LOG)));
            helper.assertTrue(Ae2Grid.own(p, tooWide, level, found).isEmpty(), "a four-wide pattern needs a bench");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    /** Not a beam case: the inscriber makes no processor outside a clean room (#450, {@code InscriberCleanRoomMixin}). */
    @GameTest(template = "empty", batch = "rooms", timeoutTicks = 60)
    public static void inscriberMakesNoProcessorOutsideACleanRoom(GameTestHelper helper) {
        if (!skipped(helper)) Ae2CleanRoomChecks.inscriberMakesNoProcessorOutsideACleanRoom(helper);
    }

    /** Not a beam case: the inscriber makes a processor inside a clean room (#3038), the refusal's pass case. */
    @GameTest(template = "empty", batch = "rooms", timeoutTicks = 60)
    public static void inscriberMakesAProcessorInACleanRoom(GameTestHelper helper) {
        if (!skipped(helper)) Ae2CleanRoomChecks.inscriberMakesAProcessorInACleanRoom(helper);
    }

    @GameTest(template = "empty")
    public static void spatialPortTakesTheBeam(GameTestHelper helper) {
        if (!skipped(helper)) Ae2BeamChecks.spatialPortTakesTheBeam(helper);
    }

    /** A real transfer through a pylon frame: refused without the beam charge, made and paid from it with (#1248). */
    @GameTest(template = "room7", timeoutTicks = 200)
    public static void spatialTransferRunsOnTheBeam(GameTestHelper helper) {
        if (!skipped(helper)) Ae2BeamChecks.spatialTransferRunsOnTheBeam(helper);
    }
}
