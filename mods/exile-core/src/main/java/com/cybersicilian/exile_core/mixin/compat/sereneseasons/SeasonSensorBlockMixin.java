package com.cybersicilian.exile_core.mixin.compat.sereneseasons;

import com.cybersicilian.exile_core.compat.sereneseasons.Seasons;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.block.SeasonSensorBlock;

/** A season sensor senses the season where it stands (docs/sky.md § Seasons). */
@Mixin(value = SeasonSensorBlock.class, remap = false)
public abstract class SeasonSensorBlockMixin {
    @ModifyExpressionValue(method = "updatePower",
            at = @At(value = "INVOKE", target = "Lsereneseasons/api/season/ISeasonState;getSeasonCycleTicks()I"))
    private int exile$local(int levels, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        return Seasons.cycleTicks(level, pos, levels);
    }
}
