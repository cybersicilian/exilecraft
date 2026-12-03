package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.client.SlotStrip;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The world list's rows grow to hold each save's character slots, and opening it forgets any choice left over. */
@Mixin(SelectWorldScreen.class)
public abstract class DoorWorldsMixin {
    @Inject(method = "init", at = @At("HEAD"))
    private void exile$listOpened(CallbackInfo ci) { SlotStrip.listOpened(); }

    @ModifyArg(method = "init", index = 5, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/worldselection/WorldSelectionList;"
            + "<init>(Lnet/minecraft/client/gui/screens/worldselection/SelectWorldScreen;Lnet/minecraft/client/Minecraft;IIIILjava/lang/String;"
            + "Lnet/minecraft/client/gui/screens/worldselection/WorldSelectionList;)V"))
    private int exile$tallerRows(int itemHeight) { return itemHeight + SlotStrip.EXTRA; }
}
