package com.cybersicilian.exile.compat.mixin.unload;

import com.cybersicilian.exile.compat.unload.CutAudit;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reports each read of a holder whose id pruning would leave unbound ({@link CutAudit}, #1297). {@code value()} is the
 * one method of {@link DeferredHolder} that throws on an unbound id ({@code get()} calls it; pinned against NeoForge
 * 21.1.267). Applied only under {@code -Dexile.unload.audit=true}, so normal play pays nothing on this hot path.
 */
@Mixin(value = DeferredHolder.class, remap = false)
abstract class DeferredHolderAuditMixin<R, T extends R> {
    @Shadow @Final protected ResourceKey<R> key;

    @Inject(method = "value", at = @At("HEAD"))
    private void exile_compat$audit(CallbackInfoReturnable<T> cir) {
        CutAudit.reached(key);
    }
}
