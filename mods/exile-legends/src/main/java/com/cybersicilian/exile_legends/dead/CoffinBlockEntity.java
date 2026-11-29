package com.cybersicilian.exile_legends.dead;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Who lies in a coffin (nobody, for an empty one). */
public class CoffinBlockEntity extends NamedBlockEntity {
    /** The coffin drops itself, with its departed, in {@code CoffinBlock.onRemove}, creative included. */
    @Override
    public boolean dropsItselfInCode() { return true; }

    public CoffinBlockEntity(BlockPos pos, BlockState state) {
        super(DeadInit.COFFIN_ENTITY.get(), pos, state);
    }
}
