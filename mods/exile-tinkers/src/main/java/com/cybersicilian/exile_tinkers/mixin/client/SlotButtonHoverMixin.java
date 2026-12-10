package com.cybersicilian.exile_tinkers.mixin.client;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.mantle.client.screen.ElementScreen;
import slimeknights.tconstruct.library.tools.layout.StationSlotLayout;
import slimeknights.tconstruct.tables.client.inventory.TinkerStationScreen;
import slimeknights.tconstruct.tables.client.inventory.widget.SlotButtonItem;

/**
 * The Tinker Station's tool picker marks the hovered button as every slot in the pack is marked (Exile Core's
 * {@code SlotRankMixin}): a gilt outline over the button's normal face. Tinkers' own hover face is a grey square
 * that, inked dusk, showed as a pale box sitting off the button.
 */
@Mixin(value = SlotButtonItem.class, remap = false)
abstract class SlotButtonHoverMixin {
    @Shadow public boolean pressed;
    @Shadow private ElementScreen normalGui;
    @Shadow @Final private StationSlotLayout layout;

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void exile_tinkers$giltHover(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        SlotButtonItem self = (SlotButtonItem) (Object) this;
        if (pressed || !self.isHovered()) return;
        int x = self.getX(), y = self.getY(), w = self.getWidth(), h = self.getHeight();
        normalGui.draw(g, x, y);
        TinkerStationScreen.renderIcon(g, layout.getIcon(), x + 1, y + 1);
        int line = DuskArt.opaque(Dusk.GILT_HI);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, DuskArt.argb(Dusk.GILT_HI, 36));
        g.fill(x, y, x + w, y + 1, line);
        g.fill(x, y + h - 1, x + w, y + h, line);
        g.fill(x, y + 1, x + 1, y + h - 1, line);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, line);
        ci.cancel();
    }
}
