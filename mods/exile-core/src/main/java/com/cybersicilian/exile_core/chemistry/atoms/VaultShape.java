package com.cybersicilian.exile_core.chemistry.atoms;

import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

final class VaultShape {
    private Chamber chamber;
    private MultiblockDefinition source;
    private MultiblockDefinition expanded;

    MultiblockDefinition resolve(ServerLevel level, BlockPos pos, Direction facing, MultiblockDefinition base) {
        var right = facing.getCounterClockWise();
        var corner = pos.below().relative(right.getOpposite(), Chamber.FRONT);
        int width = length(level, corner, right);
        int height = length(level, corner, Direction.UP);
        int depth = length(level, corner, facing.getOpposite());
        if (Math.min(width, Math.min(height, depth)) < Chamber.MIN) {
            chamber = null;
            return base;
        }
        var next = new Chamber(width, height, depth);
        if (!next.equals(chamber) || source != base) {
            source = base;
            chamber = next;
            expanded = new MultiblockDefinition(base.id(), chamber.pattern(base.pattern()), base.recheckTicks(),
                    base.properties(), base.upgrades(), base.act());
        }
        return expanded;
    }

    long capacity() { return chamber == null ? 0 : chamber.capacity(); }

    private int length(ServerLevel level, BlockPos corner, Direction direction) {
        for (int i = 0; i < Chamber.MAX; i++) {
            var at = corner.relative(direction, i);
            if (!level.hasChunkAt(at)) return 0;
            BlockState state = level.getBlockState(at);
            if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock())
                    .toString().equals("exile_core:cut_steel")) return i;
        }
        return Chamber.MAX;
    }
}
