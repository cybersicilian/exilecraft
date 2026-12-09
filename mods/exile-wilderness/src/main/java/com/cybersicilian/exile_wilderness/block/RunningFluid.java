package com.cybersicilian.exile_wilderness.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;

/**
 * What running water and running lava ({@link StreamWaterBlock}, {@link StreamLavaBlock}) share under a finite-fluid
 * simulation. Flowing Fluids moves every water block as volume, and it would empty a stream laid above the sea
 * downhill and turn each block it touched back into plain water, heading lost. So a running block holds still: the
 * drainage laid it as the stream's picture, its flow is its heading. Flowing Fluids leaves it alone
 * ({@code mixin/compat/flowingfluids/RunningHoldsMixin}), and when it does set a running block's amount (a bucket or
 * pump takes some, water pours in), the block stays running at the new amount ({@code RunningKeepsMixin}).
 *
 * <p>Open it, by digging out a bank or the bed under it, and that block is plain water again ({@link #breached}): the
 * simulation takes it from there, as it would any water, and the stream around it holds.
 */
public final class RunningFluid {
    private static final boolean FLOWING_FLUIDS = ModList.get() != null && ModList.get().isLoaded("flowing_fluids");

    private RunningFluid() {
    }

    /** Whether a finite-fluid simulation (Flowing Fluids) is moving water in this game. */
    public static boolean simulated() {
        return FLOWING_FLUIDS;
    }

    /** A running water or lava block: a liquid that keeps a heading. */
    public static boolean is(BlockState state) {
        return state.getBlock() instanceof LiquidBlock && state.hasProperty(StreamWaterBlock.FLOW);
    }

    /**
     * The same running block holding {@code amount} eighths of {@code fluid} (8 a source, 1 to 7 flowing); null when
     * the state is not running {@code fluid}.
     */
    public static BlockState withAmount(BlockState state, Fluid fluid, int amount) {
        if (!is(state) || amount < 1 || !state.getFluidState().getType().isSame(fluid)) {
            return null;
        }
        return state.setValue(LiquidBlock.LEVEL, amount >= 8 ? 0 : 8 - amount);
    }

    /**
     * After a neighbour changed: plain fluid of the same amount when the change opened its side or bed (air, or
     * something fluid passes through), else the state as it was. Only while the simulation runs; without it, vanilla's
     * spreading already treats running water as plain.
     */
    public static BlockState breached(BlockState state, Direction toward, BlockState neighbour) {
        if (!FLOWING_FLUIDS || toward == Direction.UP) {
            return state;
        }
        boolean open = neighbour.isAir() || (neighbour.canBeReplaced() && neighbour.getFluidState().isEmpty());
        return open ? state.getFluidState().createLegacyBlock() : state;
    }
}
