package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Paragliders' goddess statue, the pack's Wayside Statue (Exile Core's lang), where four Spirit Orbs buy a Heart
 * Container (#653). A soft dependency: looked up by id, so without Paragliders there is none.
 */
public final class WaysideStatue {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("paraglider", "goddess_statue");

    private WaysideStatue() {
    }

    /** The statue's block, or null when Paragliders isn't installed. */
    public static Block block() {
        Block b = BuiltInRegistries.BLOCK.get(ID);
        return b == Blocks.AIR ? null : b;
    }

    /** The statue facing {@code front} (world direction), or null when Paragliders isn't installed. */
    public static BlockState facing(Direction front) {
        Block b = block();
        if (b == null) return null;
        BlockState s = b.defaultBlockState();
        return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, front) : s;
    }
}
