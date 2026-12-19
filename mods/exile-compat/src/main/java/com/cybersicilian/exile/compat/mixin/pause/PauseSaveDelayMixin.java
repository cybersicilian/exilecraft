package com.cybersicilian.exile.compat.mixin.pause;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.Util;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A single-player world saves everything the moment the game pauses. With this pack's chunks in memory that held the
 * server 2 to 6 s each time (22% of its thread in play, six pauses in three minutes, 19 Dec 2026), and a player who
 * closed the menu at once came back to a frozen world. The save now waits until the pause has lasted {@link #WAIT_MS}:
 * a short look at a menu saves nothing, a real pause saves as before, and leaving the world saves as it always did.
 */
@Mixin(IntegratedServer.class)
public abstract class PauseSaveDelayMixin {
    @Unique private static final long WAIT_MS = 8_000;
    /** When the pause that still owes its save began; 0 when none does. */
    @Unique private long exile_compat$owedSince;

    @WrapOperation(method = "tickServer", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/server/IntegratedServer;saveEverything(ZZZ)Z"))
    private boolean exile_compat$owe(IntegratedServer server, boolean quiet, boolean flush, boolean forced, Operation<Boolean> save) {
        exile_compat$owedSince = Util.getMillis();
        return false;
    }

    @Inject(method = "tickPaused", at = @At("HEAD"), require = 0)
    private void exile_compat$payWhenStillPaused(CallbackInfo ci) {
        if (exile_compat$owedSince != 0 && Util.getMillis() - exile_compat$owedSince >= WAIT_MS) {
            exile_compat$owedSince = 0;
            ((IntegratedServer) (Object) this).saveEverything(false, false, false);
        }
    }

    @Inject(method = "tickServer", at = @At("TAIL"), require = 0)
    private void exile_compat$resumed(CallbackInfo ci) {
        if (!((IntegratedServer) (Object) this).isPaused()) exile_compat$owedSince = 0;
    }
}
