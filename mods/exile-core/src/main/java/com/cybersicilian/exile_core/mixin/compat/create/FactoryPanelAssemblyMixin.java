package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.AssemblyOrders;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelScreen;
import java.util.List;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both the Factory Gauge and Stock Keeper use this conversion. Only compact recipes take Create's 3×3 padding. */
@Mixin(value = FactoryPanelScreen.class, remap = false)
abstract class FactoryPanelAssemblyMixin extends AbstractSimiScreen {
    @Shadow private CraftingRecipe availableCraftingRecipe;
    @Shadow private boolean craftingActive;

    @Inject(method = "convertRecipeToPackageOrderContext", at = @At("HEAD"), cancellable = true)
    private static void exile$arrange(CraftingRecipe recipe, List<BigItemStack> stock, boolean limited,
                                      CallbackInfoReturnable<List<BigItemStack>> cir) {
        if (GridShapedRecipe.expanded(recipe)) cir.setReturnValue(AssemblyOrders.arrange(recipe, stock, limited));
    }

    @Inject(method = "renderInputItem", at = @At("HEAD"), cancellable = true)
    private void exile$preview(GuiGraphics g, int slot, BigItemStack part, int mx, int my, CallbackInfo ci) {
        if (!craftingActive || !(availableCraftingRecipe instanceof GridShapedRecipe grid)
                || !GridShapedRecipe.expanded(grid)) return;
        ci.cancel();
        int width = grid.getWidth(), height = grid.getHeight();
        int pitch = 60 / Math.max(width, height);
        int x = guiLeft + 66 + (60 - width * pitch) / 2 + slot % width * pitch;
        int y = guiTop + 26 + (60 - height * pitch) / 2 + slot / width * pitch;
        g.fill(x, y, x + pitch - 1, y + pitch - 1, 0xff524a4a);
        if (part.stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        float scale = (pitch - 1) / 16f;
        g.pose().scale(scale, scale, 1);
        g.renderItem(part.stack, 0, 0);
        g.pose().popPose();
        if (mx >= x && mx < x + pitch && my >= y && my < y + pitch)
            g.renderTooltip(font, part.stack, mx, my);
    }
}
