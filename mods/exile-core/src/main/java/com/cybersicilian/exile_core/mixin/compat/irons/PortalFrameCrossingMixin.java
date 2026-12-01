package com.cybersicilian.exile_core.mixin.compat.irons;

import com.cybersicilian.exile_core.compat.irons.LodestonePortal;
import io.redspace.ironsspellbooks.block.portal_frame.PortalFrameBlockEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A lodestone-bound frame's crossing rule (#1291, {@link LodestonePortal#mayCross}): asked once Iron's has checked its
 * own cooldown and just before it sets the traveller's cooldown and moves them, so a refusal moves nobody and a
 * crossing uses Iron's own teleport. Frames linked by the Portal spell pass untouched.
 */
@Mixin(value = PortalFrameBlockEntity.class, remap = false)
abstract class PortalFrameCrossingMixin {
    @Inject(method = "teleport", cancellable = true, at = @At(value = "INVOKE",
            target = "Lio/redspace/ironsspellbooks/capabilities/magic/PortalManager;addPortalCooldown(Lnet/minecraft/world/entity/Entity;Ljava/util/UUID;)V"))
    private void exile$lodestoneCrossing(Entity entity, CallbackInfo ci) {
        if (!LodestonePortal.mayCross((PortalFrameBlockEntity) (Object) this, entity)) ci.cancel();
    }
}
