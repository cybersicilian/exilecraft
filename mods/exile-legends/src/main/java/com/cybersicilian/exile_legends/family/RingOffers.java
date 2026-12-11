package com.cybersicilian.exile_legends.family;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Two players wed only when both offer (#3356): one holds out a Betrothal Ring to the other, and the other offers a
 * ring back within {@link #WINDOW_TICKS}. Pure, no Minecraft types; the open offers live only while the server runs,
 * since an offer a minute long need not survive a restart.
 */
public final class RingOffers {
    /** How long an offer stands, in game ticks: a minute. */
    public static final long WINDOW_TICKS = 1_200;

    public enum Answer { OFFERED, ACCEPTED }

    private record Offer(UUID to, long until) {}

    private final Map<UUID, Offer> open = new HashMap<>();

    /**
     * {@code from} offers a ring to {@code to} at {@code now}: ACCEPTED when {@code to} already offered one to
     * {@code from} that still stands (both offers are then spent), else OFFERED, replacing {@code from}'s older offer.
     */
    public Answer offer(UUID from, UUID to, long now) {
        if (from.equals(to)) throw new IllegalArgumentException("a ring is offered to someone else");
        Offer back = open.get(to);
        if (back != null && back.to().equals(from) && back.until() >= now) {
            open.remove(to);
            open.remove(from);
            return Answer.ACCEPTED;
        }
        open.put(from, new Offer(to, now + WINDOW_TICKS));
        return Answer.OFFERED;
    }

    /** Drops every offer that has run out by {@code now}. */
    public void expire(long now) {
        open.values().removeIf(o -> o.until() < now);
    }
}
