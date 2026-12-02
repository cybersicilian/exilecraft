package com.cybersicilian.exile.rules.story;

/**
 * What a place (a town, or a party on the road) remembers of its loud moments; {@link Pacing} reads and changes it.
 * Days are <b>seen days</b>: they count only while a player is near.
 *
 * @param seen      seen days so far
 * @param lastDay   the world day last counted, so a day counts once
 * @param restUntil the seen day the rest ends on
 * @param first     the seen day of the blow a second one would make a peak of, or -1
 * @param last      the last blow's key, so one long trouble (a herald, its night, its end) counts once
 * @param lastRest  the rest that blow earned, in seen days
 * @param hurt      how badly the place was hurt, 0 to 1
 * @param relieved  relief has been met since the hurt, so it heals faster
 */
public record Tension(int seen, long lastDay, int restUntil, int first, String last, int lastRest, double hurt,
                      boolean relieved) {
    /** Before any day was counted. */
    public static final long NO_DAY = Long.MIN_VALUE;

    Tension rest(int until) {
        return new Tension(seen, lastDay, Math.max(restUntil, until), first, last, lastRest, hurt, relieved);
    }

    Tension hurt(double now, boolean isRelieved) {
        return new Tension(seen, lastDay, restUntil, first, last, lastRest, now, isRelieved && now > 0);
    }
}
