package com.cybersicilian.exile.rules;

import java.util.Map;
import java.util.OptionalInt;

/**
 * The first act of each globe ring, by the ring's name as Exile Wilderness's layout gives it ({@code wake},
 * {@code settling}, ...; Exile Core's {@code ExileServices.ring}). The same ladder as docs/dyes.md and the Director's
 * {@code ringActs}: Wake 0, Settling 1, Frontier 3, Hardlands 5, Outlands 7; past the last ring ({@code default}, or
 * {@code beyond}) Act 9. What may stand or grow in a place keeps to its ring's first act (#2535: town growth).
 */
public final class RingActs {
    private static final Map<String, Integer> FIRST = Map.of(
            "wake", 0, "settling", 1, "frontier", 3, "hardlands", 5, "outlands", 7, "default", 9, "beyond", 9);

    private RingActs() {
    }

    /** The ring's first act; empty for no ring (null) or a name the ladder does not know. */
    public static OptionalInt firstAct(String ring) {
        Integer a = ring == null ? null : FIRST.get(ring);
        return a == null ? OptionalInt.empty() : OptionalInt.of(a);
    }
}
