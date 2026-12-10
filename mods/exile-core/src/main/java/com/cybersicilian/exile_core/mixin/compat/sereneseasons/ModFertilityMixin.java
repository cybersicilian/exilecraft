package com.cybersicilian.exile_core.mixin.compat.sereneseasons;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.api.season.Season;
import sereneseasons.init.ModFertility;

/**
 * Crops are fertile in the season where they grow (docs/sky.md § Seasons). A greenhouse keeps a crop growing out of
 * season through Serene Seasons' glass test instead ({@code SeasonalCropGrowthHandlerMixin}, {@code Greenhouses.shelters}).
 */
@Mixin(value = ModFertility.class, remap = false)
public abstract class ModFertilityMixin {
    @ModifyExpressionValue(method = "isCropFertile",
            at = @At(value = "INVOKE", target = "Lsereneseasons/api/season/ISeasonState;getSeason()Lsereneseasons/api/season/Season;"))
    private static Season exile$local(Season levels, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        return Seasons.season(level, pos, levels);
    }
}
