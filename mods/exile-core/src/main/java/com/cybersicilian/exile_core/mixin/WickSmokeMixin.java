package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.campfire.Flues;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractCandleBlock.class)
abstract class WickSmokeMixin {
    @WrapWithCondition(method = "addParticlesAndSound", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private static boolean exile$smoke(Level level, ParticleOptions kind, double x, double y, double z,
            double vx, double vy, double vz) {
        return kind != ParticleTypes.LARGE_SMOKE && kind != ParticleTypes.SMOKE || !Flues.vented(level, BlockPos.containing(x, y, z));
    }
}
