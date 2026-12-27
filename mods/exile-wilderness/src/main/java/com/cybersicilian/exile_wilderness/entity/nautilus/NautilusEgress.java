package com.cybersicilian.exile_wilderness.entity.nautilus;

import java.util.Optional;
import java.util.function.Predicate;

/** Ordered egress candidates; callers must check the passenger's entire collision box and loaded chunks. */
public final class NautilusEgress {
    private NautilusEgress() {}

    public record Offset(int x, int y, int z) {}

    public static Optional<Offset> find(Predicate<Offset> safe) {
        // Adjacent first, then above and below, without ever returning an unchecked fallback.
        for (int y : new int[] {0, 1, -1, 2}) {
            for (int radius = 2; radius <= 4; radius++) {
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                        Offset candidate = new Offset(x, y, z);
                        if (safe.test(candidate)) return Optional.of(candidate);
                    }
                }
            }
        }
        return Optional.empty();
    }
}
