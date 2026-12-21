package com.cybersicilian.exile.rules.ai;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The answer store (docs/exile-ai.md rule 5): the text kept for a request's hash. Exile Core's lives in the world
 * save. A template that stood in for a failed piece is kept too, so a reload never asks again and the world reads the
 * same every day.
 */
public interface Answers {
    Optional<String> get(String hash);

    void put(String hash, String text);

    /** Persistent stores may save a fallback while this paid request is unfinished. */
    default void pending(String hash, String template, java.util.concurrent.CompletableFuture<?> result) {}

    /** A store in memory, for tests and for a world that can't save. */
    static Answers inMemory() {
        Map<String, String> kept = new ConcurrentHashMap<>();
        return new Answers() {
            @Override public Optional<String> get(String hash) { return Optional.ofNullable(kept.get(hash)); }

            @Override public void put(String hash, String text) { kept.put(hash, text); }
        };
    }
}
