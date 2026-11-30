package com.cybersicilian.exile_core.mixin.compat.cif;

import com.cybersicilian.exile_core.compat.cif.FishTraps;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import plus.dragons.createintegratedfarming.common.fishing.net.AbstractFishingNetMovementBehaviour;

/**
 * Fish Traps (#1062): after Create: Integrated Farming's net has ticked on a contraption (counting down its catch
 * delay), {@link FishTraps#tick} lets a trap at rest fish. CIF itself catches only when the net enters a new block.
 * Applied only with CIF loaded ({@code CompatMixinPlugin}).
 */
@Mixin(value = AbstractFishingNetMovementBehaviour.class, remap = false)
abstract class FishingNetTrapMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void exile$fishAsATrap(MovementContext context, CallbackInfo ci) {
        FishTraps.tick((MovementBehaviour) this, context);
    }
}
