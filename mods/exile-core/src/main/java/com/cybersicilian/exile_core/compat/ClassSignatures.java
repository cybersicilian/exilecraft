package com.cybersicilian.exile_core.compat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One shared {@code Class<?>[]} per distinct parameter list, for reflection caches keyed by a record that holds the
 * array: a record's {@code equals} compares an array field by identity, so a fresh array with the same classes misses
 * the cache every time. Handing such a cache the canonical array makes equal signatures equal keys (#3076, Chisels &
 * Bits' {@code ClassUtils}). The map holds only the fixed signatures of the call sites that use it, so it stays a
 * handful of entries. A canonical array is shared: never mutate one.
 */
public final class ClassSignatures {
    private static final Map<List<Class<?>>, Class<?>[]> CANON = new ConcurrentHashMap<>();

    private ClassSignatures() {}

    /** The canonical array with the same classes in the same order as {@code args} (the first one seen). */
    public static Class<?>[] canonical(Class<?>[] args) {
        if (args == null) return null;
        for (Class<?> c : args) if (c == null) return args;   // List.of refuses nulls; such a signature stays as it was
        return CANON.computeIfAbsent(List.of(args), k -> args);
    }
}
