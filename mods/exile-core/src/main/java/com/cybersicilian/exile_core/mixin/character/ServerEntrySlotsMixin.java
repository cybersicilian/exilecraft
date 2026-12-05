package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.client.SlotStrip;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A server's character slots under its row in the server list, as it last told us; a click joins as that character, and
 * its × deletes it after Delete or Keep (carried out by the server at the next join).
 */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class ServerEntrySlotsMixin {
    @Shadow @Final private JoinMultiplayerScreen screen;
    @Shadow @Final private ServerData serverData;
    @Unique private final SlotStrip exile$slots = new SlotStrip();

    @Inject(method = "render", at = @At("RETURN"))
    private void exile$drawSlots(GuiGraphics g, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                                 boolean hovering, float partialTick, CallbackInfo ci) {
        exile$slots.render(g, serverData, left, top, width - 4, mouseX, mouseY, screen);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void exile$clickSlot(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 0) return;
        SlotStrip.Click click = exile$slots.click(serverData, mouseX, mouseY);
        if (click == SlotStrip.Click.JOIN) {
            screen.setSelected((ServerSelectionList.Entry) (Object) this);
            screen.joinSelectedServer();
        }
        if (click != SlotStrip.Click.NONE) cir.setReturnValue(true);
    }
}
