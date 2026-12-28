package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.mixin.compat.chiselsandbits.samples.DelegateAccess;
import com.cybersicilian.exile_core.mixin.compat.chiselsandbits.samples.FrozenAccess;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;

/** Scena 21.1.27 materializes registry.stream().toList() for both the stream and
 * size of each attempt. Keep its unmodified list only while filling one default item. */
public final class ChiselSamples {
    private static final ThreadLocal<ChiselSamples> ACTIVE = new ThreadLocal<>();
    private static final String DELEGATE =
            "com.communi.suggestu.scena.forge.platform.registry.delegates.ForgeRegistryPlatformDelegate";

    private Object owner;
    private List<?> blocks;
    private int requests, reused;

    private ChiselSamples() {}

    public static <T> T duringDefault(Supplier<T> factory) {
        var previous = ACTIVE.get();
        try {
            var scope = new ChiselSamples();
            ACTIVE.set(scope);
            T result = factory.get();
            if (Boolean.getBoolean("exilecraft.traceChiselSamples")) {
                System.getLogger("exile_core.chisels").log(System.Logger.Level.INFO,
                        "Chiseled default reused " + scope.reused + " of " + scope.requests + " block list reads");
            }
            return result;
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static Collection<?> values(Object delegate, Operation<Collection<?>> original) {
        var active = ACTIVE.get();
        if (active == null) return original.call(delegate);
        active.requests++;
        if (delegate instanceof DelegateAccess access && delegate.getClass().getName().equals(DELEGATE)) {
            var registry = access.exile$sampleRegistry();
            if (registry == BuiltInRegistries.BLOCK && registry instanceof FrozenAccess state
                    && state.exile$sampleRegistryFrozen()) {
                if (active.owner == delegate && active.blocks.size() == registry.size()) {
                    active.reused++;
                    return active.blocks;
                }
                active.owner = null;
                active.blocks = null;
                var snapshot = original.call(delegate);
                if (snapshot instanceof List<?> list && list.size() == registry.size()
                        && list.getClass() == List.of().getClass()) {
                    active.owner = delegate;
                    active.blocks = list;
                }
                return snapshot;
            }
        }
        active.owner = null;
        active.blocks = null;
        return original.call(delegate);
    }
}
