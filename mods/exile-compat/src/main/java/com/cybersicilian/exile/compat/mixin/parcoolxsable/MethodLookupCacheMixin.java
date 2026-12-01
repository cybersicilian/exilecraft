package com.cybersicilian.exile.compat.mixin.parcoolxsable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/**
 * ParCool x Sable reads ParCool's action events by reflection: on every action tick of every player (ParCool fires one
 * per action, dozens a tick) it looks up four methods by name with {@code getDeclaredMethod}, walking up the class
 * hierarchy and throwing and catching a {@code NoSuchMethodException}, stack trace and all, at each class that doesn't
 * declare it. That was the largest single allocator on the render thread: 8% of it idle in the 30 Nov smoothness run
 * and 3.7% in the 1 Dec perf tour, all garbage for the G1 young pauses behind the 1% lows. A class's methods never
 * change, so each (class, name) answer is looked up once and kept, a miss included; the found methods are already
 * made accessible by the lookup itself. Classes are ParCool's few action and event types, so the table stays tiny.
 */
@Pseudo
@Mixin(targets = "dev.parcoolxsable.motion.ShipMotionHandlerV4", remap = false)
public abstract class MethodLookupCacheMixin {
    @Unique
    private static final Map<Class<?>, Map<String, Optional<Method>>> exile_compat$found = new ConcurrentHashMap<>();

    @WrapMethod(method = "findMethod", remap = false)
    private static Method exile_compat$cached(Class<?> type, String name, Operation<Method> original) {
        if (type == null) return original.call(type, name);
        Map<String, Optional<Method>> byName = exile_compat$found.get(type);
        if (byName == null) {
            byName = new ConcurrentHashMap<>();
            Map<String, Optional<Method>> raced = exile_compat$found.putIfAbsent(type, byName);
            if (raced != null) byName = raced;
        }
        Optional<Method> known = byName.get(name);
        if (known == null) {
            known = Optional.ofNullable(original.call(type, name));
            byName.put(name, known);
        }
        return known.orElse(null);
    }
}
