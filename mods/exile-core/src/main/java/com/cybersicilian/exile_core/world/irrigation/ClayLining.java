package com.cybersicilian.exile_core.world.irrigation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Each wet segment seeps through its open banks. A field on a diagonal touches both sides.
 * The clay sits inside the ditch, leaving the bank itself, the water source and the current intact. */
public final class ClayLining {
    private ClayLining() {}

    static BooleanProperty side(Direction d) {
        return switch (d) {
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case EAST -> BlockStateProperties.EAST;
            case WEST -> BlockStateProperties.WEST;
            default -> throw new IllegalArgumentException("horizontal bank");
        };
    }

    public static boolean bank(BlockState state) {
        return !state.hasBlockEntity() && (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(Blocks.GRAVEL) || state.getBlock() instanceof FarmBlock);
    }

    public static boolean open(BlockState channel, Direction bank) {
        return channel.getBlock() instanceof DitchBlock && bank.getAxis().isHorizontal() && !channel.getValue(side(bank));
    }

    public static BlockState seal(BlockState channel, Direction bank) {
        return channel.setValue(side(bank), true);
    }

    /** Both the random moisture tick and the later crop debit must take the same route. */
    static boolean reaches(BlockState channel, BlockPos at, BlockPos soil) {
        int x = soil.getX() - at.getX(), z = soil.getZ() - at.getZ();
        if (x != 0 && Math.abs(x) >= Math.abs(z) && !open(channel, x > 0 ? Direction.EAST : Direction.WEST)) return false;
        if (z != 0 && Math.abs(z) >= Math.abs(x) && !open(channel, z > 0 ? Direction.SOUTH : Direction.NORTH)) return false;
        return true;
    }
}
