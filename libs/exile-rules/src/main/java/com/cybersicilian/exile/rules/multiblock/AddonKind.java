package com.cybersicilian.exile.rules.multiblock;

import java.util.List;

/**
 * An upgrade block a structure accepts in its addon slots: found anywhere a slot cell holds a block matching one of
 * {@code matchers}, counted up to {@code max} (more than that stand there but add nothing).
 */
public record AddonKind(String name, List<BlockMatcher> matchers, int max) {
    public AddonKind {
        if (name.isBlank()) throw new IllegalArgumentException("addon kind needs a name");
        if (max < 0) throw new IllegalArgumentException("addon max must not be negative");
        matchers = List.copyOf(matchers);
    }

    public boolean matches(BlockInfo b) { return BlockMatcher.anyMatches(matchers, b); }
}
