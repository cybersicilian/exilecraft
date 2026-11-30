package com.cybersicilian.exile_tinkers.mixin;

import io.redspace.irons_artifice.network.packets.ServerboundOpenModifierMenuPacket;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Guns are modified at the gunsmith's vise, never in a menu: the server refuses Iron's Arms' open-modifier-menu packet
 * (its G key), whatever client sent it. {@link Pseudo}: without Iron's Arms there is nothing to patch.
 */
@Pseudo
@Mixin(value = ServerboundOpenModifierMenuPacket.class, remap = false)
public abstract class IronsModifierMenuMixin {
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private static void exile$refuse(ServerboundOpenModifierMenuPacket packet, IPayloadContext context,
                                     CallbackInfo ci) {
        ci.cancel();
    }
}
