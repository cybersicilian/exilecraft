package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.gen.LevelRandom;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class LevelRandomMixin {
    // 1.21.1 creates randValue first, then the final random field read directly by NaturalSpawner.
    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/util/RandomSource;create()Lnet/minecraft/util/RandomSource;"))
    private RandomSource exile$isolateWorkers(RandomSource original) {
        if ((Object) this instanceof ServerLevel && original.getClass() == LegacyRandomSource.class) {
            return new LevelRandom((LegacyRandomSource) original);
        }
        return original;
    }
}
