package com.cybersicilian.exile.compat.mixin.minetorio;

import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MineTorio's starting patches are cut, like its ore patches (factory-sim family, #1146): a new world's first start no
 * longer lays four resource patches round the spawn and a crude oil deposit 150-400 blocks out. Its config has no
 * switch, and the laying generated each chunk it read one at a time on the server thread, about 20 s of a new world's
 * wait (#1703). Its {@code /locate} already handles a world with no starting oil.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.machine.StartingPatches", remap = false)
public abstract class NoStartingPatchesMixin {
    @Inject(method = "onStarted", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$noStartingPatches(ServerStartedEvent event, CallbackInfo ci) {
        ci.cancel();
    }
}
