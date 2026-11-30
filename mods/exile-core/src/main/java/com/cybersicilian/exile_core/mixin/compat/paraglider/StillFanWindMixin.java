package com.cybersicilian.exile_core.mixin.compat.paraglider;

import com.cybersicilian.exile_core.compat.movement.FanUpdrafts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import tictim.paraglider.wind.Wind;

/**
 * A wind source that is a stopped kinetic machine (an encased fan not turning) raises no updraft (#970). Paraglider
 * reads a block's wind height where it places wind and where it re-checks placed wind; both read the block at
 * {@code mpos}, so a fan that stops loses its column at the next check.
 */
@Mixin(value = Wind.class, remap = false)
abstract class StillFanWindMixin {
    @Shadow @Final private BlockPos.MutableBlockPos mpos;

    @ModifyExpressionValue(method = {"place", "validate"}, at = @At(value = "INVOKE",
            target = "Ltictim/paraglider/wind/WindSourceRegistry;getWindSourceHeight(Lnet/minecraft/world/level/block/state/BlockState;)I"))
    private int exile$stillFanNoWind(int height, @Local(argsOnly = true) Level level) {
        return height > 0 && FanUpdrafts.stilled(level, mpos) ? 0 : height;
    }
}
