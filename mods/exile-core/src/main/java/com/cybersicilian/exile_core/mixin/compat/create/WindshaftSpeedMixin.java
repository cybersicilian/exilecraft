package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.power.wind.WindShafts;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A windmill bearing turns only as a formed windmill's windshaft (docs/windmills.md): its speed is the one the mill
 * sets in {@link WindShafts}, and 0 anywhere else, whatever sails or wool are glued to it. On the client the bearing
 * reports the speed the server sent, so goggles read the mill's figure. Applied only with Create loaded.
 */
@Mixin(value = WindmillBearingBlockEntity.class, remap = false)
abstract class WindshaftSpeedMixin {
    @Inject(method = "getGeneratedSpeed", at = @At("HEAD"), cancellable = true)
    private void exile$millSpeed(CallbackInfoReturnable<Float> cir) {
        WindmillBearingBlockEntity self = (WindmillBearingBlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level == null) cir.setReturnValue(0f);
        else cir.setReturnValue(level.isClientSide ? Math.abs(self.getSpeed()) : WindShafts.speed(level, self.getBlockPos()));
    }
}
