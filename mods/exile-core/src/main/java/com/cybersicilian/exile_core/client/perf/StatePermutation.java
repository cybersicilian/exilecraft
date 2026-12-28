package com.cybersicilian.exile_core.client.perf;

import com.google.common.collect.ImmutableList;
import java.lang.reflect.Method;
import java.util.AbstractList;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.List;
import java.util.RandomAccess;

/** Index a completed, immutable definition without replacing any state or changing its registry ID. */
public final class StatePermutation extends AbstractList<Object> implements RandomAccess {
    public interface Matrix { void exile$packStates(ImmutableList<?> states); }
    private final ImmutableList<?> states;
    private final byte[] small;
    private final char[] large;

    private StatePermutation(ImmutableList<?> states) {
        this.states = states;
        small = states.size() <= 256 ? new byte[states.size()] : null;
        large = small == null ? new char[states.size()] : null;
    }

    @Override public int size() { return states.size(); }
    @Override public Object get(int i) { return states.get(small == null ? large[i] : small[i] & 255); }

    public static List<?> pack(ImmutableList<?> states, List<?> matrix) {
        int n = states.size();
        if (n < 64 || n > 65536 || n != matrix.size() || matrix instanceof StatePermutation) return matrix;
        int first = 0;
        while (first < n && matrix.get(first) == states.get(first)) first++;
        if (first == n) return states;
        var indices = new Reference2IntOpenHashMap<Object>(n);
        indices.defaultReturnValue(-1);
        for (int i = 0; i < n; i++) if (indices.put(states.get(i),i) != -1) return matrix;
        var result = new StatePermutation(states);
        for (int i = 0; i < n; i++) {
            int source = indices.removeInt(matrix.get(i));
            if (source < 0) return matrix;
            if (result.small == null) result.large[i] = (char) source;
            else result.small[i] = (byte) source;
        }
        return result;
    }

    // Lookup on the actual holder avoids loading optional mod types during class transformation.
    private static final ClassValue<java.util.Optional<Method>> READ = new ClassValue<>() {
        @Override protected java.util.Optional<Method> computeValue(Class<?> type) {
            try {
                Method method = type.getMethod("getStateMap");
                if (method.getReturnType().getName().equals("malte0811.ferritecore.fastmap.FastMap")
                        && !java.lang.reflect.Modifier.isStatic(method.getModifiers()))
                    return java.util.Optional.of(method);
            } catch (ReflectiveOperationException | SecurityException | LinkageError ignored) {}
            return java.util.Optional.empty();
        }
    };

    public static void bind(ImmutableList<?> states) {
        if (states.size() < 64 || states.size() > 65536) return;
        Object first = states.getFirst();
        var getter = READ.get(first.getClass());
        if (getter.isEmpty()) return;
        try {
            if (getter.get().invoke(first) instanceof Matrix matrix) matrix.exile$packStates(states);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Absent, disabled or incompatible FerriteCore uses its own matrix.
        }
    }
}
