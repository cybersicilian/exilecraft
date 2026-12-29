package com.cybersicilian.exile_core.mixin.compat.veil;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Veil 4.3.2 groups its own autoClear=false targets with borrowed FBOs.
 * Keep manual clearing in play, but let free() dispose of its own targets at reload. */
@Mixin(targets = "foundry.veil.api.client.render.framebuffer.FramebufferManager", remap = false)
abstract class VeilOwnershipMixin {
    @Shadow @Final private Set<ResourceLocation> manualFramebuffers;
    @Shadow @Final private Map<ResourceLocation, ?> framebuffers;
    @Unique private final Map<ResourceLocation, Object> exile$created = new HashMap<>();

    @Inject(method = "initFramebuffer", require = 1, allow = 1,
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private void exile$own(CallbackInfo ci, @Local(argsOnly = true) ResourceLocation id) {
        exile$created.put(id, framebuffers.get(id));
    }

    @Inject(method = "setFramebuffer", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$borrow(ResourceLocation id, @Coerce Object fbo, CallbackInfo ci) {
        exile$created.remove(id);
    }

    @Inject(method = "removeFramebuffer", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$detach(ResourceLocation id, CallbackInfoReturnable<?> cir) {
        exile$created.remove(id);
    }

    @Inject(method = "free", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$release(CallbackInfo ci) {
        for (var entry : exile$created.entrySet()) {
            if (entry.getValue() == framebuffers.get(entry.getKey())) manualFramebuffers.remove(entry.getKey());
        }
        exile$created.clear();
    }
}
