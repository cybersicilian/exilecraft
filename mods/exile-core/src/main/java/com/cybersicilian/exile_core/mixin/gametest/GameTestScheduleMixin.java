package com.cybersicilian.exile_core.mixin.gametest;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets a GameTest schedule from inside a scheduled action. Vanilla runs a test's due actions
 * ({@code GameTestHelper.runAfterDelay} / {@code runAtTickTime}) while iterating the map that holds them, so an action
 * that schedules another one puts into that map mid-iteration; fastutil's iterator then fails, and the exception is
 * thrown out of the server tick loop, crashing the whole GameTest run (exile-core, 2026-12-13, in
 * {@code GameTestInfo.tickInternal}). While the map is being run, new actions wait in a list of their own and join it
 * when the pass ends; an action due this tick then runs next tick, which a test cannot tell from a slow tick.
 */
@Mixin(GameTestInfo.class)
public abstract class GameTestScheduleMixin {
    @Shadow @Final private Object2LongMap<Runnable> runAtTickTimeMap;

    @Unique
    private boolean exile$running;
    @Unique
    private final List<Object2LongMap.Entry<Runnable>> exile$later = new ArrayList<>();

    @Inject(method = "tickInternal", at = @At("HEAD"))
    private void exile$beginPass(CallbackInfo ci) {
        exile$running = true;
    }

    @Inject(method = "tickInternal", at = @At("RETURN"))
    private void exile$endPass(CallbackInfo ci) {
        exile$running = false;
        for (Object2LongMap.Entry<Runnable> e : exile$later) runAtTickTimeMap.put(e.getKey(), e.getLongValue());
        exile$later.clear();
    }

    @Inject(method = "setRunAtTickTime", at = @At("HEAD"), cancellable = true)
    private void exile$holdWhileRunning(long tick, Runnable action, CallbackInfo ci) {
        if (!exile$running) return;
        exile$later.add(new it.unimi.dsi.fastutil.objects.AbstractObject2LongMap.BasicEntry<>(action, tick));
        ci.cancel();
    }
}
