package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.client.SlotStrip;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.world.level.storage.LevelSummary;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A save's character slots under its row in the world list; a click on one opens the save as that character, and its ×
 * deletes it after Delete or Keep (docs/characters.md § The door).
 */
@Mixin(WorldSelectionList.WorldListEntry.class)
public abstract class WorldListEntrySlotsMixin {
    @Shadow @Final LevelSummary summary;
    @Shadow @Final private SelectWorldScreen screen;
    @Unique private final SlotStrip exile$slots = new SlotStrip();

    @Shadow
    public abstract void joinWorld();

    @Inject(method = "render", at = @At("RETURN"))
    private void exile$drawSlots(GuiGraphics g, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                                 boolean hovering, float partialTick, CallbackInfo ci) {
        exile$slots.render(g, summary, left, top, width - 4, mouseX, mouseY, screen);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void exile$clickSlot(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 0 || !summary.primaryActionActive()) return;
        SlotStrip.Click click = exile$slots.click(summary, mouseX, mouseY);
        if (click == SlotStrip.Click.JOIN) joinWorld();
        if (click != SlotStrip.Click.NONE) cir.setReturnValue(true);
    }
}
