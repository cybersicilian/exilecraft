package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.power.GeothermalVents;
import com.cybersicilian.exile_core.power.VentCapBlock;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Geothermal vents (#1118): a Create tank four blocks tall on a vent cap, a steam engine on the tank's east face and
 * its shaft two blocks out, water poured in every tick as a pump would. On a vent the boiler heats and the engine turns
 * its shaft with no fuel anywhere; the same build with the cap on stone stays cold and still. Needs Create in the dev
 * run ({@code -PwithIntegratedFarming}); registered by {@link CreateCompat} only when Create is loaded.
 */
@PrefixGameTestTemplate(false)
public final class VentCapGameTest {
    private static final String BATCH = "exile_geothermal_vent";
    private static final BlockPos FLOOR = new BlockPos(1, 1, 1), CAP = FLOOR.above(), TANK = CAP.above(),
            ENGINE = TANK.east(), SHAFT = TANK.east(3);

    private VentCapGameTest() {}

    private static Block create(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id));
    }

    /** The boiler, with the floor under the cap given; water is poured in each tick from then on. */
    private static void build(GameTestHelper h, Block floor) {
        h.setBlock(FLOOR, floor);
        h.setBlock(CAP, GeothermalVents.CAP.get());
        for (int y = 0; y < 4; y++) h.setBlock(TANK.above(y), create("fluid_tank"));   // Create needs 4 tank blocks a heat level
        h.setBlock(SHAFT, create("shaft").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        h.setBlock(ENGINE, create("steam_engine").defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        h.onEachTick(() -> {
            IFluidHandler in = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(TANK), Direction.UP);
            if (in != null) in.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        });
    }

    private static float heat(GameTestHelper h) {
        BlockPos at = h.absolutePos(CAP);
        return BoilerHeater.findHeat(h.getLevel(), at, h.getLevel().getBlockState(at));
    }

    private static float shaftSpeed(GameTestHelper h) {
        return h.getBlockEntity(SHAFT) instanceof KineticBlockEntity k ? k.getSpeed() : 0;
    }

    /** A capped vent is a seething heater under the boiler, and the engine turns. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 400)
    public static void aCappedVentRunsASteamEngineWithNoFuel(GameTestHelper h) {
        build(h, GeothermalVents.VENT.get());
        h.assertTrue(heat(h) == VentCapBlock.HEAT, "a cap on a vent gave heat " + heat(h));
        BlockState shaft = h.getBlockState(SHAFT);
        h.assertTrue(shaft.is(create("powered_shaft")), "the engine did not take the shaft: " + shaft);
        h.succeedWhen(() -> h.assertTrue(shaftSpeed(h) != 0, "the engine on a capped vent is still"));
    }

    /** The same cap on stone is a cold lid: no heat, and the engine never turns. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 400)
    public static void aCapOffAVentIsCold(GameTestHelper h) {
        build(h, Blocks.STONE);
        h.assertTrue(heat(h) == VentCapBlock.NO_HEAT, "a cap on stone gave heat " + heat(h));
        h.runAtTickTime(300, () -> {
            h.assertTrue(shaftSpeed(h) == 0, "the engine over a cold cap turned at " + shaftSpeed(h));
            h.succeed();
        });
    }
}
