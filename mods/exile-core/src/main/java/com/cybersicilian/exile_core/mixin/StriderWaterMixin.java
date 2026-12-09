package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.alchemy.FieldVerbs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The strider's draught (#86): a drinker stands on water as a strider stands on lava, on the server and on their own
 * client, which moves them; sneaking sinks ({@link FieldVerbs#walksOnWater}).
 */
@Mixin(LivingEntity.class)
abstract class StriderWaterMixin {
    @Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
    private void exile$striders(FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player p && FieldVerbs.walksOnWater(p, fluid)) cir.setReturnValue(true);
    }
}
