package com.cybersicilian.exile_command.role.work;

import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;

/** A local walking failure defers that stop, not all work. Retry after two minutes or a clock reset. */
final class BlockedStops {
    static final int RETRY = 2400;
    private static final int LIMIT = 128;
    private final LinkedHashMap<Long, Long> since = new LinkedHashMap<>();

    void fail(BlockPos at, long now) {
        since.values().removeIf(t -> !recent(t, now));
        since.putLast(at.asLong(), now);
        if (since.size() > LIMIT) since.pollFirstEntry();
    }

    boolean skip(BlockPos at, long now) {
        var when = since.get(at.asLong());
        return when != null && recent(when, now);
    }

    boolean any(long now) {
        return since.values().stream().anyMatch(t -> recent(t, now));
    }

    private static boolean recent(long when, long now) { return now >= when && now - when < RETRY; }
}
