package com.cybersicilian.exile_core.ledger.client;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Matches a loaded frame to its summary by stable ID, including mirrored variants. */
final class FrameVariantSelection {
    record Match(int index, boolean mirrored) {}

    static <T, ID> Match find(List<T> sizes, Map<ID, T> mirrors, T frame, Function<T, ID> id) {
        ID target = id.apply(frame);
        for (int i = 0; i < sizes.size(); i++) {
            ID base = id.apply(sizes.get(i));
            if (base.equals(target)) return new Match(i, false);
            T mirror = mirrors.get(base);
            if (mirror != null && id.apply(mirror).equals(target)) return new Match(i, true);
        }
        return null;
    }
}
