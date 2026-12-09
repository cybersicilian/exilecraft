package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.hud.client.InnerEar;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Self Awareness's Pins and Needles (#2120): a status badge on the HUD flickers in its last ten seconds only for one
 * who holds the perk ({@link InnerEar#feelsEnding}); for anyone else it holds still until it goes.
 */
@Mixin(Gui.class)
public abstract class EffectEndFlickerMixin {
    @WrapOperation(method = "renderEffects", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/effect/MobEffectInstance;endsWithin(I)Z"))
    private boolean exile$feltEnding(MobEffectInstance effect, int ticks, Operation<Boolean> original) {
        return original.call(effect, ticks) && InnerEar.feelsEnding();
    }
}
