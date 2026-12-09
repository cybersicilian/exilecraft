package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.client.SlotStrip;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server list's rows grow to hold each server's character slots, and opening it forgets any choice left over. */
@Mixin(JoinMultiplayerScreen.class)
public abstract class DoorServersMixin {
    @Inject(method = "init", at = @At("HEAD"))
    private void exile$listOpened(CallbackInfo ci) { SlotStrip.listOpened(); }

    @ModifyArg(method = "init", index = 5, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/multiplayer/ServerSelectionList;"
            + "<init>(Lnet/minecraft/client/gui/screens/multiplayer/JoinMultiplayerScreen;Lnet/minecraft/client/Minecraft;IIII)V"))
    private int exile$tallerRows(int itemHeight) { return itemHeight + SlotStrip.EXTRA; }
}
