package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.progress.client.ExileToast;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.multiplayer.ClientAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Earned advancements show the pack's parchment toast ({@link ExileToast}) instead of vanilla's. */
@Mixin(ClientAdvancements.class)
abstract class ExileToastMixin {
    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/toasts/ToastComponent;addToast(Lnet/minecraft/client/gui/components/toasts/Toast;)V"))
    private Toast exile$parchment(Toast toast) {
        if (toast instanceof AdvancementToast vanilla) {
            AdvancementHolder holder = ((AdvancementToastAccessor) vanilla).exile$advancement();
            return new ExileToast(holder);
        }
        return toast;
    }
}
