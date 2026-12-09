package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.NeverGenerates;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Every block placed during world generation (templates, code-built pieces, features) goes through
 * {@code WorldGenRegion#setBlock}; {@link NeverGenerates} turns the ones it bars into air.
 */
@Mixin(WorldGenRegion.class)
abstract class NeverGeneratesMixin {
    @ModifyVariable(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), argsOnly = true)
    private BlockState exile$neverGenerates(BlockState state) {
        return NeverGenerates.filter(state);
    }
}
