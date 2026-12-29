package com.cybersicilian.exile_core.mixin.compat.cif;

import com.cybersicilian.exile_core.compat.cif.FishTraps;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import plus.dragons.createintegratedfarming.common.fishing.net.AbstractFishingNetMovementBehaviour;
import plus.dragons.createintegratedfarming.common.fishing.net.FishingNetCatchContext;

/**
 * Fish Traps (#1062): after Create: Integrated Farming's net has ticked on a contraption (counting down its catch
 * delay), {@link FishTraps#tick} lets a trap at rest fish. CIF itself catches only when the net enters a new block.
 * Applied only with CIF loaded ({@code CompatMixinPlugin}).
 */
@Mixin(value = AbstractFishingNetMovementBehaviour.class, remap = false)
abstract class FishingNetTrapMixin {
    // CIF also sweeps living entities every second, independently of its fishing timer and catch provider.
    @Inject(method = "canCaptureEntity", at = @At("HEAD"), cancellable = true)
    private void exile$leaveSwimmingCreatures(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    @Redirect(method = "visitNewPosition", at = @At(value = "INVOKE",
            target = "Lplus/dragons/createintegratedfarming/common/fishing/net/FishingNetCatchProviders;"
                    + "getCatch(Lplus/dragons/createintegratedfarming/common/fishing/net/FishingNetCatchContext;)Ljava/util/List;"))
    private List<ItemStack> exile$netFood(FishingNetCatchContext catchContext, MovementContext movement,
                                          net.minecraft.core.BlockPos pos) {
        return movement.motion != null && movement.motion.lengthSqr() > FishTraps.AT_REST ? FishTraps.roll(catchContext) : List.of();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void exile$fishAsATrap(MovementContext context, CallbackInfo ci) {
        FishTraps.tick((MovementBehaviour) this, context);
    }
}
