package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.SeamBlocks;
import com.cybersicilian.exile_wilderness.world.noise.NoiseRewiring;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.CubicSpline;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouterData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The globe's layers on plain teleports (#1574, #1575): the Core loads with seams for floor and roof, a fall through
 * the Undergarden's floor comes out under the Nether's roof at half the coordinates, a climb through the Nether's roof
 * comes out over the Undergarden's floor at twice them, and a fall through the Core's floor comes up on its far side,
 * turned over. Each arrival is a hollow with its lantern. A test server without the Undergarden skips that part.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class GlobeGameTest {
    private GlobeGameTest() {
    }

    @GameTest(template = "empty")
    public static void eachFloorKeepsItsOwnTier(GameTestHelper helper) {
        helper.assertTrue(GlobeLayers.floorSeam(GlobeLayers.HIVE) == SeamBlocks.HIVE_SEAM.get(), "hive uses its own seam");
        helper.assertTrue(GlobeLayers.floorSeam(GlobeLayers.UNDERGARDEN) == SeamBlocks.MANTLE_SEAM.get(), "Undergarden keeps mantle seam");
        helper.assertTrue(SeamBlocks.MANTLE_SEAM.get().defaultBlockState().is(net.minecraft.tags.BlockTags.NEEDS_IRON_TOOL), "mantle still needs iron");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theCoreHasSeamsNotBedrock(GameTestHelper helper) {
        ServerLevel core = helper.getLevel().getServer().getLevel(GlobeLayers.CORE);
        if (core == null) {
            helper.fail("The Core dimension should load");
            return;
        }
        core.getChunk(10, 10); // generated now, decorated with the seam feature
        BlockPos floor = new BlockPos(165, core.getMinBuildHeight(), 165);
        BlockPos roof = new BlockPos(165, GlobeLayers.roofTop(core), 165);
        if (!core.getBlockState(floor).is(SeamBlocks.CORE_SEAM.get())) {
            helper.fail("The Core's floor should be core seam, found " + core.getBlockState(floor));
            return;
        }
        if (!core.getBlockState(roof).is(SeamBlocks.CORE_SEAM.get())) {
            helper.fail("The Core's roof should be core seam, found " + core.getBlockState(roof));
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theUndergardenFloorOpensUnderTheNetherRoof(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        GlobeLayers.Layer undergarden = GlobeLayers.of(GlobeLayers.UNDERGARDEN);
        if (undergarden == null || server.getLevel(GlobeLayers.UNDERGARDEN) == null) {
            helper.succeed(); // no Undergarden on this server
            return;
        }
        LayerCrossing.Arrival down = LayerCrossing.below(server, undergarden, 200.5, -100.5, 0f);
        if (down == null || down.level().dimension() != Level.NETHER
                || (int) Math.floor(down.at().x) != 100 || (int) Math.floor(down.at().z) != -51) {
            helper.fail("Falling through the Undergarden at 200, -100 should come out in the Nether at 100, -50, got "
                    + (down == null ? "nothing" : down.level().dimension().location() + " " + down.at()));
            return;
        }
        if (!hasLantern(down)) {
            helper.fail("The arrival under the Nether's roof should be a hollow with its lantern");
            return;
        }
        LayerCrossing.Arrival up = LayerCrossing.up(server, undergarden, 50.5, 25.5, 0f);
        if (up == null || up.level().dimension() != GlobeLayers.UNDERGARDEN
                || (int) Math.floor(up.at().x) != 101 || (int) Math.floor(up.at().z) != 51
                || (int) up.at().y != up.level().getMinBuildHeight() + GlobeLayers.BAND + 1 || !hasLantern(up)) {
            helper.fail("Climbing the Nether's roof at 50, 25 should come out over the Undergarden's floor at 101, 51, got "
                    + (up == null ? "nothing" : up.level().dimension().location() + " " + up.at()));
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theCoreFloorOpensOnItsFarSide(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        LayerCrossing.Arrival far = LayerCrossing.below(server, GlobeLayers.of(GlobeLayers.CORE), 300, 0, 0f);
        int expectedX = (int) Math.floor(300.0 - GlobeLayers.coreRadius());
        if (far == null || far.level().dimension() != GlobeLayers.CORE
                || (int) Math.floor(far.at().x) != expectedX || (int) Math.floor(far.at().z) != 0
                || far.yaw() != 180f || !hasLantern(far)) {
            helper.fail("Falling through the Core's floor at 300, 0 should come up at " + expectedX + ", 0 facing north, got "
                    + (far == null ? "nothing" : far.at() + " yaw " + far.yaw()));
            return;
        }
        helper.succeed();
    }

    /** A function read through a spline's coordinate is rewired like any other read of it (#1636). */
    @GameTest(template = "empty")
    public static void aSplineCoordinateReadsTheRewiredFunction(GameTestHelper helper) {
        Holder<DensityFunction> continents = helper.getLevel().registryAccess()
                .registryOrThrow(Registries.DENSITY_FUNCTION).getHolderOrThrow(NoiseRouterData.CONTINENTS);
        DensityFunction spline = DensityFunctions.spline(CubicSpline.builder(
                new DensityFunctions.Spline.Coordinate(continents)).addPoint(0f, 0f, 1f).addPoint(8f, 8f, 1f).build());
        DensityFunction rewired = NoiseRewiring.during(Map.of(NoiseRouterData.CONTINENTS,
                inner -> DensityFunctions.constant(5)), () -> spline.mapAll(f -> f));
        double read = rewired.compute(new DensityFunction.SinglePointContext(0, 0, 0));
        if (Math.abs(read - 5) > 1e-4) {
            helper.fail("A spline over a rewired function should read its replacement, 5, got " + read);
            return;
        }
        helper.succeed();
    }

    private static boolean hasLantern(LayerCrossing.Arrival arrival) {
        BlockPos at = BlockPos.containing(arrival.at());
        return arrival.level().getBlockState(at.offset(1, 0, 1)).is(Blocks.LANTERN)
                && arrival.level().getBlockState(at).isAir();
    }
}
