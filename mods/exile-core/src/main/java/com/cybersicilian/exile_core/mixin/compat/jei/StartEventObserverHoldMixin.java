package com.cybersicilian.exile_core.mixin.compat.jei;

import com.cybersicilian.exile_core.compat.jei.JeiHold;
import mezz.jei.neoforge.startup.StartEventObserver;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * JEI's start waits at {@link JeiHold} (#3009). Both its paths to a start pass {@code transitionState(JEI_STARTED)}:
 * the login and recipe sync ({@code startIfReady}) and its late start when a container screen opens. The first is
 * held at the transition's head, before it clears the events it saw; the second is skipped while held, since JEI's
 * screens are off and nothing on a container screen needs it. {@link #exile$release} starts it as the events would.
 * The state enum is private to JEI, hence {@link Coerce}.
 */
@Mixin(value = StartEventObserver.class, remap = false)
abstract class StartEventObserverHoldMixin implements JeiHold.Waiting {
    @Shadow
    private boolean observedLogin;
    @Shadow
    private boolean observedRecipeSync;

    @Shadow
    private void startIfReady() {
        throw new AssertionError();
    }

    @Inject(method = "transitionState", at = @At("HEAD"), cancellable = true)
    private void exile$hold(@Coerce Object next, CallbackInfo ci) {
        if ("JEI_STARTED".equals(((Enum<?>) next).name()) && JeiHold.hold(this)) ci.cancel();
    }

    /** JEI's late start for a container screen (the {@code ScreenEvent.Init.Pre} listener): not while held. */
    @Inject(method = "lambda$register$2", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$noLateStart(ScreenEvent.Init.Pre event, CallbackInfo ci) {
        if (JeiHold.held()) ci.cancel();
    }

    @Override
    public void exile$release() {
        observedLogin = true;
        observedRecipeSync = true;
        startIfReady();
    }
}
