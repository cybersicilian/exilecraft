package com.cybersicilian.exile_core.client.perf;

import java.lang.invoke.MethodHandles;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import static java.lang.invoke.MethodType.methodType;

/** Optional Veil 4.3.2 API. Never retain the renderer or its maps across a reload. */
public interface VeilLights {
    ResourceLocation LIGHT = ResourceLocation.fromNamespaceAndPath("veil", "light");

    boolean exile$pendingLight();

    static BooleanSupplier bind(MethodHandles.Lookup lookup) {
        try {
            String pkg = "foundry.veil.api.client.render.";
            Class<?> renderer = lookup.findClass(pkg + "VeilRenderer");
            Class<?> lights = lookup.findClass(pkg + "light.renderer.LightRenderer");
            var current = lookup.findStatic(lookup.lookupClass(), "renderer", methodType(renderer));
            var buffers = lookup.findVirtual(renderer, "getFramebufferManager",
                    methodType(lookup.findClass(pkg + "framebuffer.FramebufferManager")));
            var active = lookup.findVirtual(renderer, "getActiveBuffers", methodType(int.class));
            var types = MethodHandles.filterReturnValue(
                    lookup.findVirtual(renderer, "getLightRenderer", methodType(lights)),
                    lookup.findVirtual(lights, "getRenderers", methodType(Map.class)));
            return () -> {
                try {
                    Object owner = current.invoke();
                    if (!(buffers.invoke(owner) instanceof VeilLights pending) || !pending.exile$pendingLight())
                        return false;
                    // With no active layers, disableBuffers at the end of an empty
                    // LightRenderer.render would do nothing. Keep every other path intact.
                    return (int) active.invoke(owner) == 0 && ((Map<?, ?>) types.invoke(owner)).isEmpty();
                } catch (RuntimeException | Error e) {
                    throw e;
                } catch (Throwable e) {
                    throw new IllegalStateException(e);
                }
            };
        } catch (ReflectiveOperationException | LinkageError changed) {
            return () -> false;
        }
    }
}
