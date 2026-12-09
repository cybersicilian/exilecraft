package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile.rules.units.FluidFuel;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.fire.FuelTable;
import java.util.Optional;
import java.util.OptionalDouble;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Methane from the biogas digester runs an engine (#2601), at the one fuel table's rate (#2502): the digester's own
 * gas ({@link DigesterFeed.Spec#gas}) poured into Diesel Generators' small engine burns, and over {@link #TICKS} ticks it
 * burns what {@link FuelTable#megajoulesPerBucket} says for the engine's power (the methane fuel type's 2048 su at full
 * throttle, {@link FluidFuel#mbPerTickForStress}), not the fuel type file's own 0.05 mB a tick. Only vanilla and
 * NeoForge types are named; without Diesel Generators or ChemLib's methane the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MethaneEngineGameTest {
    private static final ResourceLocation ENGINE = ResourceLocation.fromNamespaceAndPath("createdieselgenerators", "diesel_engine");
    /** The methane fuel type's small-engine strength (data/exile_core/createdieselgenerators/fuel_type/methane.json). */
    private static final double SU = 2048;
    private static final int TICKS = 100, FILL = 1000;
    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private MethaneEngineGameTest() {}

    @GameTest(template = "empty", timeoutTicks = TICKS + 40)
    public static void digesterMethaneRunsAnEngine(GameTestHelper h) {
        Optional<Block> engine = BuiltInRegistries.BLOCK.getOptional(ENGINE);
        Optional<FluidStack> gas = DigesterFeed.Spec.of(BiogasDigester.ID).gas(FILL);
        if (engine.isEmpty() || gas.isEmpty()) {
            ExileCore.LOGGER.warn("Methane engine GameTest skipped: Diesel Generators' engine or the digester's gas missing");
            h.succeed();
            return;
        }
        OptionalDouble mj = FuelTable.megajoulesPerBucket(gas.get());
        if (mj.isEmpty()) { h.fail("The fuel table names no energy for " + BuiltInRegistries.FLUID.getKey(gas.get().getFluid())); return; }
        h.setBlock(AT.below(), Blocks.STONE);
        h.setBlock(AT, engine.get());
        ServerLevel level = h.getLevel();
        IFluidHandler tank = tank(level, h.absolutePos(AT));
        if (tank == null) { h.fail("The engine has no fluid tank"); return; }
        int filled = tank.fill(gas.get().copy(), IFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0) { h.fail("The engine took no methane"); return; }
        double expected = TICKS * FluidFuel.mbPerTickForStress(SU, mj.getAsDouble());
        h.runAfterDelay(TICKS, () -> {
            IFluidHandler after = tank(level, h.absolutePos(AT));
            int left = after == null ? filled : after.getFluidInTank(0).getAmount();
            int burned = filled - left;
            if (burned <= 0) h.fail("The engine burned no methane in " + TICKS + " ticks");
            else if (Math.abs(burned - expected) > 3) h.fail("The engine burned " + burned + " mB in " + TICKS
                    + " ticks, not the fuel table's " + String.format("%.1f", expected) + " (the file's own rate would be " + TICKS / 20 + ")");
            else h.succeed();
        });
    }

    @Nullable
    private static IFluidHandler tank(ServerLevel level, BlockPos pos) {
        IFluidHandler any = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (any != null) return any;
        for (Direction d : Direction.values()) {
            IFluidHandler side = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, d);
            if (side != null) return side;
        }
        return null;
    }
}
