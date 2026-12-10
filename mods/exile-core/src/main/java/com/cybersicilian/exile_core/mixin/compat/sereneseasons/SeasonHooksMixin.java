package com.cybersicilian.exile_core.mixin.compat.sereneseasons;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.api.season.Season;
import sereneseasons.season.SeasonHooks;

/** The seasonal temperature, and with it snow, ice and rain, is the place's own season's (docs/sky.md § Seasons). */
@Mixin(value = SeasonHooks.class, remap = false)
public abstract class SeasonHooksMixin {
    @ModifyExpressionValue(method = "getBiomeTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/Holder;Lnet/minecraft/core/BlockPos;)F",
            at = @At(value = "INVOKE", target = "Lsereneseasons/season/SeasonTime;getSubSeason()Lsereneseasons/api/season/Season$SubSeason;"))
    private static Season.SubSeason exile$local(Season.SubSeason levels, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        return Seasons.subSeason(level, pos.getX(), pos.getZ(), levels);
    }
}
