package com.cybersicilian.exile_core.mixin.compat.irons;

import com.cybersicilian.exile_core.compat.irons.IronsCards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A scroll of a spell you know is not used up (Ian, 2026-12-11, #3041): Iron's spends a read scroll in
 * {@code removeScrollAfterCast} once the cast completes (and when a long cast is cancelled), so a reader who has the
 * spell on their learned list keeps it. A found scroll of a spell they don't know burns as Iron's has it.
 */
@Mixin(targets = "io.redspace.ironsspellbooks.item.Scroll", remap = false)
abstract class KnownScrollKeptMixin {
    @Inject(method = "removeScrollAfterCast", at = @At("HEAD"), cancellable = true)
    private void exile$keepKnown(ServerPlayer reader, ItemStack scroll, CallbackInfo ci) {
        if (IronsCards.knows(reader, scroll)) ci.cancel();
    }
}
