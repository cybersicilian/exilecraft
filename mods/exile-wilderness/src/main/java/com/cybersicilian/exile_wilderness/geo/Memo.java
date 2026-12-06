package com.cybersicilian.exile_wilderness.geo;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * A cache whose every value is worked out once, by the first thread to ask for it; a thread that asks while it is being
 * worked out waits for that answer rather than working it out again. A failure is dropped, so the next ask tries again.
 * Values must not ask for their own key (that waits on itself). No Minecraft types.
 */
final class Memo<K, V> {
    private final Map<K, CompletableFuture<V>> made = new ConcurrentHashMap<>();

    V get(K key, Function<K, V> make) {
        CompletableFuture<V> f = made.get(key);
        if (f == null) {
            CompletableFuture<V> mine = new CompletableFuture<>();
            f = made.putIfAbsent(key, mine);
            if (f == null) {
                try {
                    V v = make.apply(key);
                    mine.complete(v);
                    return v;
                } catch (RuntimeException | Error e) {
                    made.remove(key, mine);
                    mine.completeExceptionally(e);
                    throw e;
                }
            }
        }
        try {
            return f.join();
        } catch (CompletionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : e;
        }
    }
}
