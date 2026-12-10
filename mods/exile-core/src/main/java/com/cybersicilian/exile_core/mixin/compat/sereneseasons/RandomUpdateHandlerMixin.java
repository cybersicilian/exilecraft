package com.cybersicilian.exile_core.mixin.compat.sereneseasons;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import sereneseasons.season.RandomUpdateHandler;

/**
 * Snow and ice melt at the rate of the season where they lie (docs/sky.md § Seasons): the melt loop runs in every
 * season, and each chunk's chance is its own. Rain and thunder stay the level's, which has one weather.
 */
@Mixin(value = RandomUpdateHandler.class, remap = false)
public abstract class RandomUpdateHandlerMixin {
    @ModifyExpressionValue(method = "onWorldTick",
            at = @At(value = "INVOKE", target = "Lsereneseasons/config/SeasonsConfig$SeasonProperties;meltChance()F"))
    private static float exile$meltSomewhere(float levels, @Local ServerLevel level) {
        return LocalSeasons.local(level) ? Seasons.bestMelt().meltChance() : levels;
    }

    @ModifyExpressionValue(method = "onWorldTick",
            at = @At(value = "INVOKE", target = "Lsereneseasons/config/SeasonsConfig$SeasonProperties;meltRolls()I"))
    private static int exile$rollSomewhere(int levels, @Local ServerLevel level) {
        return LocalSeasons.local(level) ? Seasons.bestMelt().meltRolls() : levels;
    }

    @ModifyVariable(method = "meltInChunk", at = @At("HEAD"), argsOnly = true)
    private static float exile$meltHere(float chance, @Local(argsOnly = true) LevelChunk chunk) {
        return Seasons.meltChance(chunk.getLevel(), chunk.getPos(), chance);
    }
}
