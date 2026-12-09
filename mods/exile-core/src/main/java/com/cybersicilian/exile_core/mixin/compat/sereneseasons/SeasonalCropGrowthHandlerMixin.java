package com.cybersicilian.exile_core.mixin.compat.sereneseasons;

import com.cybersicilian.exile_core.greenhouse.Greenhouses;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.season.SeasonalCropGrowthHandler;

/**
 * Serene Seasons asks its greenhouse test (glass above) only for a crop out of its season. {@link Greenhouses#shelters}
 * answers for every rung of the one greenhouse ladder (#2490 M8): a stoked formed greenhouse that holds Warm, or a
 * grow room that passes LIT (closed, with lit grow lights), so the crop grows as in season.
 */
@Mixin(value = SeasonalCropGrowthHandler.class, remap = false)
public abstract class SeasonalCropGrowthHandlerMixin {
    @ModifyReturnValue(method = "isGlassAboveBlock", at = @At("RETURN"))
    private static boolean exile$growRoom(boolean glass, @Local(argsOnly = true) Level level,
                                          @Local(argsOnly = true) BlockPos pos) {
        return glass || Greenhouses.shelters(level, pos);
    }
}
