package com.cybersicilian.exile.compat.mixin.celestech;

import com.crist.celestech.multibloque.ControladorBE;
import com.cybersicilian.exile.compat.celestech.OritechAddonChips;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A CelesTech machine's controller looks for Oritech addons on its structure as it ticks (#1399, {@link OritechAddonChips}). */
@Mixin(value = ControladorBE.class, remap = false)
public abstract class ControllerAddonsMixin {
    @Inject(method = "tickEnServidor", at = @At("HEAD"), remap = false)
    private void exile_compat$addons(CallbackInfo ci) {
        OritechAddonChips.tick((ControladorBE) (Object) this);
    }
}
