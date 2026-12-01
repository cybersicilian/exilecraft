package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile.rules.units.ResonancePower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Resonance Coil burns piped Resonance into FE, and only that way (#558 seam 2). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ResonanceCoilGameTest {
    private static final BlockPos COIL = new BlockPos(1, 2, 1);

    private ResonanceCoilGameTest() {}

    @GameTest(template = "empty")
    public static void theCoilBurnsResonanceIntoPowerOneWay(GameTestHelper h) {
        if (LiquidResonance.fluid() == Fluids.EMPTY) { // no CEI in this run: nothing to burn
            h.succeed();
            return;
        }
        h.setBlock(COIL, ResonanceCoil.BLOCK.get());
        BlockPos at = h.absolutePos(COIL);
        IFluidHandler pipe = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        IEnergyStorage cable = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.UP);
        if (pipe == null || cable == null) h.fail("the coil shows no fluid or energy face");

        h.assertValueEqual(100, pipe.fill(LiquidResonance.stack(100), IFluidHandler.FluidAction.EXECUTE), "mB piped in");
        h.assertValueEqual(0, pipe.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE), "water piped in");
        h.assertTrue(pipe.drain(50, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "Resonance never comes back out");
        h.assertValueEqual(0, cable.receiveEnergy(1000, false), "FE pushed into the coil");

        ResonanceCoilBlockEntity be = (ResonanceCoilBlockEntity) h.getBlockEntity(COIL);
        be.tick(h.getLevel(), at);
        int burned = ResonancePower.MAX_MB_PER_TICK;
        h.assertValueEqual(100 - burned, be.resonance(), "mB left after a tick");
        h.assertValueEqual(ResonancePower.fe(burned), be.energy(), "FE made in a tick");
        h.assertValueEqual(ResonancePower.fe(burned), cable.extractEnergy(1_000_000, false), "FE a cable takes out");
        h.succeed();
    }

    /** Arcana 99's output (0.3) makes 65 FE of each mB instead of 50, at the same burn (#1266). */
    @GameTest(template = "empty")
    public static void anAttunedCoilMakesMoreFromEachMb(GameTestHelper h) {
        if (LiquidResonance.fluid() == Fluids.EMPTY) {
            h.succeed();
            return;
        }
        h.setBlock(COIL, ResonanceCoil.BLOCK.get());
        BlockPos at = h.absolutePos(COIL);
        ResonanceCoilBlockEntity be = (ResonanceCoilBlockEntity) h.getBlockEntity(COIL);
        be.attune(0.3);
        be.attune(0.1);   // a weaker builder never lowers it
        h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP)
                .fill(LiquidResonance.stack(100), IFluidHandler.FluidAction.EXECUTE);
        be.tick(h.getLevel(), at);
        int burned = ResonancePower.MAX_MB_PER_TICK;
        h.assertValueEqual(100 - burned, be.resonance(), "mB left after a tick");
        h.assertValueEqual(burned * 65, be.energy(), "FE made in a tick by an Arcana 99 coil");
        h.succeed();
    }
}
