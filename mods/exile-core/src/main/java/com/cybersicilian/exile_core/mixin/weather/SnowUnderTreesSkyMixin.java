package com.cybersicilian.exile_core.mixin.weather;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Snow Under Trees' live half runs only while {@code level.isRaining()}, which Weather, Storms &amp; Tornadoes keeps false
 * almost always (#510, #1034). Under a local engine let its tick run, and keep only the spots under a storm that is
 * precipitating now, as Core's {@link Sky} says; vanilla weather is untouched. Its seasons check and melting stay its own.
 * Pseudo and {@code require = 0}: skipped without the mod.
 */
@Pseudo
@Mixin(targets = "bl4ckscor3.mod.snowundertrees.LevelTickHandler")
abstract class SnowUnderTreesSkyMixin {
    @ModifyExpressionValue(method = "onWorldTick(Lnet/neoforged/neoforge/event/tick/LevelTickEvent$Pre;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"), require = 0)
    private static boolean exile$anyStorm(boolean raining) { return raining || Sky.local(); }

    @ModifyExpressionValue(method = "addSnowUnderTrees", require = 0, at = @At(value = "INVOKE",
            target = "Lbl4ckscor3/mod/snowundertrees/SnowUnderTrees;findGround(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos$MutableBlockPos;)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos exile$underStorm(BlockPos ground, @Local(argsOnly = true) ServerLevel level) {
        return ground == null || !Sky.local() || level.isRaining() || Sky.precipitating(level, ground) ? ground : null;
    }
}
