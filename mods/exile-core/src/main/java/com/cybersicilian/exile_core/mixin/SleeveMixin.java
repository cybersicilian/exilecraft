package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

@Mixin(ItemInHandLayer.class)
abstract class SleeveMixin {
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void exile$sleeve(LivingEntity player,ItemStack stack,ItemDisplayContext display,HumanoidArm arm,
                              PoseStack pose,MultiBufferSource buffer,int light,CallbackInfo ci) {
        if(arm!=player.getMainArm() && FieldSignals.covered(player,stack,"sleeve")) ci.cancel();
    }
}
