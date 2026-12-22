package com.cybersicilian.exile.compat.mixin.ae2;

import java.lang.ref.WeakReference;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AE2 consults saved data for every spatial anchor check. Reuse the live state within the tick.
 * The map inside it can change on every call. Never memoize whether a given chunk is forced.
 */
@Pseudo
@Mixin(targets = "appeng.server.services.ChunkLoadState", remap = false)
public abstract class ChunkStateLookupMixin {
    @Unique private static final ThreadLocal<WeakReference<ServerLevel>> exile$level = new ThreadLocal<>();
    @Unique private static final ThreadLocal<WeakReference<Object>> exile$state = new ThreadLocal<>();
    @Unique private static final ThreadLocal<Integer> exile$tick = new ThreadLocal<>();

    @Inject(method = "get(Lnet/minecraft/server/level/ServerLevel;)Lappeng/server/services/ChunkLoadState;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$lookup(ServerLevel level, CallbackInfoReturnable<Object> result) {
        if (!level.getServer().isSameThread()) return;
        var last = exile$level.get();
        if (last == null || last.get() != level || exile$tick.get() != level.getServer().getTickCount()) return;
        Object state = exile$state.get().get();
        if (state != null) result.setReturnValue(state);
    }

    @Inject(method = "get(Lnet/minecraft/server/level/ServerLevel;)Lappeng/server/services/ChunkLoadState;",
            at = @At("RETURN"), require = 0)
    private static void exile$remember(ServerLevel level, CallbackInfoReturnable<Object> result) {
        if (!level.getServer().isSameThread() || result.getReturnValue() == null) return;
        exile$tick.set(level.getServer().getTickCount());
        exile$state.set(new WeakReference<>(result.getReturnValue()));
        exile$level.set(new WeakReference<>(level));
    }
}
