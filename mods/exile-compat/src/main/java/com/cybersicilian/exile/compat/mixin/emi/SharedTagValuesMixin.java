package com.cybersicilian.exile.compat.mixin.emi;

import com.cybersicilian.exile.compat.emi.SharedTagStacks;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.registry.EmiTags;
import dev.emi.emi.runtime.EmiTagKey;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** EMI's tag values built once per tag and shared ({@link SharedTagStacks}, #1358). */
@Mixin(value = EmiTags.class, remap = false)
public abstract class SharedTagValuesMixin {
    @Inject(method = "getValues", at = @At("HEAD"), cancellable = true)
    private static <T> void exile_compat$sharedValues(EmiTagKey<T> key, CallbackInfoReturnable<List<EmiStack>> cir) {
        List<EmiStack> shared = SharedTagStacks.get(key);
        if (shared != null) {
            cir.setReturnValue(shared);
        }
    }

    @Inject(method = "getValues", at = @At("RETURN"), cancellable = true)
    private static <T> void exile_compat$keepValues(EmiTagKey<T> key, CallbackInfoReturnable<List<EmiStack>> cir) {
        cir.setReturnValue(SharedTagStacks.keep(key, cir.getReturnValue()));
    }

    @Inject(method = "reload", at = @At("HEAD"))
    private static void exile_compat$clearValues(CallbackInfo ci) {
        SharedTagStacks.clear();
    }
}
