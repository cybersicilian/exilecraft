package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.power.wind.WindShafts;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Override only a loaded legacy tower's kept bearing on the server. */
@Mixin(value = WindmillBearingBlockEntity.class, remap = false)
abstract class WindshaftSpeedMixin {
    @Inject(method = "getGeneratedSpeed", at = @At("HEAD"), cancellable = true)
    private void exile$millSpeed(CallbackInfoReturnable<Float> cir) {
        WindmillBearingBlockEntity self = (WindmillBearingBlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level != null && !level.isClientSide && WindShafts.owned(self))
            cir.setReturnValue(WindShafts.speed(level, self.getBlockPos()));
    }
}
