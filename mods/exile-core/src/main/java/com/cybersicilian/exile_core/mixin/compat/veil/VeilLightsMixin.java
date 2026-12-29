package com.cybersicilian.exile_core.mixin.compat.veil;

import com.cybersicilian.exile_core.client.perf.VeilLights;
import java.lang.invoke.MethodHandles;
import java.util.function.BooleanSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The level renderer already unbinds on a false result. Avoid the first lookup on empty passes. */
@Mixin(targets = "foundry.veil.api.client.render.VeilRenderSystem", remap = false)
abstract class VeilLightsMixin {
    @Unique private static BooleanSupplier exile$idleLights;

    @Inject(method = "drawLights", cancellable = true, require = 1, allow = 1,
            at = @At("HEAD"))
    private static void exile$emptyPass(CallbackInfoReturnable<Boolean> cir) {
        if (exile$idleLights == null) exile$idleLights = VeilLights.bind(MethodHandles.lookup());
        if (exile$idleLights.getAsBoolean()) cir.setReturnValue(false);
    }
}
