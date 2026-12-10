package com.cybersicilian.exile_core.mixin.compat.sereneseasons.client;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.api.season.Season;
import sereneseasons.init.ModClient;

/** Birch leaves turn in the season where they grow (docs/sky.md § Seasons). */
@Mixin(value = ModClient.class, remap = false)
public abstract class ModClientMixin {
    @ModifyExpressionValue(method = "lambda$registerBlockColors$0",
            at = @At(value = "INVOKE", target = "Lsereneseasons/api/season/ISeasonState;getSubSeason()Lsereneseasons/api/season/Season$SubSeason;"))
    private static Season.SubSeason exile$local(Season.SubSeason levels, @Local(argsOnly = true) BlockPos pos) {
        Level level = Minecraft.getInstance().level;
        return level == null ? levels : Seasons.subSeason(level, pos.getX(), pos.getZ(), levels);
    }
}
