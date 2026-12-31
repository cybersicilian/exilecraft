package com.cybersicilian.exile_core.mixin.compat.computercraft;

import com.cybersicilian.exile_core.compat.computercraft.CcPrograms;
import dan200.computercraft.core.apis.IAPIEnvironment;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Who wrote a CC: Tweaked program, and when it runs (Programming, {@link CcPrograms}, #1000). {@code fs.open} in a
 * write mode records the player at the terminal as the file's author; in a read mode it is a run. {@code fs.move} and
 * {@code fs.copy} carry the author. Each fires at RETURN, so only a call that succeeded counts (a failed one throws).
 * Applied only with CC: Tweaked loaded (CompatMixinPlugin).
 */
@Mixin(targets = "dan200.computercraft.core.apis.FSAPI", remap = false)
abstract class FsApiMixin {
    @Shadow
    @Final
    private IAPIEnvironment environment;

    @Inject(method = "open(Ljava/lang/String;Ljava/lang/String;)[Ljava/lang/Object;", at = @At("RETURN"), require = 0)
    private void exile$opened(String path, String mode, CallbackInfoReturnable<Object[]> cir) {
        Object[] handle = cir.getReturnValue();
        if (handle != null && handle.length > 0 && handle[0] != null) {
            CcPrograms.opened(environment.getComputerID(), path, mode == null ? "r" : mode);
        }
    }

    @Inject(method = "move(Ljava/lang/String;Ljava/lang/String;)V", at = @At("RETURN"), require = 0)
    private void exile$moved(String from, String to, CallbackInfo ci) {
        CcPrograms.carried(environment.getComputerID(), from, to, true);
    }

    @Inject(method = "delete(Ljava/lang/String;)V", at = @At("RETURN"), require = 1)
    private void exile$deleted(String path, CallbackInfo ci) {
        CcPrograms.deleted(environment.getComputerID(), path);
    }

    @Inject(method = "copy(Ljava/lang/String;Ljava/lang/String;)V", at = @At("RETURN"), require = 0)
    private void exile$copied(String from, String to, CallbackInfo ci) {
        CcPrograms.carried(environment.getComputerID(), from, to, false);
    }
}
