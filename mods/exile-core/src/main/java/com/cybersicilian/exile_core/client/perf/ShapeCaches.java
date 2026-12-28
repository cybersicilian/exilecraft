package com.cybersicilian.exile_core.client.perf;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.WeakReference;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Consumer;

/** Share completed 1.21.1 cache records after FerriteCore has finished canonicalizing their contents. */
public final class ShapeCaches implements Consumer<Object> {
    public interface Row {
        int exile$shapeHash();
        boolean exile$sameShape(Row other);
    }

    private final VarHandle cache;
    private final AtomicReferenceArray<WeakReference<Row>> rows = new AtomicReferenceArray<>(1024);

    private ShapeCaches(VarHandle cache) { this.cache = cache; }

    // Cache is package-private. Resolve once from its nestmate without opening the module or forcing
    // access. An unfamiliar layout (including extra data installed by another mixin) must stay private.
    public static Consumer<Object> bind(MethodHandles.Lookup lookup) {
        try {
            var owner = lookup.lookupClass();
            var field = owner.getDeclaredField("cache");
            var type = field.getType();
            if (type.getName().equals(owner.getName() + "$Cache") && Modifier.isFinal(type.getModifiers())
                    && Row.class.isAssignableFrom(type)
                    && !Modifier.isStatic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers())
                    && Arrays.stream(type.getInterfaces()).anyMatch(i ->
                            i.getName().equals("malte0811.ferritecore.ducks.BlockStateCacheAccess"))
                    && Arrays.stream(type.getDeclaredFields()).filter(f -> !Modifier.isStatic(f.getModifiers())).count() == 8)
                return new ShapeCaches(lookup.unreflectVarHandle(field));
        } catch (ReflectiveOperationException | SecurityException ignored) {
            // Keep each state's own cache.
        }
        return state -> {};
    }

    @Override public void accept(Object state) {
        Row current = (Row) cache.get(state);
        if (current == null) return; // Dynamic shapes.
        int hash = current.exile$shapeHash();
        // Don't allocate a weak reference for every miss in a high-diversity workload.
        // Search a small window and leave live entries alone when it fills.
        for (int i = 0; i < 4; i++) {
            int index = (hash + i) & (rows.length() - 1);
            var ref = rows.get(index);
            var prior = ref == null ? null : ref.get();
            if (prior == current) return;
            if (prior == null) {
                rows.compareAndSet(index, ref, new WeakReference<>(current));
                return;
            }
            if (current.exile$sameShape(prior)) {
                // Never overwrite a newer replacement during invalidation.
                cache.compareAndSet(state, current, prior);
                return;
            }
        }
    }
}
