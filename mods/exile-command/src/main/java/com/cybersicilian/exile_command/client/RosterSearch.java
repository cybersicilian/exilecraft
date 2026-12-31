package com.cybersicilian.exile_command.client;

import java.util.OptionalInt;

/**
 * An explicit resident link can land outside the current sort page. Start where the
 * user was, then visit the other pages once. A growing roster cannot extend a search,
 * and the server may clamp a requested page if residents leave. One reply per step.
 */
final class RosterSearch {
    private int start = -1, limit, next;
    private boolean done;

    OptionalInt after(int page, int total, int size, boolean found) {
        if (done) return OptionalInt.empty();
        done = true;
        if (found || size < 1 || total < 1 || page < 0) return OptionalInt.empty();
        int pages = Math.ceilDiv(total, size);
        if (page >= pages) return OptionalInt.empty();
        if (start < 0) {
            start = page;
            limit = pages;
        } else {
            if (page != next - 1) return OptionalInt.empty();
            limit = Math.min(limit, pages);
        }
        if (next == start) next++;
        if (next >= limit) return OptionalInt.empty();
        done = false;
        return OptionalInt.of(next++);
    }
}
