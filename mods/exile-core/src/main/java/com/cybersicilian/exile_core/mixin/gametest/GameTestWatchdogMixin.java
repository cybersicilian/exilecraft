package com.cybersicilian.exile_core.mixin.gametest;

import com.cybersicilian.exile_core.gametest.GameTestWatchdog;
import java.util.Collection;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Watches {@link GameTestInfo#tick(GameTestRunner)} while a test waits for its structure chunks to become
 * entity-ticking (#3092): re-forces stalled chunks after {@link GameTestWatchdog#NUDGE_TICKS} and fails with chunk
 * diagnostics after {@link GameTestWatchdog#maxWaitTicks()} instead of hanging the run indefinitely.
 */
@Mixin(GameTestInfo.class)
public abstract class GameTestWatchdogMixin {
    @Shadow @Final private Collection<GameTestListener> listeners;

    @Unique
    private int exile$waitTicks;
    @Unique
    private boolean exile$nudged;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$watchdogPreStart(GameTestRunner runner, CallbackInfo ci) {
        GameTestInfo self = (GameTestInfo) (Object) this;
        if (self.isDone() || self.hasStarted()) {
            exile$waitTicks = 0;
            return;
        }
        if (self.getLevel() == null || !(self.getLevel().getServer() instanceof GameTestServer)) {
            return;
        }
        exile$waitTicks++;
        exile$nudged = GameTestWatchdog.onWaiting(self, exile$waitTicks, exile$nudged);
        if (self.isDone()) {
            // Vanilla tells a test's listeners it failed only from inside tick, after the test body runs; cancelling
            // here skipped that, so the runner never heard of the failure and the batch waited for ever. Tell them
            // as vanilla does.
            for (GameTestListener l : listeners) l.testFailed(self, runner);
            ci.cancel();
        }
    }
}
