package com.cybersicilian.exile_core.mixin.compat.sereneseasons;

import com.cybersicilian.exile_core.world.GrowRooms;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.season.SeasonalCropGrowthHandler;

/**
 * The grow room is the greenhouse (#2382, docs/food-late.md § Ian's answers): Serene Seasons asks its greenhouse test
 * only for a crop out of its season, and a room that passes LIT (closed, with lit grow lights) answers yes as its
 * glass roof does, so the crop grows as in season. One greenhouse rule, joined, not a second one.
 */
@Mixin(value = SeasonalCropGrowthHandler.class, remap = false)
public abstract class SeasonalCropGrowthHandlerMixin {
    @ModifyReturnValue(method = "isGlassAboveBlock", at = @At("RETURN"))
    private static boolean exile$growRoom(boolean glass, @Local(argsOnly = true) Level level,
                                          @Local(argsOnly = true) BlockPos pos) {
        return glass || GrowRooms.greenhouse(level, pos);
    }
}
