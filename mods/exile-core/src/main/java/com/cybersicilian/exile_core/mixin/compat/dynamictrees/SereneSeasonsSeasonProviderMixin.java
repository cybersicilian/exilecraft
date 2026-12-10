package com.cybersicilian.exile_core.mixin.compat.dynamictrees;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Dynamic Trees grow, fruit and seed by the season where they stand (docs/sky.md § Seasons). */
@Pseudo
@Mixin(targets = "com.dtteam.dynamictrees.compat.SereneSeasonsSeasonProvider", remap = false)
public abstract class SereneSeasonsSeasonProviderMixin {
    @ModifyReturnValue(method = "getSeasonValue", at = @At("RETURN"))
    private Float exile$local(Float levels, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        return exile$value(level, pos, levels);
    }

    @ModifyExpressionValue(method = "shouldSnowMelt", at = @At(value = "FIELD",
            target = "Lcom/dtteam/dynamictrees/compat/SereneSeasonsSeasonProvider;seasonValue:F"))
    private float exile$localMelt(float levels, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        return exile$value(level, pos, levels);
    }

    /** Dynamic Trees' season value: 0 at the start of spring, 4 at the end of winter, by the middle of the sub-season. */
    @Unique
    private static float exile$value(Level level, BlockPos pos, float levels) {
        var here = Seasons.subSeason(level, pos.getX(), pos.getZ(), null);
        return here == null ? levels : (here.ordinal() + 0.5F) / 3F;
    }
}
