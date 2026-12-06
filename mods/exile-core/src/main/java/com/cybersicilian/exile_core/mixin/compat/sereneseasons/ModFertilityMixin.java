package com.cybersicilian.exile_core.mixin.compat.sereneseasons;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sereneseasons.api.season.Season;
import sereneseasons.init.ModFertility;

/** Crops are fertile in the season where they grow (docs/sky.md § Seasons). */
@Mixin(value = ModFertility.class, remap = false)
public abstract class ModFertilityMixin {
    @ModifyExpressionValue(method = "isCropFertile",
            at = @At(value = "INVOKE", target = "Lsereneseasons/api/season/ISeasonState;getSeason()Lsereneseasons/api/season/Season;"))
    private static Season exile$local(Season levels, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        return Seasons.season(level, pos, levels);
    }

    /** A crop in a formed greenhouse that holds Warm is fertile whatever the season (#2381, {@code Greenhouses.climate}). */
    @Inject(method = "isCropFertile", at = @At("HEAD"), cancellable = true)
    private static void exile$greenhouse(String crop, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (com.cybersicilian.exile_core.greenhouse.Greenhouses.outOfSeason(level, pos)) cir.setReturnValue(true);
    }
}
