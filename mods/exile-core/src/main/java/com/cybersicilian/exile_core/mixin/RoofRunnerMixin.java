package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SureFooting;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class RoofRunnerMixin {
    @WrapOperation(method = "move", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;stepOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/Entity;)V"))
    private void exile$step(Block block, Level level, BlockPos pos, BlockState state, Entity walker, Operation<Void> step) {
        if (!(walker instanceof Player p) || !SureFooting.roof(p, state))
            step.call(block, level, pos, state, walker);
    }

    @WrapOperation(method = "checkFallDamage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;fallOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;F)V"))
    private void exile$land(Block block, Level level, BlockState state, BlockPos pos, Entity walker,
                            float height, Operation<Void> land) {
        if (walker instanceof Player p && SureFooting.roof(p, state))
            p.causeFallDamage(height, 1, p.damageSources().fall());
        else land.call(block, level, state, pos, walker, height);
    }
}
