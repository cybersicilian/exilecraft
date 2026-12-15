package com.cybersicilian.exile_frontier.mixin;

import com.cybersicilian.exile_frontier.boss.wither.WitherRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WitherSkullBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Wither wakes only on a Tithe Court's dais (docs/bosses/10-wither.md § Summon and arena; #2293): vanilla's frame
 * of soul sand and skulls is kept as players know it, and the same frame anywhere else does nothing.
 */
@Mixin(WitherSkullBlock.class)
public abstract class WitherSkullBlockMixin {
    // The three-argument overload: the two-argument one only finds the skull's block entity and hands it on (#2293).
    @Inject(method = "checkSpawn(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/SkullBlockEntity;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exileFrontier$onlyOnADais(Level level, BlockPos pos, SkullBlockEntity blockEntity, CallbackInfo ci) {
        if (!level.isClientSide && !WitherRegistry.mayWake(level, pos)) ci.cancel();
    }
}
