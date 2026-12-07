package com.cybersicilian.exile_command.role.work;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who is on which work goal where (#2508), for the goals' caps ({@code max_per_place}, {@code max_in_town}), as
 * Millénaire counts villagers on a goal per building and per village. Not saved: a claim is refreshed while its
 * holder works and lapses after {@link #HOLD} ticks without, so a unit that vanished frees its place.
 */
final class GoalClaims {
    static final long HOLD = 1200;

    private record Claim(String goal, String town, String place, long tick) {}

    private static final Map<UUID, Claim> CLAIMS = new HashMap<>();

    private GoalClaims() {}

    /** {@code who} is on {@code goal} at {@code place} in {@code town} as of {@code now}. */
    static void hold(UUID who, String goal, String town, String place, long now) {
        CLAIMS.put(who, new Claim(goal, town, place, now));
    }

    static void release(UUID who) {
        CLAIMS.remove(who);
    }

    /** Others on {@code goal} at {@code place}. */
    static int at(UUID me, String goal, String place, long now) {
        return count(me, now, c -> c.goal.equals(goal) && c.place.equals(place));
    }

    /** Others on {@code goal} anywhere in {@code town}. */
    static int inTown(UUID me, String goal, String town, long now) {
        return count(me, now, c -> c.goal.equals(goal) && c.town.equals(town));
    }

    private static int count(UUID me, long now, java.util.function.Predicate<Claim> which) {
        CLAIMS.values().removeIf(c -> now - c.tick > HOLD || now < c.tick);
        int n = 0;
        for (Map.Entry<UUID, Claim> e : CLAIMS.entrySet()) if (!e.getKey().equals(me) && which.test(e.getValue())) n++;
        return n;
    }
}
