package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.belt.BeltBodies;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltVisual;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Belt bodies (#2617 item 5): the belt's scrolling texture under Flywheel runs at the speed the body lets the belt run,
 * not the shaft's. Client only; applied only with Create loaded.
 */
@Mixin(value = BeltVisual.class, remap = false)
abstract class BeltVisualScrollMixin {
    @Redirect(method = "setup", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;getSpeed()F"))
    private float exile$cappedScroll(BeltBlockEntity belt) {
        return BeltBodies.cappedRpm(belt, belt.getSpeed());
    }
}
