package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.food.campfire.CampfireStage;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Thins vanilla's column of campfire smoke as the fire burns down ({@link CampfireStage}): low embers send up about
 * half of it, a dying fire a quarter (a thin wisp, with {@code CampfireFlamesMixin}'s). Smoke from food on the grill
 * is untouched. Client side: particleTick is the lit campfire's client ticker.
 */
@Mixin(CampfireBlockEntity.class)
abstract class CampfireSmokeMixin {
    @WrapWithCondition(method = "particleTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/CampfireBlock;makeParticles(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ZZ)V"))
    private static boolean exile$thinSmoke(Level level, BlockPos pos, boolean signalFire, boolean extraSmoke) {
        if (level.getBlockEntity(pos) instanceof CampfireBlockEntity fire
                && com.cybersicilian.exile_core.food.campfire.CampfireFuel.of(fire).exile$vented()) {
            var exit=level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,pos);
            if(exit.getY()>pos.getY() && !level.isOutsideBuildHeight(exit))
                net.minecraft.world.level.block.CampfireBlock.makeParticles(level,exit,signalFire,extraSmoke);
            return false;
        }
        int stage = CampfireStage.of(level.getBlockState(pos));
        if (stage == FireRules.STAGE_DYING) return level.random.nextInt(4) == 0;
        if (stage == FireRules.STAGE_LOW) return level.random.nextInt(2) == 0;
        return true;
    }
}
