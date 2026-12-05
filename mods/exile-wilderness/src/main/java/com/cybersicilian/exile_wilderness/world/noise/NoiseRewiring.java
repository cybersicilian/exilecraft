package com.cybersicilian.exile_wilderness.world.noise;

import java.util.Map;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * Re-wires registered density functions while a RandomState is built from its settings: inside {@link #during}, each
 * reference to a listed function maps to what its wrap makes of it, so every function that reads it (heights, caves,
 * the biome climate) sees the change. Nothing else is touched, and outside {@link #during} every mapping goes on as
 * vanilla's. The hooks are SeaHolderMixin and SeaCoordinateMixin, where a reference (a function's argument, a
 * spline's coordinate) still knows the registered function it names.
 *
 * <p>Pure mechanism: callers (the Boundary Seas, the Welkin) decide what to wrap. A wrap receives the function already
 * mapped and returns its replacement, whose own children must already be mapped too.
 */
public final class NoiseRewiring {
    private static final ThreadLocal<Map<ResourceKey<DensityFunction>, UnaryOperator<DensityFunction>>> ACTIVE =
            new ThreadLocal<>();

    private NoiseRewiring() {
    }

    /** Runs {@code body} (a RandomState.create) with these wraps in force on this thread. */
    public static <T> T during(Map<ResourceKey<DensityFunction>, UnaryOperator<DensityFunction>> wraps, Supplier<T> body) {
        if (wraps.isEmpty()) {
            return body.get();
        }
        Map<ResourceKey<DensityFunction>, UnaryOperator<DensityFunction>> outer = ACTIVE.get();
        ACTIVE.set(wraps);
        try {
            return body.get();
        } finally {
            if (outer == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(outer);
            }
        }
    }

    /** The first of these ids that names a registered density function here, or null. */
    public static @Nullable ResourceKey<DensityFunction> firstPresent(Registry<DensityFunction> functions,
            Iterable<String> ids) {
        for (String id : ids) {
            ResourceKey<DensityFunction> key = ResourceKey.create(Registries.DENSITY_FUNCTION, ResourceLocation.parse(id));
            if (functions.containsKey(key)) {
                return key;
            }
        }
        return null;
    }

    /**
     * For the holder mixin: the wrapped reference, mapped as HolderHolder.mapAll would map it, when a wrap is in force
     * for this function; otherwise null and the reference maps as usual.
     */
    public static @Nullable DensityFunction wrap(Holder<DensityFunction> function, DensityFunction.Visitor visitor) {
        Map<ResourceKey<DensityFunction>, UnaryOperator<DensityFunction>> wraps = ACTIVE.get();
        if (wraps == null) {
            return null;
        }
        for (Map.Entry<ResourceKey<DensityFunction>, UnaryOperator<DensityFunction>> e : wraps.entrySet()) {
            if (function.is(e.getKey())) {
                DensityFunction inner = function.value().mapAll(visitor);
                DensityFunction outer = visitor.apply(e.getValue().apply(inner));
                return visitor.apply(new DensityFunctions.HolderHolder(Holder.direct(outer)));
            }
        }
        return null;
    }
}
