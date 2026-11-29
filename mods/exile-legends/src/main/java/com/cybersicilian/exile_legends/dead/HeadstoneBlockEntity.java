package com.cybersicilian.exile_legends.dead;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A headstone: blank until carved, then the name of the one it stands for. */
public class HeadstoneBlockEntity extends NamedBlockEntity {
    public HeadstoneBlockEntity(BlockPos pos, BlockState state) {
        super(DeadInit.HEADSTONE_ENTITY.get(), pos, state);
    }

    public boolean carved() {
        return departed() != null;
    }
}
