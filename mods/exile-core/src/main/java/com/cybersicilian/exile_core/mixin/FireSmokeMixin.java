package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.campfire.Flues;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BaseFireBlock.class)
abstract class FireSmokeMixin {
    @WrapWithCondition(method = "animateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private boolean exile$smoke(Level level, ParticleOptions kind, double x, double y, double z,
            double vx, double vy, double vz,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) BlockPos pos) {
        if(kind!=ParticleTypes.LARGE_SMOKE && kind!=ParticleTypes.SMOKE || !Flues.vented(level,pos))return true;
        var exit=level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,pos);
        if(!level.isOutsideBuildHeight(exit))level.addParticle(kind,x,Math.max(y,exit.getY()+.1),z,vx,vy,vz);
        return false;
    }
}
