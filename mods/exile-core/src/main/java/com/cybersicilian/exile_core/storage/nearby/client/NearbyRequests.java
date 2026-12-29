package com.cybersicilian.exile_core.storage.nearby.client;

/** One inventory opening at a time. Filtering is local, only the world highlights wait for typing to stop. */
final class NearbyRequests {
    private static final int REFRESH_TICKS = 40, QUIET_TICKS = 3;
    private long pendingUntil;
    private int refresh, quiet;

    void prefetched(long now) {
        pendingUntil = now + 2000;
    }

    /** A cancelled open cannot suppress later refreshes or a different inventory view. */
    boolean needsLook(long now, boolean ownMenu) {
        boolean sent = ownMenu && now < pendingUntil;
        pendingUntil = 0;
        refresh = REFRESH_TICKS;
        return !sent;
    }

    void edited(boolean blank) {
        quiet = blank ? 0 : QUIET_TICKS;
    }

    boolean refreshDue() {
        if (--refresh > 0) return false;
        refresh = REFRESH_TICKS;
        return true;
    }

    boolean findDue(boolean refreshing) {
        return quiet > 0 ? --quiet == 0 : refreshing;
    }

    boolean flush() {
        boolean pending = quiet > 0;
        quiet = 0;
        return pending;
    }
}
