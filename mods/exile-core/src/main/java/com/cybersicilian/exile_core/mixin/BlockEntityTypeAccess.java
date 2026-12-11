package com.cybersicilian.exile_core.mixin;

import java.util.Set;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The blocks a block entity type accepts, so one of our blocks can use another mod's type (the clay pot, #2910). */
@Mixin(BlockEntityType.class)
public interface BlockEntityTypeAccess {
    @Accessor("validBlocks")
    Set<Block> exile$validBlocks();

    @Mutable
    @Accessor("validBlocks")
    void exile$setValidBlocks(Set<Block> blocks);
}
