package com.cybersicilian.exile.compat.mixin.zeta;

import com.cybersicilian.exile.compat.zeta.SharedWrappers;
import java.util.function.Function;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Each Quark handler's NeoForge consumer gets Zeta's wrapper function through {@link SharedWrappers}, so the handlers of
 * one event share one wrapper instead of making one each (#1394).
 */
@Pseudo
@Mixin(targets = "org.violetmoon.zetaimplforge.event.ForgeEventsRemapper", remap = false)
public abstract class SharedWrapperMixin {
    @ModifyVariable(method = "createForgeConsumer", at = @At("HEAD"), argsOnly = true, remap = false)
    private Function<Object, Object> exile_compat$shareWrapper(Function<Object, Object> make) {
        return SharedWrappers.share(make);
    }
}
