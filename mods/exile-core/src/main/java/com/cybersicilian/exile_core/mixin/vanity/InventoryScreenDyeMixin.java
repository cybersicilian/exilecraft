package com.cybersicilian.exile_core.mixin.vanity;

import com.cybersicilian.exile_core.vanity.client.VanityClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's inventory screen makes room for the dye slots: the player preview narrows for the dye column on its right
 * (the box is redrawn narrower first), and the recipe book's button, which stood over the cape's dye slot, is gone (the
 * Ledger is the pack's recipe viewer). A book left open is closed, since nothing could close it now.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenDyeMixin extends EffectRenderingInventoryScreen<InventoryMenu> {
    @Shadow @Final private RecipeBookComponent recipeBookComponent;

    private InventoryScreenDyeMixin(InventoryMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;renderEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphics;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"))
    private void exile$narrowPreview(GuiGraphics g, int x1, int y1, int x2, int y2, int scale, float yOffset, float mouseX,
                                     float mouseY, LivingEntity entity, Operation<Void> original) {
        original.call(g, x1, y1, VanityClient.narrowPreview(g, x1, y1, x2, y2), y2, scale, yOffset, mouseX, mouseY, entity);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void exile$noRecipeBook(CallbackInfo ci) {
        if (recipeBookComponent.isVisible()) {
            recipeBookComponent.toggleVisibility();
            leftPos = recipeBookComponent.updateScreenPosition(width, imageWidth);
        }
        for (GuiEventListener l : List.copyOf(children())) {
            if (l instanceof ImageButton button) removeWidget(button);   // the book's: the only one init adds
        }
    }
}
