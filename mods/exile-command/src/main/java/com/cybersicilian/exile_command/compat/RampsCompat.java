package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_ramps.RampBlock;
import com.cybersicilian.exile_ramps.RampBlockEntity;
import com.cybersicilian.exile_ramps.RampRegistry;
import com.cybersicilian.exile_ramps.RampUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/**
 * Exile Ramps for a pit's ramp (docs/plans/districts.md § 7, #2443): each cell of a stretch is laid as the cell of a
 * straight {@link RampUnit} it would be when placed by hand, in the stairs' material. Only called when {@link #loaded}.
 */
public final class RampsCompat {
    private RampsCompat() {}

    public static boolean loaded() {
        return ModList.get().isLoaded("exile_ramps");
    }

    public static boolean isRamp(BlockState state) {
        return loaded() && state.is(RampRegistry.RAMP.get());
    }

    /** Lays part {@code part} (0 at the top) of a ramp going down {@code downhill}, made of {@code stairs}. */
    public static void lay(ServerLevel level, BlockPos at, Direction downhill, int part, Block stairs) {
        Direction uphill = downhill.getOpposite();
        RampUnit unit = RampUnit.straight(at.relative(uphill, Math.min(part, RampBlock.LENGTH - 1)), uphill);
        level.setBlock(at, unit.stateAt(RampRegistry.RAMP.get().defaultBlockState(), at), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof RampBlockEntity be) be.place(stairs, unit);
    }
}
