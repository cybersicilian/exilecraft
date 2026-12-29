package com.cybersicilian.exile_core.mixin.dusk;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskSlots;
import com.cybersicilian.exile_core.ui.client.dusk.ItemRank;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A fine item glows in its slot ({@link ItemRank}), and the slot under the pointer is outlined in gold. */
@Mixin(AbstractContainerScreen.class)
public abstract class SlotRankMixin {
    @Unique private static final int EXILE$VANILLA_HIGHLIGHT = 0x80FFFFFF;

    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void exile$well(GuiGraphics g, Slot slot, CallbackInfo ci) {
        DuskSlots.background((AbstractContainerScreen<?>) (Object) this, g, slot);
    }

    @Inject(method = "renderSlotContents", at = @At("HEAD"))
    private void exile$glow(GuiGraphics g, ItemStack stack, Slot slot, String count, CallbackInfo ci) {
        ItemRank.glow(g, stack, slot.x, slot.y);
    }

    @Inject(method = "renderSlotHighlight(Lnet/minecraft/client/gui/GuiGraphics;IIII)V", at = @At("HEAD"), cancellable = true)
    private static void exile$outline(GuiGraphics g, int x, int y, int z, int colour, CallbackInfo ci) {
        if (colour != EXILE$VANILLA_HIGHLIGHT) return;
        int line = DuskArt.opaque(Dusk.GILT_HI);
        RenderType over = RenderType.guiOverlay();
        g.fill(over, x, y, x + 16, y + 16, z, DuskArt.argb(Dusk.GILT_HI, 36));
        g.fill(over, x - 1, y - 1, x + 17, y, z, line);
        g.fill(over, x - 1, y + 16, x + 17, y + 17, z, line);
        g.fill(over, x - 1, y, x, y + 16, z, line);
        g.fill(over, x + 16, y, x + 17, y + 16, z, line);
        ci.cancel();
    }
}
