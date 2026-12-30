package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SpiritLens;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
abstract class SpiritBodyMixin {
    @ModifyReturnValue(method = "isBodyVisible", at = @At("RETURN"))
    private boolean exile$expose(boolean visible, LivingEntity subject) {
        return visible || SpiritLens.visible(subject);
    }
}
