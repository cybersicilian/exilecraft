package com.cybersicilian.exile_core.mixin.compat.veil;

import com.cybersicilian.exile_core.client.perf.TargetBindings;
import com.cybersicilian.exile_core.client.perf.VeilLights;
import com.cybersicilian.exile_core.client.perf.VeilLightDepth;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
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
abstract class VeilOwnershipMixin implements VeilLights {
    @Shadow @Final private Set<ResourceLocation> manualFramebuffers;
    @Shadow @Final private Map<ResourceLocation, ?> framebuffers;
    @Unique private final Map<ResourceLocation, Object> exile$created = new HashMap<>();

    // Only the two built-in manual-clear definitions qualify. A retained map view
    // can observe future reloads without another manager call, so keep it eager.
    @Unique private final Map<ResourceLocation, Runnable> exile$waiting = new HashMap<>();
    @Unique private boolean exile$exposed;
    @Unique private boolean exile$bundledLight;

    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V", require = 1, allow = 1,
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lfoundry/veil/api/client/render/framebuffer/FramebufferManager;free()V"))
    private void exile$select(Map<ResourceLocation, ?> definitions, ResourceManager resources,
                              ProfilerFiller profiler, CallbackInfo ci) {
        for (var id : definitions.keySet()) {
            if (!"veil".equals(id.getNamespace()) || !("light".equals(id.getPath()) || "post".equals(id.getPath())))
                continue;
            var path = id.withPath("pinwheel/framebuffers/" + id.getPath() + ".json");
            var resource = resources.getResource(path).orElse(null);
            if (resource == null || !"mod/veil".equals(resource.sourcePackId())) continue;
            if (VeilLights.LIGHT.equals(id)) exile$bundledLight = true;
            if (!exile$exposed) exile$waiting.put(id, null);
        }
    }

    // The manager still computes the screen-dependent set itself. Resize replaces
    // the unopened request with the latest dimensions. Once opened, use stock resize.
    @WrapOperation(method = {"lambda$apply$6", "resizeFramebuffers"}, require = 2, allow = 2,
            at = @At(value = "INVOKE", target = "Lfoundry/veil/api/client/render/framebuffer/FramebufferManager;"
                    + "initFramebuffer(Lnet/minecraft/resources/ResourceLocation;"
                    + "Lfoundry/veil/api/client/render/framebuffer/FramebufferDefinition;"
                    + "Lgg/moonflower/molangcompiler/api/MolangEnvironment;)V"))
    private void exile$prepare(@Coerce Object manager, ResourceLocation id, @Coerce Object definition,
                               @Coerce Object dimensions, Operation<Void> init) {
        Runnable build = () -> init.call(manager, id, definition, dimensions);
        Runnable request = exile$bundledLight && VeilLights.LIGHT.equals(id)
                ? () -> VeilLightDepth.create(build) : build;
        if (exile$waiting.containsKey(id)) exile$waiting.put(id, request);
        else request.run();
    }

    @Override public boolean exile$pendingLight() {
        return !exile$waiting.isEmpty() && exile$waiting.get(VeilLights.LIGHT) != null;
    }

    @Unique private void exile$open(ResourceLocation id) {
        if (exile$waiting.isEmpty()) return;
        Runnable request = exile$waiting.get(id);
        if (request == null) return;
        RenderSystem.assertOnRenderThread();
        exile$waiting.remove(id);
        TargetBindings.initialize(request);
    }

    @Inject(method = "getFramebuffer", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$lookup(ResourceLocation id, CallbackInfoReturnable<?> cir) {
        exile$open(id);
    }

    @Inject(method = "getFramebuffers", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$publish(CallbackInfoReturnable<?> cir) {
        exile$exposed = true;
        if (!exile$waiting.isEmpty()) {
            for (var id : Set.copyOf(exile$waiting.keySet())) exile$open(id);
        }
    }

    @Inject(method = "setDefinition", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$replace(ResourceLocation id, @Coerce Object definition, CallbackInfo ci) {
        if (VeilLights.LIGHT.equals(id)) exile$bundledLight = false;
        exile$waiting.remove(id);
    }

    @Inject(method = "initFramebuffer", require = 1, allow = 1,
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private void exile$own(CallbackInfo ci, @Local(argsOnly = true) ResourceLocation id) {
        exile$created.put(id, framebuffers.get(id));
    }

    @Inject(method = "setFramebuffer", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$borrow(ResourceLocation id, @Coerce Object fbo, CallbackInfo ci) {
        if (VeilLights.LIGHT.equals(id)) exile$bundledLight = false;
        exile$waiting.remove(id);
        exile$created.remove(id);
    }

    @Inject(method = "removeFramebuffer", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$detach(ResourceLocation id, CallbackInfoReturnable<?> cir) {
        exile$open(id);
        exile$created.remove(id);
    }

    @Inject(method = "free", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$release(CallbackInfo ci) {
        exile$bundledLight = false;
        exile$waiting.clear();
        for (var entry : exile$created.entrySet()) {
            if (entry.getValue() == framebuffers.get(entry.getKey())) manualFramebuffers.remove(entry.getKey());
        }
        exile$created.clear();
    }
}
