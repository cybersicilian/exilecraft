package com.cybersicilian.exile_core.client.perf;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.world.level.block.state.properties.Property;

/** One per definition. Keep the original default-state supplier and release the builder after use. */
public final class DeferredStateCodec<S> extends MapCodec<S> {
    // Only the field codec is owner independent. orElseGet and xmap still belong to one definition.
    private record Entry(WeakReference<Property<?>> property, WeakReference<MapCodec<?>> field) {}
    private static final AtomicReferenceArray<Entry> FIELDS = new AtomicReferenceArray<>(512);

    public record Defaults<S>(Supplier<S> original) implements Supplier<S> {
        @Override public S get() { return original.get(); }
    }

    /** Only standard properties enter here. The cache key fixes both the field name and value type. */
    @SuppressWarnings("unchecked")
    public static <T> MapCodec<T> field(Property<?> property, Codec<T> codec, String name) {
        if (name != property.getName() || codec != property.valueCodec()) return codec.fieldOf(name);
        int hash = System.identityHashCode(property);
        int slot = (hash ^ (hash >>> 16)) & (FIELDS.length() - 1);
        Entry entry = FIELDS.get(slot);
        if (entry != null && entry.property.refersTo(property)) {
            var known = entry.field.get();
            if (known != null) return (MapCodec<T>) known;
        }
        // A collision or racing miss can only replace an entry, never change an existing chain.
        var fresh = codec.fieldOf(name);
        FIELDS.lazySet(slot, new Entry(new WeakReference<>(property), new WeakReference<>(fresh)));
        return fresh;
    }

    // DFU 8.0.16 builds a MapEncoder, a MapDecoder and a name supplier per xmap.
    // Retain the pair and both original transformations in a single adapter instead.
    public static <A, B> MapCodec<B> mapped(MapCodec<A> pair, Function<A, B> read, Function<B, A> write) {
        if (!(pair instanceof com.mojang.serialization.codecs.PairMapCodec<?, ?>)) return pair.xmap(read, write);
        return new MapCodec<>() {
            @Override public <T> Stream<T> keys(DynamicOps<T> ops) {
                // MapCodec.of concatenates both key streams, including duplicates.
                return Stream.concat(pair.keys(ops), pair.keys(ops));
            }
            @Override public <T> DataResult<B> decode(DynamicOps<T> ops, MapLike<T> input) {
                return pair.decode(ops, input).map(read);
            }
            @Override public <T> RecordBuilder<T> encode(B value, DynamicOps<T> ops, RecordBuilder<T> prefix) {
                return pair.encode(write.apply(value), ops, prefix);
            }
            @Override public String toString() { return pair + "[xmapped]"; }
        };
    }

    private Supplier<MapCodec<S>> build;
    private volatile MapCodec<S> ready;

    public DeferredStateCodec(Supplier<MapCodec<S>> build) {
        this.build = build;
    }

    private MapCodec<S> codecForUse() {
        MapCodec<S> codec = ready;
        if (codec != null) return codec;
        synchronized (this) {
            if (ready == null) {
                ready = build.get();
                build = null;
            }
            return ready;
        }
    }

    @Override public <T> Stream<T> keys(DynamicOps<T> ops) {
        return codecForUse().keys(ops);
    }

    @Override public <T> DataResult<S> decode(DynamicOps<T> ops, MapLike<T> input) {
        return codecForUse().decode(ops, input);
    }

    @Override public <T> RecordBuilder<T> encode(S input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        return codecForUse().encode(input, ops, prefix);
    }

    @Override public String toString() { return codecForUse().toString(); }
}
