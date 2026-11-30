package com.cybersicilian.exile.compat.mixin.unload;

import com.cybersicilian.exile.compat.unload.CutIds;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks and items the ledger cuts in a kept mod are never registered ({@link CutIds}, #1106). Both of
 * {@link RegisterEvent}'s ways in are covered: {@code register(key, name, supplier)}, which every
 * {@code DeferredRegister} uses (the supplier is never called, so the object is never built), and the helper that
 * {@code register(key, consumer)} hands out (its body is the private lambda {@code lambda$register$0}; pinned against
 * NeoForge 21.1.267). A mod that calls {@code Registry.register} itself inside the event is not reached.
 */
@Mixin(value = RegisterEvent.class, remap = false)
abstract class RegisterEventUnloadMixin {
    @Shadow @Final private ResourceKey<? extends Registry<?>> registryKey;

    @Inject(method = "register(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/resources/ResourceLocation;Ljava/util/function/Supplier;)V",
            at = @At("HEAD"), cancellable = true)
    private <T> void exile_compat$skipCut(ResourceKey<? extends Registry<T>> key, ResourceLocation name, Supplier<T> value,
            CallbackInfo ci) {
        if (registryKey.equals(key) && CutIds.refuse(key, name)) ci.cancel();
    }

    @Inject(method = "lambda$register$0", at = @At("HEAD"), cancellable = true)
    private void exile_compat$skipCutHelper(ResourceLocation name, Object value, CallbackInfo ci) {
        if (CutIds.refuse(registryKey, name)) ci.cancel();
    }
}
