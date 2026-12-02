package com.cybersicilian.exile_core.mixin.sky;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Phantoms skip the world-wide "is it dark" gate where the sun is local: night falls at different times over each
 * player, so {@link LocalSky} asks it of each one (PlayerSpawnPhantomsEvent).
 */
@Mixin(PhantomSpawner.class)
public abstract class PhantomSpawnerSkyMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getSkyDarken()I"))
    private int exile$eachPlayersNight(int darken, @Local(argsOnly = true) ServerLevel level) {
        return LocalSky.local(level) ? 11 : darken;
    }
}
