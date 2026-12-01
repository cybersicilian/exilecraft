package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.client.VanityClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The player preview narrows to make room for the dye column on its right (the box is redrawn narrower first). */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenDyeMixin {
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;renderEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphics;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"))
    private void exile$narrowPreview(GuiGraphics g, int x1, int y1, int x2, int y2, int scale, float yOffset, float mouseX,
                                     float mouseY, LivingEntity entity, Operation<Void> original) {
        original.call(g, x1, y1, VanityClient.narrowPreview(g, x1, y1, x2, y2), y2, scale, yOffset, mouseX, mouseY, entity);
    }
}
