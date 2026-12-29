package com.cybersicilian.exile_core.mixin.compat.advanced;

import com.cybersicilian.exile_core.wiring.DuskLamps;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only veto daytime operation. The normal start, brownout and consumption rules still apply. */
@Pseudo
@Mixin(targets = "de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.LampBlockEntity", remap = false)
abstract class DuskLampMixin {
    @Inject(method = "canOperate", at = @At("RETURN"), cancellable = true, remap = false)
    private void exile_core$dusk(BlockState state, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && DuskLamps.waitingForDusk((BlockEntity) (Object) this))
            result.setReturnValue(false);
    }
}
