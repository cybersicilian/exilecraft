package com.cybersicilian.exile.compat.mixin.unload;

import com.cybersicilian.exile.compat.unload.CutAudit;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reports each read of a holder whose id pruning would leave unbound ({@link CutAudit}, #1297). {@code value()} is the
 * one method of {@link DeferredHolder} that throws on an unbound id ({@code get()} calls it; pinned against NeoForge
 * 21.1.267). Applied only under {@code -Dexile.unload.audit=true}, so normal play pays nothing on this hot path. Each
 * holder asks once: entities read theirs every tick, and asking each time was 6.6% of the server thread (17 Dec 2026).
 */
@Mixin(value = DeferredHolder.class, remap = false)
abstract class DeferredHolderAuditMixin<R, T extends R> {
    @Shadow @Final protected ResourceKey<R> key;

    @Unique private boolean exile_compat$audited;

    @Inject(method = "value", at = @At("HEAD"))
    private void exile_compat$audit(CallbackInfoReturnable<T> cir) {
        if (exile_compat$audited) return;
        exile_compat$audited = true;
        CutAudit.reached(key);
    }
}
