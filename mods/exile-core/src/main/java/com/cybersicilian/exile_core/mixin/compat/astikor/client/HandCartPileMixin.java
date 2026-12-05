package com.cybersicilian.exile_core.mixin.compat.astikor.client;

import com.cybersicilian.exile_core.compat.astikor.client.LoadPile;
import com.jusipat.astikorcartsredux.client.renderer.entity.HandCartRenderer;
import com.jusipat.astikorcartsredux.entity.HandCartEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The goods in the cart are a pile as big as the load ({@link LoadPile}), not Astikor's four tokens. */
@Mixin(value = HandCartRenderer.class, remap = false)
abstract class HandCartPileMixin {
    @Inject(method = "renderSupplies", at = @At("HEAD"), cancellable = true)
    private void exile$pile(HandCartEntity cart, PoseStack pose, MultiBufferSource buffers, int light, NonNullList<ItemStack> cargo,
                             CallbackInfo ci) {
        LoadPile.draw(cart, LoadPile.HAND_CART, cargo, pose, buffers, light);
        ci.cancel();
    }
}
