package com.hbm.ntm.compat.create;

import com.hbm.ntm.rbmk.ColumnBlockEntity;
import com.hbm.ntm.rbmk.RbmkRegistry;
import com.hbm.ntm.rbmk.sim.ColumnType;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The boiler column as a Create boiler heater (plan § 2.1, "Power"): a Create fluid tank built on boiler columns is a
 * steam boiler, and each column heats it by its own heat, up to level 3, a step hotter than a superheated blaze burner
 * (Create's seething is 2). Loaded only with Create ({@code Boilers}), so the port runs without it.
 */
public final class CreateBoilers {
    private CreateBoilers() {}

    /** Registers the boiler column with Create's boiler heater registry (common setup). */
    public static void register() {
        BoilerHeater.REGISTRY.register(RbmkRegistry.COLUMNS.get(ColumnType.BOILER).get(), CreateBoilers::heat);
    }

    /** Create's heat for a boiler column: its level while it is over 100 °C in a formed reactor, else no heat. */
    private static float heat(Level level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof ColumnBlockEntity c ? c.state.boilerLevel : BoilerHeater.NO_HEAT;
    }

    /**
     * Whether the tank at {@code tank} is a Create tank holding water (a boiler's feed). Read through the fluid
     * capability, so the port names no Create block entity class (they need Ponder on the classpath).
     */
    public static boolean wet(Level level, BlockPos tank) {
        if (!(level.getBlockState(tank).getBlock() instanceof FluidTankBlock)) return false;
        IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, tank, Direction.DOWN);
        if (fluids == null) return false;
        for (int i = 0; i < fluids.getTanks(); i++) {
            FluidStack in = fluids.getFluidInTank(i);
            if (!in.isEmpty() && in.getFluid().isSame(Fluids.WATER)) return true;
        }
        return false;
    }

    /** Tells the boiler at {@code tank} its heaters changed, so Create reads them again. */
    public static void changed(Level level, BlockPos tank) {
        FluidTankBlock.updateBoilerState(level.getBlockState(tank), level, tank);
    }
}
