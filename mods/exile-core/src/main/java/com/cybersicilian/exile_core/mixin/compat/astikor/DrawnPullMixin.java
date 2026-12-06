package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.cybersicilian.exile_core.compat.astikor.CargoHolds;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A load drags on whoever draws the cart: taken off the one who lets go, put on the one who takes hold. */
@Mixin(value = AbstractDrawnEntity.class, remap = false)
abstract class DrawnPullMixin {
    @Inject(method = "setPulling", at = @At("HEAD"))
    private void exile$letGo(Entity next, CallbackInfo ci) {
        Entity now = ((AbstractDrawnEntity) (Object) this).pulling;
        if (now != null && now != next) CargoHolds.release(now);
    }

    @Inject(method = "setPulling", at = @At("TAIL"))
    private void exile$takeHold(Entity next, CallbackInfo ci) {
        CargoHolds.drag((AbstractDrawnEntity) (Object) this);
    }
}
