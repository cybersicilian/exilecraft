package com.cybersicilian.exile.compat;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Cache keys for Curios lookups by predicate ({@code curios.PredicateKeyCacheMixin}, #2261 item 14). A stateless lambda
 * (a synthetic class with no fields) is one shared instance whose answer depends only on the stacks it is shown, so it
 * gets a key of its own; anything else gets the empty string, which Curios reads as "don't cache".
 */
public final class CuriosPredicateKeys {
    private static final AtomicInteger NEXT = new AtomicInteger();
    private static final ClassValue<String> KEYS = new ClassValue<>() {
        @Override
        protected String computeValue(Class<?> type) {
            boolean stateless = type.isSynthetic() && type.getDeclaredFields().length == 0;
            return stateless ? "exile_compat:predicate/" + NEXT.incrementAndGet() : "";
        }
    };

    private CuriosPredicateKeys() {
    }

    public static String keyFor(Object predicate) {
        return predicate == null ? "" : KEYS.get(predicate.getClass());
    }
}
