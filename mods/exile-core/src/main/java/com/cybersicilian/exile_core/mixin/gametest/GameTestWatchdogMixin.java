package com.cybersicilian.exile_core.mixin.gametest;

import com.cybersicilian.exile_core.gametest.GameTestWatchdog;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs {@link GameTestWatchdog} while a headless test waits for its structure chunks (#3092). A failure is reported
 * to the test's listeners the way vanilla's {@code tick} does, since the batch only ends when every test's
 * {@code testFailed}/{@code testPassed} has fired.
 */
@Mixin(GameTestInfo.class)
public abstract class GameTestWatchdogMixin {
    @Shadow private boolean chunksLoaded;
    @Unique private final GameTestWatchdog.Wait exile$chunkWait = new GameTestWatchdog.Wait();

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$boundChunkWait(GameTestRunner runner, CallbackInfo ci) {
        GameTestInfo self = (GameTestInfo) (Object) this;
        if (chunksLoaded || self.isDone() || !(self.getLevel().getServer() instanceof GameTestServer)) return;
        Throwable failure = exile$chunkWait.tick(self);
        if (failure == null) return;
        self.fail(failure);
        self.getListeners().forEach(listener -> listener.testFailed(self, runner));
        ci.cancel();
    }
}
