package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.soil.SoilFertility;
import com.cybersicilian.exile_core.soil.SoilTable;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #912: a loaded cart costs its puller calories by load and distance; the seed drill holds its seed over spent soil. */
// The cart half lives in CartHaulCheck: NeoForge loads every @GameTestHolder class in every run, and a method that
// passes an Astikor cart to an Entity parameter makes the verifier load Astikor's classes, which crashed runs
// without Astikor (Exile Lens's runClient, 2026-12-11).
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CartHaulGameTest {

    private CartHaulGameTest() {}

    @GameTest(template = "empty")
    public static void loadedCartCostsCalories(GameTestHelper helper) {
        // Astikor is in the run only with -PwithAstikor (build.gradle); without it CartHaulCheck cannot even load
        // (NoClassDefFoundError on AbstractCargoCart, the first full run, 2026-12-14), so the cart half is skipped,
        // as every compat test is where its mod is missing.
        if (!net.neoforged.fml.ModList.get().isLoaded(Wheelbarrows.MODID)) {
            ExileCore.LOGGER.warn("CartHaulGameTest.loadedCartCostsCalories skipped: {} is not loaded (run with -PwithAstikor)", Wheelbarrows.MODID);
            helper.succeed();
            return;
        }
        CartHaulCheck.loadedCartCostsCalories(helper);
    }

    @GameTest(template = "empty")
    public static void drillHoldsSeedOnSpentSoil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.FARMLAND);
        BlockPos soil = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockState wheat = Blocks.WHEAT.defaultBlockState();
        Optional<SoilTable.Soil> kind = SoilTable.INSTANCE.soil(level.getBlockState(soil));
        if (kind.isEmpty()) { helper.fail("Farmland is no soil in the soil table"); return; }
        if (!SeedDrills.sows(level, soil.above(), wheat)) { helper.fail("The drill held its seed over fresh farmland"); return; }
        SoilFertility.set(level, soil, kind.get(), SoilNutrients.EMPTY);
        boolean sowed = SeedDrills.sows(level, soil.above(), wheat);
        SoilFertility.set(level, soil, kind.get(), kind.get().base());
        if (sowed) { helper.fail("The drill sowed wheat into spent farmland"); return; }
        helper.succeed();
    }
}
