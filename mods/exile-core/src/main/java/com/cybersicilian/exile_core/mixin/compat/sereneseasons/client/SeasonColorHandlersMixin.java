package com.cybersicilian.exile_core.mixin.compat.sereneseasons.client;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.api.season.Season;
import sereneseasons.season.SeasonColorHandlers;

/** Grass and leaves take the colours of the season where they grow (docs/sky.md § Seasons). */
@Mixin(value = SeasonColorHandlers.class, remap = false)
public abstract class SeasonColorHandlersMixin {
    @ModifyExpressionValue(method = "resolveColors",
            at = @At(value = "INVOKE", target = "Lsereneseasons/api/season/ISeasonState;getSubSeason()Lsereneseasons/api/season/Season$SubSeason;"))
    private static Season.SubSeason exile$local(Season.SubSeason levels, @Local(argsOnly = true, ordinal = 0) double x,
                                                @Local(argsOnly = true, ordinal = 1) double z) {
        Level level = Minecraft.getInstance().level;
        return level == null ? levels : Seasons.subSeason(level, x, z, levels);
    }
}
