package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.compat.portals.PortalGates;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@link PortalGates} on Immersive Portals: its server checks {@code canTeleportEntity} before it accepts a player's
 * crossing, and sends a refused player back. Server players only; the client still tries, and is corrected. Pseudo:
 * skipped when Immersive Portals is absent, and {@code require = 0} so a renamed method only loses the gate.
 */
@Pseudo
@Mixin(targets = "qouteall.imm_ptl.core.portal.Portal", remap = false)
abstract class PortalGateMixin {
    @Shadow(remap = false)
    public String portalTag;

    @Inject(method = "canTeleportEntity", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void exile$gate(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && entity instanceof ServerPlayer player && !PortalGates.allows(portalTag, player)) {
            cir.setReturnValue(false);
        }
    }
}
